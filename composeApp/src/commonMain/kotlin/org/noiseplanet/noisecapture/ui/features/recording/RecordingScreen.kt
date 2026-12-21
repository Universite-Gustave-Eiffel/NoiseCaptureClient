package org.noiseplanet.noisecapture.ui.features.recording

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import androidx.window.core.layout.WindowSizeClass
import org.koin.compose.module.rememberKoinModules
import org.koin.core.annotation.KoinExperimentalAPI
import org.noiseplanet.noisecapture.ui.components.dialog.NCDialog
import org.noiseplanet.noisecapture.ui.components.map.MapLocationUnavailableView
import org.noiseplanet.noisecapture.ui.components.map.MapView
import org.noiseplanet.noisecapture.ui.components.spl.SoundLevelMeterView
import org.noiseplanet.noisecapture.ui.features.recording.controls.RecordingControls
import org.noiseplanet.noisecapture.ui.navigation.router.RecordingRouter
import org.noiseplanet.noisecapture.util.navigationBarInsetsTop
import org.noiseplanet.noisecapture.util.paddingBottomWithInsets


@OptIn(KoinExperimentalAPI::class)
@Composable
fun RecordingScreen(
    viewModel: RecordingScreenViewModel,
    router: RecordingRouter,
) {

    // - DI

    rememberKoinModules {
        listOf(recordingModule)
    }


    // - Properties

    val lifecycleOwner: LifecycleOwner = LocalLifecycleOwner.current
    val sizeClass = currentWindowAdaptiveInfoV2().windowSizeClass

    val dialogState by viewModel.dialogState.collectAsStateWithLifecycle()
    val isRecording by viewModel.isRecording.collectAsStateWithLifecycle()


    // - Lifecycle

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    viewModel.registerMeasurementDoneListener { measurementId ->
                        router.goToQuestionnaire(
                            measurementId = measurementId,
                            questionnaireId = viewModel.questionnaireId
                        )
                    }
                }

                Lifecycle.Event.ON_PAUSE -> {
                    viewModel.deregisterMeasurementDoneListener()
                }

                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            viewModel.endCurrentRecording()
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }


    // - Layout

    Surface(
        color = MaterialTheme.colorScheme.surface,
    ) {
        NavigationBackHandler(
            state = rememberNavigationEventState(NavigationEventInfo.None),
            isBackEnabled = isRecording,
            onBackCompleted = {
                if (viewModel.confirmPopBackStack()) {
                    router.popBackStack()
                }
            }
        )

        if (sizeClass.minWidthDp < WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND) {
            RecordingScreenCompact(viewModel)
        } else if (sizeClass.minWidthDp < WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND) {
            RecordingScreenMedium(viewModel)
        } else {
            RecordingScreenLarge(viewModel)
        }
    }

    when (dialogState) {
        is RecordingScreenViewModel.DialogState.EndAndSaveConfirmationDialog -> {
            NCDialog(
                viewModel = viewModel.endRecordingConfirmationDialogViewModel,
                onDismissRequest = { viewModel.dismissDialog() },
                onConfirm = { viewModel.endCurrentRecording() },
            )
        }
        is RecordingScreenViewModel.DialogState.DiscardConfirmationDialog -> {
            NCDialog(
                viewModel = viewModel.discardRecordingConfirmationDialogViewModel,
                onDismissRequest = { viewModel.dismissDialog() },
                onConfirm = {
                    viewModel.discardCurrentRecording()
                    router.popBackStack()
                },
            )
        }
        else -> {}
    }
}


@Composable
private fun RecordingScreenCompact(viewModel: RecordingScreenViewModel) {
    Box(
        contentAlignment = Alignment.BottomCenter,
        modifier = Modifier.background(color = MaterialTheme.colorScheme.inverseSurface)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth()
        ) {
            SoundLevelMeterView()
            RecordingPager(modifier = Modifier.fillMaxWidth().weight(1f))
        }
        RecordingControls(
            onStopRecording = { viewModel.showEndAndSaveConfirmationDialog() },
            modifier = Modifier.navigationBarInsetsTop()
                .paddingBottomWithInsets(withNavBar = 8.dp, withoutNavBar = 16.dp)
        )
    }
}


@Composable
private fun RecordingScreenMedium(viewModel: RecordingScreenViewModel) {

    // - Properties

    val isLocationAvailable by viewModel.isLocationAvailable
        .collectAsStateWithLifecycle(initialValue = true)


    // - Layout

    Column(
        verticalArrangement = Arrangement.spacedBy(24.dp),
        modifier = Modifier
            .padding(horizontal = 24.dp)
            .padding(top = 24.dp)
            .paddingBottomWithInsets(withNavBar = 16.dp, withoutNavBar = 24.dp),
    ) {
        Column(
            modifier = Modifier.weight(3f)
                .clip(shape = MaterialTheme.shapes.large)
                .background(color = MaterialTheme.colorScheme.inverseSurface)
        ) {
            SoundLevelMeterView()
            RecordingPager()
        }

        Box(
            contentAlignment = Alignment.BottomCenter,
            modifier = Modifier.weight(2f)
                .fillMaxHeight()
                .clip(shape = MaterialTheme.shapes.large)
        ) {
            if (isLocationAvailable) {
                MapView(modifier = Modifier.fillMaxSize())
            } else {
                MapLocationUnavailableView(modifier = Modifier.fillMaxSize())
            }

            RecordingControls(
                onStopRecording = { viewModel.showEndAndSaveConfirmationDialog() },
                modifier = Modifier.padding(16.dp)
            )
        }
    }
}


@Composable
private fun RecordingScreenLarge(viewModel: RecordingScreenViewModel) {

    // - Properties

    val isLocationAvailable by viewModel.isLocationAvailable
        .collectAsStateWithLifecycle(initialValue = true)


    // - Layout

    Row(
        horizontalArrangement = Arrangement.spacedBy(24.dp),
        modifier = Modifier
            .padding(horizontal = 24.dp)
            .padding(top = 24.dp)
            .paddingBottomWithInsets(withNavBar = 16.dp, withoutNavBar = 24.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f)
                .clip(shape = MaterialTheme.shapes.large)
                .background(color = MaterialTheme.colorScheme.inverseSurface)
        ) {
            SoundLevelMeterView()
            RecordingPager()
        }

        Box(
            contentAlignment = Alignment.BottomCenter,
            modifier = Modifier.weight(1f)
                .fillMaxHeight()
                .clip(shape = MaterialTheme.shapes.large)
        ) {
            if (isLocationAvailable) {
                MapView(modifier = Modifier.fillMaxSize())
            } else {
                MapLocationUnavailableView(modifier = Modifier.fillMaxSize())
            }

            RecordingControls(
                onStopRecording = { viewModel.showEndAndSaveConfirmationDialog() },
                modifier = Modifier.padding(16.dp)
            )
        }
    }
}
