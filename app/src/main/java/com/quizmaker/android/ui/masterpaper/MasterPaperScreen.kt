package com.quizmaker.android.ui.masterpaper

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.quizmaker.android.core.theme.*
import com.quizmaker.android.data.model.Question
import com.quizmaker.android.data.model.QuestionType
import com.quizmaker.android.ui.common.*
import com.quizmaker.android.util.MasterPaperMode
import com.quizmaker.android.util.MasterPaperPdfExporter
import com.quizmaker.android.util.formatPoints
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MasterPaperScreen(
    onNavigateBack: () -> Unit,
    viewModel: MasterPaperViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var mode by rememberSaveable { mutableStateOf(MasterPaperMode.WITH_ANSWERS) }
    var exporting by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }

    fun exportAndShare(selected: MasterPaperMode) {
        if (exporting) return
        exporting = true
        failed = false
        scope.launch {
            try {
                val branding = viewModel.getPdfBranding()
                val intent = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    MasterPaperPdfExporter.export(context, uiState.quizTitle, uiState.questions, selected, branding)
                }
                context.startActivity(Intent.createChooser(intent, "Export Master Paper"))
            } catch (cancel: kotlinx.coroutines.CancellationException) {
                throw cancel
            } catch (_: Exception) {
                failed = true
            } finally {
                exporting = false
            }
        }
    }

    Scaffold(
        containerColor = AppBackground,
        topBar = {
            FeatureBar("Master paper", onNavigateBack)
        }
    ) { padding ->
        LoadingCrossfade(
            isLoading = uiState.isLoading,
            modifier = Modifier.padding(padding),
            loadingContent = { ListScreenSkeleton(rowCount = 4, rowLineWidths = listOf(220.dp, 180.dp, 140.dp)) }
        ) {
            when {
                uiState.errorMessage != null -> Box(Modifier.fillMaxSize().padding(16.dp)) {
                    ErrorBanner(message = uiState.errorMessage!!, onRetry = viewModel::refresh)
                }
                uiState.questions.isEmpty() -> EmptyState(
                    icon = Icons.Default.Description,
                    title = "No questions in this quiz yet",
                    subtitle = "Add questions to generate a master paper."
                )
                else -> Column(Modifier.fillMaxSize()) {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        item {
                            FeatureSummary(uiState.quizTitle.ifBlank { "Untitled quiz" },
                                "${uiState.questions.size} questions  ·  A4 PDF", Icons.Default.PictureAsPdf)
                            Spacer(Modifier.height(12.dp))
                            FeatureSection("Choose a PDF format")
                            Column(Modifier.fillMaxWidth().elevatedSurface(elevation = 3.dp).selectableGroup()) {
                                MasterPaperMode.entries.forEach { option ->
                                    val active = option == mode
                                    Row(Modifier.fillMaxWidth().selectable(active, enabled = !exporting,
                                        role = androidx.compose.ui.semantics.Role.RadioButton,
                                        onClick = { mode = option; failed = false }).padding(14.dp, 12.dp),
                                        verticalAlignment = Alignment.CenterVertically) {
                                        RadioButton(active, onClick = null)
                                        Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                            Text(option.label(), fontWeight = FontWeight.SemiBold, color = TextPrimary)
                                            Text(when (option) {
                                                MasterPaperMode.WITH_ANSWERS -> "Highlights correct answers and includes the key."
                                                MasterPaperMode.WITHOUT_ANSWERS -> "Questions only, with answers hidden."
                                                MasterPaperMode.OFFLINE -> "Adds learner details and space for written answers."
                                            }, color = TextSecondary, fontSize = 13.sp)
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            FeatureSection("Question preview")
                            if (mode == MasterPaperMode.OFFLINE) {
                                Text("Name  ____________     Roll no.  ______", color = TextSecondary)
                                Text("Date  ____________     Marks  _______", color = TextSecondary)
                            }
                        }
                        itemsIndexed(uiState.questions, key = { _, q -> q.id }) { index, question ->
                            QuestionPreviewCard(index, question, mode)
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .padding(bottom = 16.dp, top = 4.dp)
                    ) {
                        if (failed) ErrorBanner("Couldn’t export the PDF. Try again.", onDismiss = { failed = false })
                        Button(onClick = { exportAndShare(mode) }, enabled = !exporting,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), shape = RoundedCornerShape(14.dp)) {
                            if (exporting) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                            else {
                                Icon(Icons.Default.Download, null, Modifier.size(19.dp))
                                Text(" Export PDF · ${mode.label()}")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuestionPreviewCard(index: Int, question: Question, mode: MasterPaperMode) {
    val answers = mode == MasterPaperMode.WITH_ANSWERS
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .elevatedSurface(shape = RoundedCornerShape(18.dp), elevation = 3.dp)
            .padding(16.dp)
    ) {
        FlowRow(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            FilledPill(text = "Q${index + 1}")
            Spacer(Modifier.width(8.dp))
            OutlinedPill(
                text = when (question.type) {
                    QuestionType.MULTI_CHOICE -> "Multiple Select"
                    QuestionType.FREE_TEXT -> "Free Text"
                    QuestionType.FILL_IN_BLANK -> "Fill in the Blank"
                    QuestionType.SINGLE_CHOICE -> "Single Choice"
                }
            )
            Spacer(Modifier.width(8.dp))
            Text("${question.points.formatPoints()} pt${if (question.points > 1) "s" else ""}", color = TextSecondary, fontSize = 12.sp)
        }
        Spacer(Modifier.height(10.dp))
        MathText(text = question.text, color = TextPrimary, fontSize = 15.sp)
        Spacer(Modifier.height(10.dp))

        when (question.type) {
            QuestionType.SINGLE_CHOICE, QuestionType.MULTI_CHOICE -> {
                Column {
                    question.options.forEachIndexed { optIndex, option ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
                                .background(if (answers && option.isCorrect) SuccessGreen.copy(alpha = .10f) else AppBackground,
                                    RoundedCornerShape(10.dp)).padding(10.dp)
                        ) {
                            Text(
                                "${('A' + optIndex)}. ",
                                fontWeight = FontWeight.Bold,
                                color = if (answers && option.isCorrect) SuccessGreen else TextSecondary
                            )
                            MathText(
                                text = option.text,
                                color = if (answers && option.isCorrect) SuccessGreen else TextPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            if (answers && option.isCorrect) {
                                Icon(Icons.Default.CheckCircle, contentDescription = "Correct", tint = SuccessGreen, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
            else -> {
                if (answers) Text("Answer: ${question.correctAnswer?.ifBlank { null } ?: "N/A"}", color = SuccessGreen, fontWeight = FontWeight.Medium)
                else repeat(if (mode == MasterPaperMode.OFFLINE) 3 else 2) {
                    HorizontalDivider(Modifier.padding(top = 20.dp), color = BorderGray)
                }
            }
        }
    }
}

private fun MasterPaperMode.label(): String = when (this) {
    MasterPaperMode.WITH_ANSWERS -> "With answers"
    MasterPaperMode.WITHOUT_ANSWERS -> "Without answers"
    MasterPaperMode.OFFLINE -> "Offline exam"
}
