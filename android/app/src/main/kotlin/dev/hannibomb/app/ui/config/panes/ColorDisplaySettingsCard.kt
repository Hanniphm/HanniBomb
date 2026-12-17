package dev.hannibomb.app.ui.config.panes

import android.widget.Toast
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ColorLens
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import dev.hannibomb.app.R
import dev.hannibomb.app.data.RootShell
import dev.hannibomb.app.ui.components.SettingsSubsection
import dev.hannibomb.app.ui.components.SliderSettingItem
import dev.hannibomb.app.ui.components.SwitchSettingItem
import dev.hannibomb.app.ui.components.itemShapeFor
import dev.hannibomb.shared.config.ConfigPaths
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * SurfaceFlinger saturation control, following the simple 1.0–2.0 range
 * used by AyundaRisuColorEnhancer (LoggingNewMemory, MIT).
 *
 * Values are whitelisted before they reach the root shell; the saved config
 * is consumed by module/service.sh on the next boot as well as applied live.
 */
@Composable
fun ColorDisplaySettingsCard() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var enabled by remember { mutableStateOf(false) }
    var intensity by remember { mutableFloatStateOf(2.0f) }
    var loaded by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val raw = withContext(Dispatchers.IO) { RootShell.readText(ConfigPaths.COLOR_DISPLAY_FILE) }
        if (!raw.isNullOrBlank()) {
            val values = raw.lineSequence()
                .mapNotNull { line ->
                    val pair = line.trim().split("=", limit = 2)
                    if (pair.size == 2) pair[0] to pair[1] else null
                }.toMap()
            enabled = values["enabled"]?.equals("true", ignoreCase = true) == true
            intensity = (values["value"]?.toFloatOrNull() ?: 2.0f).coerceIn(1.0f, 2.0f)
        }
        loaded = true
    }

    fun applyColorDisplay(nextEnabled: Boolean, nextIntensity: Float) {
        val safeValue = (nextIntensity.coerceIn(1.0f, 2.0f) * 10f).toInt() / 10f
        val valueText = String.format(Locale.US, "%.1f", safeValue)
        val conf = "enabled=$nextEnabled\nvalue=$valueText\n"
        scope.launch(Dispatchers.IO) {
            val persisted = RootShell.writeText(ConfigPaths.COLOR_DISPLAY_FILE, conf)
            val target = if (nextEnabled) valueText else "1.0"
            val exitCode = RootShell.exec("service call SurfaceFlinger 1022 f $target")
            withContext(Dispatchers.Main) {
                val message = when {
                    !persisted -> context.getString(R.string.config_color_display_save_failed)
                    exitCode != 0 -> context.getString(R.string.config_color_display_apply_failed)
                    else -> context.getString(R.string.config_color_display_saved)
                }
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            }
        }
    }

    SettingsSubsection(title = stringResource(R.string.config_color_display_title)) {
        SwitchSettingItem(
            title = stringResource(R.string.config_color_display_enable),
            subtitle = stringResource(R.string.config_color_display_enable_desc),
            checked = enabled,
            onCheckedChange = { value ->
                enabled = value
                applyColorDisplay(value, intensity)
            },
            icon = Icons.Outlined.ColorLens,
            shape = itemShapeFor(0, 2),
            enabled = loaded,
        )
        SliderSettingItem(
            title = stringResource(R.string.config_color_display_strength),
            description = stringResource(R.string.config_color_display_desc),
            icon = Icons.Outlined.Tune,
            value = intensity,
            onValueChange = { intensity = it.coerceIn(1.0f, 2.0f) },
            onValueChangeFinished = { applyColorDisplay(enabled, intensity) },
            valueRange = 1.0f..2.0f,
            steps = 9,
            displayValueFormatter = { String.format(Locale.US, "%.1f", it) },
            shape = itemShapeFor(1, 2),
            enabled = loaded && enabled,
        )
    }
}
