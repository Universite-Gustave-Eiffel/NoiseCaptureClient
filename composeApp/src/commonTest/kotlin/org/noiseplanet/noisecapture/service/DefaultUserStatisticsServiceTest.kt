package org.noiseplanet.noisecapture.service

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.noiseplanet.noisecapture.TestLogger
import org.noiseplanet.noisecapture.mock.MockStorageService
import org.noiseplanet.noisecapture.mock.mockUserAgent
import org.noiseplanet.noisecapture.model.dao.LAeqMetrics
import org.noiseplanet.noisecapture.model.dao.Measurement
import org.noiseplanet.noisecapture.model.dao.UserStatistics
import org.noiseplanet.noisecapture.services.statistics.DefaultUserStatisticsService
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.seconds

class DefaultUserStatisticsServiceTest {

    private val testMeasurement = Measurement(
        uuid = "test",
        startTimestamp = 0L,
        endTimestamp = 10L,
        duration = 10L,
        userAgent = mockUserAgent,
        laeqMetrics = LAeqMetrics(min = 0.0, average = 0.0, max = 0.0, recordsCount = 1)
    )

    @Test
    fun testAddRemove() = runTest {
        val service = DefaultUserStatisticsService(
            statisticsStorageService = MockStorageService(),
            measurementStorageService = MockStorageService(),
            logger = TestLogger(),
            coroutineScope = backgroundScope,
        )

        assertEquals(UserStatistics(), service.get())

        service.addMeasurement(testMeasurement)
        service.addMeasurement(testMeasurement)
        service.addMeasurement(testMeasurement)
        assertEquals(testMeasurement.duration * 3, service.get().totalMeasuredDuration)
        assertEquals(3, service.get().totalMeasurementsCount)

        service.removeMeasurement(testMeasurement)
        service.removeMeasurement(testMeasurement)
        assertEquals(testMeasurement.duration, service.get().totalMeasuredDuration)
        assertEquals(1, service.get().totalMeasurementsCount)
    }

    @Test
    fun testInitialisationInconsistency() = runTest {
        val statisticsStorageService = MockStorageService<UserStatistics>()
        val initialStats = UserStatistics(
            totalMeasuredDuration = 20L,
            totalMeasurementsCount = 2,
        )
        statisticsStorageService.set(uuid = UserStatistics.UUID, initialStats)

        val measurementStorageService = MockStorageService<Measurement>()
        measurementStorageService.set(testMeasurement.uuid, testMeasurement)

        // Initializing the service should check for inconsistencies and recompute statistics.
        val statisticsService = DefaultUserStatisticsService(
            statisticsStorageService = statisticsStorageService,
            measurementStorageService = measurementStorageService,
            logger = TestLogger(),
            coroutineScope = backgroundScope,
        )
        delay(1.seconds)

        assertEquals(
            UserStatistics(
                totalMeasuredDuration = testMeasurement.duration,
                totalMeasurementsCount = 1
            ),
            statisticsService.get()
        )
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun testStatisticsFlow() = runTest {
        val service = DefaultUserStatisticsService(
            statisticsStorageService = MockStorageService(),
            measurementStorageService = MockStorageService(),
            logger = TestLogger(),
            coroutineScope = backgroundScope,
        )
        val values = mutableListOf<UserStatistics>()

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            service.getFlow().toList(values)
        }
        assertEquals(UserStatistics(), values[0])

        service.addMeasurement(testMeasurement)
        assertEquals(
            UserStatistics(
                totalMeasurementsCount = 1,
                totalMeasuredDuration = testMeasurement.duration
            ), values[1]
        )

        service.addMeasurement(testMeasurement)
        assertEquals(
            UserStatistics(
                totalMeasurementsCount = 2,
                totalMeasuredDuration = testMeasurement.duration * 2
            ), values[2]
        )

        service.removeMeasurement(testMeasurement)
        assertEquals(
            UserStatistics(
                totalMeasurementsCount = 1,
                totalMeasuredDuration = testMeasurement.duration
            ), values[3]
        )
    }
}
