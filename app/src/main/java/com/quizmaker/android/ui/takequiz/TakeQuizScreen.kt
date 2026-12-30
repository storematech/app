package com.quizmaker.android.ui.takequiz

import com.quizmaker.android.data.model.readPassage
import com.quizmaker.android.data.model.readVideoQuestion
import com.quizmaker.android.ui.common.QuestionVideo
import androidx.compose.runtime.key
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.quizmaker.android.core.theme.StatGreenBg
import com.quizmaker.android.core.theme.SuccessGreen
import com.quizmaker.android.data.model.Question
import com.quizmaker.android.data.model.QuestionType
import com.quizmaker.android.data.model.readFlashcard
import com.quizmaker.android.ui.certificate.CertificateRenderData
import com.quizmaker.android.ui.common.ErrorBanner
import com.quizmaker.android.ui.common.MathText
import com.quizmaker.android.ui.common.playInteractionFeedback
import com.quizmaker.android.util.CertificatePdfExporter
import com.quizmaker.android.util.formatPoints
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TakeQuizScreen(
    onViewLeaderboard: (String) -> Unit,
    onFinished: () -> Unit,
    viewModel: TakeQuizViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val feedbackView = LocalView.current
    var confirmedSubmission by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(uiState.phase) {
        if (uiState.phase == TakeQuizPhase.RESULT && !confirmedSubmission) {
            confirmedSubmission = true
            feedbackView.playInteractionFeedback(confirmation = true, sound = true)
        }
    }

    Scaffold { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            when (uiState.phase) {
                TakeQuizPhase.LOADING -> LoadingContent()
                TakeQuizPhase.NOT_FOUND, TakeQuizPhase.ALREADY_COMPLETED -> MessageContent(
                    message = uiState.errorMessage ?: "This quiz isn't available.",
                    onDone = onFinished
                )
                TakeQuizPhase.REGISTRATION -> RegistrationContent(uiState, viewModel)
                TakeQuizPhase.OTP -> OtpContent(uiState, viewModel)
                TakeQuizPhase.QUESTIONS -> QuestionsContent(uiState, viewModel)
                TakeQuizPhase.SUBMITTING -> LoadingContent(label = "Submitting your answers…")
                TakeQuizPhase.RESULT -> ResultContent(uiState, onViewLeaderboard, onFinished)
            }
        }
    }
}

@Composable
private fun LoadingContent(label: String? = null) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        CircularProgressIndicator()
        if (label != null) {
            Spacer(Modifier.height(16.dp))
            Text(label)
        }
    }
}

@Composable
private fun MessageContent(message: String, onDone: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(message, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(24.dp))
        Button(onClick = onDone) { Text("Close") }
    }
}

