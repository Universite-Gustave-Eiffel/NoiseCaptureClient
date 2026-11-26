package org.noiseplanet.noisecapture.service

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.noiseplanet.noisecapture.mock.MockMicrophoneProviderService
import org.noiseplanet.noisecapture.mock.MockStorageService
import org.noiseplanet.noisecapture.model.dao.MicrophoneCalibrationProfile
import org.noiseplanet.noisecapture.model.dao.MicrophoneInfo
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.seconds


@OptIn(ExperimentalCoroutinesApi::class)
class MicrophoneProviderServiceTest {

    @Test
    fun testPreferredInput() = runTest {
        val calibrationProfileService = MockStorageService<MicrophoneCalibrationProfile>()
        val service = MockMicrophoneProviderService(
            scope = backgroundScope,
            calibrationService = calibrationProfileService,
        )
        val preferredInputs = mutableListOf<MicrophoneInfo?>()

        val micBuiltin = MockMicrophoneProviderService.MOCK_BUILTIN_MICROPHONE
        val micBluetooth = MockMicrophoneProviderService.MOCK_BLUETOOTH_MICROPHONE
        val micAux = MockMicrophoneProviderService.MOCK_WIRED_AUX_MICROPHONE

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            launch { service.preferredInput.toList(preferredInputs) }
        }
        assertNull(preferredInputs[0])

        service.mockAvailableDevices(listOf(micBuiltin))
        assertEquals(micBuiltin, preferredInputs[1])

        // Bluetooth microphone is not yet part of available devices
        service.setPreferredInput(micBluetooth)
        assertEquals(2, preferredInputs.size)

        // Add new devices, then select one
        service.mockAvailableDevices(listOf(micBuiltin, micBluetooth, micAux))
        service.setPreferredInput(micBluetooth)
        assertEquals(micBluetooth, preferredInputs[2])

        // Remove selected device, should fallback to default microphone
        service.mockAvailableDevices(listOf(micBuiltin, micAux))
        assertEquals(micBuiltin, preferredInputs[3])

        // Remove all devices, preferred input should become null
        service.mockAvailableDevices(listOf())
        assertNull(preferredInputs[4])
    }


    @Test
    fun testCalibrationProfiles() = runTest {
        val calibrationProfileService = MockStorageService<MicrophoneCalibrationProfile>()
        val service = MockMicrophoneProviderService(
            scope = backgroundScope,
            calibrationService = calibrationProfileService,
        )
        val calibrationProfiles = mutableListOf<MicrophoneCalibrationProfile?>()

        val micBuiltin = MockMicrophoneProviderService.MOCK_BUILTIN_MICROPHONE
        val micBluetooth = MockMicrophoneProviderService.MOCK_BLUETOOTH_MICROPHONE
        val micAux = MockMicrophoneProviderService.MOCK_WIRED_AUX_MICROPHONE

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            launch { service.currentCalibrationProfile.toList(calibrationProfiles) }
        }
        assertNull(calibrationProfiles[0])

        service.mockAvailableDevices(listOf(micBuiltin, micBluetooth, micAux))
        service.setPreferredInput(micBluetooth)
        delay(1.seconds)
        assertEquals(
            // Selecting this microphone should initialize its calibration profile
            MicrophoneCalibrationProfile(micBluetooth),
            calibrationProfiles[1]
        )

        val newProfile = MicrophoneCalibrationProfile(
            micBluetooth, compensationGain = 1.0, isCalibrated = true
        )
        service.saveCalibrationProfile(newProfile)
        delay(1.seconds)
        assertEquals(newProfile, calibrationProfiles[2])
    }
}
