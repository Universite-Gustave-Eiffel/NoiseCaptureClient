package org.noiseplanet.noisecapture.mock

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.noiseplanet.noisecapture.model.dao.LocationRecord
import org.noiseplanet.noisecapture.services.location.UserLocationService
import kotlin.random.Random
import kotlin.time.Clock

class MockUserLocationService(
    private val clock: Clock,
) : UserLocationService {

    // - Properties

    override val currentLocation: LocationRecord
        get() = liveLocation.value

    override val liveLocation: StateFlow<LocationRecord>
        field = MutableStateFlow(createMockLocationRecord(clock.now().toEpochMilliseconds()))

    override val isLocationAvailable: StateFlow<Boolean>
        field = MutableStateFlow(false)

    override val isSignalPoor: StateFlow<Boolean>
        field = MutableStateFlow(false)

    var isUpdatingLocation: Boolean = false
        private set


    // - Public functions

    override fun startUpdatingLocation() {
        isUpdatingLocation = true
    }

    override fun stopUpdatingLocation() {
        isUpdatingLocation = false
    }


    // - Testing functions

    suspend fun setSignalPoor(newValue: Boolean) {
        isSignalPoor.emit(newValue)
    }

    suspend fun setLocationAvailable(newValue: Boolean) {
        isLocationAvailable.emit(newValue)
    }

    suspend fun emitMockLocation() {
        liveLocation.emit(createMockLocationRecord(clock.now().toEpochMilliseconds()))
    }

    private fun createMockLocationRecord(timestamp: Long) = LocationRecord(
        timestamp = timestamp,
        lat = Random.nextDouble(47.5, 47.75),
        lon = Random.nextDouble(5.75, 6.0),
        speed = null,
        altitude = null,
        direction = null,
        horizontalAccuracy = 0.0,
    )
}
