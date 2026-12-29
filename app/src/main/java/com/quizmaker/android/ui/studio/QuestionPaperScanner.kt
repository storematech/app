package com.quizmaker.android.ui.studio

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.quizmaker.android.repository.QUESTION_SCAN_PAGE_LIMIT
import com.quizmaker.android.ui.common.BlurBehindDialog
import com.quizmaker.android.ui.common.playInteractionFeedback
import com.quizmaker.android.util.AiAttachmentUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun QuestionPaperScannerSheet(
    initialPages: List<Uri> = emptyList(),
    onDismiss: () -> Unit,
    onImport: (List<Uri>) -> Unit
) {
    val context = LocalContext.current
    val feedbackView = LocalView.current
    var pages by rememberSaveable { mutableStateOf(ArrayList(initialPages)) }
    var pending by rememberSaveable { mutableStateOf<Uri?>(null) }
    var message by rememberSaveable { mutableStateOf<String?>(null) }
    val canAdd = pages.size < QUESTION_SCAN_PAGE_LIMIT && pending == null
    val capture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        val uri = pending
        pending = null
        if (uri != null) {
            if (success) pages = ArrayList(pages + uri)
            else runCatching { context.contentResolver.delete(uri, null, null) }
        }
    }
    val gallery = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(QUESTION_SCAN_PAGE_LIMIT)
    ) { selected ->
        if (selected.isNotEmpty()) {
            val unique = selected.distinct().filterNot(pages::contains)
            val remaining = QUESTION_SCAN_PAGE_LIMIT - pages.size
            val accepted = unique.take(remaining)
            accepted.forEach { uri ->
                runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            }
            pages = ArrayList(pages + accepted)
            message = if (unique.size > remaining) "You can add up to $QUESTION_SCAN_PAGE_LIMIT pages." else null
        }
    }
    fun takePhoto() {
        message = null
        try {
            val uri = AiAttachmentUtils.createCaptureUri(context)
            pending = uri
            capture.launch(uri)
        } catch (_: ActivityNotFoundException) {
            pending = null
            message = "No camera app is available. You can choose photos instead."
        } catch (_: SecurityException) {
            pending = null
            message = "Allow camera access or choose photos instead."
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) takePhoto()
        else message = "Allow camera access or choose photos instead."
    }
    fun movePage(index: Int, offset: Int) {
        val target = index + offset
        if (target !in pages.indices) return
        pages = ArrayList(pages).apply { add(target, removeAt(index)) }
    }

    val colors = MaterialTheme.colorScheme
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
        containerColor = colors.surface,
        scrimColor = Color.Black.copy(alpha = 0.32f)
    ) {
        BlurBehindDialog(radius = 22.dp, blurEntireBackground = true)
        Column(
            Modifier.fillMaxWidth()
                .heightIn(max = (LocalConfiguration.current.screenHeightDp * 0.86f).dp)
                .padding(start = 20.dp, end = 20.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            LazyColumn(
                modifier = Modifier.weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ScannerIcon(Icons.Default.DocumentScanner, colors.primaryContainer, colors.onPrimaryContainer)
                        Text("Scan a question paper", Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
                        IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, "Close scanner") }
                    }
                }
                item {
                    Text("Add up to $QUESTION_SCAN_PAGE_LIMIT pages, then extract the questions with AI.",
                        color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                }
                item {
                    ScannerAction(
                        title = "Take photos",
                        detail = "Photograph each page in order",
                        icon = Icons.Default.CameraAlt,
                        emphasized = true,
                        enabled = canAdd,
                        onClick = {
                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                                takePhoto()
                            } else permission.launch(Manifest.permission.CAMERA)
                        }
                    )
                }
                item {
                    ScannerAction(
                        title = "Choose from gallery",
                        detail = "Select one or more photos",
                        icon = Icons.Default.PhotoLibrary,
                        emphasized = false,
                        enabled = canAdd,
                        onClick = { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                    )
                }
                message?.let { error -> item { Text(error, color = colors.error) } }
                if (pages.isNotEmpty()) {
                    item {
                        Text("${pages.size} of $QUESTION_SCAN_PAGE_LIMIT pages", style = MaterialTheme.typography.titleSmall)
                    }
                    itemsIndexed(pages, key = { _, uri -> uri.toString() }) { index, uri ->
                        val number = index + 1
                        ListItem(
                            headlineContent = { Text("Page $number") },
                            leadingContent = {
                                AsyncImage(
                                    uri, "Preview of page $number", Modifier.size(54.dp, 70.dp).clip(RoundedCornerShape(10.dp)),
                                    contentScale = ContentScale.Fit
                                )
                            },
                            trailingContent = {
                                Row {
                                    IconButton(onClick = { movePage(index, -1) }, enabled = index > 0) {
                                        Icon(Icons.Default.KeyboardArrowUp, "Move page $number up")
                                    }
                                    IconButton(onClick = { movePage(index, 1) }, enabled = index < pages.lastIndex) {
                                        Icon(Icons.Default.KeyboardArrowDown, "Move page $number down")
                                    }
                                    IconButton(onClick = {
                                        pages = ArrayList(pages).apply { removeAt(index) }
                                        message = null
                                    }) {
                                        Icon(Icons.Default.Close, "Remove page $number")
                                    }
                                }
                            }
                        )
                    }
                }
            }
            Button(
                onClick = {
                    feedbackView.playInteractionFeedback(confirmation = true)
                    onImport(pages.toList())
                },
                enabled = pages.isNotEmpty() && pending == null,
                modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp)
            ) {
                Text("Continue to AI Import")
            }
        }
    }
}

@Composable
private fun ScannerIcon(icon: ImageVector, background: Color, foreground: Color) {
    Surface(color = background, contentColor = foreground, shape = RoundedCornerShape(16.dp)) {
        Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(25.dp))
        }
    }
}

@Composable
private fun ScannerAction(
    title: String,
    detail: String,
    icon: ImageVector,
    emphasized: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val iconBackground = if (emphasized && enabled) colors.primary else colors.surface
    val iconForeground = if (emphasized && enabled) colors.onPrimary else colors.primary
    val textColor = if (enabled) colors.onSurface else colors.onSurface.copy(alpha = 0.5f)
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = if (emphasized && enabled) colors.primaryContainer else colors.surfaceVariant
    ) {
        Row(
            Modifier.heightIn(min = 84.dp).padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ScannerIcon(icon, iconBackground, iconForeground)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = textColor)
                Text(detail, style = MaterialTheme.typography.bodySmall, color = textColor)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = textColor)
        }
    }
}
