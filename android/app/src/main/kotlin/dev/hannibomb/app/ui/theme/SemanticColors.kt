package dev.hannibomb.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class HannibombSemanticColors(
    val success: Color,
    val onSuccess: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warning: Color,
    val onWarning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
)

internal val LightSemanticColors =
    HannibombSemanticColors(
        success = HannibombSuccessLight,
        onSuccess = HannibombOnSuccessLight,
        successContainer = HannibombSuccessContainerLight,
        onSuccessContainer = HannibombOnSuccessContainerLight,
        warning = HannibombWarningLight,
        onWarning = HannibombOnWarningLight,
        warningContainer = HannibombWarningContainerLight,
        onWarningContainer = HannibombOnWarningContainerLight,
    )

internal val DarkSemanticColors =
    HannibombSemanticColors(
        success = HannibombSuccessDark,
        onSuccess = HannibombOnSuccessDark,
        successContainer = HannibombSuccessContainerDark,
        onSuccessContainer = HannibombOnSuccessContainerDark,
        warning = HannibombWarningDark,
        onWarning = HannibombOnWarningDark,
        warningContainer = HannibombWarningContainerDark,
        onWarningContainer = HannibombOnWarningContainerDark,
    )

val LocalHannibombSemanticColors = compositionLocalOf { LightSemanticColors }
