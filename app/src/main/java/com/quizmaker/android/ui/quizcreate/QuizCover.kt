package com.quizmaker.android.ui.quizcreate

import android.content.ContentResolver
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.quizmaker.android.R
import com.quizmaker.android.core.theme.BrandIndigoLight

private val quizCovers = listOf(
    "Solar system" to R.drawable.quiz_cover_orbit,
    "Mountain peaks" to R.drawable.quiz_cover_peaks,
    "Geometry" to R.drawable.quiz_cover_geometry,
    "Science" to R.drawable.quiz_cover_lab,
    "Books" to R.drawable.quiz_cover_books
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun QuizCover(image: Any?, enabled: Boolean = true, onChange: ((Uri?) -> Unit)? = null) {
    if (image == null && onChange == null) return
    var choosing by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) onChange?.invoke(uri)
    }
    Box(
        Modifier.fillMaxWidth().aspectRatio(3f).clip(RoundedCornerShape(13.dp))
            .background(BrandIndigoLight)
            .then(if (onChange != null) Modifier.clickable(enabled = enabled) { choosing = true } else Modifier)
    ) {
        if (image != null) {
            AsyncImage(model = image, contentDescription = "Quiz cover", contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize())
        }
        if (onChange != null) {
            Row(
                Modifier.align(if (image == null) Alignment.Center else Alignment.BottomEnd)
                    .padding(8.dp).background(Color(0xD9152851), RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Default.Image, null, tint = Color.White, modifier = Modifier.size(17.dp))
                Text(if (image == null) "Add cover" else "Change cover", color = Color.White, fontSize = 13.sp)
            }
        }
    }
    Spacer(Modifier.height(14.dp))
    if (choosing && onChange != null) {
        ModalBottomSheet(onDismissRequest = { choosing = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)
                .navigationBarsPadding().padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Choose a cover", style = MaterialTheme.typography.titleLarge)
                OutlinedButton(onClick = {
                    choosing = false
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }, modifier = Modifier.fillMaxWidth()) { Text("Upload cover image") }
                quizCovers.forEach { (name, resource) ->
                    AsyncImage(
                        model = resource, contentDescription = name, contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().aspectRatio(3f).clip(RoundedCornerShape(12.dp))
                            .clickable(onClickLabel = "Use $name") {
                                // ContentResolver opens packaged images through the same upload path as photos.
                                onChange(Uri.Builder().scheme(ContentResolver.SCHEME_ANDROID_RESOURCE)
                                    .authority(context.packageName).appendPath(resource.toString()).build())
                                choosing = false
                            }
                    )
                }
                if (image != null) TextButton(onClick = { onChange(null); choosing = false },
                    modifier = Modifier.fillMaxWidth()) { Text("Remove cover") }
            }
        }
    }
}