@Composable
private fun RegistrationContent(uiState: TakeQuizUiState, viewModel: TakeQuizViewModel) {
    val quiz = uiState.quizForTaking?.quiz ?: return
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp)
    ) {
        quiz.coverImageUrl?.takeIf { it.isNotBlank() }?.let { url ->
            QuizImage(url, "Quiz cover")
            Spacer(Modifier.height(12.dp))
        }
        Text(quiz.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        if (quiz.description.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(quiz.description, style = MaterialTheme.typography.bodyMedium)
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "${uiState.quizForTaking?.questions?.size ?: 0} questions" +
                (quiz.timeLimit?.let { " · $it min" } ?: quiz.timePerQuestion?.let { " · ${it}s per question" } ?: ""),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(24.dp))

        uiState.errorMessage?.let {
            ErrorBanner(message = it)
            Spacer(Modifier.height(16.dp))
        }

        OutlinedTextField(
            value = uiState.name,
            onValueChange = viewModel::onNameChange,
            label = { Text("Your name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))
        if (quiz.collectEmail) {
            OutlinedTextField(
                value = uiState.email,
                onValueChange = viewModel::onEmailChange,
                label = { Text("Email") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
        }
        if (quiz.collectPhone) {
            OutlinedTextField(
                value = uiState.phone,
                onValueChange = viewModel::onPhoneChange,
                label = { Text("Phone number") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
        }
        if (quiz.collectAddress) {
            OutlinedTextField(
                value = uiState.address,
                onValueChange = viewModel::onAddressChange,
                label = { Text("Address") },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
        }

        Spacer(Modifier.height(12.dp))
        Button(
            onClick = viewModel::submitRegistration,
            enabled = !uiState.isSendingOtp,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (uiState.isSendingOtp) {
                CircularProgressIndicator(modifier = Modifier.height(18.dp), strokeWidth = 2.dp)
            } else {
                Text("Start quiz")
            }
        }
    }
}

@Composable
private fun OtpContent(uiState: TakeQuizUiState, viewModel: TakeQuizViewModel) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text("Verify your email", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(8.dp))
        Text(
            "We sent a 6-digit code to ${uiState.email}.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(24.dp))

        uiState.otpError?.let {
            ErrorBanner(message = it)
            Spacer(Modifier.height(16.dp))
        }

        OutlinedTextField(
            value = uiState.otpCode,
            onValueChange = viewModel::onOtpCodeChange,
            label = { Text("Verification code") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = viewModel::verifyOtp,
            enabled = !uiState.isSendingOtp,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (uiState.isSendingOtp) {
                CircularProgressIndicator(modifier = Modifier.height(18.dp), strokeWidth = 2.dp)
            } else {
                Text("Verify")
            }
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = viewModel::resendOtp, modifier = Modifier.fillMaxWidth()) {
            Text("Resend code")
        }
    }
}

@Composable
private fun QuestionsContent(uiState: TakeQuizUiState, viewModel: TakeQuizViewModel) {
    val question = uiState.currentQuestion ?: return
    val total = uiState.quizForTaking?.questions?.size ?: 1
    val answer = uiState.answers[question.id] ?: AnswerInput()
    val correctOption = uiState.quizForTaking?.quiz?.immediateAnswerFor(question)
    val revealed = correctOption != null && question.options.any { it.id in answer.selectedOptionIds }
    val questionScroll = rememberScrollState()
    LaunchedEffect(question.id) { questionScroll.scrollTo(0) }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        LinearProgressIndicator(
            progress = { (uiState.currentQuestionIndex + 1) / total.toFloat() },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Question ${uiState.currentQuestionIndex + 1} of $total", style = MaterialTheme.typography.bodyMedium)
            (uiState.overallSecondsRemaining ?: uiState.perQuestionSecondsRemaining)?.let { seconds ->
                Text(formatTime(seconds), style = MaterialTheme.typography.bodyMedium)
            }
        }
        Spacer(Modifier.height(16.dp))

        Column(modifier = Modifier.weight(1f).verticalScroll(questionScroll)) {
            val video = remember(question.text) { readVideoQuestion(question.text) }
            if (video != null) {
                key(question.id) { QuestionVideo(video.id) }
                Spacer(Modifier.height(12.dp))
            }
            question.imageUrl?.takeIf { it.isNotBlank() }?.let { url ->
                QuizImage(url, "Image for question ${uiState.currentQuestionIndex + 1}")
                Spacer(Modifier.height(12.dp))
            }
            val reading = remember(question.text) { readPassage(question.text) }
            if (reading != null) {
                var expanded by rememberSaveable(question.id) { mutableStateOf(true) }
                OutlinedButton(onClick = { expanded = !expanded }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (expanded) "Hide passage" else "Read passage")
                }
                if (expanded) {
                    Card(Modifier.fillMaxWidth()) {
                        MathText(text = reading.passage, fontSize = 16.sp, modifier = Modifier.padding(16.dp))
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
            val card = remember(question) {
                if (question.type == QuestionType.FREE_TEXT && question.isUngraded) readFlashcard(question.text) else null
            }
            MathText(text = video?.prompt ?: card?.front ?: reading?.prompt ?: question.text, fontSize = 20.sp, bold = true)
            Spacer(Modifier.height(16.dp))

            if (card != null) {
                var showingBack by rememberSaveable(question.id) { mutableStateOf(false) }
                Text("Flashcard · Ungraded", style = MaterialTheme.typography.labelLarge)
                if (showingBack) {
                    Card(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                        MathText(text = card.back, fontSize = 18.sp, modifier = Modifier.padding(16.dp))
                    }
                }
                OutlinedButton(onClick = {
                    showingBack = !showingBack
                    if (showingBack && answer.freeText.isBlank()) viewModel.onFreeTextChange(question.id, "Reviewed")
                }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (showingBack) "Hide answer" else "Reveal answer")
                }
            } else when (question.type) {
                QuestionType.SINGLE_CHOICE -> question.options.forEach { option ->
                    OptionRow(
                        text = option.text,
                        selected = option.id in answer.selectedOptionIds,
                        multi = false,
                        enabled = !revealed,
                        feedback = when {
                            revealed && option.id == correctOption?.id -> AnswerFeedback.CORRECT
                            revealed && option.id in answer.selectedOptionIds -> AnswerFeedback.INCORRECT
                            else -> null
                        },
                        onClick = { viewModel.selectSingleOption(question.id, option.id) }
                    )
                }

                QuestionType.MULTI_CHOICE -> question.options.forEach { option ->
                    OptionRow(
                        text = option.text,
                        selected = option.id in answer.selectedOptionIds,
                        multi = true,
                        onClick = { viewModel.toggleMultiOption(question.id, option.id) }
                    )
                }

                QuestionType.FREE_TEXT, QuestionType.FILL_IN_BLANK -> OutlinedTextField(
                    value = answer.freeText,
                    onValueChange = { viewModel.onFreeTextChange(question.id, it) },
                    label = { Text("Your answer") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (revealed && correctOption != null) {
                val correct = correctOption.id in answer.selectedOptionIds
                Text(
                    if (correct) "Correct. Your answer is saved." else "Incorrect. The correct answer is ${correctOption.text}.",
                    modifier = Modifier.padding(top = 8.dp).semantics { liveRegion = LiveRegionMode.Polite },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (correct) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error
                )
            }
        }

        Spacer(Modifier.height(16.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            OutlinedButton(
                onClick = viewModel::goToPreviousQuestion,
                enabled = uiState.currentQuestionIndex > 0
            ) { Text("Previous") }
            Button(onClick = viewModel::goToNextQuestion) {
                Text(if (uiState.isLastQuestion) "Submit" else "Next")
            }
        }
    }
}

@Composable
private fun QuizImage(url: String, label: String) {
    AsyncImage(
        model = url,
        contentDescription = label,
        contentScale = ContentScale.Fit,
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp, max = 220.dp)
    )
}

private enum class AnswerFeedback { CORRECT, INCORRECT }

@Composable
private fun OptionRow(
    text: String,
    selected: Boolean,
    multi: Boolean,
    enabled: Boolean = true,
    feedback: AnswerFeedback? = null,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(12.dp)
    val palette = MaterialTheme.colorScheme
    val resultColor = when (feedback) {
        AnswerFeedback.CORRECT -> SuccessGreen
        AnswerFeedback.INCORRECT -> palette.error
        null -> palette.outlineVariant
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .background(when (feedback) {
                AnswerFeedback.CORRECT -> StatGreenBg
                AnswerFeedback.INCORRECT -> palette.errorContainer
                null -> palette.surface
            }, shape)
            .border(1.dp, resultColor, shape)
            .selectable(selected = selected, enabled = enabled, role = if (multi) Role.Checkbox else Role.RadioButton, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (multi) {
            Checkbox(checked = selected, onCheckedChange = null, enabled = enabled)
        } else {
            RadioButton(selected = selected, onClick = null, enabled = enabled)
        }
        Column(modifier = Modifier.padding(start = 8.dp)) {
            MathText(text = text, fontSize = 16.sp)
            if (feedback != null) {
                Text(if (feedback == AnswerFeedback.CORRECT) "Correct answer" else "Your answer", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun ResultContent(uiState: TakeQuizUiState, onViewLeaderboard: (String) -> Unit, onFinished: () -> Unit) {
    val quiz = uiState.quizForTaking?.quiz
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isExportingCertificate by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Quiz complete!", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(16.dp))
        if (quiz?.showResults != false) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${uiState.finalScore.formatPoints()} / ${uiState.maxPoints.formatPoints()}", style = MaterialTheme.typography.headlineMedium)
                    Text("${uiState.scorePercent}%", style = MaterialTheme.typography.titleMedium)
                }
            }
        } else {
            Text(
                "Your response has been submitted.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(24.dp))
        if (quiz?.showLeaderboard == true) {
            Button(onClick = { onViewLeaderboard(quiz.id) }, modifier = Modifier.fillMaxWidth()) {
                Text("View leaderboard")
            }
            Spacer(Modifier.height(12.dp))
        }
        val design = uiState.certificateDesign
        if (design != null) {
            Button(
                onClick = {
                    scope.launch {
                        isExportingCertificate = true
                        val issueDateText = SimpleDateFormat("MMMM d, yyyy", Locale.getDefault()).format(Date())
                        val intent = CertificatePdfExporter.export(
                            context = context,
                            template = design.template,
                            data = CertificateRenderData(
                                title = design.title,
                                bodyText = design.bodyText,
                                companyName = design.companyName,
                                signerName = design.signerName,
                                signerRole = design.signerRole,
                                recipientName = uiState.name.trim().ifBlank { "Participant" },
                                issueDateLabel = design.issueDateLabel,
                                issueDateText = issueDateText
                            ),
                            logoUrl = design.logoUrl,
                            signatureUrl = design.signatureUrl
                        )
                        isExportingCertificate = false
                        context.startActivity(Intent.createChooser(intent, "Share certificate"))
                    }
                },
                enabled = !isExportingCertificate,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (isExportingCertificate) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Text("Download Your Certificate")
                }
            }
            Spacer(Modifier.height(12.dp))
        }
        OutlinedButton(onClick = onFinished, modifier = Modifier.fillMaxWidth()) {
            Text("Done")
        }
    }
}

private fun formatTime(totalSeconds: Int): String {
    val m = totalSeconds / 60
    val s = totalSeconds % 60
    return "%d:%02d".format(m, s)
}
