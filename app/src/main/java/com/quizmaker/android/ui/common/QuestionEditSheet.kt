package com.quizmaker.android.ui.common

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Subject
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.automirrored.filled.ShortText
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.quizmaker.android.core.theme.AppBackground
import com.quizmaker.android.core.theme.BorderGray
import com.quizmaker.android.core.theme.BrandIndigo
import com.quizmaker.android.core.theme.BrandIndigoLight
import com.quizmaker.android.core.theme.PoppinsFamily
import com.quizmaker.android.core.theme.SurfaceWhite
import com.quizmaker.android.core.theme.TextPrimary
import com.quizmaker.android.core.theme.TextSecondary
import com.quizmaker.android.data.model.NewQuestionDraft
import com.quizmaker.android.data.model.QuestionDifficulty
import com.quizmaker.android.data.model.QuestionImage
import com.quizmaker.android.data.model.QuestionType
import com.quizmaker.android.data.model.youtubeVideoId
import com.quizmaker.android.util.formatPoints

/**
 * "New/Edit Question" bottom sheet — shared by Question Bank (create or edit) and Revision (edit
 * only, tapping a bookmarked question). Pure state + callbacks so neither screen's ViewModel type
 * leaks into the other; both just supply their own `draft`/`updateDraft`/`saveDraft`/`dismissDraft`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuestionEditSheet(
    draft: NewQuestionDraft,
    isSaving: Boolean,
    error: String?,
    onUpdateDraft: (transform: (NewQuestionDraft) -> NewQuestionDraft) -> Unit,
    onSave: () -> Unit,
    onAddAnother: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val editing = draft.editingQuestionId != null
    var grading by rememberSaveable { mutableStateOf(false) }
    val questionScroll = rememberScrollState()
    LaunchedEffect(isSaving) {
        if (!isSaving && (draft.passage != null || draft.videoUrl != null) && draft.text.isEmpty()) questionScroll.scrollTo(0)
    }
    val gradingScroll = rememberScrollState()
    val focus = LocalFocusManager.current
    val saving by rememberUpdatedState(isSaving)
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true,
        confirmValueChange = { it != SheetValue.Hidden || !saving })
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = SurfaceWhite) {
        BlurBehindDialog()
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp)) {
            if (WindowInsets.ime.getBottom(LocalDensity.current) == 0) Row(
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(Modifier.size(42.dp).background(BrandIndigoLight, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Edit, null, tint = MaterialTheme.colorScheme.primary)
                }
                Column(Modifier.weight(1f)) {
                    Text(if (editing) "Edit question" else "Add question", fontFamily = PoppinsFamily,
                        fontWeight = FontWeight.Bold, fontSize = 19.sp, color = TextPrimary)
                    Text("Question bank", color = TextSecondary, fontSize = 12.sp)
                }
                IconButton(onDismiss, enabled = !isSaving) { Icon(Icons.Default.Close, "Close") }
            }
            Row(Modifier.padding(vertical = 12.dp).fillMaxWidth().selectableGroup()
                .background(BrandIndigoLight, RoundedCornerShape(14.dp)).padding(4.dp)) {
                listOf("Question", "Grading & details").forEachIndexed { index, label ->
                    val selected = grading == (index == 1)
                    Box(Modifier.weight(1f).clip(RoundedCornerShape(11.dp))
                        .background(if (selected) SurfaceWhite else Color.Transparent)
                        .selectable(selected, enabled = !isSaving, role = Role.Tab) {
                            focus.clearFocus()
                            grading = index == 1
                        }.heightIn(min = 44.dp), contentAlignment = Alignment.Center) {
                        Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
                            color = if (selected) MaterialTheme.colorScheme.primary else TextSecondary)
                    }
                }
            }
            Column(Modifier.weight(1f, fill = false).fillMaxWidth()
                .verticalScroll(if (grading) gradingScroll else questionScroll).padding(bottom = 12.dp)) {
                if (grading) GradingFields(draft, !isSaving, onUpdateDraft)
                else QuestionFields(draft, !isSaving, onUpdateDraft)
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp) }
            HorizontalDivider(color = BorderGray)
            if (!editing && (draft.passage != null || draft.videoUrl != null) && onAddAnother != null) {
                AddPassageQuestionButton(!isSaving && (draft.passage?.isNotBlank() == true || youtubeVideoId(draft.videoUrl.orEmpty()) != null), video = draft.videoUrl != null) {
                    focus.clearFocus()
                    grading = false
                    onAddAnother()
                }
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilledTonalButton(onDismiss, Modifier.weight(1f).heightIn(min = 52.dp), enabled = !isSaving,
                    shape = RoundedCornerShape(15.dp), contentPadding = PaddingValues(6.dp)) { Text("Cancel") }
                Button({
                    focus.clearFocus()
                    if (draft.text.isBlank() || draft.passage?.isBlank() == true || (draft.videoUrl != null && youtubeVideoId(draft.videoUrl) == null)) grading = false
                    onSave()
                }, Modifier.weight(2f).heightIn(min = 52.dp), enabled = !isSaving, shape = RoundedCornerShape(15.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = BrandIndigo, contentColor = Color.White),
                    contentPadding = PaddingValues(6.dp)) {
                    if (isSaving) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    else {
                        Icon(Icons.Default.Check, null, Modifier.size(18.dp))
                        Text(if (editing) " Save changes" else " Save question", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

private typealias DraftChange = ((NewQuestionDraft) -> NewQuestionDraft) -> Unit

internal fun QuestionType.editorIcon(): ImageVector = when (this) {
    QuestionType.SINGLE_CHOICE -> Icons.Default.RadioButtonChecked
    QuestionType.MULTI_CHOICE -> Icons.Default.CheckBox
    QuestionType.FREE_TEXT -> Icons.AutoMirrored.Filled.Subject
    QuestionType.FILL_IN_BLANK -> Icons.AutoMirrored.Filled.ShortText
}

@Composable
private fun FieldLabel(text: String) {
    Text(text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
}

@Composable
internal fun QuestionImagePreview(model: Any) {
    var failed by remember(model) { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(AppBackground), contentAlignment = Alignment.Center) {
        AsyncImage(model, "Question image", Modifier.fillMaxWidth().heightIn(min = 90.dp, max = 190.dp),
            contentScale = ContentScale.Fit, onError = { failed = true }, onSuccess = { failed = false })
        if (failed) Text("Image unavailable", color = TextSecondary, fontSize = 13.sp)
    }
}

@Composable
private fun QuestionFields(draft: NewQuestionDraft, enabled: Boolean, update: DraftChange) {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) update { it.copy(image = QuestionImage.Picked(uri.toString())) }
    }
    if (!draft.flashcard && draft.passage == null) VideoQuestionFields(draft.videoUrl, enabled) { url -> update { it.copy(videoUrl = url) } }
    if (!draft.flashcard && draft.videoUrl == null) PassageFields(draft.passage, enabled) { passage -> update { it.copy(passage = passage) } }
    FieldLabel(if (draft.passage == null && draft.videoUrl == null) "Question type" else "Answer type")
    val types = listOf(QuestionType.SINGLE_CHOICE to "Single choice", QuestionType.MULTI_CHOICE to "Multiple choice",
        QuestionType.FREE_TEXT to "Free text", QuestionType.FILL_IN_BLANK to "Fill in the blanks")
    types.chunked(2).forEach { pair ->
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            pair.forEach { (type, label) ->
                val active = !draft.flashcard && draft.type == type
                val ink = if (active) MaterialTheme.colorScheme.primary else TextSecondary
                val shape = RoundedCornerShape(12.dp)
                Row(Modifier.weight(1f).clip(shape).background(if (active) BrandIndigoLight else SurfaceWhite)
                    .border(1.dp, if (active) BrandIndigo else BorderGray, shape)
                    .selectable(active, enabled, Role.RadioButton) { update { it.copy(type = type, flashcard = false) } }
                    .heightIn(min = 48.dp).padding(horizontal = 9.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(type.editorIcon(), null, Modifier.size(17.dp), tint = ink)
                    Text(label, fontSize = 12.sp, lineHeight = 16.sp, color = ink,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium)
                }
            }
        }
    }
    if (draft.passage == null && draft.videoUrl == null) {
        Spacer(Modifier.height(8.dp))
        QuestionTypeOption("Flashcard", "Reveal the answer · Ungraded", draft.flashcard, Modifier.fillMaxWidth()) {
            if (enabled) update { it.copy(type = QuestionType.FREE_TEXT, flashcard = true) }
        }
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        FieldLabel(if (draft.flashcard) "Front · Question" else "Question")
        TextButton({
            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }, enabled = enabled) {
            Icon(Icons.Default.Image, null, Modifier.size(18.dp))
            Text(if (draft.image == null) " Add image" else " Replace image", fontSize = 13.sp)
        }
    }
    OutlinedTextField(draft.text, { text -> update { it.copy(text = text) } },
        Modifier.fillMaxWidth(), placeholder = { Text("Type your question") },
        minLines = 2, shape = RoundedCornerShape(14.dp), enabled = enabled)
    MathPreview(draft.text)
    draft.image?.let { image ->
        Spacer(Modifier.height(10.dp))
        QuestionImagePreview(when (image) {
            is QuestionImage.Saved -> image.url
            is QuestionImage.Picked -> android.net.Uri.parse(image.uri)
        })
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton({ update { it.copy(image = null) } }, enabled = enabled) {
                Text("Remove image", color = MaterialTheme.colorScheme.error)
            }
        }
    }
    Spacer(Modifier.height(12.dp))
    val single = draft.type == QuestionType.SINGLE_CHOICE
    if (!single && draft.type != QuestionType.MULTI_CHOICE) {
        FieldLabel(if (draft.flashcard) "Back · Answer" else "Expected answer")
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(draft.freeTextAnswer, { answer -> update { it.copy(freeTextAnswer = answer) } },
            Modifier.fillMaxWidth(), enabled = enabled, shape = RoundedCornerShape(14.dp))
        MathPreview(draft.freeTextAnswer)
        return
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween) {
        FieldLabel("Answers")
        Text(if (single) "Tap the correct letter" else "Tap all correct letters", fontSize = 12.sp, color = TextSecondary)
    }
    draft.options.forEachIndexed { index, option ->
        val correct = if (single) draft.correctOptionIndex == index else index in draft.correctOptionIndices
        val letter = ('A' + index).toString()
        val green = Color(0xFF008664)
        OutlinedTextField(option, { text -> update {
            it.copy(options = it.options.toMutableList().also { values -> values[index] = text })
        } }, Modifier.fillMaxWidth().padding(top = 8.dp), enabled = enabled,
            shape = RoundedCornerShape(14.dp), placeholder = { Text("Option ${index + 1}") },
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedContainerColor = if (correct) green.copy(alpha = .08f) else SurfaceWhite,
                unfocusedBorderColor = if (correct) green else BorderGray),
            leadingIcon = {
                Box(Modifier.size(48.dp).selectable(correct, enabled, if (single) Role.RadioButton else Role.Checkbox) {
                    update {
                        if (single) it.copy(correctOptionIndex = index)
                        else it.copy(correctOptionIndices = if (correct) it.correctOptionIndices - index else it.correctOptionIndices + index)
                    }
                }.semantics { contentDescription = "Correct answer $letter" }, contentAlignment = Alignment.Center) {
                    Box(Modifier.size(27.dp).background(if (correct) green else AppBackground, CircleShape),
                        contentAlignment = Alignment.Center) {
                        Text(letter, color = if (correct) Color.White else TextSecondary, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    }
                }
            },
            trailingIcon = if (correct) ({
                Row(Modifier.padding(end = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Check, null, Modifier.size(16.dp), tint = green)
                    Text(" Correct", color = green, fontSize = 11.sp)
                }
            }) else null)
        MathPreview(option)
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        if (draft.options.size < 6) TextButton({ update { it.copy(options = it.options + "") } }, enabled = enabled) {
            Icon(Icons.Default.Add, null, Modifier.size(16.dp))
            Text(" Add option", fontSize = 12.sp)
        }
        if (draft.options.size > 2) TextButton({
            update {
                val options = it.options.dropLast(1)
                it.copy(options = options, correctOptionIndex = it.correctOptionIndex.coerceAtMost(options.lastIndex),
                    correctOptionIndices = it.correctOptionIndices.filter { i -> i < options.size }.toSet())
            }
        }, enabled = enabled) { Text("Remove option", fontSize = 12.sp) }
    }
}

@Composable
private fun GradingFields(draft: NewQuestionDraft, editable: Boolean, onUpdateDraft: DraftChange) {
    FieldLabel("Difficulty")
    Spacer(Modifier.height(10.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        QuestionDifficulty.entries.forEach { difficulty ->
            QuestionEditFilterChip(
                label = difficulty.value.replaceFirstChar { c -> c.uppercase() },
                selected = draft.difficulty == difficulty,
                onClick = { onUpdateDraft { it.copy(difficulty = difficulty) } }
            )
        }
    }

    Spacer(Modifier.height(20.dp))
    if (!draft.flashcard) {
        FieldLabel("Scoring")
        Spacer(Modifier.height(8.dp))
        Column(Modifier.fillMaxWidth().border(1.dp, BorderGray, RoundedCornerShape(17.dp)).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Points", Modifier.weight(1f), color = TextPrimary)
                PointsStepper("Points", draft.points, { value -> onUpdateDraft { it.copy(points = value) } }, editable)
            }
            HorizontalDivider(color = BorderGray)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Ungraded", color = TextPrimary, fontWeight = FontWeight.Medium, fontSize = 14.sp)
                    if (draft.type == QuestionType.FREE_TEXT) {
                        Text("Leave off to award points manually.", color = TextSecondary, fontSize = 12.sp)
                    }
                }
                Switch(draft.isUngraded, { checked -> onUpdateDraft { it.copy(isUngraded = checked) } }, enabled = editable)
            }
            HorizontalDivider(color = BorderGray)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Negative marking", Modifier.weight(1f), color = TextPrimary, fontWeight = FontWeight.Medium, fontSize = 14.sp)
                Switch(draft.negativePoints > 0, { checked ->
                    onUpdateDraft { it.copy(negativePoints = if (checked) it.points else 0.0) }
                }, enabled = editable)
            }
            if (draft.negativePoints > 0) {
                Text("Deduct on wrong answer", color = TextSecondary, fontSize = 12.sp)
                PointsStepper("Negative points", draft.negativePoints,
                    { value -> onUpdateDraft { it.copy(negativePoints = value) } }, editable)
            }
        }
    }
    Spacer(Modifier.height(12.dp))
    FieldLabel("Tags · Separate with commas")
    Spacer(Modifier.height(8.dp))
    var tagsText by rememberSaveable { mutableStateOf(draft.tags.joinToString(", ")) }
    OutlinedTextField(
        value = tagsText, enabled = editable,
        onValueChange = { text ->
            tagsText = text
            onUpdateDraft { it.copy(tags = text.split(",").map { tag -> tag.trim() }.filter { tag -> tag.isNotBlank() }) }
        },
        placeholder = { Text("e.g. algebra, geometry") },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    )

    Spacer(Modifier.height(20.dp))
    FieldLabel("Explanation (optional)")
    Spacer(Modifier.height(8.dp))
    OutlinedTextField(
        value = draft.explanation.orEmpty(), enabled = editable,
        onValueChange = { text -> onUpdateDraft { it.copy(explanation = text.ifBlank { null }) } },
        placeholder = { Text("Explain why this answer is correct...") },
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth(), minLines = 3
    )
}

/** +/- always moves by exactly 1 regardless of the current decimal value; the field in the middle
 *  can also be typed into directly, including decimals like "1.2". */
