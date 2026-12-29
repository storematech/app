package com.quizmaker.android.ui.common

import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quizmaker.android.core.theme.BorderGray
import com.quizmaker.android.core.theme.BrandIndigo
import com.quizmaker.android.core.theme.BrandIndigoLight
import com.quizmaker.android.core.theme.PoppinsFamily
import com.quizmaker.android.core.theme.SurfaceWhite
import com.quizmaker.android.core.theme.TextPrimary
import com.quizmaker.android.core.theme.TextSecondary
import com.quizmaker.android.util.PdfBranding
import com.quizmaker.android.util.QrCodeGenerator
import com.quizmaker.android.util.QrFlyerPdfExporter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * "Share Quiz" bottom sheet: the full link plus its QR code, native share, a printable QR flyer
 * (PDF) export, and a link out to Master Paper (the PDF export screen — answer key / without
 * answers / offline exam paper). [onOpenMasterPaper] is null to hide that row entirely for callers
 * that don't have a Master Paper destination wired up. [getPdfBranding] supplies the account's
 * letterhead/report design for the printable QR PDF — defaults to no branding for callers that
 * haven't wired one up.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareQuizSheet(
    quizTitle: String,
    shareUrl: String,
    onDismiss: () -> Unit,
    onOpenMasterPaper: (() -> Unit)? = null,
    getPdfBranding: suspend () -> PdfBranding = { PdfBranding.NONE }
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    var printing by remember(shareUrl) { mutableStateOf(false) }
    var printError by remember(shareUrl) { mutableStateOf(false) }
    val qr by produceState<Result<Bitmap>?>(null, shareUrl) {
        value = withContext(Dispatchers.Default) { runCatching { QrCodeGenerator.generate(shareUrl) } }
    }

    // skipPartiallyExpanded: opens at full content height right away instead of a half-height
    // sheet the user has to drag up first just to reach the Share Link/Done buttons below the
    // fold. Unlike LearnerFormDialog, this sheet has no text fields — no keyboard-close-driven
    // anchor recalculation that could silently dismiss it — so swipe-down/tap-outside dismiss is
    // left at its default instead of being blocked down to the Done button only.
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = SurfaceWhite) {
        BlurBehindDialog()
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Share quiz", Modifier.weight(1f), fontFamily = PoppinsFamily, fontWeight = FontWeight.Bold,
                    fontSize = 20.sp, color = TextPrimary)
                IconButton(onDismiss, Modifier.background(BrandIndigoLight, RoundedCornerShape(14.dp))) {
                    Icon(Icons.Default.Close, "Close", tint = TextPrimary)
                }
            }
            Spacer(Modifier.height(12.dp))
            val qrBitmap = qr?.getOrNull()
            FeatureBackdrop {
                Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(quizTitle.ifBlank { "Untitled quiz" }, color = Color.White, textAlign = TextAlign.Center,
                        fontFamily = PoppinsFamily, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Spacer(Modifier.height(12.dp))
                    Box(Modifier.size(176.dp).background(Color.White, RoundedCornerShape(16.dp)).padding(6.dp),
                        contentAlignment = Alignment.Center) {
                        when {
                            qr == null -> CircularProgressIndicator(color = BrandIndigo)
                            qrBitmap == null -> Text("QR unavailable. Use the link below.", color = Color.DarkGray)
                            else -> Image(qrBitmap.asImageBitmap(), "QR code linking to this quiz",
                                Modifier.fillMaxSize(), filterQuality = FilterQuality.None)
                        }
                    }
                    Text("Scan to open the quiz", Modifier.padding(top = 10.dp), color = Color.White, fontSize = 13.sp)
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(shareUrl, Modifier.fillMaxWidth().background(BrandIndigoLight, RoundedCornerShape(12.dp)).padding(12.dp),
                color = TextPrimary, fontSize = 13.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                var copied by remember(shareUrl) { mutableStateOf(false) }
                OutlinedButton({
                    clipboardManager.setText(AnnotatedString(shareUrl))
                    copied = true
                }, Modifier.weight(1f).heightIn(min = 48.dp), shape = RoundedCornerShape(13.dp), contentPadding = PaddingValues(6.dp)) {
                    Icon(Icons.Default.ContentCopy, null, Modifier.size(17.dp))
                    Text(if (copied) " Copied" else " Copy link")
                }
                Button({
                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, "Take my quiz \"$quizTitle\": $shareUrl")
                    }
                    context.startActivity(Intent.createChooser(sendIntent, "Share quiz"))
                }, Modifier.weight(1f).heightIn(min = 48.dp), shape = RoundedCornerShape(13.dp), contentPadding = PaddingValues(6.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = BrandIndigo, contentColor = Color.White)) {
                    Icon(Icons.Default.Share, null, Modifier.size(17.dp))
                    Text(" Share link")
                }
            }
            Spacer(Modifier.height(12.dp))
            FeatureSection("Website embed")
            var embedCopied by remember(shareUrl, quizTitle) { mutableStateOf(false) }
            OutlinedButton(onClick = {
                val url = android.text.TextUtils.htmlEncode(shareUrl)
                val title = android.text.TextUtils.htmlEncode(quizTitle.ifBlank { "Quiz" })
                val html = """
                    <div data-yuno-quiz style="width:100%;max-width:100%">
                      <div data-yuno-loading role="status" style="padding:12px;background:#edf4ff;color:#17365f">Loading quiz…</div>
                      <iframe src="$url" width="100%" height="700" title="$title" allow="fullscreen" allowfullscreen style="display:block;border:0;border-radius:8px;max-width:100%;"></iframe>
                      <script src="https://yunolms.com/quiz-embed.js"></script>
                    </div>
                """.trimIndent()
                clipboardManager.setText(AnnotatedString(html))
                embedCopied = true
            }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Icon(Icons.Default.ContentCopy, null, Modifier.size(17.dp))
                Text(if (embedCopied) " iFrame code copied" else " Copy responsive iFrame")
            }
            Text("Paste the full code into your website’s Custom HTML block.", color = TextSecondary, fontSize = 13.sp)
            Spacer(Modifier.height(12.dp))
            FeatureSection("Print and export")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .border(1.dp, BorderGray, RoundedCornerShape(14.dp))
                    .clickable(enabled = qrBitmap != null && !printing) {
                        if (qrBitmap == null) return@clickable
                        scope.launch {
                            printing = true
                            printError = false
                            try {
                                val branding = getPdfBranding()
                                val intent = withContext(Dispatchers.IO) {
                                    QrFlyerPdfExporter.export(context, quizTitle, shareUrl, qrBitmap, branding)
                                }
                                context.startActivity(Intent.createChooser(intent, "Export"))
                            } catch (error: CancellationException) {
                                throw error
                            } catch (_: Exception) {
                                printError = true
                            } finally {
                                printing = false
                            }
                        }
                    }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FeatureIcon(Icons.Default.QrCode2)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(if (printing) "Preparing PDF…" else "Printable quiz QR (PDF)", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text("A print-ready flyer with the QR code and link", color = TextSecondary, fontSize = 13.sp)
                }
                Icon(Icons.Default.ChevronRight, contentDescription = null, tint = TextSecondary)
            }

            if (printError) Text("Couldn’t create the PDF. Try again.", color = androidx.compose.material3.MaterialTheme.colorScheme.error)
            if (onOpenMasterPaper != null) {
                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .border(1.dp, BorderGray, RoundedCornerShape(14.dp))
                        .clickable(onClick = onOpenMasterPaper)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FeatureIcon(Icons.Default.PictureAsPdf)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Master Paper (PDF)", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text("Answer key, blank paper, or offline exam version", color = TextSecondary, fontSize = 13.sp)
                    }
                    Icon(Icons.Default.ChevronRight, contentDescription = null, tint = TextSecondary)
                }
            }

            Spacer(Modifier.height(20.dp))

            OutlinedButton(onDismiss, Modifier.fillMaxWidth().heightIn(min = 50.dp), shape = RoundedCornerShape(15.dp)) {
                Text("Done", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
