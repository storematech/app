package com.quizmaker.android.ui.studio

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import android.graphics.pdf.PdfDocument
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import coil.imageLoader
import coil.request.ImageRequest
import com.quizmaker.android.core.network.AppResult
import com.quizmaker.android.core.theme.BrandIndigoDark
import com.quizmaker.android.data.remote.dto.CertificateTemplateSummary
import com.quizmaker.android.repository.CertificateRepository
import com.quizmaker.android.repository.StudioApi
import com.quizmaker.android.repository.StudioFailure
import com.quizmaker.android.repository.fields
import com.quizmaker.android.repository.studioId
import com.quizmaker.android.repository.text
import com.quizmaker.android.repository.with
import com.quizmaker.android.ui.certificate.CERTIFICATE_HEIGHT
import com.quizmaker.android.ui.certificate.CERTIFICATE_WIDTH
import com.quizmaker.android.ui.certificate.CertificateRenderData
import com.quizmaker.android.ui.certificate.SignaturePadDialog
import com.quizmaker.android.ui.certificate.certificateLayouts
import com.quizmaker.android.ui.certificate.drawCertificate
import com.quizmaker.android.ui.common.*
import dagger.hilt.android.lifecycle.HiltViewModel
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject

private const val STARTER_CERTIFICATE_TITLE = "Certificate of Appreciation"
private const val STARTER_CERTIFICATE_TEXT = "In recognition of your contribution and commitment."
private const val STARTER_CERTIFICATE_ORGANIZATION = "Your Organization"
private const val STARTER_CERTIFICATE_DATE_LABEL = "Date of Issue"
private const val CERTIFICATE_SAMPLE_RECIPIENT = "Sample Recipient"
private const val CERTIFICATE_NAME_ERROR = "Please enter the template name"

private enum class CertificateEditorTab {
    Content, Layout, Branding
}

@HiltViewModel
internal class CertificateTemplatesViewModel @Inject constructor(
    val repo: CertificateRepository,
    private val api: StudioApi
) : ViewModel() {
    fun owner() = api.owner()
    suspend fun list(): List<CertificateTemplateSummary> = when (val result = repo.listTemplates(owner())) {
        is AppResult.Success -> result.data
        is AppResult.Error -> throw StudioFailure(result.message)
    }
    suspend fun artwork(bitmap: Bitmap, signature: Boolean): String {
        val bytes = withContext(Dispatchers.IO) {
            val scale = (800f / maxOf(bitmap.width, bitmap.height)).coerceAtMost(1f)
            val image = Bitmap.createScaledBitmap(bitmap,(bitmap.width*scale).toInt().coerceAtLeast(1),
                (bitmap.height*scale).toInt().coerceAtLeast(1),true)
            java.io.ByteArrayOutputStream().use { output ->
                image.compress(Bitmap.CompressFormat.PNG, 100, output)
                output.toByteArray()
            }.also { if (image !== bitmap) image.recycle() }
        }
        val result = if (signature) repo.uploadSignature(owner(), bytes, "image/png", "png") else repo.uploadLogo(owner(),bytes,"image/png","png")
        return when (result) { is AppResult.Success -> result.data; is AppResult.Error -> throw StudioFailure(result.message) }
    }
}

