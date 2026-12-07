package org.noiseplanet.noisecapture.services

import org.koin.dsl.module
import org.noiseplanet.noisecapture.services.audio.DefaultLiveAudioService
import org.noiseplanet.noisecapture.services.audio.LiveAudioService
import org.noiseplanet.noisecapture.services.campaign.CampaignService
import org.noiseplanet.noisecapture.services.campaign.DefaultCampaignService
import org.noiseplanet.noisecapture.services.location.DefaultUserLocationService
import org.noiseplanet.noisecapture.services.location.UserLocationService
import org.noiseplanet.noisecapture.services.measurement.DefaultMeasurementService
import org.noiseplanet.noisecapture.services.measurement.DefaultRecordingService
import org.noiseplanet.noisecapture.services.measurement.MeasurementService
import org.noiseplanet.noisecapture.services.measurement.RecordingService
import org.noiseplanet.noisecapture.services.permission.DefaultPermissionService
import org.noiseplanet.noisecapture.services.permission.PermissionService
import org.noiseplanet.noisecapture.services.questionnaire.DefaultQuestionnaireService
import org.noiseplanet.noisecapture.services.questionnaire.QuestionnaireService
import org.noiseplanet.noisecapture.services.settings.DefaultUserSettingsService
import org.noiseplanet.noisecapture.services.settings.UserSettingsService
import org.noiseplanet.noisecapture.services.statistics.DefaultUserStatisticsService
import org.noiseplanet.noisecapture.services.statistics.UserStatisticsService
import org.noiseplanet.noisecapture.services.storage.getStorageService
import org.noiseplanet.noisecapture.util.getLogger

val servicesModule = module {

    single<PermissionService> {
        DefaultPermissionService()
    }

    single<LiveAudioService> {
        DefaultLiveAudioService(
            audioSource = get(),
            permissionService = get(),
            settingsService = get(),
            microphoneProvider = get(),
            logger = getLogger<LiveAudioService>()
        )
    }

    single<UserSettingsService> {
        DefaultUserSettingsService(
            settingsProvider = get(),
        )
    }

    single<UserLocationService> {
        DefaultUserLocationService(
            locationProvider = get(),
            settingsService = get(),
            permissionService = get()
        )
    }

    single<RecordingService> {
        DefaultRecordingService(
            measurementService = get(),
            userLocationService = get(),
            liveAudioService = get(),
            audioRecordingService = get(),
            settingsService = get(),
            logger = getLogger<RecordingService>()
        )
    }

    single<MeasurementService> {
        DefaultMeasurementService(
            measurementStorageService = getStorageService(),
            leqSequenceStorageService = getStorageService(),
            locationSequenceStorageService = getStorageService(),
            campaignService = get(),
            userStatisticsService = get(),
            fileSystemService = get(),
            microphoneProvider = get(),
            platform = get(),
            logger = getLogger<MeasurementService>()
        )
    }

    single<UserStatisticsService> {
        DefaultUserStatisticsService(
            statisticsStorageService = getStorageService(),
            measurementStorageService = getStorageService(),
            logger = getLogger<UserStatisticsService>()
        )
    }

    single<CampaignService> {
        DefaultCampaignService(
            userSettingsService = get()
        )
    }

    single<QuestionnaireService> {
        DefaultQuestionnaireService(
            questionnaireStorageService = getStorageService(),
            logger = getLogger<QuestionnaireService>()
        )
    }
}
