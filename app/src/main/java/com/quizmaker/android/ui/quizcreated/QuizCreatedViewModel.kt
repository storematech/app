package com.quizmaker.android.ui.quizcreated

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.quizmaker.android.core.analytics.AnalyticsLogger
import com.quizmaker.android.core.network.AppResult
import com.quizmaker.android.data.model.Quiz
import com.quizmaker.android.repository.QuizRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class QuizCreatedUiState(
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val quiz: Quiz? = null
)

@HiltViewModel
class QuizCreatedViewModel @Inject constructor(
    private val quizRepository: QuizRepository,
    private val analyticsLogger: AnalyticsLogger,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val quizId: String = checkNotNull(savedStateHandle["quizId"])

    private val _uiState = MutableStateFlow(QuizCreatedUiState())
    val uiState: StateFlow<QuizCreatedUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            _uiState.value = when (val result = quizRepository.getQuizById(quizId)) {
                is AppResult.Success -> QuizCreatedUiState(isLoading = false, quiz = result.data)
                is AppResult.Error -> QuizCreatedUiState(isLoading = false, errorMessage = result.message)
            }
        }
    }

    fun logShared(channel: String) = analyticsLogger.logQuizShared(channel)
}
