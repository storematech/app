package com.quizmaker.android.ui.fulltest

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import com.quizmaker.android.ui.aiquiz.FullTestEntrance
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.hilt.navigation.compose.hiltViewModel
import com.quizmaker.android.core.theme.AppBackground
import com.quizmaker.android.core.theme.BorderGray
import com.quizmaker.android.core.theme.BrandIndigo
import com.quizmaker.android.core.theme.PoppinsFamily
import com.quizmaker.android.core.theme.SurfaceWhite
import com.quizmaker.android.core.theme.TextPrimary
import com.quizmaker.android.core.theme.TextSecondary
import com.quizmaker.android.data.model.ExamCategory
import com.quizmaker.android.data.model.ExamSuggestion
import com.quizmaker.android.data.model.FullTestChapterConfig
import com.quizmaker.android.data.model.Question
import com.quizmaker.android.data.model.QuestionFormat
import com.quizmaker.android.data.model.Quiz
import com.quizmaker.android.data.model.fullTestCountries
import com.quizmaker.android.data.model.fullTestCountryName
import com.quizmaker.android.ui.aiquiz.AiCount
import com.quizmaker.android.ui.aiquiz.AiHeading
import com.quizmaker.android.ui.aiquiz.AiModes
import com.quizmaker.android.ui.aiquiz.AiQuestion
import com.quizmaker.android.ui.aiquiz.aiBackground
import com.quizmaker.android.ui.common.ErrorBanner
import com.quizmaker.android.ui.common.GradientButton
import com.quizmaker.android.ui.common.elevatedSurface

