package com.quizmaker.android.ui.certificate

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import com.quizmaker.android.R

internal val certificateLayouts = listOf(
    "traditional" to "Traditional", "modern" to "Modern", "simple" to "Simple",
    "corporate" to "Corporate", "academic" to "Academic", "distinction" to "Distinction",
    "horizon" to "Horizon", "editorial" to "Editorial", "achievement" to "Achievement"
)

private const val WEB_WIDTH = 794f
private const val WEB_HEIGHT = 560f
private const val NAVY = "#14233c"

private data class WebLayout(
    val left: Float, val top: Float, val right: Float, val bottom: Float, val headerGap: Float,
    val background: String = "#ffffff", val ink: String = NAVY,
    val accent: String = NAVY, val muted: String = "#435269", val rule: String = "#a6b6c8",
    val centered: Boolean = false, val centeredFooter: Boolean = false,
    val initial: Boolean = false, val sans: Boolean = false, val titleSize: Float = 40f, val nameSize: Float = 48f
)

private val webLayouts = mapOf(
    "traditional" to WebLayout(79f,42f,79f,44f,19f,"#fffaf0",accent="#785424",rule="#b4925a",centered=true,initial=true),
    "modern" to WebLayout(156f,40f,48f,34f,24f,accent="#1747bc",rule="#8bb0fb",sans=true,titleSize=34f,nameSize=39f),
    "simple" to WebLayout(76f,44f,76f,39f,28f,accent=NAVY,centered=true,centeredFooter=true,titleSize=38f,nameSize=47f),
    "corporate" to WebLayout(58f,16f,58f,39f,32f,accent=NAVY,rule="#819aba",initial=true,titleSize=40f,nameSize=43f),
    "academic" to WebLayout(72f,53f,72f,44f,22f,"#f7faf2","#17392b","#32604a",rule="#72907b",centered=true,centeredFooter=true,initial=true,titleSize=40f,nameSize=49f),
    "distinction" to WebLayout(77f,44f,77f,43f,22f,"#351b2a","#fff5e5","#e9c99a","#f0dfd8","#b88c5c",centered=true,initial=true,titleSize=39f,nameSize=47f),
    "horizon" to WebLayout(54f,40f,54f,36f,28f,"#f0faf9",accent="#12665e",rule="#64a29e",sans=true,titleSize=35f,nameSize=40f),
    "editorial" to WebLayout(45f,60f,116f,40f,30f,"#faf7fc","#382848","#60476f",rule="#bba8c8",titleSize=38f,nameSize=44f),
    "achievement" to WebLayout(55f,45f,55f,45f,27f,"#fffdf7",accent="#814317",rule="#bd8841",sans=true,titleSize=35f,nameSize=42f)
)

