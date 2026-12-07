package org.noiseplanet.noisecapture.mock

import kotlinx.coroutines.CoroutineScope
import org.noiseplanet.noisecapture.TestLogger
import org.noiseplanet.noisecapture.audio.AudioSamples
import org.noiseplanet.noisecapture.audio.AudioSource
import org.noiseplanet.noisecapture.log.Logger
import org.noiseplanet.noisecapture.services.audio.MicrophoneProviderService
import kotlin.random.Random
import kotlin.time.Clock

class MockAudioSource(
    microphoneProvider: MicrophoneProviderService,
    scope: CoroutineScope,
    private val clock: Clock,
    logger: Logger = TestLogger(),
) : AudioSource(microphoneProvider, logger, scope) {

    // - Properties

    val sampleRate: Int = 44100
    val bufferSize: Int = (sampleRate * 0.125).toInt()


    // - Public functions

    override suspend fun setupInternal() {
        // Does nothing
    }

    override fun startInternal() {
        // Does nothing
    }

    override fun pauseInternal() {
        // Does nothing
    }

    override suspend fun releaseInternal() {
        // Does nothing
    }

    fun mockEmitSamples() {
        emitAudioSamples(
            AudioSamples(
                timestamp = clock.now().toEpochMilliseconds(),
                samples = FloatArray(bufferSize) { Random.nextFloat() },
                sampleRate = sampleRate,
            )
        )
    }
}
