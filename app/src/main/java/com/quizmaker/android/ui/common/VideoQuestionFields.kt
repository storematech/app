package com.quizmaker.android.ui.common

import android.annotation.SuppressLint
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.quizmaker.android.core.theme.TextPrimary
import com.quizmaker.android.core.theme.TextSecondary
import com.quizmaker.android.data.model.youtubeVideoId

@Composable
internal fun VideoQuestionFields(value: String?, enabled: Boolean, onChange: (String?) -> Unit) {
    var cached by remember { mutableStateOf(value.orEmpty()) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text("Video question", color = TextPrimary, fontWeight = FontWeight.SemiBold)
            Text("Show a YouTube video above the question.", color = TextSecondary, fontSize = 12.sp)
        }
        Switch(checked = value != null, enabled = enabled, onCheckedChange = { show ->
            if (!show) cached = value.orEmpty()
            onChange(if (show) cached else null)
        })
    }
    if (value != null) {
        val id = remember(value) { youtubeVideoId(value) }
        OutlinedTextField(value, onChange, enabled = enabled, modifier = Modifier.fillMaxWidth(),
            label = { Text("YouTube link") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            placeholder = { Text("https://www.youtube.com/watch?v=…") },
            isError = value.isNotEmpty() && id == null,
            supportingText = { Text(if (id == null) "Paste a valid HTTPS YouTube video link." else "Check that the video plays before sharing.") })
        if (id != null) {
            var preview by remember(id) { mutableStateOf(false) }
            TextButton(onClick = { preview = !preview }) { Text(if (preview) "Hide preview" else "Preview video") }
            if (preview) QuestionVideo(id)
        }
    }
    Spacer(Modifier.height(12.dp))
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun QuestionVideo(id: String) {
    if (youtubeVideoId("https://youtu.be/$id") != id) return
    key(id) {
        AndroidView(
            modifier = Modifier.fillMaxWidth().heightIn(min = 200.dp).aspectRatio(16f / 9f),
            factory = { context ->
                WebView(context).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.allowFileAccess = false
                    settings.allowContentAccess = false
                    settings.mediaPlaybackRequiresUserGesture = true
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                            request.isForMainFrame || request.url.scheme != "https"
                    }
                    val html = """<meta name="viewport" content="width=device-width,initial-scale=1">
                        <style>body{margin:0;background:black}iframe{border:0;width:100%;height:100%}</style>
                        <iframe title="Question video" referrerpolicy="strict-origin-when-cross-origin"
                        src="https://www.youtube-nocookie.com/embed/$id?playsinline=1&amp;fs=0&amp;rel=0"
                        allow="encrypted-media"></iframe>"""
                    loadDataWithBaseURL("https://${context.packageName}/", html, "text/html", "UTF-8", null)
                }
            },
            onRelease = { it.stopLoading(); it.destroy() }
        )
    }
}
