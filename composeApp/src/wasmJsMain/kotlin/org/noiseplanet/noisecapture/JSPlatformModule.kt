package org.noiseplanet.noisecapture

import Platform
import WasmJSPlatform
import com.russhwolf.settings.Settings
import com.russhwolf.settings.StorageSettings
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpRequestRetry
import org.koin.core.module.Module
import org.koin.dsl.module
import org.noiseplanet.noisecapture.audio.AudioSource
import org.noiseplanet.noisecapture.audio.JsAudioSource
import org.noiseplanet.noisecapture.audio.player.AudioPlayer
import org.noiseplanet.noisecapture.audio.player.JSAudioPlayer
import org.noiseplanet.noisecapture.log.Logger
import org.noiseplanet.noisecapture.services.audio.AudioRecordingService
import org.noiseplanet.noisecapture.services.audio.JSAudioRecordingService
import org.noiseplanet.noisecapture.services.audio.JSMicrophoneProviderService
import org.noiseplanet.noisecapture.services.audio.MicrophoneProviderService
import org.noiseplanet.noisecapture.services.location.UserLocationProvider
import org.noiseplanet.noisecapture.services.location.WasmJSUserLocationProvider
import org.noiseplanet.noisecapture.services.storage.FileSystemService
import org.noiseplanet.noisecapture.services.storage.OPFSFileSystemService
import org.noiseplanet.noisecapture.services.storage.getStorageService
import org.noiseplanet.noisecapture.util.getLogger

val platformModule: Module = module {

    single<Platform> {
        WasmJSPlatform()
    }

    factory<Logger> { params ->
        val tag: String? = params.values.firstOrNull() as? String
        JSLogger(tag)
    }

    factory<AudioSource> {
        JsAudioSource(
            microphoneProvider = get(),
            logger = getLogger<AudioSource>()
        )
    }

    factory<UserLocationProvider> {
        WasmJSUserLocationProvider()
    }

    single<Settings> {
        StorageSettings()
    }

    single<AudioRecordingService> {
        JSAudioRecordingService()
    }

    single<FileSystemService> {
        OPFSFileSystemService()
    }

    factory<AudioPlayer> { (filePath: String) ->
        JSAudioPlayer(filePath)
    }

    single<MicrophoneProviderService> {
        JSMicrophoneProviderService(
            calibrationService = getStorageService(),
            logger = getLogger<MicrophoneProviderService>(),
            permissionService = get(),
        )
    }

    single<HttpClient> {
        HttpClient {

            // Override HttpClient configuration and let browser handle caching for WasmJS target

            install(HttpRequestRetry) {
                retryOnServerErrors(maxRetries = 5)
                exponentialDelay()
            }
        }
    }
}
