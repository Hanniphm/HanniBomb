use clap::builder::styling::{AnsiColor, Effects, Styles};

pub fn cli_styles() -> Styles {
    Styles::styled()
        .header(AnsiColor::Cyan.on_default() | Effects::BOLD)
        .usage(AnsiColor::Cyan.on_default() | Effects::BOLD)
        .literal(AnsiColor::Yellow.on_default() | Effects::BOLD)
        .placeholder(AnsiColor::Green.on_default())
}

pub const EXAMPLES: &str = "\
EXAMPLES:
  hannibombctl status                      Check daemon status and active game session
  hannibombctl doctor                      Run health check across daemon, Binder, HALs, and config
  hannibombctl fg                          Inspect current foreground app, GameMode, and GPU VRAM
  hannibombctl info                        Inspect hardware, SoC board, and eBPF support
  hannibombctl monitor                     Live telemetry stream (matching info format)
  hannibombctl monitor --oneline           Single-line compact telemetry
  hannibombctl log -f                      Follow daemon logs in real-time
  hannibombctl set-profile performance     Switch daemon power profile
  hannibombctl set-governor walt           Switch active/default CPU governor
  hannibombctl update-game <pkg> --fps 120 Update per-game profile settings
  hannibombctl thermal preset extreme      Apply Xiaomi sconfig thermal preset
  hannibombctl config validate             Validate settings.toml and gamelist.toml
  hannibombctl binder probe                Probe Android Binder and Stable AIDL HALs
  hannibombctl restart                     Gracefully restart daemon";