/**
 * "Full Test" mode — the AI Quiz screen's second entry point alongside the existing prompt-based
 * Quick Test. A 5-step wizard (see FullTestStep): pick/name a real exam, the AI researches its
 * actual structure, the user reviews/edits the generated configuration, the AI generates the full
 * test batched per chapter, then a final review/select step identical in spirit to Quick Test's —
 * confirming hands the saved question ids off to Create Quiz, same as everywhere else in the app.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FullTestScreen(
    onNavigateToCreateQuiz: (List<String>, String?) -> Unit,
    onNavigateBack: () -> Unit,
    onNavigateToQuizList: () -> Unit,
    onOpenQuiz: (String) -> Unit,
    viewModel: FullTestViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    var entering by rememberSaveable { mutableStateOf(true) }

    LaunchedEffect(uiState.navigateToCreateQuizWith) {
        uiState.navigateToCreateQuizWith?.let { ids ->
            val title = uiState.navigateToCreateQuizTitle
            viewModel.consumeNavigation()
            onNavigateToCreateQuiz(ids, title)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().background(aiBackground()))
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                if (uiState.step == FullTestStep.SELECT_EXAM) {
                    Column(Modifier.statusBarsPadding().padding(horizontal = 18.dp)) {
                        AiHeading("Create with AI", "Build a practice test for an exam.")
                        AiModes(full = true, onSwitch = onNavigateBack)
                    }
                } else {
                    Row(Modifier.fillMaxWidth().statusBarsPadding().padding(6.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = {
                            if (uiState.step == FullTestStep.CONFIGURE) viewModel.onBackToSelectExam()
                            else onNavigateBack()
                        }, enabled = !uiState.isSaving) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = TextPrimary)
                        }
                        Text(when (uiState.step) {
                            FullTestStep.RESEARCHING -> "Exam research"
                            FullTestStep.CONFIGURE -> "Configure test"
                            FullTestStep.GENERATING -> "Generating test"
                            FullTestStep.REVIEW -> "Review questions"
                            else -> "Full Test"
                        }, Modifier.weight(1f), fontFamily = PoppinsFamily, fontWeight = FontWeight.Bold,
                            fontSize = 19.sp, color = TextPrimary)
                        Text("PRO", Modifier.padding(end = 12.dp).background(Color(0xFFFFE7AB), RoundedCornerShape(7.dp))
                            .padding(horizontal = 8.dp, vertical = 3.dp), color = Color(0xFF72471B),
                            fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }
                }
            },
            bottomBar = {
                val selecting = uiState.step == FullTestStep.SELECT_EXAM
                if (selecting || uiState.step == FullTestStep.CONFIGURE) {
                    Surface(color = SurfaceWhite, shadowElevation = 4.dp) {
                        Box(Modifier.navigationBarsPadding().padding(horizontal = 18.dp, vertical = 12.dp)) {
                            GradientButton(
                                text = if (selecting) "Research exam" else "Generate test (${uiState.totalQuestions})",
                                onClick = { if (selecting) viewModel.startResearch() else viewModel.generateFullTest() },
                                enabled = if (selecting) uiState.canResearch else uiState.canGenerate,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        ) { padding ->
            Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                androidx.compose.animation.AnimatedContent(
                    targetState = uiState.step, label = "Full test stage"
                ) { stage ->
                    when (stage) {
                        FullTestStep.SELECT_EXAM -> SelectExamStep(
                            examName = uiState.examName,
                            errorMessage = uiState.errorMessage,
                            countryCode = uiState.countryCode,
                            loadingSuggestions = uiState.loadingSuggestions,
                            suggestionError = uiState.suggestionError,
                            suggestions = uiState.suggestions,
                            recentQuizzes = uiState.recentQuizzes,
                            recentQuizQuestionCounts = uiState.recentQuizQuestionCounts,
                            onOpenQuiz = onOpenQuiz,
                            onViewAllQuizzes = onNavigateToQuizList,
                            viewModel = viewModel
                        )
                        FullTestStep.RESEARCHING -> LoadingStep(
                            title = "Researching ${uiState.examName}",
                            phase = FullTestLoadingPhase.RESEARCHING
                        )
                        FullTestStep.CONFIGURE -> ConfigureStep(uiState, viewModel)
                        FullTestStep.GENERATING -> LoadingStep(
                            title = "Generating your full test",
                            phase = FullTestLoadingPhase.GENERATING
                        )
                        FullTestStep.REVIEW -> ReviewStep(uiState, viewModel)
                    }
                }
            }
        }
        if (entering && uiState.step == FullTestStep.SELECT_EXAM) {
            FullTestEntrance { entering = false }
        }
    }
}

private enum class FullTestLoadingPhase { RESEARCHING, GENERATING }

@Composable
private fun LoadingStep(title: String, phase: FullTestLoadingPhase) {
    val research = phase == FullTestLoadingPhase.RESEARCHING
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.Center) {
        Column(Modifier.fillMaxWidth().background(SurfaceWhite, RoundedCornerShape(20.dp)).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            AiHeading(if (research) "Exam pattern" else "Test draft",
                if (research) "Subjects, marks and timing" else "Questions and answer keys")
            LinearProgressIndicator(Modifier.fillMaxWidth(), color = BrandIndigo)
            Text(title, fontFamily = PoppinsFamily, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, color = TextPrimary)
            Text(if (research) "Next, choose your question formats and adjust the number of questions in each chapter."
                else "You’ll be able to review the answers and choose which questions to keep.",
                color = TextSecondary, fontSize = 14.sp)
        }
    }
}

@Composable
private fun SelectExamStep(
    examName: String,
    errorMessage: String?,
    countryCode: String,
    loadingSuggestions: Boolean,
    suggestionError: String?,
    suggestions: List<ExamSuggestion>,
    recentQuizzes: List<Quiz>,
    recentQuizQuestionCounts: Map<String, Int>,
    onOpenQuiz: (String) -> Unit,
    onViewAllQuizzes: () -> Unit,
    viewModel: FullTestViewModel
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 16.dp)
    ) {
        errorMessage?.let {
            ErrorBanner(message = it)
            Spacer(Modifier.height(12.dp))
        }
        Column(Modifier.fillMaxWidth().background(SurfaceWhite, RoundedCornerShape(18.dp)).padding(16.dp)) {
            FullTestCountryPicker(countryCode, viewModel::selectCountry)
            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                label = { Text("Which exam?") },
                value = examName,
                onValueChange = viewModel::onExamNameChange,
                placeholder = { Text("Search for an exam…") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = TextSecondary) },
                trailingIcon = {
                    if (examName.isNotEmpty()) {
                        IconButton(onClick = { viewModel.onExamNameChange("") }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear", tint = TextSecondary)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedBorderColor = BorderGray,
                    focusedBorderColor = BrandIndigo,
                    unfocusedContainerColor = SurfaceWhite,
                    focusedContainerColor = SurfaceWhite
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }
        Spacer(Modifier.height(14.dp))
        if (suggestions.isNotEmpty()) {
            ExamChoices(suggestions, examName, viewModel::selectExamSuggestion)
        }
        if (loadingSuggestions) Text("Finding exam suggestions…", color = TextSecondary)
        if (suggestionError != null) {
            Text(suggestionError, color = TextSecondary)
            TextButton(onClick = { viewModel.selectCountry(countryCode) }) { Text("Retry suggestions") }
        }
        Spacer(Modifier.height(24.dp))

        if (recentQuizzes.isNotEmpty()) {
            RecentQuizSection(
                quizzes = recentQuizzes,
                questionCounts = recentQuizQuestionCounts,
                onOpenQuiz = onOpenQuiz,
                onViewAll = onViewAllQuizzes
            )
            Spacer(Modifier.height(24.dp))
        }

    }
}

@Composable
private fun FullTestCountryPicker(value: String, onSelect: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Text("Country", fontWeight = FontWeight.SemiBold, color = TextPrimary)
    OutlinedButton(onClick = { open = true }, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp)) {
        Text(fullTestCountryName(value), Modifier.weight(1f))
        Icon(Icons.Default.ArrowDropDown, contentDescription = "Choose country")
    }
    if (open) Dialog(onDismissRequest = { open = false }) {
        var query by remember { mutableStateOf("") }
        val matches = remember(query) { fullTestCountries.filter { fullTestCountryName(it).contains(query.trim(), ignoreCase = true) } }
        Surface(shape = RoundedCornerShape(20.dp)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Choose country", fontWeight = FontWeight.SemiBold)
                OutlinedTextField(query, { query = it }, label = { Text("Search countries") },
                    singleLine = true, modifier = Modifier.fillMaxWidth())
                LazyColumn(Modifier.heightIn(max = 320.dp)) {
                    items(matches, key = { it }) { code ->
                        TextButton(onClick = { open = false; onSelect(code) }, modifier = Modifier.fillMaxWidth()) {
                            Text(fullTestCountryName(code), Modifier.weight(1f))
                            if (code == value) Icon(Icons.Default.Check, contentDescription = "Selected")
                        }
                    }
                }
            }
        }
    }
}

/** Up to RECENT_QUIZZES_LIMIT of the user's most recently created quizzes, shown right below the
 *  search box — "View all" hands off to the same Quiz List screen the bottom nav tab opens. */