@Composable
internal fun CertificateTemplatesScreen(back: () -> Unit, model: CertificateTemplatesViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val task = rememberStudioTask()
    var list by remember { mutableStateOf<List<CertificateTemplateSummary>?>(null) }
    var deleting by remember { mutableStateOf<CertificateTemplateSummary?>(null) }
    var design by remember { mutableStateOf<JsonObject?>(null) }
    var recipient by remember { mutableStateOf(CERTIFICATE_SAMPLE_RECIPIENT) }
    var drawSignature by remember { mutableStateOf(false) }
    var previewFromList by remember { mutableStateOf(false) }
    var showPreview by remember { mutableStateOf(false) }
    var selectedAsset by remember { mutableStateOf("logo_url") }
    var page by remember { mutableStateOf(CertificateEditorTab.Content) }
    var nameError by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf("") }
    fun refresh() = task.run { list = model.list() }
    fun startDesign(layout: String) {
        design = fields(
            "id" to studioId(), "name" to "", "title" to STARTER_CERTIFICATE_TITLE,
            "body_text" to STARTER_CERTIFICATE_TEXT, "company_name" to STARTER_CERTIFICATE_ORGANIZATION,
            "signer_name" to "", "signer_role" to "", "issue_date_label" to STARTER_CERTIFICATE_DATE_LABEL,
            "template" to layout
        ).with("logo_url", JsonNull).with("signature_url", JsonNull)
        recipient = CERTIFICATE_SAMPLE_RECIPIENT
        page = CertificateEditorTab.Content
        nameError = false
        notice = ""
    }
    val goBack = { if (design != null) { design = null; refresh() } else back() }
    BackHandler(design != null, goBack)
    LaunchedEffect(Unit) { refresh() }
    val record = design
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null && record != null) task.run {
            val bitmap = withContext(Dispatchers.IO) {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it,null,bounds) }
                val options = BitmapFactory.Options().apply {
                    inSampleSize = 1
                    while (maxOf(bounds.outWidth,bounds.outHeight) / (inSampleSize * 2) > 800) inSampleSize *= 2
                }
                context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it,null,options) }
            } ?: throw StudioFailure("Couldn’t open this image.")
            try { design = record.with(selectedAsset,model.artwork(bitmap,selectedAsset == "signature_url")); notice = "" }
            finally { bitmap.recycle() }
        }
    }
    val layout = record?.text("template").orEmpty().takeIf { id -> certificateLayouts.any { it.first == id } } ?: "traditional"
    val logoUrl = record?.text("logo_url").orEmpty()
    val signatureUrl = record?.text("signature_url").orEmpty()
    var logo by remember(logoUrl) { mutableStateOf<Bitmap?>(null) }
    var signature by remember(signatureUrl) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(logoUrl) { if (logoUrl.isNotBlank()) logo = certificateBitmap(context,logoUrl) }
    LaunchedEffect(signatureUrl) { if (signatureUrl.isNotBlank()) signature = certificateBitmap(context,signatureUrl) }
    fun renderData(it: JsonObject, recipient: String) =
        CertificateRenderData(it.text("title"), it.text("body_text"), it.text("company_name"), it.text("signer_name"),
            it.text("signer_role"), recipient, it.text("issue_date_label"), DateFormat.getDateInstance(DateFormat.LONG, Locale.US).format(Date()))
    val copy = record?.let { renderData(it, recipient) }
    var downloadId by remember { mutableStateOf<String?>(null) }
    val export = rememberStudioExport("application/pdf", task) { output ->
        val source = record ?: model.repo.loadTemplate(model.owner(), requireNotNull(downloadId))
        val pdfLayout = source.text("template").takeIf { id -> certificateLayouts.any { it.first == id } } ?: "traditional"
        val content = copy ?: renderData(source, CERTIFICATE_SAMPLE_RECIPIENT)
        suspend fun artwork(key: String): Bitmap? {
            val url = source.text(key)
            if (url.isBlank()) return null
            return certificateBitmap(context, url) ?: throw StudioFailure("Couldn’t load certificate artwork.")
        }
        val pdfLogo = logo ?: artwork("logo_url")
        val pdfSignature = signature ?: artwork("signature_url")
        val pdf = PdfDocument()
        try {
            val sheet = pdf.startPage(PdfDocument.PageInfo.Builder(CERTIFICATE_WIDTH.toInt(),CERTIFICATE_HEIGHT.toInt(),1).create())
            drawCertificate(pdfLayout, context, sheet.canvas, CERTIFICATE_WIDTH, CERTIFICATE_HEIGHT, content, pdfLogo, pdfSignature)
            pdf.finishPage(sheet)
            pdf.writeTo(output)
        } finally { pdf.close() }
    }
    deleting?.let { item ->
        ConfirmStudioAction("Delete template?", "Remove “${item.name}” from your certificate designs?", "Delete",
            onDismiss = { deleting = null },
            onConfirm = {
                deleting = null
                task.run {
                    model.repo.deleteTemplate(model.owner(), item.id)
                    list = list.orEmpty() - item
                }
            })
    }
    StudioScreen(
        if (record == null) "Certificate templates" else "Design certificate", goBack, task,
        customBar = {
            FeatureBar(if (record == null) "Certificate design" else "Edit certificate", goBack) {
                if (record == null) IconButton(onClick = ::refresh, enabled = !task.busy) {
                    Icon(Icons.Default.Refresh, "Refresh templates")
                }
            }
        },
        footer = if (record != null) {
            { CertificateEditorTabs(page, enabled = !task.busy, onSelect = { page = it }) }
        } else null
    ) {
        if (record == null) {
            FeatureSummary("Design studio", "Personalize a certificate with your logo and signature.", Icons.Default.WorkspacePremium) {
                Button(enabled = !task.busy, onClick = { startDesign("traditional") },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = BrandIndigoDark),
                    shape = RoundedCornerShape(14.dp), contentPadding = PaddingValues(12.dp)) {
                    Icon(Icons.Default.Add, null, Modifier.size(18.dp))
                    Text(" New design")
                }
            }
            list?.let { templates ->
                if (templates.isNotEmpty()) FeatureSection("Saved designs (${templates.size})")
                templates.forEach { item ->
                    fun open(preview: Boolean) = task.run {
                        design = model.repo.loadTemplate(model.owner(), item.id)
                        page = CertificateEditorTab.Content
                        nameError = false
                        notice = ""
                        recipient = CERTIFICATE_SAMPLE_RECIPIENT
                        previewFromList = preview
                        showPreview = preview
                    }
                    StudioSavedCard(
                        title = item.name,
                        detail = "",
                        leading = { FeatureIcon(Icons.Default.WorkspacePremium) },
                        updatedAt = item.updatedAt.orEmpty(),
                        enabled = !task.busy,
                        actions = listOf(
                            StudioCardAction("Edit template", Icons.Default.Edit) { open(false) },
                            StudioCardAction("Preview design", Icons.Default.Visibility) { open(true) },
                            StudioCardAction("Download sample PDF", Icons.Default.Download) {
                                downloadId = item.id
                                export("${item.name}.pdf")
                            },
                            StudioCardAction("Delete template", Icons.Default.Delete, destructive = true) { deleting = item }
                        ),
                        onOpen = { open(false) }
                    )
                }
                CertificateLayoutCarousel(onUseLayout = { if (!task.busy) startDesign(it) })
            }
        } else if (copy != null) {
            StudioFormPanel {
                CertificateArt(layout,copy,logo,signature)
                if (notice.isNotEmpty()) Text(notice, color = MaterialTheme.colorScheme.primary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(enabled = !task.busy, onClick = {
                        if (record.text("name").isBlank()) {
                            page = CertificateEditorTab.Content
                            nameError = true
                        } else task.run {
                            design = model.repo.saveTemplate(model.owner(), record.with("template", layout))
                            notice = "Saved to YunoLMS"
                        }
                    }) { Text("Save template") }
                    OutlinedButton(enabled = !task.busy, onClick = { export(record.text("name").ifBlank { "Certificate" } + ".pdf") }) { Text("Download PDF") }
                }
                TextButton(onClick = { showPreview = true }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Visibility, null)
                    Text(" Preview design")
                }
            }
            if (showPreview) {
                CertificatePreviewDialog("Preview design", onDismiss = {
                    showPreview = false
                    if (previewFromList) {
                        previewFromList = false
                        design = null
                    }
                }) {
                    CertificateArt(layout, copy, logo, signature)
                }
            }
            fun field(key: String, value: String) { design = record.with(key,value); notice = "" }
            StudioFormPanel {
                FeatureSection(when (page) {
                    CertificateEditorTab.Content -> "Certificate details"
                    CertificateEditorTab.Layout -> "Choose a layout"
                    CertificateEditorTab.Branding -> "Organization and signature"
                })
                when (page) {
                    CertificateEditorTab.Content -> {
                        val nameFocus = remember { FocusRequester() }
                        LaunchedEffect(nameError) { if (nameError) nameFocus.requestFocus() }
                        OutlinedTextField(
                            value = record.text("name"),
                            onValueChange = {
                                field("name", it.take(100))
                                if (it.isNotBlank()) nameError = false
                            },
                            label = { Text("Template name") },
                            isError = nameError,
                            supportingText = if (nameError) { { Text(CERTIFICATE_NAME_ERROR) } } else null,
                            enabled = !task.busy,
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().focusRequester(nameFocus)
                        )
                        StudioField("Certificate title",copy.title,{ field("title",it.take(180)) },enabled = !task.busy)
                        StudioField("Certificate text",copy.bodyText,{ field("body_text",it.take(900)) },3,!task.busy)
                        StudioField("Preview recipient",recipient,{ recipient = it.take(100) })
                        StudioField("Date label",copy.issueDateLabel,{ field("issue_date_label",it.take(80)) },enabled = !task.busy)
                    }
                    CertificateEditorTab.Layout -> certificateLayouts.chunked(2).forEach { group ->
                        StudioActions {
                            group.forEach { (id, title) ->
                                Card(onClick = { field("template",id) }, enabled = !task.busy, modifier = Modifier.weight(1f),
                                    border = if (id == layout) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null) {
                                    Column(Modifier.padding(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        CertificateArt(id,copy,logo,signature)
                                        Text(title, color = if (id == layout) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                                    }
                                }
                            }
                        }
                    }
                    CertificateEditorTab.Branding -> {
                        StudioField("Organization",copy.companyName,{ field("company_name",it.take(100)) })
                        StudioField("Signer",copy.signerName,{ field("signer_name",it.take(100)) })
                        StudioField("Signer role",copy.signerRole,{ field("signer_role",it.take(100)) })
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(enabled = !task.busy, onClick = {
                                selectedAsset = "logo_url"; pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }) { Text("Upload logo") }
                            TextButton(enabled = logoUrl.isNotBlank() && !task.busy, onClick = { design = record.with("logo_url",JsonNull) }) { Text("Remove logo") }
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(enabled = !task.busy,onClick = {
                                selectedAsset = "signature_url"; pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }) { Text("Upload signature") }
                            TextButton(enabled = !task.busy,onClick = { drawSignature = true }) { Text("Draw signature") }
                        }
                        if (signatureUrl.isNotBlank()) TextButton(enabled = !task.busy,onClick = { design = record.with("signature_url",JsonNull) }) { Text("Remove signature") }
                    }
                }
            }
            if (drawSignature) SignaturePadDialog({ drawSignature = false }) { bitmap ->
                drawSignature = false
                task.run {
                    try { field("signature_url",model.artwork(bitmap,true)) } finally { bitmap.recycle() }
                }
            }
        }
    }
}

