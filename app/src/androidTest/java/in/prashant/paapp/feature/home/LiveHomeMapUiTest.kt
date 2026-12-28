package `in`.prashant.paapp.feature.home

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import `in`.prashant.paapp.core.data.FoundationShellRepository
import `in`.prashant.paapp.core.data.local.PAAppDatabase
import `in`.prashant.paapp.core.data.model.AdaptiveMapZoomCalculator
import `in`.prashant.paapp.core.data.model.GeoPoint
import `in`.prashant.paapp.core.data.model.LiveLocationState
import `in`.prashant.paapp.core.data.model.LocationAvailabilityState
import `in`.prashant.paapp.core.data.model.LocationFix
import `in`.prashant.paapp.core.data.model.LocationPermissionState
import `in`.prashant.paapp.core.data.model.LocationPrecision
import `in`.prashant.paapp.core.data.model.UserProfile
import `in`.prashant.paapp.core.data.profile.DataStoreUserProfileRepository
import `in`.prashant.paapp.core.data.repository.OfflineTaskRepository
import `in`.prashant.paapp.core.design.PAAppTheme
import `in`.prashant.paapp.core.design.ThemeMode
import `in`.prashant.paapp.core.location.LiveLocationRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

private class FakeLiveLocationRepository : LiveLocationRepository {
    private val _state = MutableStateFlow(LiveLocationState())
    override val locationState: StateFlow<LiveLocationState> = _state.asStateFlow()

    var startCount = 0
    var stopCount = 0
    var recalibrateCount = 0

    override fun startForegroundUpdates() {
        startCount += 1
        _state.update { it.copy(isForegroundUpdating = true) }
    }

    override fun stopForegroundUpdates() {
        stopCount += 1
        _state.update { it.copy(isForegroundUpdating = false) }
    }

    override fun refreshNow() = Unit

    override fun recalibrateReferenceToCurrent() {
        recalibrateCount += 1
        val cur = _state.value.currentLocation ?: return
        _state.update {
            it.copy(
                referenceLocation = cur.point,
                distanceFromReferenceKm = 0.0,
                targetZoom = AdaptiveMapZoomCalculator.calculateZoom(cur.point, cur.point, cur.precision),
                isAutoFollowEnabled = true,
            )
        }
    }

    override fun resetReferenceLocation() {
        _state.update { it.copy(referenceLocation = null, distanceFromReferenceKm = 0.0) }
    }

    override fun setAutoFollow(enabled: Boolean) {
        _state.update { it.copy(isAutoFollowEnabled = enabled) }
    }

    fun emitFix(
        point: GeoPoint,
        precision: LocationPrecision = LocationPrecision.PRECISE,
        accuracyMeters: Float = 12f,
    ) {
        val perm = when (precision) {
            LocationPrecision.PRECISE -> LocationPermissionState.PRECISE_GRANTED
            LocationPrecision.APPROXIMATE -> LocationPermissionState.APPROXIMATE_GRANTED
            LocationPrecision.NONE -> LocationPermissionState.DENIED
        }
        val ref = _state.value.referenceLocation ?: point
        val dist = AdaptiveMapZoomCalculator.distanceKm(ref, point)
        val zoom = AdaptiveMapZoomCalculator.calculateZoom(ref, point, precision)
        val avail = if (precision == LocationPrecision.PRECISE) {
            LocationAvailabilityState.LIVE_PRECISE
        } else {
            LocationAvailabilityState.LIVE_APPROXIMATE
        }
        _state.update {
            it.copy(
                permissionState = perm,
                availabilityState = avail,
                currentLocation = LocationFix(point, accuracyMeters, System.currentTimeMillis(), precision),
                referenceLocation = ref,
                distanceFromReferenceKm = dist,
                targetZoom = zoom,
            )
        }
    }

    fun revokePermission() {
        stopForegroundUpdates()
        _state.update {
            it.copy(
                permissionState = LocationPermissionState.DENIED,
                availabilityState = LocationAvailabilityState.PERMISSION_REQUIRED,
                currentLocation = null,
            )
        }
    }
}

class LiveHomeMapUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var database: PAAppDatabase
    private lateinit var dataStoreScope: CoroutineScope
    private lateinit var fakeLocationRepo: FakeLiveLocationRepository
    private lateinit var homeViewModel: HomeViewModel

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, PAAppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dataStoreScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        val dsFile = File(tempFolder.newFolder("live_map_ui"), "profile.preferences_pb")
        val profileRepo = DataStoreUserProfileRepository(
            PreferenceDataStoreFactory.create(scope = dataStoreScope, produceFile = { dsFile }),
        )
        runBlocking {
            profileRepo.saveProfile(UserProfile(preferredName = "Prashant", onboardingCompleted = true))
        }
        fakeLocationRepo = FakeLiveLocationRepository()
        homeViewModel = HomeViewModel(
            taskRepository = OfflineTaskRepository(database.taskDao(), database.taskOccurrenceDao()),
            userProfileRepository = profileRepo,
            shellRepository = FoundationShellRepository(),
            liveLocationRepository = fakeLocationRepo,
        )
    }

    @After
    fun tearDown() {
        database.close()
        dataStoreScope.cancel()
    }

    @Test
    fun homeMap_tracksPermissionApproximateAdaptiveZoomRecenterAndRevocation() {
        val homePoint = GeoPoint(28.6139, 77.2090)
        val fiveKmNorth = GeoPoint(28.6589, 77.2090)

        composeRule.setContent {
            val state = homeViewModel.uiState.collectAsStateWithLifecycle()
            PAAppTheme(themeMode = ThemeMode.LIGHT) {
                HomeScreen(
                    uiState = state.value,
                    currentThemeMode = ThemeMode.LIGHT,
                    onThemeModeSelected = {},
                    onSaveProfileEdits = homeViewModel::updateProfile,
                    onRefreshLocalContext = {},
                    onReplayOnboarding = {},
                    onDeleteProfileData = homeViewModel::deleteProfileData,
                    onToggleTaskCompletion = homeViewModel::toggleItemCompletion,
                    onTaskClick = {},
                    onQuickAddTask = {},
                    onNavigateToPlanner = {},
                    onNavigateToActivity = {},
                    onStartLocationUpdates = homeViewModel::startLocationUpdates,
                    onStopLocationUpdates = homeViewModel::stopLocationUpdates,
                    onSetMapAutoFollow = homeViewModel::setMapAutoFollow,
                    onRecalibrateHomeReference = homeViewModel::recalibrateHomeReference,
                    onResetHomeReference = homeViewModel::resetHomeReference,
                )
            }
        }

        // Lifecycle startup should have initiated foreground updates
        composeRule.waitForIdle()
        assertTrue(fakeLocationRepo.startCount >= 1)
        composeRule.onNodeWithContentDescription("Enable location").assertIsDisplayed()

        // Approximate fix shows explicit "Approx · 0.0 km" and capped zoom (<= 14.2)
        composeRule.runOnUiThread {
            fakeLocationRepo.emitFix(homePoint, LocationPrecision.APPROXIMATE, accuracyMeters = 800f)
        }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Approx · 0.0 km").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("© OpenMapTiles · © OpenStreetMap contributors").assertIsDisplayed()
        assertTrue(
            composeRule.onAllNodesWithText("OpenFreeMap", substring = true)
                .fetchSemanticsNodes()
                .isEmpty(),
        )
        composeRule.onNodeWithContentDescription("OpenStreetMap copyright notice").assertIsDisplayed()
        assertTrue(homeViewModel.uiState.value.liveLocationState.targetZoom <= 14.21)

        // Precise movement 5 km away adapts zoom out & keeps current position as camera target
        composeRule.runOnUiThread {
            fakeLocationRepo.emitFix(fiveKmNorth, LocationPrecision.PRECISE, accuracyMeters = 10f)
        }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("5.0 km").fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(fiveKmNorth, homeViewModel.uiState.value.liveLocationState.cameraTarget?.center)
        assertEquals(13.5, homeViewModel.uiState.value.liveLocationState.targetZoom, 0.15)

        // Moving back near home reference zooms back in cleanly
        composeRule.runOnUiThread {
            fakeLocationRepo.emitFix(homePoint, LocationPrecision.PRECISE, accuracyMeters = 10f)
        }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("0.0 km").fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(17.5, homeViewModel.uiState.value.liveLocationState.targetZoom, 0.05)

        // Simulate user manual pan -> Recenter button appears -> tap Recenter resumes auto-follow
        composeRule.runOnUiThread {
            homeViewModel.setMapAutoFollow(false)
        }
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithContentDescription("Recenter map").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithContentDescription("Recenter map").performClick()
        assertTrue(homeViewModel.uiState.value.liveLocationState.isAutoFollowEnabled)

        // Permission revocation stops updates and returns to clean permission prompt
        composeRule.runOnUiThread {
            fakeLocationRepo.revokePermission()
        }
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithContentDescription("Enable location").fetchSemanticsNodes().isNotEmpty()
        }
        assertFalse(homeViewModel.uiState.value.liveLocationState.isForegroundUpdating)
    }
}
