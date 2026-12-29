package com.quizmaker.android.ui.businesscard

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import com.quizmaker.android.R

/** Standard business-card proportions (3.5in x 2in) at 72dpi — same point-based sizing convention
 *  as this app's other Canvas-drawn exports (see CertificateDrawing's CERTIFICATE_WIDTH/HEIGHT).
 *  Shared by the on-screen Compose live preview (scaled down) and BusinessCardImageExporter (scaled
 *  up to a print-quality bitmap) — both call [drawBusinessCard] with these same dimensions. */
const val BUSINESS_CARD_WIDTH = 252f
const val BUSINESS_CARD_HEIGHT = 144f

enum class BusinessCardTemplate { CLASSIC, MODERN, MINIMAL, BOLD, CORPORATE }

/** Every field but [personName]/[businessName] is optional — every template below skips a blank
 *  field entirely rather than rendering an empty line or a dangling separator. */
data class BusinessCardRenderData(
    val personName: String,
    val businessName: String,
    val tagline: String?,
    val phone: String?,
    val email: String?,
    val address: String?,
    val website: String?
)

// Lay out in a 1008 × 576 coordinate space so even small text has sub-point precision.
private const val W = 1008f
private const val H = 576f
private val ink = Color.rgb(15, 32, 59)
private val slate = Color.rgb(56, 73, 96)
private val gold = Color.rgb(153, 110, 48)
private val white = Color.WHITE
private fun mix(a: Int, b: Int, fraction: Float) = androidx.core.graphics.ColorUtils.blendARGB(a, b, fraction)

fun drawBusinessCard(
    template: BusinessCardTemplate,
    context: Context,
    canvas: Canvas,
    width: Float,
    height: Float,
    data: BusinessCardRenderData,
    logoBitmap: Bitmap?,
    accentColor: Int
) {
    val checkpoint = canvas.save()
    canvas.scale(width / W, height / H)
    canvas.clipRect(0f, 0f, W, H)
    CardArtwork(context, canvas, data, logoBitmap, accentColor).draw(template)
    canvas.restoreToCount(checkpoint)
}

private enum class Contact { PHONE, EMAIL, WEBSITE, ADDRESS }