internal fun drawWebCertificate(
    id: String, context: Context, canvas: Canvas, width: Float, height: Float,
    data: CertificateRenderData, logo: Bitmap?, signature: Bitmap?
) {
    val template = id.takeIf { it in webLayouts } ?: "traditional"
    val layout = webLayouts.getValue(template)
    val state = canvas.save()
    canvas.scale(width / WEB_WIDTH, height / WEB_HEIGHT)
    canvas.clipRect(0f, 0f, WEB_WIDTH, WEB_HEIGHT)
    canvas.drawColor(Color.parseColor(layout.background))

    fun paint(color: String, stroke: Float = 0f) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = Color.parseColor(color)
        if (stroke > 0) { style = Paint.Style.STROKE; strokeWidth = stroke }
    }
    fun rect(left: Float, top: Float, right: Float, bottom: Float, color: String, line: Float = 0f) =
        canvas.drawRect(left, top, right, bottom, paint(color, line))
    fun border(inset: Float, color: String, line: Float = 1f) =
        rect(inset,inset,WEB_WIDTH-inset,WEB_HEIGHT-inset,color,line)
    val sans = ResourcesCompat.getFont(context,R.font.poppins_regular) ?: Typeface.SANS_SERIF
    val boldSans = ResourcesCompat.getFont(context,R.font.poppins_bold) ?: Typeface.DEFAULT_BOLD
    val serif = ResourcesCompat.getFont(context,R.font.eb_garamond) ?: Typeface.SERIF
    val body = if (layout.sans) sans else serif
    val heading = if (layout.sans) boldSans else Typeface.create(serif,Typeface.BOLD)
    fun text(value: String, x: Float, y: Float, box: Float, color: String, points: Float,
        type: Typeface = body, center: Boolean = false, right: Boolean = false, maxLines: Int = 8, line: Float = 1f): Float {
        if (value.isBlank()) return y
        val textPaint = TextPaint(paint(color)).apply { typeface = type; textSize = points }
        val textLayout = StaticLayout.Builder.obtain(value,0,value.length,textPaint,box.toInt().coerceAtLeast(1))
            .setIncludePad(false).setMaxLines(maxLines).setEllipsize(android.text.TextUtils.TruncateAt.END)
            .setAlignment(if (center) Layout.Alignment.ALIGN_CENTER else if (right) Layout.Alignment.ALIGN_OPPOSITE else Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(0f,line).build()
        val save = canvas.save()
        canvas.translate(x,y)
        textLayout.draw(canvas)
        canvas.restoreToCount(save)
        return y + textLayout.height
    }
    fun image(bitmap: Bitmap, x: Float, y: Float, maxWidth: Float, height: Float, centered: Boolean) {
        val ratio = minOf(maxWidth/bitmap.width, height/bitmap.height)
        val w = bitmap.width*ratio
        val h = bitmap.height*ratio
        val start = if (centered) x-w/2 else x
        canvas.drawBitmap(bitmap,null,RectF(start,y+(height-h)/2,start+w,y+(height+h)/2),Paint(Paint.FILTER_BITMAP_FLAG))
    }

    when (template) {
        "traditional" -> {
            border(18f,"#a57b37",2f); border(25f,"#cfb580")
            for (x in listOf(26f,742f)) for (y in listOf(26f,508f)) {
                val edgeX = if (x < WEB_WIDTH/2) x else x+26f
                val edgeY = if (y < WEB_HEIGHT/2) y else y+26f
                canvas.drawLine(x,edgeY,x+26f,edgeY,paint("#a57b37",3f))
                canvas.drawLine(edgeX,y,edgeX,y+26f,paint("#a57b37",3f))
            }
        }
        "simple" -> border(25f,"#d4dce6")
        "modern" -> {
            rect(0f,0f,108f,WEB_HEIGHT,"#1747bc")
            val save = canvas.save()
            canvas.clipRect(0f,0f,108f,WEB_HEIGHT)
            canvas.drawCircle(15f,103f,175f,paint("#77a6ff",1f))
            canvas.drawCircle(17f,105f,140f,paint("#77a6ff",1f))
            canvas.drawCircle(43f,399f,119f,paint("#2563eb"))
            rect(32f,410f,36f,520f,"#c0dbff")
            canvas.restoreToCount(save)
        }
        "corporate" -> {
            rect(0f,0f,WEB_WIDTH,93f,NAVY); rect(0f,93f,WEB_WIDTH,97f,"#78a3f2")
            rect(0f,553f,WEB_WIDTH,560f,NAVY)
        }
        "academic" -> {
            border(22f,"#72907b"); rect(22f,22f,29f,538f,"#72907b"); rect(765f,22f,772f,538f,"#72907b")
        }
        "distinction" -> { border(19f,"#b88c5c"); border(27f,"#805769") }
        "horizon" -> {
            canvas.drawCircle(727f,-6f,150f,paint("#bde4e0",42f))
            canvas.drawCircle(696f,-49f,122f,paint("#74c6bf"))
        }
        "editorial" -> rect(45f,40f,749f,45f,"#60476f")
        "achievement" -> {
            rect(660f,37f,748f,53f,"#e2af50"); rect(660f,37f,674f,53f,"#93511d"); rect(734f,37f,748f,53f,"#93511d")
            rect(0f,547f,WEB_WIDTH,560f,"#e2af50"); rect(0f,547f,WEB_WIDTH,551f,"#814317")
        }
    }

    val x = layout.left
    val box = WEB_WIDTH - x - layout.right
    val center = layout.centered
    val orgX = if (template == "corporate") 46f else x
    val orgWidth = if (template in listOf("horizon","achievement")) 470f else box
    val organizationInk = if (template == "corporate") "#e7efff" else layout.accent
    var y = layout.top
    if (logo != null) {
        image(logo, if (center) WEB_WIDTH/2 else orgX,y,120f,40f,center)
        y += 40f
        if (data.companyName.isNotBlank()) y += 10f
    } else if (layout.initial) {
        val badgeX = if (center) WEB_WIDTH / 2 else orgX + 22f
        canvas.drawCircle(badgeX,y+22f,21.5f,paint(organizationInk,1f))
        text(data.companyName.trim().firstOrNull()?.uppercase() ?: "?",badgeX-21f,y+6f,42f,organizationInk,25f,serif,true,maxLines=1)
        y += if (data.companyName.isEmpty()) 44f else 54f
    }
    y = text(data.companyName.uppercase(),orgX,y,orgWidth,organizationInk,if (data.companyName.length > 55) 8f else 10f,boldSans,center,maxLines=2)
    y = if (template == "corporate") maxOf(y + 38f,129f) else y + layout.headerGap
    when (template) {
        "simple" -> { rect(376f,y,418f,y+1,"#536274"); y+=21 }
        "modern" -> { rect(x,y,x+40,y+4,"#2563eb"); y+=18 }
        "editorial" -> {
            rect(703f,y,749f,520f,"#e9dfee"); rect(744f,y,749f,520f,"#60476f")
            rect(x+160,y-18,749f,y-17,"#d1bfdc")
        }
    }
    val titleScale = when { data.title.length > 85 -> .68f; data.title.length > 54 -> .82f; else -> 1f }
    y = text(data.title,x,y,box,layout.ink,layout.titleSize*titleScale,heading,center,maxLines=3,line=1.05f) + 18
    if (data.recipientName.isNotBlank()) {
        y = text("PRESENTED TO",x,y,box,layout.muted,10f,boldSans,center,maxLines=1) + 5
        val nameScale = when { data.recipientName.length > 54 -> .66f; data.recipientName.length > 34 -> .8f; else -> 1f }
        y = text(data.recipientName,x,y,box,layout.accent,layout.nameSize*nameScale,heading,center,maxLines=2,line=1.12f) + 13
    }
    val bodySize = when { data.bodyText.length > 420 -> 12f; data.bodyText.length > 235 -> 14f; else -> 16f }
    val bodyWidth = box.coerceAtMost(560f)
    y = text(data.bodyText,if (center) (WEB_WIDTH-bodyWidth)/2 else x,y,bodyWidth,layout.muted,bodySize,body,center,
        maxLines=((477f-y)/(bodySize*1.45)).toInt().coerceIn(1,12),line=1.5f)
    if (template == "traditional" && y+17 < 470) rect(364.5f,y+17,429.5f,y+18,"#9b712e")
    val footer = WEB_HEIGHT-layout.bottom
    val hasSigner = signature != null || data.signerName.isNotBlank() || data.signerRole.isNotBlank()
    val signerX = if (layout.centeredFooter && data.issueDateText.isNotBlank()) WEB_WIDTH/2-212 else if (layout.centeredFooter) WEB_WIDTH/2-100 else x
    val signerY = footer - (if (data.signerRole.isNotBlank()) 14 else 0) - (if (data.signerName.isNotBlank()) 17 else 0)
    if (hasSigner) {
        val align = layout.centeredFooter
        if (signature != null) image(signature, if (align) signerX+100 else signerX,signerY-43f,155f,36f,align)
        val ruleX = if (align) signerX+33 else signerX
        rect(ruleX,signerY-7,ruleX+134f,signerY-6,layout.rule)
        val roleTop = text(data.signerName,signerX,signerY,200f,layout.ink,14f,boldSans,align,maxLines=1)
        text(data.signerRole,signerX,roleTop,200f,layout.muted,12f,sans,align,maxLines=1)
    }
    if (data.issueDateText.isNotBlank()) {
        val onCenter = layout.centeredFooter
        val dateX = when { !onCenter -> WEB_WIDTH-layout.right-176; hasSigner -> WEB_WIDTH/2+12; else -> WEB_WIDTH/2-88 }
        text(data.issueDateLabel.ifBlank { "Date of issue" }.uppercase(),dateX,footer-32,176f,layout.muted,10f,boldSans,onCenter,!onCenter,maxLines=1)
        text(data.issueDateText,dateX,footer-17,176f,layout.ink,13f,boldSans,onCenter,!onCenter,maxLines=1)
    }
    canvas.restoreToCount(state)
}
