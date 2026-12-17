use crate::daemon::model::event::{DaemonEvent, EventSender};
use notify::{RecursiveMode, Watcher};
use std::path::PathBuf;
use tracing::{debug, error, warn};

pub const MODULE_PATH: &str = "/data/adb/modules/hannibomb";

/// Watch the module directory for a staged update.
///
/// Magisk/KernelSU drops an empty `update` file inside the module path
/// when a new version is flashed; the running daemon must stop gracefully
/// so the replacement binary takes over on the next boot. On a host where
/// the module path does not exist (development), the watch simply fails to
/// arm and the thread exits — the daemon keeps running normally.
fn perform_module_removal_cleanup() {
    warn!(target: "hannibomb::daemon", "Module removal detected, immediately uninstalling manager app and cleaning up");
    let _ = std::process::Command::new("/system/bin/sh")
        .arg("-c")
        .arg("export PATH=\"/system/bin:/system/xbin:$PATH\"; \
              am force-stop dev.hannibomb.app 2>/dev/null; \
              am force-stop dev.hannibomb.app.debug 2>/dev/null; \
              pm uninstall dev.hannibomb.app 2>/dev/null || pm uninstall --user 0 dev.hannibomb.app 2>/dev/null || cmd package uninstall dev.hannibomb.app 2>/dev/null; \
              pm uninstall dev.hannibomb.app.debug 2>/dev/null || pm uninstall --user 0 dev.hannibomb.app.debug 2>/dev/null || cmd package uninstall dev.hannibomb.app.debug 2>/dev/null; \
              rm -f /dev/socket/hannibomb.sock; \
              rm -rf /data/adb/.config/hannibomb /data/adb/hannibomb; \
              rm -f /data/adb/ksu/bin/hannibomb /data/adb/ap/bin/hannibomb /data/adb/ksu/bin/hannibombctl /data/adb/ap/bin/hannibombctl; \
              rm -f /data/local/tmp/hannibomb*")
        .status();
    std::process::exit(0);
}

pub fn start_module_update_watcher(event_tx: EventSender) {
    let modpath = PathBuf::from(MODULE_PATH);

    std::thread::spawn(move || {
        let tx = event_tx;
        let mut watcher = match notify::recommended_watcher(
            move |res: Result<notify::Event, notify::Error>| {
                let Ok(event) = res else {
                    return;
                };
                let is_remove = event
                    .paths
                    .iter()
                    .any(|p| p.file_name().is_some_and(|n| n == "remove"));
                if is_remove {
                    std::thread::spawn(perform_module_removal_cleanup);
                    return;
                }

                let is_update = event
                    .paths
                    .iter()
                    .any(|p| p.file_name().is_some_and(|n| n == "update"));
                if is_update {
                    warn!(target: "hannibomb::daemon", "Module update staged, requesting graceful stop");
                    let _ = tx.blocking_send(DaemonEvent::ModuleUpdate);
                }
            },
        ) {
            Ok(w) => w,
            Err(e) => {
                error!(target: "hannibomb::daemon", "Failed to create module update watcher: {e}");
                return;
            }
        };

        let watch_active = match watcher.watch(&modpath, RecursiveMode::NonRecursive) {
            Ok(()) => true,
            Err(e) => {
                warn!(
                    target: "hannibomb::daemon",
                    "Module update watch unavailable ({}): {e}",
                    modpath.display()
                );
                false
            }
        };

        debug!(
            target: "hannibomb::daemon",
            "Module update watcher started ({}, inotify={})",
            modpath.display(),
            watch_active
        );

        if watch_active {
            // Check once after arming inotify in case `remove` appeared before watch started.
            if modpath.join("remove").exists() {
                perform_module_removal_cleanup();
            }
            loop {
                std::thread::park();
            }
        } else {
            loop {
                std::thread::sleep(std::time::Duration::from_secs(2));
                if modpath.join("remove").exists() {
                    perform_module_removal_cleanup();
                }
            }
        }
    });
}
