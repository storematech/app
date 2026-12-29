package com.quizmaker.android.ui.quizcreated

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.ui.platform.LocalContext
import com.quizmaker.android.ui.common.FeatureBackdrop
import com.quizmaker.android.ui.common.elevatedSurface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.quizmaker.android.core.alert.AlertBus
import com.quizmaker.android.core.theme.AppBackground
import com.quizmaker.android.core.theme.BorderGray
import com.quizmaker.android.core.theme.PoppinsFamily
import com.quizmaker.android.core.theme.TextPrimary
import com.quizmaker.android.core.theme.TextSecondary
import com.quizmaker.android.data.model.Quiz
import com.quizmaker.android.ui.common.ErrorBanner
import com.quizmaker.android.ui.common.LoadingCrossfade
import com.quizmaker.android.ui.common.SuccessCheckmark
import com.quizmaker.android.util.QrCodeGenerator
import kotlinx.coroutines.launch

@Composable
fun QuizCreatedScreen(
    onDashboard: () -> Unit,
    viewModel: QuizCreatedViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    BackHandler(onBack = onDashboard)

    Scaffold(containerColor = AppBackground) { padding ->
        LoadingCrossfade(isLoading = uiState.isLoading, modifier = Modifier.padding(padding)) {
            val quiz = uiState.quiz
            val error = uiState.errorMessage
            when {
                quiz != null -> QuizCreatedContent(quiz, onDashboard, viewModel::logShared)
                error != null -> Column(
                    modifier = Modifier.fillMaxSize().padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    ErrorBanner(message = error)
                    OutlinedButton(onClick = onDashboard) { Text("Dashboard") }
                }
            }
        }
    }
}

@Composable
private fun QuizCreatedContent(
    quiz: Quiz,
    onDashboard: () -> Unit,
    onShared: (String) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val quizUrl = quiz.shareUrl
    val context = LocalContext.current
    val title = quiz.title.ifBlank { "Untitled quiz" }
    var qr by remember(quizUrl) { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    LaunchedEffect(quizUrl) {
        qr = withContext(Dispatchers.Default) { QrCodeGenerator.generate(quizUrl).asImageBitmap() }
    }

    fun launch(intent: Intent, channel: String, failure: String) {
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            scope.launch { AlertBus.error(failure) }
            return
        } catch (_: SecurityException) {
            scope.launch { AlertBus.error(failure) }
            return
        }
        onShared(channel)
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(Modifier.widthIn(max = 480.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            FeatureBackdrop {
                Row(Modifier.fillMaxWidth().padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                    SuccessCheckmark(size = 54.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Quiz created!", fontFamily = PoppinsFamily, fontWeight = FontWeight.Bold,
                            fontSize = 23.sp, lineHeight = 30.sp, color = Color.White)
                        Text(title, Modifier.padding(top = 4.dp), fontSize = 15.sp, color = Color.White)
                    }
                }
            }

            Column(Modifier.fillMaxWidth().elevatedSurface(RoundedCornerShape(22.dp), elevation = 4.dp)
                .padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Scan to open the quiz", fontFamily = PoppinsFamily, color = TextPrimary,
                    fontWeight = FontWeight.SemiBold, fontSize = 17.sp, textAlign = TextAlign.Center)
                Spacer(Modifier.height(14.dp))
                Surface(Modifier.widthIn(max = 210.dp).fillMaxWidth().aspectRatio(1f),
                    shape = RoundedCornerShape(18.dp), color = Color.White, border = BorderStroke(1.dp, BorderGray)) {
                    val bitmap = qr
                    if (bitmap != null) {
                        Image(bitmap, "QR code linking to this quiz", Modifier.fillMaxSize().padding(6.dp),
                            filterQuality = FilterQuality.None)
                    } else {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            androidx.compose.material3.CircularProgressIndicator()
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                Surface(onClick = {
                    clipboard.setText(AnnotatedString(quizUrl))
                    onShared("copy")
                    scope.launch { AlertBus.success("Link copied") }
                }, shape = RoundedCornerShape(14.dp), color = AppBackground, border = BorderStroke(1.dp, BorderGray)) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(quizUrl, Modifier.weight(1f), fontSize = 13.sp, lineHeight = 18.sp, color = TextSecondary)
                        Spacer(Modifier.width(10.dp))
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.ContentCopy, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(19.dp))
                            Text("Copy link", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                val action = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                val shape = RoundedCornerShape(14.dp)
                Button(onClick = {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, title)
                        putExtra(Intent.EXTRA_TEXT, quizUrl)
                    }
                    launch(Intent.createChooser(send, "Share quiz"), "share", "Unable to share. Copy the quiz link instead.")
                }, modifier = action, shape = shape) {
                    Icon(Icons.Default.Share, null, Modifier.size(19.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Share quiz", fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = {
                    // A generic VIEW intent can resolve back to our verified /take-quiz app link.
                    val chrome = Intent(Intent.ACTION_VIEW, Uri.parse(quizUrl)).setPackage("com.android.chrome")
                    launch(chrome, "view", "Chrome couldn’t open the quiz. Copy the link and paste it into your browser.")
                }, modifier = action, shape = shape) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, null, Modifier.size(19.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("View Quiz", fontWeight = FontWeight.SemiBold)
                }
            }
            TextButton(onClick = onDashboard, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Icon(Icons.Default.Home, null, Modifier.size(19.dp))
                Spacer(Modifier.width(8.dp))
                Text("Back to dashboard")
            }
        }
    }
}
