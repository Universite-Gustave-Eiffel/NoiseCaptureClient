package org.noiseplanet.noisecapture.mock

import kotlinx.coroutines.CoroutineScope
import org.noiseplanet.noisecapture.TestLogger
import org.noiseplanet.noisecapture.log.Logger
import org.noiseplanet.noisecapture.model.dao.MicrophoneCalibrationProfile
import org.noiseplanet.noisecapture.model.dao.MicrophoneInfo
import org.noiseplanet.noisecapture.model.dao.MicrophoneType
import org.noiseplanet.noisecapture.services.audio.MicrophoneProviderService
import org.noiseplanet.noisecapture.services.storage.StorageService


class MockMicrophoneProviderService(
    scope: CoroutineScope,
    calibrationService: StorageService<MicrophoneCalibrationProfile> = MockStorageService(),
    logger: Logger = TestLogger(),
) : MicrophoneProviderService(
    calibrationService = calibrationService,
    logger = logger,
    scope = scope,
) {
    // - Constants

    companion object {

        val MOCK_BUILTIN_MICROPHONE = MicrophoneInfo(
            id = "mock_builtin",
            label = "Builtin",
            type = MicrophoneType.BUILTIN,
        )

        val MOCK_BLUETOOTH_MICROPHONE = MicrophoneInfo(
            id = "mock_bluetooth",
            label = "Bluetooth",
            type = MicrophoneType.BLUETOOTH,
        )

        val MOCK_WIRED_AUX_MICROPHONE = MicrophoneInfo(
            id = "mock_wired_aux",
            label = "Wired Aux",
            type = MicrophoneType.WIRED_AUX,
        )

        val MOCK_WIRED_USB_MICROPHONE = MicrophoneInfo(
            id = "mock_wired_usb",
            label = "Wired USB",
            type = MicrophoneType.WIRED_USB,
        )
    }


    // - Properties

    private var availableDevices: List<MicrophoneInfo> = listOf()


    // - Public functions

    override suspend fun getCurrentlyAvailableInputs(): List<MicrophoneInfo> {
        return availableDevices
    }

    override suspend fun getDefaultInput(): MicrophoneInfo {
        return MOCK_BUILTIN_MICROPHONE
    }

    suspend fun mockAvailableDevices(newValue: List<MicrophoneInfo>) {
        availableDevices = newValue
        refresh()
    }
}
