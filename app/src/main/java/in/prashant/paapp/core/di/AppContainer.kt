package `in`.prashant.paapp.core.di

import android.content.Context
import `in`.prashant.paapp.core.data.FoundationShellRepository
import `in`.prashant.paapp.core.data.local.PAAppDatabase
import `in`.prashant.paapp.core.data.preferences.DataStoreUserPreferencesRepository
import `in`.prashant.paapp.core.data.preferences.UserPreferencesRepository
import `in`.prashant.paapp.core.data.preferences.userPreferencesDataStore
import `in`.prashant.paapp.core.data.profile.DataStoreUserProfileRepository
import `in`.prashant.paapp.core.data.profile.UserProfileRepository
import `in`.prashant.paapp.core.data.profile.userProfileDataStore
import `in`.prashant.paapp.core.data.repository.OfflineTaskRepository
import `in`.prashant.paapp.core.data.repository.TaskRepository
import `in`.prashant.paapp.core.location.FusedLiveLocationRepository
import `in`.prashant.paapp.core.location.LiveLocationRepository

interface AppContainer {
    val taskRepository: TaskRepository
    val userPreferencesRepository: UserPreferencesRepository
    val userProfileRepository: UserProfileRepository
    val foundationShellRepository: FoundationShellRepository
    val liveLocationRepository: LiveLocationRepository
}

class DefaultAppContainer(
    context: Context,
) : AppContainer {

    private val appContext = context.applicationContext

    private val database: PAAppDatabase by lazy {
        PAAppDatabase.create(appContext)
    }

    override val taskRepository: TaskRepository by lazy {
        OfflineTaskRepository(
            taskDao = database.taskDao(),
            taskOccurrenceDao = database.taskOccurrenceDao(),
        )
    }

    override val userPreferencesRepository: UserPreferencesRepository by lazy {
        DataStoreUserPreferencesRepository(dataStore = appContext.userPreferencesDataStore)
    }

    override val userProfileRepository: UserProfileRepository by lazy {
        DataStoreUserProfileRepository(dataStore = appContext.userProfileDataStore)
    }

    override val foundationShellRepository: FoundationShellRepository by lazy {
        FoundationShellRepository()
    }

    override val liveLocationRepository: LiveLocationRepository by lazy {
        FusedLiveLocationRepository(
            context = appContext,
            userPreferencesRepository = userPreferencesRepository,
        )
    }
}
