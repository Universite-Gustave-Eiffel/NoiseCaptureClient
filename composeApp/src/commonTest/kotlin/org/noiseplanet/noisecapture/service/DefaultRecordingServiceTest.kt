package org.noiseplanet.noisecapture.service

import Platform
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.noiseplanet.noisecapture.TestClock
import org.noiseplanet.noisecapture.TestLogger
import org.noiseplanet.noisecapture.log.Logger
import org.noiseplanet.noisecapture.mock.MockAudioRecordingService
import org.noiseplanet.noisecapture.mock.MockAudioSource
import org.noiseplanet.noisecapture.mock.MockFileSystemService
import org.noiseplanet.noisecapture.mock.MockMicrophoneProviderService
import org.noiseplanet.noisecapture.mock.MockPermissionService
import org.noiseplanet.noisecapture.mock.MockPlatform
import org.noiseplanet.noisecapture.mock.MockStorageService
import org.noiseplanet.noisecapture.mock.MockUserLocationService
import org.noiseplanet.noisecapture.mock.MockUserSettingsService
import org.noiseplanet.noisecapture.model.dao.LeqSequenceFragment
import org.noiseplanet.noisecapture.model.dao.LocationSequenceFragment
import org.noiseplanet.noisecapture.model.dao.Measurement
import org.noiseplanet.noisecapture.model.dao.UserStatistics
import org.noiseplanet.noisecapture.services.audio.DefaultLiveAudioService
import org.noiseplanet.noisecapture.services.audio.LiveAudioService
import org.noiseplanet.noisecapture.services.audio.MicrophoneProviderService
import org.noiseplanet.noisecapture.services.campaign.CampaignService
import org.noiseplanet.noisecapture.services.campaign.DefaultCampaignService
import org.noiseplanet.noisecapture.services.measurement.DefaultMeasurementService
import org.noiseplanet.noisecapture.services.measurement.DefaultRecordingService
import org.noiseplanet.noisecapture.services.measurement.MeasurementService
import org.noiseplanet.noisecapture.services.statistics.DefaultUserStatisticsService
import org.noiseplanet.noisecapture.services.statistics.UserStatisticsService
import org.noiseplanet.noisecapture.services.storage.StorageService
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue


@OptIn(ExperimentalCoroutinesApi::class)
class DefaultRecordingServiceTest {

    // - Dependencies

    private val scope = TestScope()
    private val clock = TestClock(scope.testScheduler)
    private val logger: Logger = TestLogger()
    private val platform: Platform = MockPlatform()

    private lateinit var measurementService: MeasurementService
    private lateinit var measurementStorageService: StorageService<Measurement>
    private lateinit var statisticsStorageService: StorageService<UserStatistics>
    private lateinit var leqSequenceStorageService: StorageService<LeqSequenceFragment>
    private lateinit var locationSequenceStorageService: StorageService<LocationSequenceFragment>
    private lateinit var campaignService: CampaignService
    private lateinit var userStatisticsService: UserStatisticsService
    private lateinit var fileSystemService: MockFileSystemService
    private lateinit var userLocationService: MockUserLocationService
    private lateinit var userSettingsService: MockUserSettingsService
    private lateinit var liveAudioService: LiveAudioService
    private lateinit var audioRecordingService: MockAudioRecordingService
    private lateinit var permissionService: MockPermissionService
    private lateinit var microphoneProvider: MicrophoneProviderService
    private lateinit var audioSource: MockAudioSource


    // - Lifecycle

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher(scope.testScheduler))

        measurementStorageService = MockStorageService()
        statisticsStorageService = MockStorageService()
        leqSequenceStorageService = MockStorageService()
        locationSequenceStorageService = MockStorageService()
        fileSystemService = MockFileSystemService()
        permissionService = MockPermissionService()
        userSettingsService = MockUserSettingsService()
        userLocationService = MockUserLocationService(clock)

        audioRecordingService = MockAudioRecordingService(
            fileSystemService = fileSystemService,
            scope = scope.backgroundScope,
        )
        campaignService = DefaultCampaignService(
            userSettingsService = MockUserSettingsService(),
            clock = clock,
        )
        userStatisticsService = DefaultUserStatisticsService(
            statisticsStorageService = statisticsStorageService,
            measurementStorageService = measurementStorageService,
            logger = logger
        )
        microphoneProvider = MockMicrophoneProviderService(
            calibrationService = MockStorageService(),
            scope = scope.backgroundScope,
        )
        measurementService = DefaultMeasurementService(
            measurementStorageService = measurementStorageService,
            leqSequenceStorageService = leqSequenceStorageService,
            locationSequenceStorageService = locationSequenceStorageService,
            campaignService = campaignService,
            userStatisticsService = userStatisticsService,
            fileSystemService = fileSystemService,
            microphoneProvider = microphoneProvider,
            platform = platform,
            logger = logger,
            clock = clock,
        )
        audioSource = MockAudioSource(
            microphoneProvider = microphoneProvider,
            scope = scope.backgroundScope,
            clock = clock,
            logger = logger,
        )
        liveAudioService = DefaultLiveAudioService(
            audioSource = audioSource,
            permissionService = permissionService,
            settingsService = userSettingsService,
            microphoneProvider = microphoneProvider,
            logger = logger,
            scope = scope.backgroundScope,
        )
    }


    // - Tests

    @Test
    fun testRecordMeasurement() = scope.runTest {
        val recordingService = DefaultRecordingService(
            measurementService = measurementService,
            userLocationService = userLocationService,
            liveAudioService = liveAudioService,
            audioRecordingService = audioRecordingService,
            settingsService = userSettingsService,
            logger = logger,
            clock = clock,
            scope = scope.backgroundScope,
        )
        liveAudioService.setupAudioSource()
        assertFalse(recordingService.isRecording)

        recordingService.start()
        assertTrue(recordingService.isRecording)
        assertTrue(userLocationService.isUpdatingLocation)

        val measurementId = measurementService.ongoingMeasurementUuid
        assertNotNull(measurementId)

        audioSource.mockEmitSamples()
        measurementService.getOngoingMeasurementLaeqMetricsFlow().first { it != null }

        recordingService.endAndSave()
        assertFalse(recordingService.isRecording)

        val measurement = measurementService.getMeasurementFlow(measurementId).first { it != null }
        assertNotNull(measurement)
        assertNotNull(measurement.recordedAudioUrl?.let { fileSystemService.read(it) })
        assertEquals(1, measurement.leqsSequenceIds.size)
        assertEquals(1, measurement.locationSequenceIds.size)
        assertNotNull(userStatisticsService.get())
    }

    @Test
    fun testDiscardMeasurement() = scope.runTest {
        val recordingService = DefaultRecordingService(
            measurementService = measurementService,
            userLocationService = userLocationService,
            liveAudioService = liveAudioService,
            audioRecordingService = audioRecordingService,
            settingsService = userSettingsService,
            logger = logger,
            clock = clock,
            scope = scope.backgroundScope,
        )
        liveAudioService.setupAudioSource()

        recordingService.start()
        val measurementId = measurementService.ongoingMeasurementUuid
        assertNotNull(measurementId)

        audioSource.mockEmitSamples()
        measurementService.getOngoingMeasurementLaeqMetricsFlow().first { it != null }

        recordingService.endAndDiscard()
        assertFalse(recordingService.isRecording)
        testScheduler.runCurrent()

        assertEquals(emptyList(), measurementStorageService.getAll())
        assertEquals(emptyList(), leqSequenceStorageService.getAll())
        assertEquals(UserStatistics(), userStatisticsService.get())
    }
}
