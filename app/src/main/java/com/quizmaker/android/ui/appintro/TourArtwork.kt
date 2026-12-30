package com.quizmaker.android.ui.appintro

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.PathParser
import androidx.core.graphics.withSave
import com.quizmaker.android.R
import kotlin.math.PI
import kotlin.math.sin

internal class Landscape(sky: Long, light: Long, land: Long, ink: Long) {
    val sky = Color(sky)
    val light = Color(light)
    val land = Color(land)
    val ink = Color(ink)
}

private fun path(data: String) = PathParser.createPathFromPathData(data).asComposePath()

@Composable
internal fun TourBackground(colors: Landscape) {
    val sky by animateColorAsState(colors.sky, tween(650), label = "Sky")
    val light by animateColorAsState(colors.light, tween(650), label = "Horizon")
    val land by animateColorAsState(colors.land, tween(650), label = "Hills")
    val ink by animateColorAsState(colors.ink, tween(650), label = "Forest")
    Canvas(Modifier.fillMaxSize().drawWithCache {
        val clouds = path("M0 207q20-10 42-8 25-29 54-6l58 14Z M400 153h-103l20-5q23-27 49-7l34 3Z")
        val ridge = path("M0 330l49 34 35-22 106 68 76-44 22 4 71-61 41 24v210H0Z")
        val middle = path("M0 372q51-14 109 18l115 40q50-12 86-42t90-39v166H0Z")
        val hill = path("M0 390q110 3 179 60 84-10 144-40l77-29v470H0Z")
        val forest = path("M0 429q70 3 157 44 85 31 243-55v432H0Z")
        val tree = path("M0 0l-7 1 4-8-3 1 4-8-2 1 4-13 4 13-2-1 4 8-3-1 4 8Z")
        onDrawBehind {
            drawRect(Brush.verticalGradient(listOf(sky, Color(0xFFE7EDFF), light), endY = size.height * .52f))
            withTransform({ scale(size.width / 400f, size.height / 850f, Offset.Zero) }) {
                drawPath(clouds, Color.White.copy(alpha = .55f))
                drawCircle(Color(0x55FFF8DD), 154f, Offset(200f, 343f))
                drawCircle(Color(0xAAFFF9DB), 130f, Offset(200f, 343f))
                drawPath(ridge, land.copy(alpha = .3f))
                drawPath(middle, land.copy(alpha = .68f))
                drawPath(hill, Brush.verticalGradient(listOf(land, ink), startY = 380f, endY = 540f))
                repeat(50) { i ->
                    val fraction = i / 49f
                    val factor = 1f + sin(i * 35f) * .47f
                    withTransform({
                        translate(fraction * 400f, 433f + sin(fraction * PI.toFloat()) * 57f - fraction * 8f)
                        scale(factor, factor, Offset.Zero)
                    }) { drawPath(tree, ink) }
                }
                drawPath(forest, ink)
            }
        }
    }) {}
}

@Composable
internal fun TourIllustration(index: Int, active: Boolean, modifier: Modifier) {
    val context = LocalContext.current
    val art = remember(context) { TourDrawing(ResourcesCompat.getFont(context, R.font.poppins_semibold)) }
    val reveal = remember { Animatable(0f) }
    LaunchedEffect(active) {
        if (active) reveal.animateTo(1f, tween(750)) else reveal.snapTo(0f)
    }
    val motion = if (active) rememberInfiniteTransition(label = "Tour").animateFloat(
        0f, 1f, infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "Float"
    ) else null
    Canvas(modifier) {
        val phase = motion?.value ?: 0f
        val factor = minOf(size.width / 400f, size.height / 338f) * (.93f + reveal.value * .07f)
        drawContext.canvas.nativeCanvas.withSave {
            translate(size.width / 2, size.height / 2)
            scale(factor, factor)
            translate(-200f, -165f - phase * 8)
            art.draw(this, index, phase, reveal.value)
        }
    }
}

