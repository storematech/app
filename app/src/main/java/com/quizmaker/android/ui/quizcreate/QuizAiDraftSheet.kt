package com.quizmaker.android.ui.quizcreate

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.quizmaker.android.core.theme.StatGreenIcon
import com.quizmaker.android.core.theme.SurfaceWhite
import com.quizmaker.android.ui.aiquiz.MAX_AI_QUIZ_QUESTION_COUNT
import com.quizmaker.android.ui.aiquiz.MIN_AI_QUESTION_COUNT
import com.quizmaker.android.ui.common.ErrorBanner
import com.quizmaker.android.ui.common.GradientButton
import com.quizmaker.android.ui.common.MathText

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun QuizAiDraftSheet(uiState: CreateQuizUiState, viewModel: CreateQuizViewModel) {
    val draft = uiState.aiDraft
    val busy = uiState.isGeneratingAiQuestions || uiState.isApplyingAiQuestions
    val canDismiss by rememberUpdatedState(!busy)
    var countInput by rememberSaveable { mutableStateOf(uiState.aiQuestionCount.toString()) }
    val validCount = countInput.toIntOrNull()?.let { it in MIN_AI_QUESTION_COUNT..MAX_AI_QUIZ_QUESTION_COUNT } == true
    val list = rememberLazyListState()
    LaunchedEffect(draft?.questions?.size, uiState.aiShowPrompt) { list.scrollToItem(0) }

    ModalBottomSheet(
        onDismissRequest = viewModel::dismissAiQuestionSheet,
        sheetState = rememberModalBottomSheetState(
            skipPartiallyExpanded = true,
            confirmValueChange = { it != SheetValue.Hidden || canDismiss }
        ),
        containerColor = SurfaceWhite
    ) {
        Column(
            modifier = Modifier.fillMaxWidth()
                .heightIn(max = (LocalConfiguration.current.screenHeightDp * 0.82f).dp)
                .padding(start = 20.dp, end = 20.dp, bottom = 12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (uiState.aiUseQuizDetails) "Create quiz with AI" else "Add questions with AI",
                    modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleLarge
                )
                IconButton(onClick = viewModel::dismissAiQuestionSheet, enabled = !busy) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
            }
            uiState.aiQuestionError?.let { ErrorBanner(message = it) }
            LazyColumn(
                modifier = Modifier.weight(1f, fill = false),
                state = list,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(vertical = 8.dp)
            ) {
                if (uiState.aiShowPrompt) item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (draft != null) {
                            TextButton(onClick = { viewModel.showMoreAiQuestions(false) }, enabled = !busy) {
                                Text("Back to preview")
                            }
                        }
                        OutlinedTextField(
                            value = uiState.aiPrompt,
                            onValueChange = viewModel::onAiPromptChange,
                            label = { Text("What should the quiz cover?") },
                            placeholder = { Text("e.g. Photosynthesis for Class 7") },
                            minLines = 2,
                            maxLines = 4,
                            enabled = !busy,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = countInput,
                            onValueChange = { input ->
                                if (input.length <= 3 && input.all { it in '0'..'9' }) {
                                    countInput = input
                                    input.toIntOrNull()?.let(viewModel::onAiQuestionCountChange)
                                }
                            },
                            label = { Text("Number of questions") },
                            isError = countInput.isNotEmpty() && !validCount,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            enabled = !busy,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                if (!uiState.aiShowPrompt && draft != null) {
                    if (uiState.aiUseQuizDetails) item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = draft.title,
                                onValueChange = { value -> viewModel.updateAiDraft { it.copy(title = value.take(120)) } },
                                label = { Text("Quiz title") },
                                singleLine = true,
                                enabled = !busy,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = draft.description,
                                onValueChange = { value -> viewModel.updateAiDraft { it.copy(description = value.take(1000)) } },
                                label = { Text("Description") },
                                maxLines = 4,
                                enabled = !busy,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    item {
                        Column {
                            Text("Question preview", fontWeight = FontWeight.Bold)
                            TextButton(onClick = { viewModel.showMoreAiQuestions(true) }, enabled = !busy) {
                                Icon(Icons.Default.Add, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Add more questions via AI")
                            }
                            uiState.aiNotice?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                            Text("${draft.selectedIds.size} of ${draft.questions.size} selected", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    items(draft.questions, key = { it.id }) { question ->
                        Row(verticalAlignment = Alignment.Top, modifier = Modifier.fillMaxWidth()) {
                            Checkbox(
                                checked = question.id in draft.selectedIds,
                                enabled = !busy,
                                onCheckedChange = { checked ->
                                    viewModel.updateAiDraft {
                                        it.copy(selectedIds = if (checked) it.selectedIds + question.id else it.selectedIds - question.id)
                                    }
                                }
                            )
                            Column(Modifier.weight(1f).padding(top = 9.dp)) {
                                MathText(question.text, bold = true)
                                question.options.forEach { option ->
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (option.isCorrect) Icon(
                                            Icons.Default.Check, contentDescription = "Correct answer",
                                            tint = StatGreenIcon, modifier = Modifier.size(16.dp)
                                        )
                                        MathText(option.text, modifier = Modifier.padding(start = 5.dp, top = 3.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (uiState.aiShowPrompt) {
                GradientButton(
                    text = if (draft == null && uiState.aiUseQuizDetails) "Generate quiz draft" else "Generate questions",
                    onClick = viewModel::generateAiQuestions,
                    leadingIcon = Icons.Default.AutoAwesome,
                    enabled = uiState.aiPrompt.isNotBlank() && validCount && !busy,
                    loading = uiState.isGeneratingAiQuestions,
                    modifier = Modifier.fillMaxWidth()
                )
            } else if (draft != null) {
                GradientButton(
                    text = if (uiState.aiUseQuizDetails) "Use quiz draft" else "Add ${draft.selectedIds.size} selected",
                    onClick = viewModel::applyAiQuestions,
                    enabled = !busy && draft.selectedIds.isNotEmpty() && (!uiState.aiUseQuizDetails || draft.title.isNotBlank()),
                    loading = uiState.isApplyingAiQuestions,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
