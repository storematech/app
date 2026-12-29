package com.quizmaker.android.ui.studio

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatStrikethrough
import androidx.compose.material.icons.filled.FormatUnderlined
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.quizmaker.android.repository.flag
import com.quizmaker.android.repository.obj
import com.quizmaker.android.repository.text
import com.quizmaker.android.repository.with
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.math.roundToInt

private val fontChoices = listOf("Arial", "Calibri", "Georgia", "Times New Roman", "Trebuchet MS", "Verdana", "Courier New")
    .map { it to it }

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SlideElementPicker(fields: List<String>, selected: String?, enabled: Boolean, onSelect: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        fields.forEach { field ->
            FilterChip(selected = field == selected, onClick = { onSelect(field) },
                label = { Text(slideFieldLabel(field)) }, enabled = enabled)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SlideTextEditor(
    slide: JsonObject,
    item: SlideItem,
    theme: JsonObject,
    enabled: Boolean,
    onUpdate: ((JsonObject) -> JsonObject) -> Unit,
    onDone: () -> Unit
) {
    val field = item.field
    val value = slide.text(field)
    val style = slideRuns(slide, field).firstOrNull()?.style ?: obj()
    val size = (style.text("fontSize").toIntOrNull() ?: item.size).coerceIn(8, 96)
    val font = style.text("fontFamily").ifBlank { theme.text("font") }
    val bold = style.text("bold").ifBlank { item.bold.toString() } == "true"
    val italic = style.flag("italic")
    val underline = style.flag("underline")
    val strike = style.flag("strike")
    val canFormat = enabled && value.isNotEmpty()
    val limit = when (field) { "title" -> 100; "secondary" -> 300; else -> 480 }
    fun format(transform: (JsonObject) -> JsonObject) = onUpdate { formatSlideText(it, field, transform) }
    fun toggle(key: String, active: Boolean) = format { it.with(key, JsonPrimitive(true).takeUnless { active }) }

    OutlinedTextField(
        value = value,
        onValueChange = { next -> onUpdate { editSlideText(it, field, next.take(limit)) } },
        label = { Text(slideFieldLabel(field)) },
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
        minLines = if (field == "title") 1 else 2,
        maxLines = 5,
        shape = RoundedCornerShape(14.dp)
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected = bold, onClick = { format { it.with("bold", !bold) } }, enabled = canFormat,
            label = { Text("Bold") }, leadingIcon = { Icon(Icons.Default.FormatBold, null, Modifier.size(16.dp)) })
        FilterChip(selected = italic, onClick = { toggle("italic", italic) }, enabled = canFormat,
            label = { Text("Italic") }, leadingIcon = { Icon(Icons.Default.FormatItalic, null, Modifier.size(16.dp)) })
        FilterChip(selected = underline, onClick = { toggle("underline", underline) }, enabled = canFormat,
            label = { Text("Underline") }, leadingIcon = { Icon(Icons.Default.FormatUnderlined, null, Modifier.size(16.dp)) })
        FilterChip(selected = strike, onClick = { toggle("strike", strike) }, enabled = canFormat,
            label = { Text("Strikethrough") }, leadingIcon = { Icon(Icons.Default.FormatStrikethrough, null, Modifier.size(16.dp)) })
    }
    StudioSelect("Font", font, fontChoices, enabled = canFormat) { chosen -> format { it.with("fontFamily", chosen) } }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text("Font size", style = MaterialTheme.typography.titleSmall)
        Text("$size pt", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
    }
    Slider(
        value = size.toFloat(),
        onValueChange = { next ->
            val points = next.roundToInt()
            if (size != points) format { it.with("fontSize", points) }
        },
        valueRange = 8f..96f,
        enabled = canFormat,
        modifier = Modifier.semantics {
            contentDescription = "Font size"
            stateDescription = "$size points"
        }
    )
    Button(enabled = enabled, onClick = onDone,
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp).heightIn(min = 48.dp),
        shape = RoundedCornerShape(14.dp)) { Text("Done") }
}
