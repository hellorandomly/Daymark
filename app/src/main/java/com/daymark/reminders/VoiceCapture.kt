package com.daymark.reminders

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun VoiceCapture(onDismiss: () -> Unit, onUse: (String) -> Unit) {
    val context = LocalContext.current
    var permitted by remember { mutableStateOf(context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) }
    var transcript by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("Starting microphone…") }
    var listening by remember { mutableStateOf(false) }
    var processing by remember { mutableStateOf(false) }
    var level by remember { mutableFloatStateOf(0f) }
    var attempt by remember { mutableIntStateOf(0) }
    var service by remember { mutableStateOf<SpeechRecognizer?>(null) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        permitted = it
        if (!it) status = "Microphone access is off. You can still type your reminder."
    }
    LaunchedEffect(Unit) {
        if (!permitted) permission.launch(Manifest.permission.RECORD_AUDIO)
    }
    DisposableEffect(permitted, attempt) {
        var recognizer: SpeechRecognizer? = null
        if (permitted && SpeechRecognizer.isRecognitionAvailable(context)) {
            transcript = ""
            processing = true
            status = "Starting microphone…"
            runCatching {
                recognizer = SpeechRecognizer.createSpeechRecognizer(context)
                service = recognizer
                recognizer?.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        listening = true
                        processing = false
                        status = "Listening…"
                    }
                    override fun onBeginningOfSpeech() = Unit
                    override fun onRmsChanged(rmsdB: Float) { level = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f) }
                    override fun onBufferReceived(buffer: ByteArray?) = Unit
                    override fun onEndOfSpeech() { listening = false; processing = true; status = "Transcribing…" }
                    override fun onError(error: Int) {
                        listening = false
                        processing = false
                        status = if (transcript.isBlank()) "Couldn’t catch that. Try again or type your reminder." else "Review your transcript"
                    }
                    override fun onResults(results: Bundle?) {
                        onPartialResults(results)
                        listening = false
                        processing = false
                        status = if (transcript.isBlank()) "No speech detected" else "Review your transcript"
                    }
                    override fun onPartialResults(partialResults: Bundle?) {
                        partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()?.let { transcript = it }
                    }
                    override fun onEvent(eventType: Int, params: Bundle?) = Unit
                })
                recognizer?.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true))
            }.onFailure { processing = false; status = "Couldn’t start speech recognition." }
        } else if (permitted) {
            status = "Speech recognition is unavailable on this device."
        }
        onDispose { recognizer?.destroy(); service = null }
    }
    LaunchedEffect(processing, service) {
        if (processing && service != null) {
            delay(12_000)
            service?.cancel()
            processing = false
            status = "Speech recognition timed out. Try again."
        }
    }
    val phase by rememberInfiniteTransition(label = "Speech waveform").animateFloat(
        0f, 6.283f, infiniteRepeatable(tween(920, easing = LinearEasing)), label = "Wave"
    )
    val accent = MaterialTheme.colorScheme.primary
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Speak a reminder", style = MaterialTheme.typography.headlineSmall)
            Text(status, style = MaterialTheme.typography.bodyMedium)
            Canvas(Modifier.width(174.dp).height(52.dp)) {
                val step = size.width / 15f
                repeat(15) { index ->
                    val envelope = if (listening) .14f + (.24f + .45f * level) * (1f + sin(phase + index * .63f)) / 2f else .12f
                    val bar = size.height * envelope
                    drawRoundRect(accent, Offset(step * index + step * .27f, (size.height - bar) / 2),
                        Size(step * .46f, bar), CornerRadius(step * .23f))
                }
            }
            if (transcript.isNotBlank()) {
                OutlinedTextField(transcript, { transcript = it }, readOnly = listening || processing,
                    label = { Text("Transcript") }, modifier = Modifier.fillMaxWidth())
            }
            if (listening) Button(onClick = {
                service?.stopListening()
                listening = false
                processing = true
                status = "Transcribing…"
            }) { Text("Finish speaking") }
            else if (!processing) {
                Button(onClick = { onUse(transcript.trim()) }, enabled = transcript.isNotBlank()) { Text("Use transcript") }
                TextButton(onClick = { if (permitted) attempt++ else permission.launch(Manifest.permission.RECORD_AUDIO) }) {
                    Text(if (permitted) "Try again" else "Enable microphone")
                }
            }
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    }
}
