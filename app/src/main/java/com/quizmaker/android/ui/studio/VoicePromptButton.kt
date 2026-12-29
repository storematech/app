package com.quizmaker.android.ui.studio

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import com.quizmaker.android.repository.StudioApi
import com.quizmaker.android.repository.StudioFailure
import com.quizmaker.android.repository.studioJson
import com.quizmaker.android.repository.text
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject

@HiltViewModel
internal class VoicePromptViewModel @Inject constructor(private val api: StudioApi) : ViewModel() {
    suspend fun transcribe(wave: ByteArray): String {
        val response = api.request("/api/ai-studio/transcribe", wave, "audio/wav")
        return (studioJson.parseToJsonElement(response.decodeToString()) as JsonObject).text("transcript")
            .takeIf(String::isNotBlank) ?: throw StudioFailure("No speech was detected. Try recording again.")
    }
}

@Composable
internal fun VoicePromptButton(
    enabled: Boolean,
    onBusyChange: (Boolean) -> Unit,
    onTranscript: (String) -> Unit,
    onError: (String) -> Unit,
    model: VoicePromptViewModel = hiltViewModel(),
    onSendingChange: (Boolean) -> Unit = {},
    button: (@Composable (recording: Boolean, enabled: Boolean, onClick: () -> Unit) -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val latestTranscript by rememberUpdatedState(onTranscript)
    val stop = remember { AtomicBoolean(false) }
    var recording by remember { mutableStateOf(false) }
    var sending by remember { mutableStateOf(false) }
    fun record() {
        if (recording || sending) return
        stop.set(false)
        recording = true
        onBusyChange(true)
        scope.launch {
            try {
                val wave = recordPcmWave(stop)
                recording = false
                sending = true
                onSendingChange(true)
                latestTranscript(model.transcribe(wave))
            } catch (error: CancellationException) { throw error }
            catch (error: StudioFailure) { onError(error.message.orEmpty()) }
            catch (_: Exception) { onError("Couldn’t record or transcribe your voice. Try again.") }
            finally { recording = false; sending = false; onSendingChange(false); onBusyChange(false) }
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (it) record() else onError("Allow microphone access to record your prompt.")
    }
    val canClick = recording || (enabled && !sending)
    val onClick: () -> Unit = {
        when {
            recording -> stop.set(true)
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED -> record()
            else -> permission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }
    if (button != null) {
        button(recording, canClick, onClick)
    } else TextButton(enabled = canClick, onClick = onClick) {
        Icon(if (recording) Icons.Default.Stop else Icons.Default.Mic, contentDescription = null)
        Text(when { recording -> "Stop"; sending -> "Transcribing…"; else -> "Voice" })
    }
}

@SuppressLint("MissingPermission")
private suspend fun recordPcmWave(stop: AtomicBoolean): ByteArray = withContext(Dispatchers.IO) {
    val rate = 16_000
    val config = AudioFormat.CHANNEL_IN_MONO
    val encoding = AudioFormat.ENCODING_PCM_16BIT
    val minimum = AudioRecord.getMinBufferSize(rate, config, encoding)
    if (minimum <= 0) throw StudioFailure("This device couldn’t start the microphone.")
    val recorder = AudioRecord(MediaRecorder.AudioSource.MIC, rate, config, encoding, minimum.coerceAtLeast(4096))
    val pcm = ByteArrayOutputStream()
    try {
        if (recorder.state != AudioRecord.STATE_INITIALIZED) throw StudioFailure("Couldn’t start the microphone.")
        recorder.startRecording()
        val chunk = ByteArray(2048)
        val max = rate * 60 * 2
        while (!stop.get() && pcm.size() < max) {
            currentCoroutineContext().ensureActive()
            val count = recorder.read(chunk, 0, minOf(chunk.size, max - pcm.size()), AudioRecord.READ_BLOCKING)
            if (count < 0) throw StudioFailure("The microphone stopped responding.")
            pcm.write(chunk, 0, count)
        }
    } finally {
        if (recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) recorder.stop()
        recorder.release()
    }
    if (pcm.size() < rate / 4) throw StudioFailure("Record a little more audio and try again.")
    ByteBuffer.allocate(44 + pcm.size()).order(ByteOrder.LITTLE_ENDIAN).apply {
        put("RIFF".encodeToByteArray()); putInt(36 + pcm.size()); put("WAVEfmt ".encodeToByteArray())
        putInt(16); putShort(1); putShort(1); putInt(rate); putInt(rate * 2); putShort(2); putShort(16)
        put("data".encodeToByteArray()); putInt(pcm.size()); put(pcm.toByteArray())
    }.array()
}
