package com.quizmaker.android.ui.aiquiz

import com.quizmaker.android.ui.common.YunoAlertButton
import com.quizmaker.android.ui.common.YunoAlertDialog
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quizmaker.android.core.theme.*
import com.quizmaker.android.data.model.Question
import com.quizmaker.android.ui.common.MathText

@Composable
internal fun aiBackground() = Brush.verticalGradient(listOf(BrandIndigoLight, AppBackground, AppBackground))

@Composable
internal fun AiHeading(title: String, subtitle: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = TextPrimary, fontFamily = PoppinsFamily, fontWeight = FontWeight.Bold,
                fontSize = 23.sp, lineHeight = 28.sp, letterSpacing = (-.7).sp)
            Text(subtitle, color = TextSecondary, fontSize = 12.sp)
        }
        PaperPlane(Modifier.width(94.dp).height(78.dp))
    }
}

@Composable
internal fun PaperPlane(modifier: Modifier, onBlue: Boolean = false) {
    val arrival = remember { Animatable(0f) }
    LaunchedEffect(Unit) { arrival.animateTo(1f, tween(650)) }
    Canvas(modifier) {
        withTransform({ scale(size.width / 130, size.height / 90, Offset.Zero) }) {
            val trail = Path().apply {
                moveTo(5f, 70f)
                cubicTo(29f,47f,64f,77f,45f,77f)
                cubicTo(26f,77f,39f,43f,82f,43f)
            }
            drawPath(trail, if (onBlue) Color.White else Color(0xFF729BEF), alpha = arrival.value,
                style = Stroke(2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f))))
            drawCircle(Color(0xFFFFB53F), 5f, Offset(33f,25f))
            drawCircle(Color(0xFF6589EA), 3f, Offset(109f,65f))
            val remaining = 1 - arrival.value
            withTransform({ translate(-35 * remaining, 28 * remaining) }) {
                fun triangle(x: Float, y: Float, endX: Float, endY: Float, color: Color) {
                    drawPath(Path().apply {
                        moveTo(x, y); lineTo(114f, 10f); lineTo(endX, endY); close()
                    }, color, alpha = arrival.value)
                }
                triangle(51f,34f,68f,42f,Color(0xFF6DAAFF))
                triangle(68f,42f,67f,55f,Color.White)
                triangle(67f,55f,82f,52f,Color(0xFF1444BA))
                triangle(76f,46f,93f,64f, if (onBlue) Color(0xFFB4EDFF) else Color(0xFF2353DA))
            }
        }
    }
}

