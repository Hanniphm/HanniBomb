package dev.hannibomb.app

import android.content.Context
import android.content.res.Configuration
import android.database.ContentObserver
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.createLifecycleAwareWindowRecomposer
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.hannibomb.app.data.ThemePrefs
import dev.hannibomb.app.ui.components.HannibombMotionScale
import dev.hannibomb.app.ui.components.LocalHannibombHaptics
import dev.hannibomb.app.ui.components.LocalBlurIntensityDp
import dev.hannibomb.app.ui.components.LocalCardCornerDp
import dev.hannibomb.app.ui.components.ProvideModalBlurState
import dev.hannibomb.app.ui.components.modalBackdropBlur
import dev.hannibomb.app.ui.components.rememberHannibombHaptics
import dev.hannibomb.app.ui.navigation.HannibombNavigation
import dev.hannibomb.app.ui.theme.HannibombTheme
import dev.hannibomb.app.util.LocaleHelper
import dev.hannibomb.app.util.UiWatchdog
import dev.hannibomb.app.viewmodel.ThemeViewModel
import dev.hannibomb.app.viewmodel.UiViewModel

class MainActivity : ComponentActivity() {
    private val viewModel: UiViewModel by viewModels()
    private val themeViewModel: ThemeViewModel by viewModels()

    // Observable configuration state to trigger instant Compose recomposition on system QS toggle
    private var configurationState by mutableStateOf(Configuration())
    private var systemScaleObserver: ContentObserver? = null
    private val uiWatchdog: UiWatchdog by lazy { UiWatchdog.create(applicationContext) }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrapContext(newBase))
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        configurationState = Configuration(newConfig)
        LocaleHelper.applySavedLocale(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        LocaleHelper.applySavedLocale(this)
        enableEdgeToEdge()
        systemScaleObserver = HannibombMotionScale.followSystemScale(this)
        configurationState = Configuration(resources.configuration)
        val motionRecomposer =
            window.decorView.createLifecycleAwareWindowRecomposer(
                coroutineContext = HannibombMotionScale.durationScale,
                lifecycle = lifecycle,
            )
        setContent(parent = motionRecomposer) {
            val config = configurationState
            val prefs by themeViewModel.prefs.collectAsStateWithLifecycle()
            val resolvedPrefs = prefs ?: ThemePrefs()
            val currentLanguage by LocaleHelper.currentLanguage.collectAsStateWithLifecycle()
            val baseContext = LocalContext.current
            val localizedContext =
                remember(baseContext, currentLanguage, config) {
                    LocaleHelper.wrapContext(baseContext, currentLanguage)
                }
            val hannibombHaptics = rememberHannibombHaptics(resolvedPrefs.hapticStrength)

            SideEffect {
                HannibombMotionScale.speed = resolvedPrefs.motionSpeed
            }

            CompositionLocalProvider(
                LocalContext provides localizedContext,
                LocalConfiguration provides config,
                LocalHannibombHaptics provides hannibombHaptics,
                LocalBlurIntensityDp provides resolvedPrefs.blurRadiusDp.dp,
                LocalCardCornerDp provides resolvedPrefs.cardCornerDp.dp,
                androidx.activity.compose.LocalActivityResultRegistryOwner provides this@MainActivity,
                androidx.activity.compose.LocalOnBackPressedDispatcherOwner provides this@MainActivity,
            ) {
                HannibombTheme(prefs = prefs) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        ProvideModalBlurState { modalBlurState ->
                            Box(modifier = Modifier.fillMaxSize().modalBackdropBlur(modalBlurState)) {
                                HannibombNavigation(
                                    viewModel = viewModel,
                                    themeViewModel = themeViewModel,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.setActive(true)
        uiWatchdog.startWhenForeground()
    }

    override fun onStop() {
        super.onStop()
        uiWatchdog.stopWhenBackground()
        viewModel.setActive(false)
    }

    override fun onDestroy() {
        systemScaleObserver?.let { contentResolver.unregisterContentObserver(it) }
        systemScaleObserver = null
        super.onDestroy()
    }
}
