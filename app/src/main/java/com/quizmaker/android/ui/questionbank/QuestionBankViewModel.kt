package com.quizmaker.android.ui.questionbank

import com.quizmaker.android.data.model.passageAnswerError
import com.quizmaker.android.data.model.flashcardText
import com.quizmaker.android.data.model.questionText
import com.quizmaker.android.data.model.youtubeVideoId
import com.quizmaker.android.data.model.videoQuestionText
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.quizmaker.android.core.alert.AlertBus
import com.quizmaker.android.core.analytics.AnalyticsLogger
import com.quizmaker.android.core.network.AppResult
import com.quizmaker.android.data.model.NewQuestionDraft
import com.quizmaker.android.data.model.Question
import com.quizmaker.android.data.model.QuestionDifficulty
import com.quizmaker.android.data.model.QuestionType
import com.quizmaker.android.data.model.toDraft
import com.quizmaker.android.repository.AuthRepository
import com.quizmaker.android.repository.QuestionRepository
import com.quizmaker.android.repository.AssessmentImageRepository
import com.quizmaker.android.repository.prepareQuestionImage
import com.quizmaker.android.ui.dashboard.DashboardStateCache
import com.quizmaker.android.util.TrialStatus
import com.quizmaker.android.util.trialStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class QuestionBankUiState(
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val questions: List<Question> = emptyList(),
    val searchQuery: String = "",
    val tagFilter: String? = null,
    val difficultyFilter: QuestionDifficulty? = null,
    val isFilterSheetOpen: Boolean = false,
    val isSelectionMode: Boolean = false,
    val selectedQuestionIds: Set<String> = emptySet(),
    val draft: NewQuestionDraft? = null,
    val isSaving: Boolean = false,
    val isCreationBlocked: Boolean = false,
    val showTrialPaywall: Boolean = false,
    // Non-null while that question's delete request is in flight — lets the row show a "Deleting…" state.
    val deletingQuestionId: String? = null
) {
    val filtered: List<Question>
        get() = questions.filter { question ->
            val matchesSearch = searchQuery.isBlank() ||
                question.text.contains(searchQuery, ignoreCase = true) ||
                question.tags.any { tag -> tag.contains(searchQuery, ignoreCase = true) }
            val matchesTag = tagFilter == null || tagFilter in question.tags
            val matchesDifficulty = difficultyFilter == null || question.difficulty == difficultyFilter
            matchesSearch && matchesTag && matchesDifficulty
        }

    val availableTags: List<String> get() = questions.flatMap { it.tags }.distinct().sorted()
}

