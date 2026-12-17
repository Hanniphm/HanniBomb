#!/system/bin/sh
# hannibomb - Background Daemon Service Runner

MODDIR="${MODDIR:-${0%/*}}"
[ "$MODDIR" = "$0" ] && MODDIR="/data/adb/modules/hannibomb"

MODULE_CONFIG="${MODULE_CONFIG:-/data/adb/.config/hannibomb}"
LOGDIR="${LOGDIR:-/data/adb/hannibomb}"
SOCK="/dev/socket/hannibomb.sock"

# 1. Wait for Android Boot Completion
wait_for_boot() {
  if [ "$(getprop sys.boot_completed)" != "1" ]; then
    until [ "$(getprop sys.boot_completed)" = "1" ]; do
      sleep 2
    done
    sleep 3
  fi
}

# 2. Removal Guard (only runs after boot completed so PackageManager is up)
check_removal() {
  if [ -f "$MODDIR/remove" ] || [ -f "/data/adb/modules_update/hannibomb/remove" ]; then
    log -t hannibomb "Module marked for removal, executing cleanup..."
    [ -f "$MODDIR/uninstall.sh" ] && sh "$MODDIR/uninstall.sh"
    exit 0
  fi
}

# 3. Apply SELinux Policy Rules
apply_sepolicy() {
  local rule_file="$MODDIR/sepolicy.rule"
  [ -f "$rule_file" ] || return 0

  if [ -x /data/adb/ksu/bin/ksud ]; then
    /data/adb/ksu/bin/ksud sepolicy apply "$rule_file" >/dev/null 2>&1 || true
  elif [ -x /data/adb/ksud ]; then
    /data/adb/ksud sepolicy apply "$rule_file" >/dev/null 2>&1 || true
  elif command -v ksud >/dev/null 2>&1; then
    ksud sepolicy apply "$rule_file" >/dev/null 2>&1 || true
  elif command -v magiskpolicy >/dev/null 2>&1; then
    magiskpolicy --live --apply "$rule_file" >/dev/null 2>&1 || true
  elif [ -x /data/adb/ap/bin/magiskpolicy ]; then
    /data/adb/ap/bin/magiskpolicy --live --apply "$rule_file" >/dev/null 2>&1 || true
  elif [ -x /data/adb/magisk/magiskpolicy ]; then
    /data/adb/magisk/magiskpolicy --live --apply "$rule_file" >/dev/null 2>&1 || true
  fi
}

# 4. Apply optional SurfaceFlinger color display profile.
# Config is written by the Android configuration screen and is intentionally
# parsed through a strict whitelist before invoking the service command.
apply_color_display() {
  local conf="$MODULE_CONFIG/color_display.conf"
  [ -f "$conf" ] || return 0

  local enabled value
  enabled=$(sed -n 's/^enabled=//p' "$conf" | head -n 1 | tr -d '[:space:]')
  value=$(sed -n 's/^value=//p' "$conf" | head -n 1 | tr -d '[:space:]')

  case "$value" in
    1.0|1.1|1.2|1.3|1.4|1.5|1.6|1.7|1.8|1.9|2.0) ;;
    *) value="2.0" ;;
  esac

  case "$enabled" in
    true|1|yes|on) ;;
    *) value="1.0" ;;
  esac

  service call SurfaceFlinger 1022 f "$value" >/dev/null 2>&1 || \
    log -t hannibomb "Color display: SurfaceFlinger command failed (value=$value)"
}

# 5. Resolve Daemon Binary Path
resolve_daemon_bin() {
  for candidate in \
    "$MODDIR/system/bin/hannibomb" \
    "/data/adb/ksu/bin/hannibomb" \
    "/data/adb/ap/bin/hannibomb" \
    "/system/bin/hannibomb"; do
    if [ -x "$candidate" ]; then
      echo "$candidate"
      return 0
    fi
  done

  if command -v hannibomb >/dev/null 2>&1; then
    command -v hannibomb
    return 0
  fi

  echo "$MODDIR/system/bin/hannibomb"
}

# 6. Stop Running Processes
stop_proc() {
  local proc_name="$1"
  local pids
  pids=$(pidof "$proc_name" 2>/dev/null || pgrep -x "$proc_name" 2>/dev/null || true)
  pids=$(echo "$pids" | grep -v "^$$$" | tr '\n' ' ' || true)
  [ -z "${pids// /}" ] && return 0

  kill -TERM $pids 2>/dev/null || true
  for _ in 1 2 3; do
    kill -0 $pids 2>/dev/null || return 0
    sleep 1
  done
  kill -KILL $pids 2>/dev/null || true
}

# 7. Ensure PATH Symlinks for KernelSU & APatch
setup_symlinks() {
  for bin_dir in /data/adb/ksu/bin /data/adb/ap/bin; do
    if [ -d "$bin_dir" ]; then
      ln -sf "$MODDIR/system/bin/hannibomb" "$bin_dir/hannibomb"
      if [ -f "$MODDIR/system/bin/hannibombctl" ]; then
        chmod 0755 "$MODDIR/system/bin/hannibombctl" 2>/dev/null || true
        ln -sf "$MODDIR/system/bin/hannibombctl" "$bin_dir/hannibombctl"
      fi
    fi
  done
}

# Main Execution Flow
main() {
  wait_for_boot
  check_removal

  mkdir -p "$MODULE_CONFIG" "$LOGDIR"
  chmod 0755 "$MODULE_CONFIG" "$LOGDIR"

  apply_sepolicy
  apply_color_display

  HANNIBOMB_BIN="$(resolve_daemon_bin)"
  if [ ! -f "$HANNIBOMB_BIN" ] && [ ! -L "$HANNIBOMB_BIN" ]; then
    log -t hannibomb "ERROR: Daemon binary not found: $HANNIBOMB_BIN"
    exit 1
  fi
  chmod 0755 "$HANNIBOMB_BIN" 2>/dev/null || true

  setup_symlinks
  stop_proc hannibomb
  rm -f "$SOCK"

  log -t hannibomb "Starting hannibomb daemon from $HANNIBOMB_BIN..."
  export RUST_LOG=info
  export RUST_BACKTRACE=1

  if command -v setsid >/dev/null 2>&1; then
    setsid "$HANNIBOMB_BIN" >> "$LOGDIR/daemon.log" 2>&1 &
  else
    nohup "$HANNIBOMB_BIN" >> "$LOGDIR/daemon.log" 2>&1 &
  fi

  for _ in 1 2 3 4 5; do
    if pidof hannibomb >/dev/null 2>&1 && [ -S "$SOCK" ]; then
      log -t hannibomb "hannibomb daemon and IPC socket ready"
      exit 0
    fi
    sleep 1
  done

  if pidof hannibomb >/dev/null 2>&1; then
    log -t hannibomb "hannibomb daemon running (socket pending)"
    exit 0
  fi

  log -t hannibomb "ERROR: Failed to start hannibomb daemon"
  exit 1
}

main "$@"
