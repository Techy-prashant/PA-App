package `in`.prashant.paapp.core.di

import `in`.prashant.paapp.core.common.ThemeStateHolder
import `in`.prashant.paapp.core.data.FoundationShellRepository

interface AppContainer {
    val themeStateHolder: ThemeStateHolder
    val foundationShellRepository: FoundationShellRepository
}

class DefaultAppContainer : AppContainer {
    override val themeStateHolder: ThemeStateHolder by lazy {
        ThemeStateHolder()
    }

    override val foundationShellRepository: FoundationShellRepository by lazy {
        FoundationShellRepository()
    }
}