@Composable
private fun CertificateEditorTabs(page: CertificateEditorTab, enabled: Boolean, onSelect: (CertificateEditorTab) -> Unit) {
    Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        CertificateEditorTab.entries.forEach { tab ->
            val active = tab == page
            val shape = RoundedCornerShape(14.dp)
            val colors = MaterialTheme.colorScheme
            Surface(
                modifier = Modifier.weight(1f).clip(shape)
                    .selectable(selected = active, enabled = enabled, role = Role.Tab, onClick = { onSelect(tab) }),
                shape = shape,
                color = if (active) colors.primary else colors.surfaceVariant,
                contentColor = if (active) colors.onPrimary else colors.onSurfaceVariant
            ) {
                Column(
                    Modifier.heightIn(min = 54.dp).padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(when (tab) {
                        CertificateEditorTab.Content -> Icons.Default.Edit
                        CertificateEditorTab.Layout -> Icons.Default.ViewQuilt
                        CertificateEditorTab.Branding -> Icons.Default.Palette
                    }, contentDescription = null)
                    Text(tab.name, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
internal fun CertificateLayoutCarousel(onUseLayout: (String) -> Unit) {
    var openLayout by rememberSaveable { mutableStateOf<String?>(null) }
    val sample = remember {
        CertificateRenderData(
            title = STARTER_CERTIFICATE_TITLE,
            bodyText = STARTER_CERTIFICATE_TEXT,
            companyName = "Yuno Learning Academy",
            signerName = "Jordan Lee",
            signerRole = "Course Instructor",
            recipientName = "Alex Morgan",
            issueDateLabel = STARTER_CERTIFICATE_DATE_LABEL,
            issueDateText = "December 12, 2026"
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        StudioExamples(count = certificateLayouts.size, title = "Explore certificate designs", itemLabel = "design") { index ->
            val (id, name) = certificateLayouts[index]
            OutlinedCard(
                onClick = { openLayout = id },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp)
            ) {
                CertificateArt(id, sample, null, null)
                Text(name, modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
    val preview = certificateLayouts.firstOrNull { it.first == openLayout } ?: return
    CertificatePreviewDialog(preview.second, onDismiss = { openLayout = null }) {
        CertificateArt(preview.first, sample, null, null)
        Button(
            modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
            onClick = {
                openLayout = null
                onUseLayout(preview.first)
            }
        ) { Text("Use this design") }
    }
}

@Composable
private fun CertificatePreviewDialog(title: String, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(horizontal = 8.dp),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, "Close certificate preview") }
                }
                content()
            }
        }
    }
}

@Composable
private fun CertificateArt(layout: String, copy: CertificateRenderData, logo: Bitmap?, signature: Bitmap?) {
    val context = LocalContext.current
    Canvas(Modifier.fillMaxWidth().aspectRatio(CERTIFICATE_WIDTH/CERTIFICATE_HEIGHT)) {
        drawCertificate(layout,context,drawContext.canvas.nativeCanvas,size.width,size.height,copy,logo,signature)
    }
}

private suspend fun certificateBitmap(context: android.content.Context, url: String): Bitmap? {
    val result = context.imageLoader.execute(ImageRequest.Builder(context).data(url).allowHardware(false).build())
    return (result.drawable as? BitmapDrawable)?.bitmap
}