@Composable
private fun RecentQuizSection(
    quizzes: List<Quiz>,
    questionCounts: Map<String, Int>,
    onOpenQuiz: (String) -> Unit,
    onViewAll: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("Recent Quiz", fontFamily = PoppinsFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TextPrimary)
        TextButton(onClick = onViewAll) {
            Text("View all", color = BrandIndigo, fontFamily = PoppinsFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        }
    }
    Spacer(Modifier.height(4.dp))
    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items(quizzes, key = { it.id }) { quiz ->
            RecentQuizCard(
                title = quiz.title,
                questionCount = questionCounts[quiz.id],
                onClick = { onOpenQuiz(quiz.id) }
            )
        }
    }
}

@Composable
private fun RecentQuizCard(title: String, questionCount: Int?, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(140.dp)
            .height(108.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(SurfaceWhite)
            .border(1.dp, BorderGray, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(12.dp)
    ) {
        Box(
            modifier = Modifier.size(24.dp).clip(CircleShape).background(BrandIndigo.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.AutoMirrored.Filled.Article, contentDescription = null, tint = BrandIndigo, modifier = Modifier.size(13.dp))
        }
        Spacer(Modifier.height(8.dp))
        Text(
            title,
            fontFamily = PoppinsFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            lineHeight = 14.sp,
            color = TextPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (questionCount != null) {
            Spacer(Modifier.height(2.dp))
            Text("$questionCount Qs", color = TextSecondary, fontSize = 10.sp)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExamChoices(suggestions: List<ExamSuggestion>, query: String, onSelect: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val exams = remember(suggestions) { suggestions.distinctBy { it.name.trim().lowercase() } }
    val matches = remember(exams, query) { exams.filter { it.name.contains(query.trim(), ignoreCase = true) } }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("Suggested exams", Modifier.weight(1f), fontSize = 17.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
        TextButton(onClick = { open = true }) { Text("View all (${exams.size})") }
    }
    if (matches.isEmpty()) Text("You can research the exam name you entered.", color = TextSecondary)
    matches.take(4).forEach { exam -> ExamRow(exam) { onSelect(exam.name) } }
    if (open) {
        var search by remember { mutableStateOf("") }
        val results = remember(exams, search) {
            exams.filter { it.name.contains(search.trim(), ignoreCase = true) }
        }
        ModalBottomSheet(onDismissRequest = { open = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp).navigationBarsPadding()) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("All exams", Modifier.weight(1f), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    IconButton(onClick = { open = false }) { Icon(Icons.Default.Close, "Close") }
                }
                OutlinedTextField(search, { search = it }, placeholder = { Text("Search exams") },
                    leadingIcon = { Icon(Icons.Default.Search, null) }, singleLine = true,
                    shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(12.dp))
                if (results.isEmpty()) Text("No matching exams", Modifier.padding(bottom = 24.dp))
                LazyColumn(Modifier.weight(1f, fill = false)) {
                    items(results, key = { it.name }) { exam ->
                        ExamRow(exam) {
                            open = false
                            onSelect(exam.name)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExamRow(exam: ExamSuggestion, onClick: () -> Unit) {
    val shape = RoundedCornerShape(15.dp)
    Row(Modifier.fillMaxWidth().padding(bottom = 9.dp).clip(shape).background(SurfaceWhite)
        .border(1.dp, BorderGray, shape).clickable(onClick = onClick).padding(13.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(Icons.Default.School, null, Modifier.background(BrandIndigo.copy(alpha = .1f),
            RoundedCornerShape(11.dp)).padding(10.dp), tint = BrandIndigo)
        Column(Modifier.weight(1f)) {
            Text(exam.name, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(when (exam.category) {
                ExamCategory.EXAM_PREP -> "Exam prep"
                ExamCategory.JOB_PREP -> "Job prep"
                ExamCategory.SCHOOLS -> "Schools"
            }, color = TextSecondary, fontSize = 12.sp)
        }
        Icon(Icons.Default.ChevronRight, null, tint = TextSecondary)
    }
}

@Composable
private fun ConfigureStep(uiState: FullTestUiState, viewModel: FullTestViewModel) {
    val pattern = uiState.examPattern
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        uiState.errorMessage?.let {
            ErrorBanner(message = it)
            Spacer(Modifier.height(16.dp))
        }

        Column(Modifier.fillMaxWidth().background(SurfaceWhite, RoundedCornerShape(18.dp)).padding(16.dp)) {
            if (pattern != null) {
                Text(pattern.examName, fontFamily = PoppinsFamily, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = TextPrimary)
                Spacer(Modifier.height(4.dp))
                Text(
                    "${pattern.totalMarks} marks · ${pattern.durationMinutes} min · usually ${pattern.totalQuestions} questions",
                    color = TextSecondary,
                    fontSize = 12.sp
                )
                Spacer(Modifier.height(20.dp))
            }

            SectionLabel("Total questions")
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                AiCount(uiState.totalQuestions, 1..250, viewModel::onTotalQuestionsChange)
                Spacer(Modifier.width(12.dp))
                Text(
                    "Redistribute",
                    color = BrandIndigo,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    modifier = Modifier.clickable(onClick = viewModel::resetEvenly)
                )
            }
            Spacer(Modifier.height(20.dp))

            SectionLabel("Question formats")
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                QuestionFormat.entries.forEach { format ->
                    FormatChip(
                        label = format.label,
                        selected = format in uiState.selectedFormats,
                        onClick = { viewModel.onFormatToggle(format) }
                    )
                }
            }
            Spacer(Modifier.height(20.dp))

        }
        Spacer(Modifier.height(14.dp))
        uiState.negativeMarking?.let { negMarking ->
            SectionLabel("Negative Marking")
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth().elevatedSurface(shape = RoundedCornerShape(14.dp)).padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("This exam deducts marks for wrong answers", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    Text("+${negMarking.correctMarks} correct · −${negMarking.incorrectMarks} wrong", color = TextSecondary, fontSize = 12.sp)
                }
                Switch(
                    checked = uiState.negativeMarkingEnabled,
                    onCheckedChange = viewModel::onNegativeMarkingToggle,
                    colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = BrandIndigo)
                )
            }
            Spacer(Modifier.height(20.dp))
        }

        SectionLabel("Questions by chapter")
        Text("Set a chapter to 0 to leave it out.", fontSize = 12.sp, color = TextSecondary)
        Spacer(Modifier.height(8.dp))
        uiState.chapters.forEach { chapter ->
            ChapterRow(chapter = chapter, onCountChange = { viewModel.onChapterCountChange(chapter.id, it) })
            Spacer(Modifier.height(8.dp))
        }
        Spacer(Modifier.height(12.dp))

    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, fontFamily = PoppinsFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TextPrimary)
}

@Composable
private fun FormatChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) BrandIndigo else AppBackground)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp)
    ) {
        Text(label, color = if (selected) Color.White else TextSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun ChapterRow(chapter: FullTestChapterConfig, onCountChange: (Int) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().elevatedSurface(shape = RoundedCornerShape(14.dp)).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(chapter.chapter, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(chapter.subject, color = TextSecondary, fontSize = 11.sp)
        }
        AiCount(chapter.questionCount, 0..30, onCountChange)
    }
}

@Composable
private fun ReviewStep(uiState: FullTestUiState, viewModel: FullTestViewModel) {
    Column(modifier = Modifier.fillMaxSize().navigationBarsPadding().padding(horizontal = 18.dp)) {
        uiState.errorMessage?.let {
            ErrorBanner(message = it)
            Spacer(Modifier.height(12.dp))
        }
        if (uiState.failedChapters.isNotEmpty()) {
            ErrorBanner(message = "Couldn't generate: ${uiState.failedChapters.joinToString(", ")}. The rest of the test is ready below.")
            Spacer(Modifier.height(12.dp))
        }

        Row(horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
            Text("${uiState.selectedReviewIds.size} of ${uiState.reviewQuestions.size} selected", fontFamily = PoppinsFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = TextPrimary)
            Text(
                if (uiState.selectedReviewIds.size == uiState.reviewQuestions.size) "Clear all" else "Select all",
                color = BrandIndigo,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                modifier = Modifier.clickable(enabled = !uiState.isSaving) {
                    if (uiState.selectedReviewIds.size == uiState.reviewQuestions.size) viewModel.deselectAllReview() else viewModel.selectAllReview()
                }
            )
        }

        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
            items(uiState.reviewQuestions, key = { it.id }) { question ->
                AiQuestion(
                    question = question,
                    selected = question.id in uiState.selectedReviewIds,
                    enabled = !uiState.isSaving,
                    toggle = { viewModel.toggleReviewQuestion(question.id) }
                )
            }
        }

        GradientButton(
            text = "Create Quiz (${uiState.selectedReviewIds.size})",
            onClick = viewModel::confirmSelection,
            enabled = uiState.selectedReviewIds.isNotEmpty() && !uiState.isSaving,
            loading = uiState.isSaving,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(16.dp))
    }
}
