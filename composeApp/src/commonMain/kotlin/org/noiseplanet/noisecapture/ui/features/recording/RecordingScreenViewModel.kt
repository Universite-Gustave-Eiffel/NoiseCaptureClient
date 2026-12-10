package org.noiseplanet.noisecapture.ui.features.recording

import androidx.compose.ui.graphics.Color
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import noisecapture.composeapp.generated.resources.Res
import noisecapture.composeapp.generated.resources.cancel
import noisecapture.composeapp.generated.resources.measurement_discard_confirmation_dialog_body
import noisecapture.composeapp.generated.resources.measurement_discard_confirmation_dialog_confirm
import noisecapture.composeapp.generated.resources.measurement_discard_confirmation_dialog_title
import noisecapture.composeapp.generated.resources.measurement_end_confirmation_dialog_body
import noisecapture.composeapp.generated.resources.measurement_end_confirmation_dialog_confirm
import noisecapture.composeapp.generated.resources.measurement_end_confirmation_dialog_title
import noisecapture.composeapp.generated.resources.measurement_title
import org.jetbrains.compose.resources.StringResource
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import org.noiseplanet.noisecapture.services.campaign.CampaignService
import org.noiseplanet.noisecapture.services.location.UserLocationService
import org.noiseplanet.noisecapture.services.measurement.RecordingService
import org.noiseplanet.noisecapture.services.questionnaire.QuestionnaireService
import org.noiseplanet.noisecapture.ui.components.ButtonContent
import org.noiseplanet.noisecapture.ui.components.appbar.ScreenViewModel
import org.noiseplanet.noisecapture.ui.components.dialog.NCDialogViewModel
import org.noiseplanet.noisecapture.ui.components.secondaryContainerColors
import org.noiseplanet.noisecapture.ui.components.tertiaryContainerColors
import org.noiseplanet.noisecapture.ui.components.transparentContainerColors
import org.noiseplanet.noisecapture.ui.theme.Noise

class RecordingScreenViewModel : ViewModel(), ScreenViewModel, KoinComponent {

    // - Associated types

    sealed interface DialogState {

        object EndAndSaveConfirmationDialog : DialogState
        object DiscardConfirmationDialog : DialogState
    }


    // - Properties

    private val recordingService: RecordingService by inject()
    private val locationService: UserLocationService by inject()
    private val campaignService: CampaignService by inject()

    val dialogState: StateFlow<DialogState?>
        field = MutableStateFlow(null)

    val isRecording: StateFlow<Boolean> = recordingService.isRecordingFlow
    val isLocationAvailable = locationService.isLocationAvailable
    val questionnaireId: String = campaignService
        .getCurrentCampaign(activeOnly = true)?.questionnaireId
        ?: QuestionnaireService.DEFAULT_QUESTIONNAIRE_ID


    // - ScreenViewModel

    override val title: StringResource
        get() = Res.string.measurement_title

    override val confirmPopBackStack: () -> Boolean
        get() = {
            if (recordingService.isRecording) {
                dialogState.tryEmit(DialogState.DiscardConfirmationDialog)
                false
            } else {
                true
            }
        }

    val endRecordingConfirmationDialogViewModel = NCDialogViewModel(
        containerColors = Color.Noise.two.secondaryContainerColors(),
        confirmButtonContent = ButtonContent(title = Res.string.measurement_end_confirmation_dialog_confirm),
        confirmButtonColors = Color.Noise.two.tertiaryContainerColors(hasDropShadow = true),
        dismissButtonContent = ButtonContent(title = Res.string.cancel),
        dismissButtonColors = Color.Noise.two.transparentContainerColors(),
        title = Res.string.measurement_end_confirmation_dialog_title,
        text = Res.string.measurement_end_confirmation_dialog_body,
    )

    val discardRecordingConfirmationDialogViewModel = NCDialogViewModel(
        containerColors = Color.Noise.six.secondaryContainerColors(),
        confirmButtonContent = ButtonContent(title = Res.string.measurement_discard_confirmation_dialog_confirm),
        confirmButtonColors = Color.Noise.eight.tertiaryContainerColors(hasDropShadow = true),
        dismissButtonContent = ButtonContent(title = Res.string.cancel),
        dismissButtonColors = Color.Noise.six.transparentContainerColors(),
        title = Res.string.measurement_discard_confirmation_dialog_title,
        text = Res.string.measurement_discard_confirmation_dialog_body,
    )


    // - Public functions

    fun showEndAndSaveConfirmationDialog() {
        dialogState.tryEmit(DialogState.EndAndSaveConfirmationDialog)
    }

    fun dismissDialog() {
        dialogState.tryEmit(null)
    }

    fun discardCurrentRecording() {
        recordingService.endAndDiscard()
    }

    fun endCurrentRecording() {
        recordingService.endAndSave()
    }

    fun registerMeasurementDoneListener(onMeasurementDone: (String) -> Unit) {
        recordingService.onMeasurementDone = object : RecordingService.OnMeasurementDoneListener {
            override fun onDone(measurementUuid: String) {
                onMeasurementDone(measurementUuid)
                dismissDialog()
            }
        }
    }

    fun deregisterMeasurementDoneListener() {
        recordingService.onMeasurementDone = null
    }
}
