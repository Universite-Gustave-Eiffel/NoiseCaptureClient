package org.noiseplanet.noisecapture.service

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.noiseplanet.noisecapture.TestClock
import org.noiseplanet.noisecapture.TestLogger
import org.noiseplanet.noisecapture.audio.AudioSource
import org.noiseplanet.noisecapture.mock.MockAudioSource
import org.noiseplanet.noisecapture.mock.MockMicrophoneProviderService
import org.noiseplanet.noisecapture.mock.MockPermissionService
import org.noiseplanet.noisecapture.mock.MockUserSettingsService
import org.noiseplanet.noisecapture.permission.Permission
import org.noiseplanet.noisecapture.permission.PermissionState
import org.noiseplanet.noisecapture.services.audio.DefaultLiveAudioService
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

class DefaultLiveAudioServiceTests {

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun testAudioSourceLifecycle() = runTest {
        val permissionService = MockPermissionService()
        val microphoneProvider = MockMicrophoneProviderService(scope = backgroundScope)
        microphoneProvider.mockAvailableDevices(
            listOf(
                MockMicrophoneProviderService.MOCK_BUILTIN_MICROPHONE,
                MockMicrophoneProviderService.MOCK_BLUETOOTH_MICROPHONE
            )
        )
        microphoneProvider.setPreferredInput(MockMicrophoneProviderService.MOCK_BUILTIN_MICROPHONE)

        val audioSource = MockAudioSource(
            microphoneProvider = microphoneProvider,
            scope = backgroundScope,
            clock = TestClock(testScheduler),
        )
        val liveAudioService = DefaultLiveAudioService(
            audioSource = audioSource,
            permissionService = permissionService,
            settingsService = MockUserSettingsService(),
            microphoneProvider = microphoneProvider,
            logger = TestLogger(),
            scope = backgroundScope,
        )

        val audioSourceStates = mutableListOf<AudioSource.State>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            liveAudioService.audioSourceState.toList(audioSourceStates)
        }

        assertEquals(AudioSource.State.UNINITIALIZED, audioSourceStates[0])
        assertFalse(liveAudioService.isRunning.value)

        liveAudioService.setupAudioSource()
        liveAudioService.startListening()

        // Starting audio source should do nothing if permission is not granted
        assertFalse(liveAudioService.isRunning.value)

        // Setting permission to granted should trigger audio source init and start
        permissionService.setPermissionState(Permission.RECORD_AUDIO, PermissionState.GRANTED)
        delay(1.seconds)
        assertEquals(AudioSource.State.READY, audioSourceStates[1])
        assertEquals(AudioSource.State.RUNNING, audioSourceStates[2])
        assertTrue(liveAudioService.isRunning.value)

        // Switching active microphone should restart the audio source
        microphoneProvider.setPreferredInput(MockMicrophoneProviderService.MOCK_BLUETOOTH_MICROPHONE)
        delay(1.seconds)
        assertEquals(AudioSource.State.UNINITIALIZED, audioSourceStates[3])
        assertEquals(AudioSource.State.READY, audioSourceStates[4])
        assertEquals(AudioSource.State.RUNNING, audioSourceStates[5])
        assertTrue(liveAudioService.isRunning.value)

        liveAudioService.stopListening()
        delay(1.seconds)
        assertEquals(AudioSource.State.PAUSED, audioSourceStates[6])
        assertFalse(liveAudioService.isRunning.value)

        liveAudioService.releaseAudioSource()
        delay(1.seconds)
        assertEquals(AudioSource.State.UNINITIALIZED, audioSourceStates[7])
        assertFalse(liveAudioService.isRunning.value)
    }

    // TODO: Make audio samples processing test work despite of issues with flow concurrency
}
