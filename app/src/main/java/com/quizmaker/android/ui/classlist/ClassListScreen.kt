package com.quizmaker.android.ui.classlist

import com.quizmaker.android.ui.common.YunoAlertButton
import com.quizmaker.android.ui.common.YunoAlertDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.quizmaker.android.core.theme.AppBackground
import com.quizmaker.android.core.theme.BorderGray
import com.quizmaker.android.core.theme.BrandIndigo
import com.quizmaker.android.core.theme.PoppinsFamily
import com.quizmaker.android.core.theme.SurfaceWhite
import com.quizmaker.android.core.theme.TextPrimary
import com.quizmaker.android.core.theme.TextSecondary
import com.quizmaker.android.data.model.QuizClass
import com.quizmaker.android.ui.common.BlurBehindDialog
import com.quizmaker.android.ui.common.EmptyState
import com.quizmaker.android.ui.common.ErrorBanner
import com.quizmaker.android.ui.common.GradientButton
import com.quizmaker.android.ui.common.ListScreenSkeleton
import com.quizmaker.android.ui.common.LoadingCrossfade
import com.quizmaker.android.ui.studio.ConfirmStudioAction
import com.quizmaker.android.ui.studio.StudioCardAction
import com.quizmaker.android.ui.studio.StudioSavedCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClassListScreen(
    onNavigateBack: () -> Unit,
    onOpenClass: (String) -> Unit,
    onLinkQuizzes: (String) -> Unit,
    viewModel: ClassListViewModel = hiltViewModel()
) {
    var deleting by remember { mutableStateOf<QuizClass?>(null) }
    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        containerColor = AppBackground,
        contentWindowInsets = WindowInsets.systemBars.only(WindowInsetsSides.Top),
        topBar = {
            TopAppBar(
                title = { Text("Classes", fontFamily = PoppinsFamily, fontWeight = FontWeight.Bold, fontSize = 18.sp) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                Spacer(Modifier.height(16.dp))
                GradientButton(
                    text = "Create Class",
                    onClick = { if (!uiState.isCreating) viewModel.openCreateDialog() },
                    leadingIcon = Icons.Default.NoteAdd,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(16.dp))
                uiState.errorMessage?.let {
                    ErrorBanner(message = it, onRetry = viewModel::refresh)
                    Spacer(Modifier.height(12.dp))
                }
            }

            LoadingCrossfade(
                isLoading = uiState.isLoading,
                loadingContent = { ListScreenSkeleton(rowCount = 5, rowLineWidths = listOf(160.dp, 110.dp)) }
            ) {
                if (uiState.classes.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        EmptyState(
                            icon = Icons.AutoMirrored.Filled.MenuBook,
                            title = "No classes yet",
                            subtitle = "Create a class to group quizzes and see combined performance."
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(uiState.classes, key = { it.id }) { quizClass ->
                            val view = { onOpenClass(quizClass.id) }
                            StudioSavedCard(
                                title = quizClass.name,
                                detail = "Class dashboard",
                                supportingText = quizClass.description,
                                updatedAt = quizClass.createdAt.orEmpty(),
                                enabled = !uiState.isCreating,
                                actions = listOf(
                                    StudioCardAction("Edit class", Icons.Default.Edit) { viewModel.openCreateDialog(quizClass) },
                                    StudioCardAction("View dashboard", Icons.Default.Assessment, onClick = view),
                                    StudioCardAction("Link quizzes", Icons.Default.Link) { onLinkQuizzes(quizClass.id) },
                                    StudioCardAction("Delete class", Icons.Default.Delete, destructive = true) { deleting = quizClass }
                                ),
                                onOpen = view
                            )
                        }
                        item { Spacer(Modifier.height(80.dp)) }
                    }
                }
            }
        }
    }

    deleting?.let { item ->
        ConfirmStudioAction("Delete class?", "Remove “${item.name}” and its quiz links?", "Delete",
            onDismiss = { deleting = null },
            onConfirm = { deleting = null; viewModel.deleteClass(item.id) })
    }
    if (uiState.isCreateDialogOpen) {
        ClassDialog(
            editing = uiState.editing,
            isCreating = uiState.isCreating,
            onDismiss = viewModel::dismissCreateDialog,
            onCreate = viewModel::saveClass
        )
    }
}

@Composable
private fun ClassDialog(editing: QuizClass?, isCreating: Boolean, onDismiss: () -> Unit, onCreate: (String, String) -> Unit) {
    var name by remember { mutableStateOf(editing?.name.orEmpty()) }
    var description by remember { mutableStateOf(editing?.description.orEmpty()) }

    // Explicit colors rather than the OutlinedTextField/AlertDialog defaults: those fall back to
    // MaterialTheme.colorScheme, which flips to a dark scheme under system dark mode — but every
    // other screen in this app is hardcoded to the light palette, so on a dark-mode device this
    // dialog was the one place with a near-invisible border/label against a mismatched background.
    // A placeholder is added too, since a 1dp outline plus a small floating label alone wasn't
    // enough of an affordance for "this is tappable text input."
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = BrandIndigo,
        unfocusedBorderColor = BorderGray,
        focusedLabelColor = BrandIndigo,
        unfocusedLabelColor = TextSecondary,
        focusedTextColor = TextPrimary,
        unfocusedTextColor = TextPrimary,
        cursorColor = BrandIndigo,
        focusedContainerColor = SurfaceWhite,
        unfocusedContainerColor = SurfaceWhite
    )

    YunoAlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceWhite,
        title = { BlurBehindDialog(); Text(if (editing == null) "Create Class" else "Edit Class", color = TextPrimary) },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Class name") },
                    placeholder = { Text("e.g. Grade 10 - Section A") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description (optional)") },
                    placeholder = { Text("What's this class for?") },
                    minLines = 2,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            YunoAlertButton(enabled = !isCreating, onClick = { onCreate(name, description) }) {
                Text(if (isCreating) "Saving…" else if (editing == null) "Create" else "Save", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) }
        }
    )
}
