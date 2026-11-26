package org.noiseplanet.noisecapture.service

import Platform
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.noiseplanet.noisecapture.TestClock
import org.noiseplanet.noisecapture.TestLogger
import org.noiseplanet.noisecapture.log.Logger
import org.noiseplanet.noisecapture.mock.MockFileSystemService
import org.noiseplanet.noisecapture.mock.MockMicrophoneProviderService
import org.noiseplanet.noisecapture.mock.MockPlatform
import org.noiseplanet.noisecapture.mock.MockStorageService
import org.noiseplanet.noisecapture.mock.MockUserSettingsService
import org.noiseplanet.noisecapture.model.dao.LeqRecord
import org.noiseplanet.noisecapture.model.dao.LeqSequenceFragment
import org.noiseplanet.noisecapture.model.dao.LocationRecord
import org.noiseplanet.noisecapture.model.dao.LocationSequenceFragment
import org.noiseplanet.noisecapture.model.dao.Measurement
import org.noiseplanet.noisecapture.services.audio.MicrophoneProviderService
import org.noiseplanet.noisecapture.services.campaign.CampaignService
import org.noiseplanet.noisecapture.services.campaign.DefaultCampaignService
import org.noiseplanet.noisecapture.services.measurement.DefaultMeasurementService
import org.noiseplanet.noisecapture.services.statistics.DefaultUserStatisticsService
import org.noiseplanet.noisecapture.services.statistics.UserStatisticsService
import org.noiseplanet.noisecapture.services.storage.FileSystemService
import org.noiseplanet.noisecapture.services.storage.StorageService
import org.noiseplanet.noisecapture.util.VuMeterOptions
import org.noiseplanet.noisecapture.util.dbAverage
import kotlin.random.Random
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class DefaultMeasurementServiceTest {

    // - Mock dependencies

    private lateinit var measurementStorageService: StorageService<Measurement>
    private lateinit var leqSequenceStorageService: StorageService<LeqSequenceFragment>
    private lateinit var locationSequenceStorageService: StorageService<LocationSequenceFragment>
    private lateinit var campaignService: CampaignService
    private lateinit var userStatisticsService: UserStatisticsService
    private lateinit var fileSystemService: FileSystemService
    private lateinit var microphoneProvider: MicrophoneProviderService
    private lateinit var platform: Platform
    private lateinit var logger: Logger


    // - Lifecycle

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())

        measurementStorageService = MockStorageService()
        leqSequenceStorageService = MockStorageService()
        locationSequenceStorageService = MockStorageService()
        campaignService = DefaultCampaignService(MockUserSettingsService())
        userStatisticsService = DefaultUserStatisticsService(
            statisticsStorageService = MockStorageService(),
            measurementStorageService = MockStorageService(),
            logger = TestLogger()
        )
        fileSystemService = MockFileSystemService()
        microphoneProvider = MockMicrophoneProviderService(
            scope = CoroutineScope(Dispatchers.Main),
            calibrationService = MockStorageService()
        )
        platform = MockPlatform()
        logger = TestLogger()
    }


    // - Tests

    @Test
    fun testMakingMeasurement() = runTest {
        val clock = TestClock(testScheduler)
        val service = DefaultMeasurementService(
            measurementStorageService,
            leqSequenceStorageService,
            locationSequenceStorageService,
            campaignService,
            userStatisticsService,
            fileSystemService,
            microphoneProvider,
            platform,
            logger,
            clock,
        )
        assertNull(service.ongoingMeasurementUuid)
        assertEquals(emptyList(), locationSequenceStorageService.getAll())
        assertEquals(emptyList(), leqSequenceStorageService.getAll())

        service.openOngoingMeasurement("test")
        assertEquals("test", service.ongoingMeasurementUuid)

        val metricsFlow = service.getOngoingMeasurementLaeqMetricsFlow()
        assertNull(metricsFlow.value)

        val leqRecords = List(300) { index ->
            mockLeqRecord(clock.now().toEpochMilliseconds() + index)
        }
        val locationRecords = List(300) { index ->
            mockLocationRecord(clock.now().toEpochMilliseconds() + index)
        }

        // Push records to measurement, and check the value of LaeqMetrics on the fly
        leqRecords.forEachIndexed { index, record ->
            service.pushToOngoingMeasurement(locationRecords[index])
            service.pushToOngoingMeasurement(record)

            val average = leqRecords.take(index + 1).map { it.laeq }.dbAverage()
            val min = leqRecords.take(index + 1).minOf { it.laeq }
            val max = leqRecords.take(index + 1).maxOf { it.laeq }

            assertEquals(average, metricsFlow.value!!.average, absoluteTolerance = 0.01)
            assertEquals(min, metricsFlow.value!!.min, absoluteTolerance = 0.01)
            assertEquals(max, metricsFlow.value!!.max, absoluteTolerance = 0.01)
        }

        // We pushed 300 records, so we should have one store sequence fragment,
        // the rest still in-memory.
        val leqSequenceIds = measurementStorageService.get("test")!!.leqsSequenceIds
        assertEquals(1, leqSequenceIds.size)
        assertEquals(
            leqRecords.take(250).toSequenceFragment(leqSequenceIds[0], "test", 0),
            leqSequenceStorageService.get(leqSequenceIds[0])!!
        )

        // Do the same check for location sequence
        val locationSequenceIds = measurementStorageService.get("test")!!.locationSequenceIds
        assertEquals(1, locationSequenceIds.size)
        assertEquals(
            locationRecords.take(250).toSequenceFragment(locationSequenceIds[0], "test", 0),
            locationSequenceStorageService.get(locationSequenceIds[0])!!
        )
    }


    // - Utility

    private fun mockLeqRecord(
        timestamp: Long,
    ) = LeqRecord(
        timestamp = timestamp,
        lzeq = Random.nextDouble(VuMeterOptions.DB_MIN, VuMeterOptions.DB_MAX),
        laeq = Random.nextDouble(VuMeterOptions.DB_MIN, VuMeterOptions.DB_MAX),
        leqsPerThirdOctave = mapOf(
            50 to Random.nextDouble(VuMeterOptions.DB_MIN, VuMeterOptions.DB_MAX),
            100 to Random.nextDouble(VuMeterOptions.DB_MIN, VuMeterOptions.DB_MAX),
        )
    )

    private fun mockLocationRecord(
        timestamp: Long,
    ) = LocationRecord(
        timestamp = timestamp,
        lat = Random.nextDouble(45.75, 46.0),
        lon = Random.nextDouble(4.75, 5.0),
        speed = Random.nextDouble(),
        altitude = Random.nextDouble(),
        direction = Random.nextDouble(),
        horizontalAccuracy = Random.nextDouble(),
    )

    private fun List<LeqRecord>.toSequenceFragment(
        uuid: String,
        measurementId: String,
        index: Int,
    ) = LeqSequenceFragment(
        uuid = uuid,
        measurementId = measurementId,
        index = index,
        timestamp = this.map { it.timestamp }.toMutableList(),
        laeq = this.map { it.laeq }.toMutableList(),
        lzeq = this.map { it.lzeq }.toMutableList(),
        leqsPerThirdOctaveBand = this.fold(mutableMapOf()) { acc, record ->
            for (key in record.leqsPerThirdOctave.keys) {
                if (key !in acc) {
                    acc[key] = mutableListOf()
                }
                acc[key]?.add(record.leqsPerThirdOctave[key]!!)
            }
            acc
        }
    )

    private fun List<LocationRecord>.toSequenceFragment(
        uuid: String,
        measurementId: String,
        index: Int,
    ) = LocationSequenceFragment(
        uuid = uuid,
        measurementId = measurementId,
        index = index,
        timestamp = this.map { it.timestamp }.toMutableList(),
        lat = this.map { it.lat }.toMutableList(),
        lon = this.map { it.lon }.toMutableList(),
        speed = this.map { it.speed }.toMutableList(),
        altitude = this.map { it.altitude }.toMutableList(),
        direction = this.map { it.direction }.toMutableList(),
        horizontalAccuracy = this.map { it.horizontalAccuracy }.toMutableList(),
        verticalAccuracy = this.map { it.verticalAccuracy }.toMutableList(),
        speedAccuracy = this.map { it.speedAccuracy }.toMutableList(),
        directionAccuracy = this.map { it.directionAccuracy }.toMutableList(),
    )
}
