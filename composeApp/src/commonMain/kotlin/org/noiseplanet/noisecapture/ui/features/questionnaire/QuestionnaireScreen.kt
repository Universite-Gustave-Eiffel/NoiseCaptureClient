package org.noiseplanet.noisecapture.ui.features.questionnaire

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import noisecapture.composeapp.generated.resources.Res
import noisecapture.composeapp.generated.resources.previous
import noisecapture.composeapp.generated.resources.questionnaire_review_disclaimer
import org.jetbrains.compose.resources.stringResource
import org.noiseplanet.noisecapture.model.dao.Question
import org.noiseplanet.noisecapture.model.dao.QuestionAnswer
import org.noiseplanet.noisecapture.model.dao.QuestionnaireAnswers
import org.noiseplanet.noisecapture.ui.components.ButtonContent
import org.noiseplanet.noisecapture.ui.components.Container
import org.noiseplanet.noisecapture.ui.components.NCButton
import org.noiseplanet.noisecapture.ui.components.dialog.NCDialog
import org.noiseplanet.noisecapture.ui.components.secondaryContainerColors
import org.noiseplanet.noisecapture.ui.components.tertiaryContainerColors
import org.noiseplanet.noisecapture.ui.navigation.router.QuestionnaireRouter
import org.noiseplanet.noisecapture.ui.theme.Noise
import org.noiseplanet.noisecapture.ui.theme.titleMono

@Composable
fun QuestionnaireScreen(
    viewModel: QuestionnaireScreenViewModel,
    router: QuestionnaireRouter,
) {
    // - Properties

    val lifecycleOwner: LifecycleOwner = LocalLifecycleOwner.current
    val focusManager: FocusManager = LocalFocusManager.current
    val scrollState: ScrollState = rememberScrollState()

    val viewState: QuestionnaireScreenViewModel.ViewState by viewModel.viewState.collectAsStateWithLifecycle()
    val answers = remember { mutableStateMapOf<String, QuestionAnswer>() }

    var showSkipConfirmationPopup by remember { mutableStateOf(false) }
    var showSubmitConfirmationPopup by remember { mutableStateOf(false) }


    // - Lifecycle

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    viewModel.listener = object : QuestionnaireScreenViewModel.Listener {
                        override fun onSkipQuestionnaire() {
                            showSkipConfirmationPopup = true
                        }

                        override fun onSubmitQuestionnaire() {
                            if (viewModel.isReviewMode) {
                                router.popBackStack()
                            } else {
                                showSubmitConfirmationPopup = true
                            }
                        }

                        override fun shouldNavigateToDetails() {
                            router.goToMeasurementDetails(viewModel.measurementId)
                        }
                    }
                }

                Lifecycle.Event.ON_PAUSE -> {
                    viewModel.listener = null
                }

                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(scrollState.isScrollInProgress) {
        if (scrollState.isScrollInProgress) {
            focusManager.clearFocus()
        }
    }


    // - Layout

    Surface {
        // Prevent back gestures in questionnaire
        if (!viewModel.isReviewMode) {
            NavigationBackHandler(
                state = rememberNavigationEventState(NavigationEventInfo.None),
                isBackEnabled = true,
                onBackCompleted = {}
            )
        }

        when (viewState) {
            is QuestionnaireScreenViewModel.ViewState.QuestionnaireState -> {
                val state = viewState as QuestionnaireScreenViewModel.ViewState.QuestionnaireState

                // If user has already filled in the questionnaire (review mode), fill in each answer
                state.previousAnswers?.answers?.forEach {
                    answers[it.questionId] = it
                }

                Column(
                    verticalArrangement = Arrangement.spacedBy(32.dp),
                    modifier = Modifier.verticalScroll(state = scrollState)
                        .padding(vertical = 24.dp, horizontal = 16.dp)
                        .pointerInput(Unit) {
                            detectTapGestures { focusManager.clearFocus() }
                        },
                ) {
                    val page = state.questionnaire.pages[state.currentPageIndex]
                    val requiredQuestionsIds = page.questions.filter { it.required }.map { it.id }

                    // Check if all required questions on this page have been answered
                    val isValid = answers.values.map { it.questionId }
                        .containsAll(requiredQuestionsIds)

                    if (viewModel.isReviewMode) {
                        Container(colors = Color.Noise.eleven.secondaryContainerColors()) {
                            Text(
                                text = stringResource(Res.string.questionnaire_review_disclaimer),
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }

                    Container {
                        Column {
                            Text(
                                text = "${state.currentPageIndex + 1}/${state.questionnaire.pages.size}",
                                style = MaterialTheme.typography.titleMono,
                                color = Color.Noise.three.dark
                            )
                            Text(text = page.title, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = page.description,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }

                    for (question in page.questions) {
                        when (question) {
                            is Question.Slider ->
                                SliderQuestion(
                                    question = question,
                                    answer = answers[question.id] as? QuestionAnswer.Slider,
                                    onAnswerChange = { answers[question.id] = it },
                                    enabled = !viewModel.isReviewMode,
                                )

                            is Question.Text ->
                                TextQuestion(
                                    question = question,
                                    answer = answers[question.id] as? QuestionAnswer.Text,
                                    onAnswerChange = { answers[question.id] = it },
                                    enabled = !viewModel.isReviewMode,
                                )

                            is Question.SingleChoice ->
                                SingleChoiceQuestion(
                                    question = question,
                                    answer = answers[question.id] as? QuestionAnswer.SingleChoice,
                                    onAnswerChange = { answers[question.id] = it },
                                    enabled = !viewModel.isReviewMode,
                                )

                            is Question.MultipleChoice ->
                                MultipleChoiceQuestion(
                                    question = question,
                                    answer = answers[question.id] as? QuestionAnswer.MultipleChoice,
                                    onAnswerChange = { answers[question.id] = it },
                                    enabled = !viewModel.isReviewMode,
                                )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (state.currentPageIndex > 0) {
                            NCButton(
                                content = ButtonContent(title = Res.string.previous),
                                colors = Color.Noise.one.tertiaryContainerColors(),
                                onClick = { viewModel.previousPage() },
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        NCButton(
                            content = state.confirmButtonContent,
                            enabled = isValid || viewModel.isReviewMode,
                            onClick = {
                                viewModel.confirmPage()
                            }
                        )
                    }
                }

                if (showSkipConfirmationPopup) {
                    NCDialog(
                        viewModel = viewModel.skipConfirmationDialogViewModel,
                        onConfirm = {
                            router.goToMeasurementDetails(viewModel.measurementId)
                        },
                        onDismissRequest = {
                            showSkipConfirmationPopup = false
                        },
                    )
                }
                if (showSubmitConfirmationPopup) {
                    NCDialog(
                        viewModel = viewModel.submitConfirmationDialogViewModel,
                        onConfirm = {
                            viewModel.submitAnswers(
                                answers = QuestionnaireAnswers(
                                    questionnaireId = state.questionnaire.id,
                                    answers = answers.values.toList()
                                )
                            )
                        },
                        onDismissRequest = {
                            showSubmitConfirmationPopup = false
                        },
                    )
                }
            }

            else -> {
                Box(contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
        }
    }
}
