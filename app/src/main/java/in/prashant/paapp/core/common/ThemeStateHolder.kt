package `in`.prashant.paapp.core.common

import `in`.prashant.paapp.core.design.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Holds the in-memory theme selection for Phase 01 before DataStore persistence is introduced.
 */
class ThemeStateHolder(
    initialMode: ThemeMode = ThemeMode.SYSTEM,
) {
    private val _themeMode = MutableStateFlow(initialMode)
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    fun setThemeMode(mode: ThemeMode) {
        _themeMode.value = mode
    }
}
