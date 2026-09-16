package com.quizmaker.android.ui.certificate

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint as AndroidPaint
import android.graphics.Path as AndroidPath
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.quizmaker.android.core.theme.BorderGray
import com.quizmaker.android.core.theme.PoppinsFamily
import com.quizmaker.android.core.theme.TextPrimary
import com.quizmaker.android.core.theme.TextSecondary
import com.quizmaker.android.ui.common.GradientButton
import kotlin.math.roundToInt

private const val SIGNATURE_CANVAS_WIDTH_DP = 300
private const val SIGNATURE_CANVAS_HEIGHT_DP = 150
private const val SIGNATURE_STROKE_WIDTH_DP = 4.5f

/**
 * Full-screen draw-your-signature pad — an alternative to [CertificateDesignerScreen]'s existing
 * "pick a photo" signature upload, for a teacher/business who'd rather just sign with a finger.
 *
 * Strokes are recorded as raw point lists rather than only drawn to the visible Compose [Canvas],
 * so on Save the exact same points can be replayed onto a real [android.graphics.Bitmap] with a
 * FULLY TRANSPARENT background (not white) — CertificateDrawing.kt composites the signature
 * straight onto whatever the chosen template's own background is (several are dark, e.g. the
 * charcoal/gold template), via plain `canvas.drawBitmap(...)` alpha compositing. A white-background
 * signature image would show as an ugly opaque box on any non-white template; a transparent one
 * only shows the ink.
 */