@Composable
private fun PointsStepper(
    label: String,
    value: Double,
    onValueChange: (Double) -> Unit,
    enabled: Boolean,
    minValue: Double = 0.25,
    maxValue: Double = 100.0
) {
    // Re-keyed on `value` (not on every keystroke) so the field only snaps back to the canonical
    // formatted value once a valid number actually lands — an in-progress string like "1." never
    // gets clobbered mid-type.
    var text by remember(value) { mutableStateOf(value.formatPoints()) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(
            onClick = { onValueChange((value - 1.0).coerceIn(minValue, maxValue)) },
            enabled = enabled, modifier = Modifier.size(44.dp)
        ) {
            Icon(Icons.Default.Remove, contentDescription = "Decrease $label", tint = BrandIndigo)
        }
        OutlinedTextField(
            value = text, enabled = enabled,
            onValueChange = { input ->
                text = input
                input.toDoubleOrNull()?.let { onValueChange(it.coerceIn(minValue, maxValue)) }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            textStyle = LocalTextStyle.current.copy(textAlign = TextAlign.Center),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.width(84.dp)
        )
        IconButton(
            onClick = { onValueChange((value + 1.0).coerceIn(minValue, maxValue)) },
            enabled = enabled, modifier = Modifier.size(44.dp)
        ) {
            Icon(Icons.Default.Add, contentDescription = "Increase $label", tint = BrandIndigo)
        }
    }
}

@Composable
private fun QuestionEditFilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) BrandIndigo else AppBackground)
            .border(1.dp, if (selected) BrandIndigo else BorderGray, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Text(label, color = if (selected) Color.White else TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}
