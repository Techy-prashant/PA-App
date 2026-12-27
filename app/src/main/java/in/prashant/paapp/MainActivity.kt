package `in`.prashant.paapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import `in`.prashant.paapp.core.design.PAAppTheme
import `in`.prashant.paapp.core.navigation.PAAppShell

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val appContainer = (application as PAApp).appContainer

        setContent {
            val themeMode by appContainer.themeStateHolder.themeMode.collectAsStateWithLifecycle()

            PAAppTheme(themeMode = themeMode) {
                PAAppShell(
                    appContainer = appContainer,
                    currentThemeMode = themeMode,
                    onThemeModeSelected = appContainer.themeStateHolder::setThemeMode,
                )
            }
        }
    }
}