@Composable
fun SignaturePadDialog(
    onDismiss: () -> Unit,
    onSave: (Bitmap) -> Unit
) {
    val density = LocalDensity.current
    val strokes = remember { mutableStateListOf<List<Offset>>() }
    var currentStroke by remember { mutableStateOf<List<Offset>>(emptyList()) }
    val hasInk = strokes.isNotEmpty() || currentStroke.size > 1

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Color.White)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Draw your signature", fontFamily = PoppinsFamily, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = TextPrimary)
            Spacer(Modifier.height(4.dp))
            Text("Use your finger or a stylus", color = TextSecondary, fontSize = 12.5.sp)
            Spacer(Modifier.height(16.dp))

            Box(
                modifier = Modifier
                    .size(SIGNATURE_CANVAS_WIDTH_DP.dp, SIGNATURE_CANVAS_HEIGHT_DP.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFFF8F9FB))
                    .border(1.dp, BorderGray, RoundedCornerShape(14.dp))
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = { offset -> currentStroke = listOf(offset) },
                            onDrag = { change, _ -> currentStroke = currentStroke + change.position },
                            onDragEnd = {
                                if (currentStroke.size > 1) strokes.add(currentStroke)
                                currentStroke = emptyList()
                            }
                        )
                    }
            ) {
                if (!hasInk) {
                    Text(
                        "Sign here",
                        color = TextSecondary.copy(alpha = 0.5f),
                        fontSize = 14.sp,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
                Canvas(modifier = Modifier.fillMaxWidth().height(SIGNATURE_CANVAS_HEIGHT_DP.dp)) {
                    val strokeWidthPx = SIGNATURE_STROKE_WIDTH_DP.dp.toPx()
                    (strokes + listOf(currentStroke)).forEach { points ->
                        if (points.size < 2) return@forEach
                        val path = Path().apply {
                            moveTo(points.first().x, points.first().y)
                            for (i in 1 until points.size) lineTo(points[i].x, points[i].y)
                        }
                        drawPath(
                            path = path,
                            color = Color.Black,
                            style = Stroke(width = strokeWidthPx, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = { strokes.clear(); currentStroke = emptyList() },
                    enabled = hasInk,
                    modifier = Modifier.weight(1f)
                ) { Text("Clear") }
                TextButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("Cancel") }
            }
            Spacer(Modifier.height(10.dp))
            GradientButton(
                text = "Use This Signature",
                enabled = hasInk,
                onClick = {
                    val strokeWidthPx = with(density) { SIGNATURE_STROKE_WIDTH_DP.dp.toPx() }
                    val widthPx = with(density) { SIGNATURE_CANVAS_WIDTH_DP.dp.toPx() }.roundToInt()
                    val heightPx = with(density) { SIGNATURE_CANVAS_HEIGHT_DP.dp.toPx() }.roundToInt()
                    onSave(renderSignatureBitmap(strokes, widthPx, heightPx, strokeWidthPx))
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/** Replays the recorded strokes onto a real transparent-background Bitmap — the same point data
 *  the live Compose Canvas preview drew, just rendered through android.graphics this time so it
 *  can be compressed straight to PNG bytes for upload. [widthPx]/[heightPx]/[strokeWidthPx] all
 *  come from the SAME density-converted values as the on-screen canvas, so the recorded points
 *  (already in that canvas's local pixel space) line up exactly with no rescaling needed. */
private fun renderSignatureBitmap(strokes: List<List<Offset>>, widthPx: Int, heightPx: Int, strokeWidthPx: Float): Bitmap {
    val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bitmap)
    val paint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.BLACK
        style = AndroidPaint.Style.STROKE
        strokeWidth = strokeWidthPx
        strokeCap = AndroidPaint.Cap.ROUND
        strokeJoin = AndroidPaint.Join.ROUND
    }
    strokes.forEach { points ->
        if (points.size < 2) return@forEach
        val path = AndroidPath().apply {
            moveTo(points.first().x, points.first().y)
            for (i in 1 until points.size) lineTo(points[i].x, points[i].y)
        }
        canvas.drawPath(path, paint)
    }
    return bitmap
}

/**
 * Makes near-white/light-gray pixels in a photographed signature transparent, leaving the ink
 * strokes untouched — a signature picked from the gallery is almost always a photo of dark ink on
 * a white/cream paper background, and CertificateDrawing.kt composites the signature straight onto
 * whatever the chosen template's own background is via plain drawBitmap() alpha compositing. On any
 * non-white template (the dark/charcoal one, navy ones, etc.) that paper background shows through
 * as an ugly opaque box around the signature instead of just the ink. This is the upload-path
 * counterpart to [renderSignatureBitmap] already producing a transparent PNG for drawn signatures.
 *
 * Deliberately signature-only, never applied to logos — a logo can legitimately contain white as
 * part of its own design (lettering, negative space), and stripping that would break it. A
 * signature's ink is reliably the only non-light content in the photo, so the same "min(r,g,b)"
 * heuristic that's safe here would not be for an arbitrary logo.
 */
fun stripLightBackground(source: Bitmap): Bitmap {
    val width = source.width
    val height = source.height
    val pixels = IntArray(width * height)
    source.getPixels(pixels, 0, width, 0, 0, width, height)

    // Pixels at/below lowThreshold's "brightness" stay fully opaque (real ink); at/above
    // highThreshold they're fully transparent (paper); the range between fades smoothly so an
    // anti-aliased stroke edge doesn't end up with a jagged, hard-cut outline.
    val lowThreshold = 225
    val highThreshold = 250
    for (i in pixels.indices) {
        val p = pixels[i]
        val r = (p shr 16) and 0xFF
        val g = (p shr 8) and 0xFF
        val b = p and 0xFF
        val a = (p shr 24) and 0xFF
        val brightness = minOf(r, g, b)
        val newAlpha = when {
            brightness <= lowThreshold -> a
            brightness >= highThreshold -> 0
            else -> {
                val fade = 1f - (brightness - lowThreshold).toFloat() / (highThreshold - lowThreshold)
                (a * fade).toInt().coerceIn(0, 255)
            }
        }
        pixels[i] = (newAlpha shl 24) or (r shl 16) or (g shl 8) or b
    }

    val result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    result.setPixels(pixels, 0, width, 0, 0, width, height)
    return result
}
