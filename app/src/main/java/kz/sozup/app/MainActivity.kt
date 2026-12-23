package kz.sozup.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import kz.sozup.app.domain.model.ThemeMode
import kz.sozup.app.presentation.navigation.SozUpNavigation
import kz.sozup.app.presentation.theme.SozUpTheme
import kz.sozup.app.presentation.viewmodel.MainViewModel

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()
    private var isTrainingRequested by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        // Заставка видна, пока из DataStore читается выбранная тема.
        installSplashScreen().setKeepOnScreenCondition { viewModel.themeMode.value == null }
        super.onCreate(savedInstanceState)
        // После поворота экрана старое уведомление не должно открыть тренировку повторно.
        if (savedInstanceState == null) handleIntent(intent)
        enableEdgeToEdge()

        setContent {
            val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
            val isDark = when (themeMode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM, null -> isSystemInDarkTheme()
            }
            LaunchedEffect(isDark) {
                val style = SystemBarStyle.auto(
                    lightScrim = android.graphics.Color.TRANSPARENT,
                    darkScrim = android.graphics.Color.TRANSPARENT,
                ) { isDark }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            SozUpTheme(isDark = isDark) {
                SozUpNavigation(
                    isTrainingRequested = isTrainingRequested,
                    onTrainingOpened = { isTrainingRequested = false },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent) {
        if (intent.action == ACTION_OPEN_TRAINING) isTrainingRequested = true
    }

    companion object {
        const val ACTION_OPEN_TRAINING = "kz.sozup.app.action.OPEN_TRAINING"
    }
}