// All four drawings share a 400 x 338 coordinate system. Only the canvas redraws during motion.
private class TourDrawing(font: Typeface?) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = font
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val white = android.graphics.Color.WHITE
    private val blue = 0xFF245BE5.toInt()
    private val navy = 0xFF15336C.toInt()
    private val pale = 0xFFB2C7EB.toInt()
    private val mint = 0xFF06B78E.toInt()
    private val gradient = LinearGradient(100f, 50f, 250f, 265f, 0xFF5A99FF.toInt(), blue, Shader.TileMode.CLAMP)
    private val frame = PathParser.createPathFromPathData("M115 36H89V62M89 264v26h26m168 0h26v-26M309 62V36h-26")
    private val sparkle = PathParser.createPathFromPathData("M0-16Q2-2 14 0Q2 2 0 16Q-2 2-14 0Q-2-2 0-16")
    private val ribbon = PathParser.createPathFromPathData("M244 92h29v58l-15-11-14 11Z")
    private val star = PathParser.createPathFromPathData("M0-11 3-4 11-3 5 2 7 10 0 6-7 10-5 2-11-3-3-4Z")

    private fun fill(color: Int): Paint = paint.apply {
        shader = null
        style = Paint.Style.FILL
        this.color = color
    }
    private fun stroke(color: Int, width: Float) = fill(color).apply {
        style = Paint.Style.STROKE
        strokeWidth = width
    }
    private fun Canvas.box(x: Int, y: Int, w: Int, h: Int, r: Int, color: Int) {
        fill(color)
        if (color == blue && h > 100) paint.shader = gradient
        drawRoundRect(x.toFloat(), y.toFloat(), (x+w).toFloat(), (y+h).toFloat(), r.toFloat(), r.toFloat(), paint)
    }
    private fun Canvas.label(x: Int, y: Int, text: String, size: Int, color: Int = navy) {
        fill(color).textSize = size.toFloat()
        drawText(text, x.toFloat(), y.toFloat(), paint)
    }
    private fun Canvas.check(x: Float, y: Float, progress: Float) = withSave {
        translate(x, y)
        scale(progress, progress)
        drawCircle(0f, 0f, 32f, fill(white))
        drawCircle(0f, 0f, 27f, fill(mint))
        drawLine(-12f, 0f, -4f, 8f, stroke(white, 6f))
        drawLine(-4f, 8f, 16f, -11f, paint)
    }

    fun draw(canvas: Canvas, index: Int, phase: Float, progress: Float) = with(canvas) {
        withSave { translate(55f, 106f); drawPath(sparkle, fill(white)) }
        withSave { translate(337f, 53f); drawPath(sparkle, fill(white)) }
        drawOval(84f, 260f, 319f, 302f, fill(0x19152C78))
        when (index) {
            0 -> scan(phase, progress)
            1 -> bank()
            2 -> printPaper(progress)
            3 -> classroom(progress)
        }
    }

    private fun Canvas.scan(phase: Float, progress: Float) {
        withSave {
            rotate(-7f, 200f, 165f)
            box(105, 53, 194, 236, 18, blue)
            box(102, 45, 194, 236, 18, white)
            label(126, 85, "Science quiz", 19)
            box(126, 100, 138, 7, 4, blue)
            box(126, 115, 91, 7, 4, pale)
            repeat(3) { i ->
                drawCircle(138f, 153f + 34*i, 9f, fill(if (i == 1) blue else pale))
                box(158, 149 + 34*i, 100 - i*13, 8, 4, pale)
            }
            drawPath(frame, stroke(blue, 6f))
        }
        val y = 100 + (136 * phase).toInt()
        box(61, y, 278, 15, 7, 0x663ADFFE)
        box(56, y+5, 288, 5, 3, 0xFF0BC3F4.toInt())
        box(59, y+6, 282, 2, 1, white)
        check(292f, 253f, progress)
    }

    private fun Canvas.bank() {
        repeat(3) { i ->
            withSave {
                rotate(-14f + 14f*i, 200f, 280f)
                box(92, 44+i*24, 207, 200, 18, when (i) {
                    0 -> 0xFF5836D1.toInt()
                    1 -> blue
                    else -> white
                })
                label(101, 63+i*24, when(i) { 0 -> "SSC"; 1 -> "UPSC"; else -> "CTET" },
                    12, if (i < 2) white else navy)
                if (i == 2) {
                    label(110, 160, "1 lakh+", 36, blue)
                    label(112, 183, "questions", 16)
                    box(110, 204, 132, 8, 4, pale)
                    box(110, 222, 100, 8, 4, pale)
                    drawPath(ribbon, fill(0xFFFF996A.toInt()))
                }
            }
        }
        drawLine(290f, 247f, 325f, 285f, stroke(navy, 17f))
        drawCircle(266f, 222f, 42f, fill(0xBBC5F5FF.toInt()))
        drawCircle(266f, 222f, 42f, stroke(blue, 11f))
        drawArc(243f, 200f, 289f, 246f, 190f, 75f, false, stroke(white, 6f))
    }

    private fun Canvas.printPaper(progress: Float) {
        box(116, 40, 168, 122, 10, white)
        label(137, 74, "Mock test", 19)
        box(136, 87, 114, 6, 3, pale)
        box(68, 111, 264, 128, 26, navy)
        box(68, 105, 264, 119, 26, blue)
        box(97, 170, 206, 31, 10, navy)
        drawCircle(299f, 135f, 6f, fill(0xFF7AFFA8.toInt()))
        withSave {
            clipRect(65, 184, 335, 319)
            translate(0f, -86f * (1f - progress))
            skew(-.15f, 0f)
            box(142, 180, 170, 115, 5, white)
            repeat(4) { i -> box(160, 201+i*21, 119-i*7, 7, 4, if (i == 0) blue else pale) }
        }
        check(275f, 262f, progress)
    }

    private fun Canvas.classroom(progress: Float) {
        box(83, 49, 234, 236, 23, blue)
        label(107, 85, "Class 10 · A", 20, white)
        box(100, 105, 200, 161, 14, white)
        repeat(3) { i ->
            val name = when (i) { 0 -> "Aarav"; 1 -> "Riya"; else -> "Sam" }
            val y = 139 + 47*i
            drawCircle(129f, y.toFloat(), 17f, fill(0xFFDDE9FF.toInt()))
            label(123, y+6, name.take(1), 15)
            label(158, y+5, name, 15)
            drawLine(260f, y.toFloat(), 265f, y+5f, stroke(mint, 4f))
            drawLine(265f, y+5f, 276f, y-7f, paint)
        }
        box(37, 249, 103, 51, 18, white)
        repeat(3) { i ->
            withSave { translate(60f + 28*i, 274f); drawPath(star, fill(0xFFF8A124.toInt())) }
        }
        check(305f, 74f, progress)
    }
}
