package dev.hannibomb.app.ui.config.popups

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.hannibomb.app.ui.components.HannibombDragHandle
import dev.hannibomb.app.ui.components.HannibombModalBottomSheet
import dev.hannibomb.app.ui.components.rememberExpandedSheetState
import dev.hannibomb.app.ui.config.components.BottomSheetHeader
import dev.hannibomb.app.ui.config.components.RichSelectionCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LogLevelPickerPopup(
    logLevel: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberExpandedSheetState()

    val levels =
        listOf(
            Triple("trace", "Verbose Trace Logging", "Logs every internal function call and micro-event. High verbosity for debugging."),
            Triple("debug", "Detailed Debug Output", "Logs frame statistics, socket commands, and kernel events."),
            Triple("info", "Standard Operational Info", "Logs game detection, profile transitions, and thermal warnings. (Recommended)"),
            Triple("warn", "Warnings Only", "Logs only potential issues or unexpected states."),
            Triple("error", "Critical Errors Only", "Logs only critical failures and exceptions."),
        )

    HannibombModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = { HannibombDragHandle() },
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        LazyColumn(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(top = 4.dp, bottom = 48.dp),
        ) {
            item(key = "log_level_header", contentType = "sheet_header") {
                BottomSheetHeader(
                    title =
                        androidx.compose.ui.res
                            .stringResource(dev.hannibomb.app.R.string.config_log_verbosity),
                    subtitle = "${androidx.compose.ui.res.stringResource(dev.hannibomb.app.R.string.common_active)}: ${logLevel.uppercase()}",
                )
            }

            items(
                count = levels.size,
                key = { index -> levels[index].first },
                contentType = { "log_level" },
            ) { index ->
                val (key, sub, desc) = levels[index]
                val isSelected = key.equals(logLevel, ignoreCase = true)
                val icon =
                    when (key) {
                        "trace" -> Icons.Outlined.BugReport
                        "debug" -> Icons.Outlined.Terminal
                        "info" -> Icons.Outlined.Info
                        "warn" -> Icons.Outlined.WarningAmber
                        "error" -> Icons.Outlined.ErrorOutline
                        else -> Icons.Outlined.Description
                    }

                RichSelectionCard(
                    title = key.uppercase(),
                    subtitle = sub,
                    description = desc,
                    icon = icon,
                    selected = isSelected,
                    onClick = { onSelect(key) },
                )
            }
        }
    }
}
