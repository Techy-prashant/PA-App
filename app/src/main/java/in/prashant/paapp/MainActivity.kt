package `in`.prashant.paapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import `in`.prashant.paapp.core.design.PAAppTheme
import `in`.prashant.paapp.core.navigation.PAAppShell

class MainActivity : ComponentActivity() {

    private val mainViewModel: MainViewModel by viewModels {
        val appContainer = (application as PAApp).appContainer
        MainViewModel.provideFactory(appContainer.userPreferencesRepository)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val appContainer = (application as PAApp).appContainer

        setContent {
            val themeState by mainViewModel.themeState.collectAsStateWithLifecycle()

            when (val currentState = themeState) {
                AppThemeUiState.Loading -> {
                    // Wait for persisted DataStore theme before composing the UI to avoid theme flicker.
                }
                is AppThemeUiState.Ready -> {
                    PAAppTheme(themeMode = currentState.themeMode) {
                        PAAppShell(
                            appContainer = appContainer,
                            currentThemeMode = currentState.themeMode,
                            onThemeModeSelected = mainViewModel::setThemeMode,
                        )
                    }
                }
            }
        }
    }
}