@Composable
internal fun AiModes(full: Boolean, onSwitch: () -> Unit) {
    Row(Modifier.fillMaxWidth().background(BrandIndigoLight, RoundedCornerShape(15.dp)).padding(4.dp)) {
        listOf("Quick", "Full Test").forEachIndexed { index, label ->
            val active = full == (index == 1)
            Row(Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                .background(if (active) SurfaceWhite else Color.Transparent)
                .clickable(enabled = !active, onClick = onSwitch).heightIn(min = 42.dp),
                horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                Text(label, color = if (active) MaterialTheme.colorScheme.primary else TextSecondary,
                    fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                if (index == 1) Text("PRO", Modifier.padding(start = 6.dp)
                    .background(Color(0xFFFFF0C9), RoundedCornerShape(5.dp)).padding(horizontal = 5.dp),
                    color = Color(0xFF825314), fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
internal fun AiCount(value: Int, range: IntRange, onChange: (Int) -> Unit, enabled: Boolean = true) {
    var editing by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { onChange(value - 1) }, enabled = enabled && value > range.first) {
            Icon(Icons.Default.Remove, "Decrease count", tint = if (enabled && value > range.first) BrandIndigo else BorderGray)
        }
        TextButton(onClick = { editing = true }, enabled = enabled, modifier = Modifier.widthIn(min = 44.dp)) {
            Text(value.toString(), fontWeight = FontWeight.Bold, color = TextPrimary)
        }
        IconButton(onClick = { onChange(value + 1) }, enabled = enabled && value < range.last) {
            Icon(Icons.Default.Add, "Increase count", tint = if (enabled && value < range.last) BrandIndigo else BorderGray)
        }
    }
    if (editing) {
        var input by remember { mutableStateOf(value.toString()) }
        val count = input.toIntOrNull()
        YunoAlertDialog(onDismissRequest = { editing = false }, title = { Text("Number of questions") },
            text = {
                OutlinedTextField(input, { if (it.all(Char::isDigit) && it.length <= 3) input = it },
                    label = { Text("${range.first} to ${range.last}") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            }, confirmButton = {
                YunoAlertButton(enabled = enabled && count != null && count in range, onClick = {
                    count?.let(onChange)
                    editing = false
                }) { Text("Apply") }
            }, dismissButton = { TextButton(onClick = { editing = false }) { Text("Cancel") } })
    }
}

@Composable
internal fun AiQuestion(question: Question, selected: Boolean, enabled: Boolean, figure: ByteArray? = null, toggle: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Row(Modifier.fillMaxWidth().clip(shape).background(SurfaceWhite)
        .border(1.dp, if (selected) BrandIndigo.copy(alpha = .55f) else BorderGray, shape)
        .toggleable(selected, enabled = enabled, role = Role.Checkbox, onValueChange = { toggle() })
        .padding(15.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Checkbox(checked = selected, onCheckedChange = null, enabled = enabled,
            colors = CheckboxDefaults.colors(checkedColor = BrandIndigo))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            MathText(question.text, color = TextPrimary, fontSize = 14.sp)
            if (figure != null) {
                coil.compose.AsyncImage(model = figure, contentDescription = "Question figure",
                    modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp))
            }
            val topic = question.tags.drop(1).joinToString(" · ")
            if (topic.isNotBlank()) Text(topic, color = TextSecondary, fontSize = 12.sp)
            val answers = question.options.filter { it.isCorrect }.map { it.text }
                .ifEmpty { listOfNotNull(question.correctAnswer) }
            answers.filter { it.isNotBlank() }.forEach { answer ->
                Box(Modifier.fillMaxWidth().background(Color(0xFFE8F8EF), RoundedCornerShape(9.dp)).padding(9.dp)) {
                    MathText("✓ $answer", color = Color(0xFF0A7356), fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
internal fun FullTestEntrance(onReady: () -> Unit) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(1050, easing = androidx.compose.animation.core.LinearEasing))
        onReady()
    }
    Box(Modifier.fillMaxSize().graphicsLayer {
        alpha = ((1f - progress.value) / .18f).coerceIn(0f, 1f)
    }.clickable(indication = null,
        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }) {},
        contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val reveal = (progress.value / .54f).coerceIn(0f, 1f)
            val radius = size.maxDimension * 1.45f * (1 - (1 - reveal) * (1 - reveal))
            val origin = Offset(size.width * .73f, size.height * .2f)
            drawCircle(Color(0xFFFFD989), radius, origin)
            drawCircle(Brush.verticalGradient(listOf(Color(0xFF276BF3), Color(0xFF102C88))),
                (radius - 14.dp.toPx()).coerceAtLeast(0f), origin)
        }
        Column(Modifier.graphicsLayer {
            val arrival = ((progress.value - .16f) / .38f).coerceIn(0f, 1f)
            alpha = arrival
            translationY = (1 - arrival) * 36.dp.toPx()
            scaleX = .88f + .12f * arrival
            scaleY = scaleX
        }, horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.AutoMirrored.Filled.Send, null,
                Modifier.size(62.dp).graphicsLayer {
                    rotationZ = -35f
                    val flight = ((progress.value - .68f) / .32f).coerceIn(0f, 1f)
                    translationX = flight * flight * 220.dp.toPx()
                    translationY = -flight * flight * 180.dp.toPx()
                }, tint = Color.White)
            Spacer(Modifier.height(14.dp))
            Text("Full Test", fontFamily = PoppinsFamily, fontWeight = FontWeight.Bold,
                color = Color.White, fontSize = 32.sp)
            Spacer(Modifier.height(8.dp))
            Text("PRO", Modifier.background(Color(0xFFFFDA86), RoundedCornerShape(8.dp))
                .padding(horizontal = 12.dp, vertical = 4.dp), color = Color(0xFF492D05),
                fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
        }
    }
}
