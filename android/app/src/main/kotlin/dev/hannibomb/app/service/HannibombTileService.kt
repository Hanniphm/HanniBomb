package dev.hannibomb.app.service

import android.graphics.drawable.Icon
import androidx.annotation.StringRes
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast
import dev.hannibomb.app.R
import dev.hannibomb.app.data.RootShell
import dev.hannibomb.app.data.stats.StatsParser
import dev.hannibomb.shared.config.ConfigPaths
import dev.hannibomb.shared.config.TomlParser

class HannibombTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        updateTileState()
    }

    override fun onClick() {
        super.onClick()
        val current = resolveCurrentProfile()
        val nextMode =
            when (current) {
                "1", "performance" -> "balance"
                "2", "balance" -> "powersave"
                "3", "powersave" -> "fast"
                "4", "fast", "fas" -> "performance"
                else -> "balance"
            }

        // Profile changes and persistence are owned by the daemon.
        val resp = StatsParser.sendCommand("SETPROFILE ${nextMode.uppercase()}")
        val succeeded = if (resp == null) {
            RootShell.exec("${ConfigPaths.HANNIBOMBCTL_BIN} set-profile $nextMode") == 0
        } else {
            resp.startsWith("OK")
        }

        // Show Toast Notification
        if (succeeded) {
            Toast.makeText(
                this,
                getString(R.string.tile_toast_profile_set, getString(profileTitleRes(nextMode))),
                Toast.LENGTH_SHORT,
            ).show()
        } else {
            Toast.makeText(this, "Profile change failed", Toast.LENGTH_SHORT).show()
        }

        updateTileState()
    }

    private fun resolveCurrentProfile(): String {
        StatsParser.fetchStats()?.session?.profile?.lowercase()?.takeIf { it.isNotEmpty() }?.let {
            return it
        }
        val settingsText = RootShell.readText(ConfigPaths.SETTINGS_FILE)
        if (settingsText != null) {
            runCatching { TomlParser.parseSettings(settingsText).daemon.defaultMode.lowercase() }
                .getOrNull()
                ?.takeIf { it.isNotEmpty() }
                ?.let { return it }
        }
        return "balance"
    }

    private fun updateTileState() {
        val tile = qsTile ?: return
        val current = resolveCurrentProfile()
        val profileName = getString(profileTitleRes(current))
        val iconRes =
            when (current) {
                "1", "performance" -> R.drawable.ic_gamepad
                "3", "powersave" -> R.drawable.ic_battery
                "4", "fast", "fas" -> R.drawable.ic_gamepad
                else -> R.drawable.ic_settings
            }

        tile.label = getString(R.string.tile_label)
        tile.subtitle = profileName

        tile.icon = Icon.createWithResource(this, iconRes)
        tile.state = Tile.STATE_ACTIVE
        tile.updateTile()
    }

    /** Maps a raw profile key to its localized display-name string resource. */
    @StringRes
    private fun profileTitleRes(profile: String): Int =
        when (profile) {
            "1", "performance" -> R.string.profile_preset_performance_title
            "2", "balance" -> R.string.profile_preset_balance_title
            "3", "powersave" -> R.string.profile_preset_powersave_title
            "4", "fast", "fas" -> R.string.profile_preset_fas_title
            else -> R.string.profile_preset_balance_title
        }
}
