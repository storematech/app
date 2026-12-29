package com.quizmaker.android.ui.businesscard

import android.content.Intent
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.quizmaker.android.core.alert.AlertBus
import com.quizmaker.android.core.theme.*
import com.quizmaker.android.ui.common.*
import com.quizmaker.android.util.BusinessCardImageExporter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val BusinessCardTemplate.label get() = name.lowercase().replaceFirstChar { it.uppercase() }

@Composable
fun BusinessCardScreen(
    onNavigateBack: () -> Unit,
    viewModel: BusinessCardViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var exporting by remember { mutableStateOf(false) }
    val data = state.renderData
    val template = state.template
    val bitmap = if (state.isLoading) null else rememberCardImage(state, template, false)

    fun export(block: suspend () -> Unit) {
        if (exporting) return
        exporting = true
        scope.launch {
            try {
                block()
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                AlertBus.error("Couldn’t export your business card. Please try again.")
            } finally {
                exporting = false
            }
        }
    }

    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
        if (uri != null && bitmap != null) export {
            withContext(Dispatchers.IO) {
                checkNotNull(context.contentResolver.openOutputStream(uri)).use { stream ->
                    check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream))
                }
            }
            AlertBus.success("Business card saved")
        }
    }

    Scaffold(containerColor = AppBackground, topBar = { FeatureBar("Business card", onNavigateBack) },
        bottomBar = {
            Surface(color = SurfaceWhite, shadowElevation = 6.dp) {
                Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp, 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val action = Modifier.weight(1f).heightIn(min = 52.dp)
                    OutlinedButton(onClick = { save.launch("Business card.png") }, modifier = action,
                        enabled = bitmap != null && !exporting, shape = RoundedCornerShape(14.dp), contentPadding = PaddingValues(8.dp)) {
                        Icon(Icons.Default.Download, null, Modifier.size(19.dp))
                        Text(" Save PNG")
                    }
                    Button(onClick = {
                        export {
                            val intent = withContext(Dispatchers.IO) { viewModel.buildShareIntent(context) }
                            context.startActivity(Intent.createChooser(intent, "Share business card"))
                        }
                    }, modifier = action, enabled = bitmap != null && !exporting,
                        shape = RoundedCornerShape(14.dp), contentPadding = PaddingValues(8.dp)) {
                        Icon(Icons.Default.Share, null, Modifier.size(19.dp))
                        Text(" Share card")
                    }
                }
            }
        }
    ) { padding ->
        LoadingCrossfade(state.isLoading, Modifier.padding(padding)) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                if (exporting) LinearProgressIndicator(Modifier.fillMaxWidth())
                Column(Modifier.widthIn(max = 560.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(template.label, fontFamily = PoppinsFamily, fontWeight = FontWeight.Bold,
                                fontSize = 20.sp, color = TextPrimary)
                            Text("PNG  ·  1050 × 600 px", color = TextSecondary, fontSize = 13.sp)
                        }
                        TextButton(onNavigateBack) {
                            Icon(Icons.Default.Edit, null, Modifier.size(17.dp))
                            Text(" Edit profile")
                        }
                    }
                    val description = listOfNotNull(data.personName, data.businessName, data.tagline,
                        data.phone, data.email, data.website, data.address).filter { it.isNotBlank() }.joinToString(", ")
                    CardImage(bitmap, description, Modifier.fillMaxWidth().elevatedSurface(RoundedCornerShape(10.dp), 6.dp))
                    if (state.hasIncompleteDetails) {
                        Text("Add a phone number, email or website in your profile.", color = TextSecondary, fontSize = 14.sp)
                    }
                    FeatureSection("Choose a design")
                    Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        BusinessCardTemplate.entries.chunked(2).forEach { pair ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                pair.forEach { option ->
                                    val selected = option == template
                                    val shape = RoundedCornerShape(16.dp)
                                    Column(Modifier.weight(1f).clip(shape).background(SurfaceWhite)
                                        .border(if (selected) 2.dp else 1.dp,
                                            if (selected) MaterialTheme.colorScheme.primary else BorderGray, shape)
                                        .selectable(selected, enabled = !exporting, role = Role.RadioButton,
                                            onClick = { if (!selected) viewModel.onTemplateSelected(option) })
                                        .padding(9.dp)) {
                                        CardImage(rememberCardImage(state, option, true), null,
                                            Modifier.fillMaxWidth().clip(RoundedCornerShape(7.dp)))
                                        Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Text(option.label, Modifier.weight(1f), fontWeight = FontWeight.SemiBold,
                                                color = TextPrimary, fontSize = 14.sp)
                                            if (selected) Icon(Icons.Default.CheckCircle, null, Modifier.size(18.dp),
                                                tint = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun rememberCardImage(state: BusinessCardUiState, template: BusinessCardTemplate, small: Boolean): Bitmap? {
    val context = LocalContext.current
    return key(template, state.renderData, state.logoBitmap, state.accentColor, small) {
        val image by produceState<Bitmap?>(null) {
            value = withContext(Dispatchers.Default) {
                BusinessCardImageExporter.render(context, template, state.renderData, state.logoBitmap, state.accentColor,
                    scale = if (small) 1.5f else 300f / 72f)
            }
        }
        image
    }
}

@Composable
private fun CardImage(bitmap: Bitmap?, description: String?, modifier: Modifier) {
    Box(modifier.aspectRatio(BUSINESS_CARD_WIDTH / BUSINESS_CARD_HEIGHT), contentAlignment = Alignment.Center) {
        if (bitmap != null) Image(bitmap.asImageBitmap(), description, Modifier.fillMaxSize())
        else CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
    }
}
