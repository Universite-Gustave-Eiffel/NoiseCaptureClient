package org.noiseplanet.noisecapture

import AndroidLogger
import AndroidPlatform
import Platform
import androidx.preference.PreferenceManager
import com.russhwolf.settings.Settings
import com.russhwolf.settings.SharedPreferencesSettings
import org.koin.core.module.Module
import org.koin.dsl.module
import org.noiseplanet.noisecapture.audio.AndroidAudioSource
import org.noiseplanet.noisecapture.audio.AudioSource
import org.noiseplanet.noisecapture.audio.player.AndroidAudioPlayer
import org.noiseplanet.noisecapture.audio.player.AudioPlayer
import org.noiseplanet.noisecapture.log.Logger
import org.noiseplanet.noisecapture.services.audio.AndroidAudioRecordingService
import org.noiseplanet.noisecapture.services.audio.AndroidMicrophoneProviderService
import org.noiseplanet.noisecapture.services.audio.AudioRecordingService
import org.noiseplanet.noisecapture.services.audio.MicrophoneProviderService
import org.noiseplanet.noisecapture.services.location.AndroidUserLocationProvider
import org.noiseplanet.noisecapture.services.location.UserLocationProvider
import org.noiseplanet.noisecapture.services.measurement.AndroidRecordingService
import org.noiseplanet.noisecapture.services.measurement.RecordingService
import org.noiseplanet.noisecapture.services.storage.AndroidCacheFileSystemService
import org.noiseplanet.noisecapture.services.storage.AndroidFileSystemService
import org.noiseplanet.noisecapture.services.storage.CacheFileSystemService
import org.noiseplanet.noisecapture.services.storage.FileSystemService
import org.noiseplanet.noisecapture.services.storage.getStorageService
import org.noiseplanet.noisecapture.util.getLogger

/**
 * Registers koin components specific to this platform
 */
val platformModule: Module = module {

    single<Platform> {
        AndroidPlatform()
    }

    factory<Logger> { params ->
        val tag: String? = params.values.firstOrNull() as? String
        AndroidLogger(tag)
    }

    factory<AudioSource> {
        AndroidAudioSource(
            context = get(),
            microphoneProvider = get(),
            logger = getLogger<AudioSource>()
        )
    }

    factory<UserLocationProvider> {
        AndroidUserLocationProvider()
    }

    single<Settings> {
        val sharedPreferences = PreferenceManager.getDefaultSharedPreferences(get())
        SharedPreferencesSettings(sharedPreferences)
    }

    single<AudioRecordingService> {
        AndroidAudioRecordingService()
    }

    /**
     * Override the default [RecordingService] implementation with the one
     * wrapped into a foreground service.
     */
    single<RecordingService> {
        AndroidRecordingService()
    }

    single<FileSystemService> {
        AndroidFileSystemService()
    }

    single<CacheFileSystemService> {
        AndroidCacheFileSystemService()
    }

    single {
        AndroidFilePickerEventBus()
    }

    single<MicrophoneProviderService> {
        AndroidMicrophoneProviderService(
            calibrationService = getStorageService(),
            logger = getLogger<MicrophoneProviderService>(),
        )
    }

    factory<AudioPlayer> { (filePath: String) ->
        AndroidAudioPlayer(filePath)
    }
}