private class CardArtwork(
    private val context: Context,
    private val canvas: Canvas,
    data: BusinessCardRenderData,
    private val logo: Bitmap?,
    private val accent: Int
) {
    private val regular by lazy { font(R.font.poppins_regular) }
    private val medium by lazy { font(R.font.poppins_medium) }
    private val bold by lazy { font(R.font.poppins_bold) }
    private val serif by lazy { font(R.font.eb_garamond) }
    private val italic by lazy { font(R.font.eb_garamond_italic) }
    private fun font(id: Int): Typeface = ResourcesCompat.getFont(context, id) ?: Typeface.DEFAULT
    private val company = data.businessName.trim()
    private val person = data.personName.trim()
    private val tagline = data.tagline.orEmpty().trim()
    private val brand = company.ifBlank { person }
    private val initials = brand.split(Regex("\\s+")).filter { it.isNotEmpty() }.take(2)
        .joinToString("") { it.substring(0, it.offsetByCodePoints(0, 1)) }.uppercase()
    private val contacts = listOf(Contact.PHONE to data.phone, Contact.EMAIL to data.email,
        Contact.WEBSITE to data.website, Contact.ADDRESS to data.address)
        .mapNotNull { (key, value) -> value?.trim()?.takeIf(String::isNotEmpty)?.let { key to it } }
    private val strong = mix(accent, ink, .32f)
    private fun fill(c: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = c }
    private fun stroke(c: Int, size: Float) = fill(c).apply {
        style = Paint.Style.STROKE
        strokeWidth = size
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    // Fit each field in its own box. Wrap long contact details before ellipsizing.
    private fun text(value: String, x: Float, y: Float, width: Float, height: Float, size: Float,
        face: Typeface, color: Int, centered: Boolean = false, lines: Int = 1) {
        if (value.isBlank()) return
        val content = value.replace('\n', ' ').trim()
        val paint = android.text.TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            typeface = face
            this.color = color
            textSize = size
        }
        val alignment = if (centered) android.text.Layout.Alignment.ALIGN_CENTER else android.text.Layout.Alignment.ALIGN_NORMAL
        fun layout() = android.text.StaticLayout.Builder.obtain(content, 0, content.length, paint, width.toInt())
            .setAlignment(alignment).setIncludePad(false).setMaxLines(lines)
            .setEllipsize(android.text.TextUtils.TruncateAt.END).build()
        var block = layout()
        while ((block.height > height || block.getEllipsisCount(block.lineCount - 1) > 0) && paint.textSize > 20f) {
            paint.textSize = (paint.textSize * .91f).coerceAtLeast(20f)
            block = layout()
        }
        val checkpoint = canvas.save()
        val scale = minOf(1f, height / block.height)
        canvas.translate(x, y + (height - block.height * scale) / 2)
        canvas.scale(1f, scale)
        block.draw(canvas)
        canvas.restoreToCount(checkpoint)
    }

    private fun mark(cx: Float, cy: Float, size: Float, color: Int, background: Int) {
        if (logo == null && initials.isBlank()) return
        val box = RectF(cx - size/2, cy - size/2, cx + size/2, cy + size/2)
        canvas.drawRoundRect(box, size * .22f, size * .22f, fill(if (logo == null) background else white))
        if (logo == null) {
            text(initials, box.left + size * .06f, box.top, size * .88f, size, size * .39f, bold, color, true)
        } else {
            val ratio = size * .84f / maxOf(logo.width, logo.height)
            val dx = logo.width * ratio / 2
            val dy = logo.height * ratio / 2
            canvas.drawBitmap(logo, null, RectF(cx-dx, cy-dy, cx+dx, cy+dy), Paint(Paint.FILTER_BITMAP_FLAG))
        }
    }

    private fun identity(x: Float, y: Float, width: Float, height: Float, light: Boolean = false,
        personal: Boolean = false, large: Boolean = false) {
        val primary = if (personal) person.ifBlank { company } else brand
        val second = if (company.isEmpty() || person.isEmpty()) "" else if (personal) company else person
        val subtitle = if (second.isBlank()) 0f else 46f
        val caption = if (tagline.isBlank()) 0f else 42f
        val first = minOf(height - subtitle - caption, if (large) 108f else 90f)
        val top = y + (height - first - subtitle - caption) / 2
        text(primary, x, top, width, first, if (large) 70f else 56f, bold, if (light) white else ink, lines = 2)
        text(second, x, top + first, width, subtitle, 33f, medium, if (light) white else strong)
        text(tagline, x, top + first + subtitle, width, caption, 26f, regular, if (light) Color.rgb(222,235,255) else slate)
    }

    private fun contactIcon(kind: Contact, x: Float, y: Float, color: Int) {
        val checkpoint = canvas.save()
        canvas.translate(x, y)
        val p = stroke(color, 2.4f)
        when (kind) {
            Contact.EMAIL -> {
                canvas.drawRoundRect(-14f,-10f,14f,10f,3f,3f,p)
                canvas.drawLine(-13f,-8f,0f,2f,p)
                canvas.drawLine(0f,2f,13f,-8f,p)
            }
            Contact.PHONE -> {
                canvas.drawRoundRect(-9f,-14f,9f,14f,3f,3f,p)
                canvas.drawLine(-2f,10f,2f,10f,p)
            }
            Contact.WEBSITE -> {
                canvas.drawCircle(0f,0f,13f,p)
                canvas.drawOval(-6f,-13f,6f,13f,p)
                canvas.drawLine(-13f,0f,13f,0f,p)
            }
            Contact.ADDRESS -> {
                canvas.drawPath(Path().apply {
                    moveTo(0f,15f)
                    cubicTo(-4f,10f,-11f,3f,-11f,-3f)
                    arcTo(RectF(-11f,-14f,11f,8f),180f,180f)
                    cubicTo(11f,3f,4f,10f,0f,15f)
                }, p)
                canvas.drawCircle(0f,-3f,4f,p)
            }
        }
        canvas.restoreToCount(checkpoint)
    }

    private fun details(x: Float, y: Float, width: Float, height: Float, light: Boolean = false) {
        if (contacts.isEmpty()) return
        val step = minOf(64f, height / contacts.size)
        val top = y + (height - step * contacts.size) / 2
        contacts.forEachIndexed { i, (kind, value) ->
            val cy = top + (i + .5f) * step
            contactIcon(kind, x + 16f, cy, if (light) white else strong)
            text(value, x + 53f, cy - step/2 + 1, width - 53f, step - 2, 28f, regular,
                if (light) white else slate, lines = 2)
        }
    }

    private fun rings(x: Float, y: Float, start: Float) {
        val line = stroke(Color.argb(52,255,255,255), 2.4f)
        repeat(9) { canvas.drawCircle(x, y, start + it * 17, line) }
    }

    fun draw(template: BusinessCardTemplate) {
        canvas.drawColor(white)
        when (template) {
            BusinessCardTemplate.CLASSIC -> {
                canvas.drawColor(Color.rgb(255,252,245))
                canvas.drawRect(22f,22f,W-22,H-22,stroke(gold,2f))
                canvas.drawRect(30f,30f,W-30,H-30,stroke(gold,1f))
                val center = W/2
                val offset = if (contacts.isEmpty()) 95f else 0f
                canvas.drawLine(305f,96f+offset,426f,96f+offset,stroke(gold,2f))
                canvas.drawLine(582f,96f+offset,703f,96f+offset,stroke(gold,2f))
                mark(center,96f+offset,94f,gold,Color.rgb(247,237,214))
                text(brand,62f,147f+offset,884f,88f,72f,serif,ink,true,2)
                val personLine = person.takeIf { company.isNotBlank() }.orEmpty()
                text(personLine,62f,235f+offset,884f,48f,39f,italic,gold,true)
                text(tagline,62f,283f+offset,884f,40f,25f,medium,slate,true)
                if (contacts.isNotEmpty()) {
                    canvas.drawLine(433f,340f,575f,340f,stroke(gold,2f))
                    val step = minOf(54f,184f/contacts.size)
                    contacts.forEachIndexed { i, pair ->
                        text(pair.second,64f,351f+(184f-step*contacts.size)/2+i*step,880f,step-2,27f,regular,ink,true,2)
                    }
                }
            }
            BusinessCardTemplate.MODERN -> {
                val saved = canvas.save()
                canvas.clipRect(0f,0f,270f,H)
                canvas.drawColor(strong)
                canvas.drawCircle(32f,525f,315f,fill(accent))
                rings(12f,535f,184f)
                rings(255f,-80f,112f)
                canvas.restoreToCount(saved)
                mark(135f,H/2,170f,strong,white)
                val top = if (contacts.isEmpty()) 172f else 30f
                identity(321f,top,640f,224f,personal = true)
                if (contacts.isNotEmpty()) {
                    canvas.drawRoundRect(321f,265f,420f,273f,4f,4f,fill(accent))
                    details(321f,296f,642f,250f)
                }
            }
            BusinessCardTemplate.MINIMAL -> {
                val top = if (contacts.isEmpty()) 172f else 45f
                mark(884f,top+86f,134f,strong,mix(white,accent,.10f))
                identity(58f,top,715f,203f,large = true)
                if (contacts.isNotEmpty()) {
                    canvas.drawLine(58f,277f,950f,277f,stroke(Color.rgb(214,221,232),2f))
                    canvas.drawLine(58f,277f,188f,277f,stroke(accent,5f))
                    details(58f,300f,892f,238f)
                }
            }
            BusinessCardTemplate.BOLD -> {
                canvas.drawRect(0f,0f,W,H,fill(ink).apply {
                    shader = android.graphics.LinearGradient(0f,H,W,0f,ink,strong,android.graphics.Shader.TileMode.CLAMP)
                })
                canvas.drawCircle(998f,15f,279f,fill(mix(strong,accent,.7f)))
                rings(990f,0f,196f)
                mark(865f,135f,146f,strong,white)
                val top = if (contacts.isEmpty()) 176f else 42f
                identity(57f,top,664f,200f,light = true,personal = true,large = true)
                if (contacts.isNotEmpty()) {
                    canvas.drawRoundRect(55f,264f,947f,268f,2f,2f,fill(Color.argb(80,255,255,255)))
                    details(57f,286f,890f,252f,light = true)
                }
            }
            BusinessCardTemplate.CORPORATE -> {
                val band = if (contacts.isEmpty()) H else 259f
                canvas.drawRect(0f,0f,W,band,fill(ink))
                canvas.drawPath(Path().apply {
                    moveTo(0f,0f); lineTo(288f,0f); lineTo(194f,band); lineTo(0f,band); close()
                },fill(accent))
                mark(116f,band/2,145f,strong,white)
                identity(314f,band/2-104,650f,208f,light = true)
                details(64f,284f,880f,254f)
            }
        }
    }
}