@HiltViewModel
class QuestionBankViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val images: AssessmentImageRepository,
    private val questionRepository: QuestionRepository,
    private val analyticsLogger: AnalyticsLogger,
    private val dashboardStateCache: DashboardStateCache
) : ViewModel() {

    companion object {
        const val MAX_SELECTABLE_QUESTIONS = 100
    }

    private val _uiState = MutableStateFlow(QuestionBankUiState())
    val uiState: StateFlow<QuestionBankUiState> = _uiState.asStateFlow()

    init {
        loadQuestions()
        loadTrialGate()
    }

    /** Independent of the question list load — a failed/slow trial check shouldn't block the list from showing. */
    private fun loadTrialGate() {
        viewModelScope.launch {
            val profile = (authRepository.getCurrentProfile() as? AppResult.Success)?.data ?: return@launch
            _uiState.value = _uiState.value.copy(isCreationBlocked = profile.trialStatus() is TrialStatus.Expired)
        }
    }

    /** Gate for both the manual "Add Question" button and the "AI" banner — same rule for both. */
    fun onAddQuestionClick() {
        if (_uiState.value.isCreationBlocked) {
            _uiState.value = _uiState.value.copy(showTrialPaywall = true)
        } else {
            startNewQuestion()
        }
    }

    fun onOpenAiClick(onAllowed: () -> Unit) {
        if (_uiState.value.isCreationBlocked) {
            _uiState.value = _uiState.value.copy(showTrialPaywall = true)
        } else {
            onAllowed()
        }
    }

    fun dismissTrialPaywall() {
        _uiState.value = _uiState.value.copy(showTrialPaywall = false)
    }

    fun loadQuestions() {
        val userId = authRepository.currentUserId() ?: return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
            when (val result = questionRepository.getQuestionsForUser(userId)) {
                is AppResult.Success -> _uiState.value = _uiState.value.copy(isLoading = false, questions = result.data)
                is AppResult.Error -> _uiState.value = _uiState.value.copy(isLoading = false, errorMessage = result.message)
            }
        }
    }

    fun onSearchQueryChange(query: String) {
        _uiState.value = _uiState.value.copy(searchQuery = query)
    }

    fun openFilterSheet() {
        _uiState.value = _uiState.value.copy(isFilterSheetOpen = true)
    }

    fun closeFilterSheet() {
        _uiState.value = _uiState.value.copy(isFilterSheetOpen = false)
    }

    fun applyFilter(tag: String?, difficulty: QuestionDifficulty?) {
        _uiState.value = _uiState.value.copy(tagFilter = tag, difficultyFilter = difficulty, isFilterSheetOpen = false)
    }

    fun toggleSelectionMode() {
        val enteringSelectionMode = !_uiState.value.isSelectionMode
        _uiState.value = _uiState.value.copy(
            isSelectionMode = enteringSelectionMode,
            selectedQuestionIds = if (enteringSelectionMode) _uiState.value.selectedQuestionIds else emptySet()
        )
    }

    fun exitSelectionMode() {
        _uiState.value = _uiState.value.copy(isSelectionMode = false, selectedQuestionIds = emptySet())
    }

    fun toggleQuestionSelection(questionId: String) {
        val current = _uiState.value.selectedQuestionIds
        if (questionId in current) {
            _uiState.value = _uiState.value.copy(selectedQuestionIds = current - questionId)
            return
        }
        if (current.size >= MAX_SELECTABLE_QUESTIONS) {
            _uiState.value = _uiState.value.copy(errorMessage = "You can select up to $MAX_SELECTABLE_QUESTIONS questions.")
            return
        }
        _uiState.value = _uiState.value.copy(selectedQuestionIds = current + questionId)
    }

    fun deleteQuestion(questionId: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(deletingQuestionId = questionId)
            when (val result = questionRepository.deleteQuestion(questionId)) {
                is AppResult.Success -> {
                    analyticsLogger.logQuestionDeleted()
                    _uiState.value = _uiState.value.copy(
                        deletingQuestionId = null,
                        questions = _uiState.value.questions.filterNot { it.id == questionId }
                    )
                }
                is AppResult.Error -> _uiState.value =
                    _uiState.value.copy(deletingQuestionId = null, errorMessage = result.message)
            }
        }
    }

    fun startNewQuestion() {
        _uiState.value = _uiState.value.copy(draft = NewQuestionDraft(), errorMessage = null)
    }

    fun startEditQuestion(question: Question) {
        _uiState.value = _uiState.value.copy(draft = question.toDraft(), errorMessage = null)
    }

    fun dismissDraft() {
        if (_uiState.value.isSaving) return
        _uiState.value = _uiState.value.copy(draft = null, errorMessage = null)
    }

    fun updateDraft(transform: (NewQuestionDraft) -> NewQuestionDraft) {
        if (_uiState.value.isSaving) return
        val current = _uiState.value.draft ?: return
        _uiState.value = _uiState.value.copy(draft = transform(current), errorMessage = null)
    }

    fun saveDraft(keepEditing: Boolean) {
        if (_uiState.value.isSaving) return
        val draft = _uiState.value.draft ?: return
        val userId = authRepository.currentUserId() ?: return
        if (draft.videoUrl != null && youtubeVideoId(draft.videoUrl) == null) {
            _uiState.value = _uiState.value.copy(errorMessage = "Paste a valid HTTPS YouTube video link.")
            return
        }
        if (draft.flashcard && (draft.text.isBlank() || draft.freeTextAnswer.isBlank())) {
            _uiState.value = _uiState.value.copy(errorMessage = "Enter both sides of the flashcard.")
            return
        }
        if (draft.passage?.isBlank() == true) {
            _uiState.value = _uiState.value.copy(errorMessage = "Enter the reading passage.")
            return
        }
        if (draft.text.isBlank()) {
            _uiState.value = _uiState.value.copy(errorMessage = "Enter the question text.")
            return
        }

        val savedText = when {
            draft.videoUrl != null -> videoQuestionText(draft.videoUrl, draft.text)
            draft.flashcard -> flashcardText(draft.text, draft.freeTextAnswer)
            else -> questionText(draft.passage, draft.text)
        }
        val optionPairs: List<Pair<String, Boolean>> = when (draft.type) {
            QuestionType.SINGLE_CHOICE -> draft.options.mapIndexed { index, text -> text to (index == draft.correctOptionIndex) }
            QuestionType.MULTI_CHOICE -> draft.options.mapIndexed { index, text -> text to (index in draft.correctOptionIndices) }
            else -> emptyList()
        }
        if (draft.passage != null || draft.videoUrl != null) {
            passageAnswerError(draft.type, optionPairs, draft.freeTextAnswer, draft.isUngraded)?.let {
                _uiState.value = _uiState.value.copy(errorMessage = it)
                return
            }
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSaving = true, errorMessage = null)
            val imageUrl = when (val result = draft.prepareQuestionImage { images.upload(userId, android.net.Uri.parse(it)) }) {
                is AppResult.Success -> result.data
                is AppResult.Error -> {
                    _uiState.value = _uiState.value.copy(isSaving = false, errorMessage = result.message)
                    return@launch
                }
            }
            val editingId = draft.editingQuestionId
            val result = if (editingId != null) {
                questionRepository.updateQuestion(
                    questionId = editingId,
                    userId = userId,
                    text = savedText,
                    type = draft.type,
                    points = draft.points,
                    negativePoints = if (draft.flashcard) 0.0 else draft.negativePoints,
                    difficulty = draft.difficulty,
                    explanation = draft.explanation,
                    tags = draft.tags,
                    options = optionPairs,
                    freeTextAnswer = if (draft.flashcard) null else draft.freeTextAnswer.ifBlank { null },
                    imageUrl = imageUrl,
                    isUngraded = draft.flashcard || draft.isUngraded
                )
            } else {
                questionRepository.createQuestion(
                    userId = userId,
                    text = savedText,
                    type = draft.type,
                    points = draft.points,
                    negativePoints = if (draft.flashcard) 0.0 else draft.negativePoints,
                    difficulty = draft.difficulty,
                    explanation = draft.explanation,
                    tags = draft.tags,
                    options = optionPairs,
                    freeTextAnswer = if (draft.flashcard) null else draft.freeTextAnswer.ifBlank { null },
                    imageUrl = imageUrl,
                    isUngraded = draft.flashcard || draft.isUngraded
                )
            }
            when (result) {
                is AppResult.Success -> {
                    if (editingId == null) dashboardStateCache.needsRefresh = true
                    _uiState.value = _uiState.value.copy(
                        isSaving = false,
                        questions = if (editingId != null) {
                            _uiState.value.questions.map { if (it.id == result.data.id) result.data else it }
                        } else {
                            listOf(result.data) + _uiState.value.questions
                        },
                        draft = if (keepEditing) NewQuestionDraft(videoUrl = draft.videoUrl, passage = draft.passage, type = draft.type) else null
                    )
                    AlertBus.success(if (editingId != null) "Question updated" else "Question added")
                }
                is AppResult.Error -> _uiState.value = _uiState.value.copy(isSaving = false, errorMessage = result.message)
            }
        }
    }
}
