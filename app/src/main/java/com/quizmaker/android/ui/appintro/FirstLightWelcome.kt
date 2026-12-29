package com.quizmaker.android.ui.appintro

import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.PathParser
import com.quizmaker.android.R
import com.quizmaker.android.core.theme.BrandIndigo
import com.quizmaker.android.core.theme.PoppinsFamily
import kotlin.math.atan2

private fun Float.ease(start: Float, end: Float): Float {
    val fraction = ((this - start) / (end - start)).coerceIn(0f, 1f)
    return fraction * fraction * (3 - 2 * fraction)
}

@Composable
internal fun AppIntroWelcomeScreen(onContinue: () -> Unit) {
    val time = remember { Animatable(0f) }
    LaunchedEffect(Unit) { time.animateTo(5f, tween(5000, easing = LinearEasing)) }
    val book = ImageBitmap.imageResource(R.drawable.first_light_book)
    val welcome by remember { derivedStateOf { time.value >= 1.96f } }
    BoxWithConstraints(
        Modifier.fillMaxSize().firstLightScene(book) { time.value },
        contentAlignment = Alignment.TopCenter
    ) {
        val unit = minOf(maxWidth.value / 390, maxHeight.value / 710).coerceAtMost(1.3f)
        val ink = Color(0xFF142D61)
        Column(
            Modifier.padding(top = maxHeight * .19f).graphicsLayer {
                alpha = if (welcome) time.value.ease(2f, 2.8f) else 1f - time.value.ease(1.3f, 1.95f)
                translationY = (1 - alpha) * 18.dp.toPx() * if (welcome) 1 else -1
            },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(if (welcome) "Welcome to" else "Take a", color = ink,
                fontFamily = PoppinsFamily, fontWeight = FontWeight.Medium, fontSize = (21 * unit).sp)
            if (welcome) {
                Text(buildAnnotatedString {
                    append("Yuno")
                    withStyle(SpanStyle(color = BrandIndigo)) { append("LMS") }
                }, color = ink, fontFamily = PoppinsFamily, fontWeight = FontWeight.Bold,
                    fontSize = (56 * unit).sp, letterSpacing = (-3 * unit).sp,
                    maxLines = 1, softWrap = false)
            } else {
                Text("deep breath.", color = ink, fontSize = (39 * unit).sp,
                    fontFamily = FontFamily(Font(R.font.eb_garamond_italic)))
            }
        }
        Button(
            onClick = onContinue,
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding()
                .padding(bottom = maxHeight * .035f).widthIn(max = 380.dp)
                .fillMaxWidth(.78f).heightIn(min = 54.dp),
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF173F9B))
        ) {
            Text("Continue", fontFamily = PoppinsFamily, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
        }
    }
}

// All artwork and motion paths share the illustration's 390 x 844 coordinate system.
private fun Modifier.firstLightScene(book: ImageBitmap, seconds: () -> Float) = drawWithCache {
    val dawn = Brush.verticalGradient(0f to Color(0xFF738BDF), .46f to Color(0xFFDFDEFE),
        .68f to Color(0xFFFFDCC5), endY = 844f)
    val morning = Brush.verticalGradient(0f to Color(0xFFAACCFF), .35f to Color(0xFFE2F1FF),
        .57f to Color(0xFFFFF4DC), .69f to Color(0xFFFFCA95), endY = 844f)
    val sun = Brush.verticalGradient(listOf(Color(0xFFFFFDE5), Color(0xFFFFCE76)), 450f, 590f)
    fun path(data: String) = PathParser.createPathFromPathData(data)!!
    val clouds = path("M-40 334Q-10 302 21 320Q52 283 81 324Q105 318 119 334Z M302 128Q317 111 339 117Q365 78 401 109V128Z M-10 94Q18 76 42 89L86 94Z M315 394Q331 381 349 385Q365 359 405 375V394Z")
    val birds = path("M67 420q5 -1 8 4q3 -5 8 -4 M94 402q3 0 5 3q2 -3 5 -3 M321 458q4 0 6 3q2 -3 6 -3")
    val flight = PathMeasure(path("M195 661C181 578 89 592 106 505C121 426 241 438 210 483C186 512 122 435 278 357"), false)
    val plane = listOf(
        path("M-59 -13L8 0 -55 25 -39 4Z") to 0xFF2863ED.toInt(),
        path("M-39 4L-55 25 -32 12 8 0Z") to 0xFF103FBA.toInt(),
        path("M-39 4L8 0 -31 10 -24 37Z") to android.graphics.Color.WHITE,
        path("M-31 10L8 0 -24 37Z") to 0xFF9CC4FF.toInt()
    )
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val trail = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.7f
        strokeCap = Paint.Cap.ROUND
        color = 0xA62459BF.toInt()
        pathEffect = android.graphics.DashPathEffect(floatArrayOf(4f, 6f), 0f)
    }
    val segment = Path()
    val position = FloatArray(2)
    val tangent = FloatArray(2)
    onDrawBehind {
        val t = seconds()
        withTransform({ scale(size.width / 390, size.height / 844, Offset.Zero) }) {
            val bounds = androidx.compose.ui.geometry.Size(390f, 844f)
            drawRect(morning, size = bounds)
            drawRect(dawn, size = bounds, alpha = 1 - t.ease(.6f, 3.9f))
            val drift = t.ease(0f, 5f)
            val canvas = drawContext.canvas.nativeCanvas
            canvas.save()
            canvas.translate(18 * drift, 0f)
            paint.color = 0x90FFFFFF.toInt()
            canvas.drawPath(clouds, paint)
            canvas.restore()
            withTransform({ translate(0f, 76f * (1 - t.ease(.3f, 3.6f))) }) {
                val center = Offset(195f, 520f)
                drawCircle(Color(0x38FFF7C9), 132f, center)
                drawCircle(Color(0x5CFFEFB0), 99f, center)
                drawCircle(sun, 70f, center)
            }
            canvas.save()
            canvas.translate(-16 + 22 * drift, -8 * drift)
            canvas.drawPath(birds, trail)
            canvas.restore()
            drawImage(book, dstSize = IntSize(390, 844))
            val fraction = t.ease(.8f, 4.05f)
            val distance = flight.length * fraction
            segment.rewind()
            flight.getSegment(0f, distance, segment, true)
            canvas.drawPath(segment, trail)
            flight.getPosTan(distance, position, tangent)
            canvas.save()
            canvas.translate(position[0], position[1])
            canvas.rotate(Math.toDegrees(atan2(tangent[1], tangent[0]).toDouble()).toFloat())
            val scale = .35f + .65f * fraction
            canvas.scale(scale, scale)
            plane.forEach { (shape, color) ->
                paint.color = color
                paint.alpha = (255 * t.ease(.8f, 1.24f)).toInt()
                canvas.drawPath(shape, paint)
            }
            canvas.restore()
        }
    }
}
