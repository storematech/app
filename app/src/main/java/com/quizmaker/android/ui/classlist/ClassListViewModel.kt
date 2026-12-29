package com.quizmaker.android.ui.classlist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.quizmaker.android.core.network.AppResult
import com.quizmaker.android.data.model.QuizClass
import com.quizmaker.android.core.analytics.AnalyticsLogger
import com.quizmaker.android.repository.AuthRepository
import com.quizmaker.android.repository.ClassRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ClassListUiState(
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val classes: List<QuizClass> = emptyList(),
    val editing: QuizClass? = null,
    val isCreateDialogOpen: Boolean = false,
    val isCreating: Boolean = false
)

/** Powers the Class List screen — More → Classes. Create Class lives here, same shape as Quiz List's Create Quiz button. */
@HiltViewModel
class ClassListViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val classRepository: ClassRepository,
    private val analyticsLogger: AnalyticsLogger
) : ViewModel() {

    private val _uiState = MutableStateFlow(ClassListUiState())
    val uiState: StateFlow<ClassListUiState> = _uiState.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        val userId = authRepository.currentUserId() ?: return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
            when (val result = classRepository.getClasses(userId)) {
                is AppResult.Success -> _uiState.value = _uiState.value.copy(isLoading = false, classes = result.data)
                is AppResult.Error -> _uiState.value = _uiState.value.copy(isLoading = false, errorMessage = result.message)
            }
        }
    }

    fun deleteClass(id: String) {
        val userId = authRepository.currentUserId() ?: return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isCreating = true, errorMessage = null)
            when (val result = classRepository.deleteClass(userId, id)) {
                is AppResult.Success -> _uiState.value = _uiState.value.copy(
                    isCreating = false, classes = _uiState.value.classes.filterNot { it.id == id }
                )
                is AppResult.Error -> _uiState.value = _uiState.value.copy(isCreating = false, errorMessage = result.message)
            }
        }
    }

    fun openCreateDialog(editing: QuizClass? = null) {
        _uiState.value = _uiState.value.copy(isCreateDialogOpen = true, editing = editing)
    }

    fun dismissCreateDialog() {
        _uiState.value = _uiState.value.copy(isCreateDialogOpen = false)
    }

    fun saveClass(name: String, description: String) {
        val userId = authRepository.currentUserId() ?: return
        if (name.isBlank()) {
            _uiState.value = _uiState.value.copy(errorMessage = "Enter a class name.")
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isCreating = true, errorMessage = null)
            val editing = _uiState.value.editing
            val details = description.trim().ifBlank { null }
            val result = if (editing == null) classRepository.createClass(userId, name.trim(), details)
                else classRepository.updateClass(userId, editing.id, name.trim(), details)
            when (result) {
                is AppResult.Success -> {
                    if (editing == null) analyticsLogger.logClassCreated()
                    _uiState.value = _uiState.value.copy(
                        isCreating = false,
                        isCreateDialogOpen = false,
                        editing = null,
                        classes = if (editing == null) listOf(result.data) + _uiState.value.classes
                            else _uiState.value.classes.map { if (it.id == editing.id) result.data else it }
                    )
                }
                is AppResult.Error -> _uiState.value = _uiState.value.copy(isCreating = false, errorMessage = result.message)
            }
        }
    }
}
