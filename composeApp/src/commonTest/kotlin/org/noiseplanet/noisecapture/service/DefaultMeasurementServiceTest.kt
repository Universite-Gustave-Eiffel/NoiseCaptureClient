package org.noiseplanet.noisecapture.service

import Platform
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.JsonPrimitive
import org.noiseplanet.noisecapture.TestClock
import org.noiseplanet.noisecapture.TestLogger
import org.noiseplanet.noisecapture.log.Logger
import org.noiseplanet.noisecapture.mock.MockFileSystemService
import org.noiseplanet.noisecapture.mock.MockMicrophoneProviderService
import org.noiseplanet.noisecapture.mock.MockPlatform
import org.noiseplanet.noisecapture.mock.MockStorageService
import org.noiseplanet.noisecapture.mock.MockUserSettingsService
import org.noiseplanet.noisecapture.mock.mockUserAgent
import org.noiseplanet.noisecapture.model.dao.Campaign
import org.noiseplanet.noisecapture.model.dao.LAeqMetrics
import org.noiseplanet.noisecapture.model.dao.LeqRecord
import org.noiseplanet.noisecapture.model.dao.LeqSequenceFragment
import org.noiseplanet.noisecapture.model.dao.LocationRecord
import org.noiseplanet.noisecapture.model.dao.LocationSequenceFragment
import org.noiseplanet.noisecapture.model.dao.Measurement
import org.noiseplanet.noisecapture.model.dao.MeasurementSummary
import org.noiseplanet.noisecapture.model.dao.UserStatistics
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
import org.noiseplanet.noisecapture.util.geo.Feature
import org.noiseplanet.noisecapture.util.geo.FeatureCollection
import org.noiseplanet.noisecapture.util.geo.GeoJson
import org.noiseplanet.noisecapture.util.geo.Point
import org.noiseplanet.noisecapture.util.geo.Position
import kotlin.random.Random
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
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

        // Save a mock campaign and audio files that will be linked to our measurement
        campaignService.enroll(Campaign(id = "test_campaign", code = "", title = ""))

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

        fileSystemService.writeString(fileUri = "audio/test.mp3", text = "dummy_audio")
        service.setOngoingMeasurementRecordedAudioName("audio/test.mp3")

        // End ongoing measurement and check for saved data
        service.closeOngoingMeasurement()
        assertEquals(2, locationSequenceIds.size)
        assertEquals(2, leqSequenceIds.size)
        assertEquals(
            leqRecords.takeLast(50).toSequenceFragment(leqSequenceIds[1], "test", 1),
            leqSequenceStorageService.get(leqSequenceIds[1])!!
        )
        assertEquals(
            locationRecords.takeLast(50).toSequenceFragment(locationSequenceIds[1], "test", 1),
            locationSequenceStorageService.get(locationSequenceIds[1])!!
        )
        assertEquals(1, userStatisticsService.get().totalMeasurementsCount)

        val measurement = service.getMeasurement("test")
        assertNotNull(measurement)
        assertEquals(locationSequenceIds, measurement.locationSequenceIds)
        assertEquals(leqSequenceIds, measurement.leqsSequenceIds)
        assertEquals("test_campaign", measurement.campaignId)
        assertNull(measurement.summary)
        assertEquals("audio/test.mp3", measurement.recordedAudioUrl)
    }

    @Test
    fun testDeleteMeasurement() = runTest {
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
        leqSequenceStorageService.set(
            uuid = "leq_sequence",
            LeqSequenceFragment(
                uuid = "leq_sequence",
                index = 0,
                measurementId = "measurement"
            )
        )
        locationSequenceStorageService.set(
            uuid = "location_sequence",
            LocationSequenceFragment(
                uuid = "location_sequence",
                index = 0,
                measurementId = "measurement"
            )
        )
        fileSystemService.writeString(
            fileUri = "audio/test.mp3",
            text = "dummy_audio"
        )
        fileSystemService.writeString(
            fileUri = "measurement/geojson/measurement.geojson",
            text = "dummy_geojson"
        )
        val measurement = Measurement(
            uuid = "measurement",
            startTimestamp = 0L,
            endTimestamp = 1L,
            duration = 1L,
            userAgent = mockUserAgent,
            laeqMetrics = LAeqMetrics(min = 0.0, max = 1.0, average = 0.5, recordsCount = 2),
            leqsSequenceIds = listOf("leq_sequence"),
            locationSequenceIds = listOf("location_sequence"),
            recordedAudioUrl = "audio/test.mp3",
        )
        measurementStorageService.set(uuid = "measurement", newValue = measurement)
        userStatisticsService.addMeasurement(measurement)

        // Check measurement size
        assertEquals(
            measurementStorageService.getSize("measurement")!!
                + leqSequenceStorageService.getSize("leq_sequence")!!
                + locationSequenceStorageService.getSize("location_sequence")!!
                + fileSystemService.size("audio/test.mp3")!!
                + fileSystemService.size("measurement/geojson/measurement.geojson")!!,
            service.getMeasurementSize("measurement")
        )

        // Delete measurement and assert that everything was properly deleted
        service.deleteMeasurement(measurement)
        assertEquals(listOf(), leqSequenceStorageService.getAll())
        assertEquals(listOf(), locationSequenceStorageService.getAll())
        assertNull(fileSystemService.read("audio/test.mp3"))
        assertNull(fileSystemService.read("measurement/geojson/measurement.geojson"))
        assertEquals(UserStatistics(), userStatisticsService.get())
        assertNull(measurementStorageService.get("measurement"))
    }

    @Test
    fun testMeasurementSummary() = runTest {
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
        leqSequenceStorageService.set(
            uuid = "leq_sequence",
            LeqSequenceFragment(
                uuid = "leq_sequence",
                index = 0,
                measurementId = "measurement"
            )
        )
        locationSequenceStorageService.set(
            uuid = "location_sequence",
            LocationSequenceFragment(
                uuid = "location_sequence",
                index = 0,
                measurementId = "measurement"
            )
        )
        val measurement = Measurement(
            uuid = "measurement",
            startTimestamp = 0L,
            endTimestamp = 1L,
            duration = 1L,
            userAgent = mockUserAgent,
            laeqMetrics = LAeqMetrics(min = 0.0, max = 1.0, average = 0.5, recordsCount = 2),
            leqsSequenceIds = listOf("leq_sequence"),
            locationSequenceIds = listOf("location_sequence"),
        )
        measurementStorageService.set(uuid = "measurement", newValue = measurement)
    }


    @Test
    fun testSummaryDownsampleLeqSequence() = runTest {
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

        // Test returns raw map when size is below or equal to target count
        var input = mapOf(0L to 40.0, 10L to 50.0, 20L to 60.0)
        assertEquals(input, service.downsampleLeqSequence(input, outputValuesCount = 3))

        // Test returns raw map when empty
        assertEquals(
            emptyMap(),
            service.downsampleLeqSequence(emptyMap(), outputValuesCount = 10)
        )

        // Test returns raw map when outputValuesCount is zero or negative
        input = mapOf(0L to 40.0, 100L to 50.0, 200L to 60.0, 300L to 55.0)
        assertEquals(input, service.downsampleLeqSequence(input, outputValuesCount = 0))
        assertEquals(input, service.downsampleLeqSequence(input, outputValuesCount = -1))

        // Test downsamples to expected interval keys with averaged values
        // 8 samples every 10s, target 4 -> interval = 70 / 4 = 17 (Long division!)
        input = mapOf(
            0L to 40.0, 10L to 50.0,   // bucket 0: keys 0,10
            20L to 60.0, 30L to 70.0,  // bucket 17: keys 20,30
            40L to 80.0, 50L to 90.0,  // bucket 34
            60L to 100.0, 70L to 110.0 // bucket 68
        )
        val result = service.downsampleLeqSequence(input, outputValuesCount = 4)
        assertEquals(setOf(0L, 17L, 34L, 51L, 68L), result.keys)
        assertEquals(47.4036, result[0L]!!, 0.001)   // dB avg of 40,50
        assertEquals(67.4036, result[17L]!!, 0.001)  // dB avg of 60,70
        assertEquals(87.4036, result[34L]!!, 0.001)  // dB avg of 80,90
        assertEquals(100.0, result[51L]!!, 0.001)  // single value: unchanged
        assertEquals(110.0, result[68L]!!, 0.001)  // single value: unchanged
    }

    @Test
    fun testGeojson() = runTest {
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
        leqSequenceStorageService.set(
            uuid = "leq_sequence",
            LeqSequenceFragment(
                uuid = "leq_sequence",
                index = 0,
                measurementId = "measurement",
                timestamp = mutableListOf(100L),
                laeq = mutableListOf(42.0),
            )
        )
        locationSequenceStorageService.set(
            uuid = "location_sequence",
            LocationSequenceFragment(
                uuid = "location_sequence",
                index = 0,
                measurementId = "measurement",
                timestamp = mutableListOf(100L),
                lat = mutableListOf(2.4),
                lon = mutableListOf(4.2),
            )
        )
        val measurement = Measurement(
            uuid = "measurement",
            startTimestamp = 0L,
            endTimestamp = 1L,
            duration = 1L,
            userAgent = mockUserAgent,
            laeqMetrics = LAeqMetrics(min = 0.0, max = 1.0, average = 0.5, recordsCount = 2),
            leqsSequenceIds = listOf("leq_sequence"),
            locationSequenceIds = listOf("location_sequence"),
        )
        measurementStorageService.set(uuid = "measurement", newValue = measurement)

        assertEquals(
            FeatureCollection(
                features = listOf(
                    Feature(
                        geometry = Point(coordinates = listOf(4.2, 2.4).toDoubleArray()),
                        properties = mapOf(
                            "laeq" to JsonPrimitive(42.0),
                            "timestamp" to JsonPrimitive(100),
                            "marker-color" to JsonPrimitive("#b8d6d1")
                        )
                    )
                )
            ),
            service.getMeasurementAsGeoJson("measurement")
        )

        // Override stored geojson to assert that we read from cache instead of recomputing everytime
        val dummyGeojson = FeatureCollection(
            features = listOf(
                Feature(
                    geometry = Point(Position(2)),
                    properties = mapOf(
                        "test" to JsonPrimitive(42)
                    )
                )
            )
        )
        fileSystemService.writeString(
            "measurement/geojson/measurement.geojson",
            GeoJson.encodeToString(dummyGeojson)
        )
        assertEquals(dummyGeojson, service.getMeasurementAsGeoJson("measurement"))
    }

    @Test
    fun testSummaryRne() = runTest {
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
        val measurement = Measurement(
            uuid = "measurement",
            startTimestamp = 0L,
            endTimestamp = 1L,
            duration = 1L,
            userAgent = mockUserAgent,
            laeqMetrics = LAeqMetrics(min = 0.0, max = 1.0, average = 0.5, recordsCount = 2),
            leqsSequenceIds = listOf("leq_sequence"),
        )
        measurementStorageService.set(uuid = "measurement", newValue = measurement)
        var summary: MeasurementSummary?

        // Assert that levels out of VU_METER bounds are left out
        leqSequenceStorageService.set(
            uuid = "leq_sequence",
            LeqSequenceFragment(
                uuid = "leq_sequence",
                index = 0,
                measurementId = "measurement",
                timestamp = mutableListOf(1L, 2L, 3L),
                laeq = mutableListOf(-5.0, 50.0, 999.0),
            )
        )
        summary = service.calculateSummary(measurement).summary
        assertEquals(50.0, summary?.la10)
        assertEquals(50.0, summary?.la50)
        assertEquals(50.0, summary?.la90)

        // Assert calculation of percentiles
        leqSequenceStorageService.set(
            uuid = "leq_sequence",
            LeqSequenceFragment(
                uuid = "leq_sequence",
                index = 0,
                measurementId = "measurement",
                timestamp = (50L until 100L).toMutableList(),
                laeq = (50 until 100).map { it.toDouble() }.toMutableList(),
            )
        )
        summary = service.calculateSummary(measurement).summary
        assertEquals(95.0, summary?.la10)
        assertEquals(75.0, summary?.la50)
        assertEquals(55.0, summary?.la90)

        // Assert calculation of RNE
        leqSequenceStorageService.set(
            uuid = "leq_sequence",
            LeqSequenceFragment(
                uuid = "leq_sequence",
                index = 0,
                measurementId = "measurement",
                timestamp = mutableListOf(1L, 2L, 3L, 4L, 5L, 6L, 7L, 8L, 9L, 10L),
                laeq = mutableListOf(35.0, 39.9, 40.0, 50.0, 54.8, 54.9, 91.0, 92.0, 93.0, 94.0),
            )
        )
        summary = service.calculateSummary(measurement).summary
        assertEquals(1.0, summary?.repartitionOfNoiseExposure?.values?.sum())
        assertEquals(2.0 / 10.0, summary?.repartitionOfNoiseExposure?.get(35.0))
        assertEquals(1.0 / 10.0, summary?.repartitionOfNoiseExposure?.get(40.0))
        assertEquals(3.0 / 10.0, summary?.repartitionOfNoiseExposure?.get(50.0))
        assertEquals(4.0 / 10.0, summary?.repartitionOfNoiseExposure?.get(80.0))

        // Assert calculation of average level per frequency band
        val leqsPerThirdOctaveBand = mapOf(
            50 to MutableList(10) {
                Random.nextDouble(VuMeterOptions.DB_MIN, VuMeterOptions.DB_MAX)
            },
            100 to MutableList(10) {
                Random.nextDouble(VuMeterOptions.DB_MIN, VuMeterOptions.DB_MAX)
            },
        )
        leqSequenceStorageService.set(
            uuid = "leq_sequence",
            LeqSequenceFragment(
                uuid = "leq_sequence",
                index = 0,
                measurementId = "measurement",
                timestamp = mutableListOf(1L, 2L, 3L, 4L, 5L, 6L, 7L, 8L, 9L, 10L),
                laeq = mutableListOf(35.0, 39.9, 40.0, 50.0, 54.8, 54.9, 91.0, 92.0, 93.0, 94.0),
                leqsPerThirdOctaveBand = leqsPerThirdOctaveBand.toMutableMap()
            )
        )
        summary = service.calculateSummary(measurement).summary
        assertEquals(leqsPerThirdOctaveBand[50]?.dbAverage(), summary?.avgLevelPerFreq[50])
        assertEquals(leqsPerThirdOctaveBand[100]?.dbAverage(), summary?.avgLevelPerFreq[100])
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
