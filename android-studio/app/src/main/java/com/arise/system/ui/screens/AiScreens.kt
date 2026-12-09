package com.arise.system.ui.screens

import android.Manifest
import android.content.Intent
import android.content.Context
import android.app.ActivityManager
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Build
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.media.MediaPlayer
import java.io.File
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import java.util.Locale
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.arise.system.KanjiWakeWordService
import com.arise.system.KanjiVoiceProfile
import com.arise.system.network.OwnerStatusResponse
import com.arise.system.network.VaultOverview
import com.arise.system.theme.AriseColors
import com.arise.system.theme.AriseShapes
import com.arise.system.ui.AriseDestination
import com.arise.system.ui.AriseViewModel
import com.arise.system.ui.AssistantMessage
import com.arise.system.ui.components.*

private suspend fun playKanjiAudioChunk(context: Context, audio: ByteArray, onPlayer: (MediaPlayer?) -> Unit) {
    suspendCancellableCoroutine<Unit> { continuation ->
        val audioFile = File(context.cacheDir, "kanji_chunk_${System.nanoTime()}.wav")
        val player = MediaPlayer()
        var finished = false
        fun finish() {
            if (finished) return
            finished = true
            onPlayer(null)
            runCatching { player.reset() }
            player.release()
            audioFile.delete()
            if (continuation.isActive) continuation.resume(Unit)
        }
        try {
            audioFile.writeBytes(audio)
            onPlayer(player)
            player.setDataSource(audioFile.absolutePath)
            player.setOnPreparedListener { mediaPlayer ->
                if (continuation.isActive) mediaPlayer.start() else finish()
            }
            player.setOnCompletionListener { finish() }
            player.setOnErrorListener { _, _, _ -> finish(); true }
            continuation.invokeOnCancellation { finish() }
            player.prepareAsync()
        } catch (_: Exception) {
            finish()
        }
    }
}

private fun splitKanjiSpeech(text: String, maxChars: Int = 220): List<String> {
    val sentences = text.trim().split(Regex("(?<=[.!?])\\s+")).filter { it.isNotBlank() }
    val chunks = mutableListOf<String>()
    for (sentence in sentences) {
        var remaining = sentence.trim()
        while (remaining.length > maxChars) {
            val cut = remaining.lastIndexOf(' ', maxChars).takeIf { it > maxChars / 2 } ?: maxChars
            chunks += remaining.substring(0, cut).trim()
            remaining = remaining.substring(cut).trim()
        }
        if (remaining.isNotBlank()) chunks += remaining
    }
    return chunks
}

@Composable
private fun KanjiVoiceControls(
    busy: Boolean,
    latestReply: String?,
    onRecognized: (String) -> Unit,
    onStopGlobalSpeech: () -> Unit,
    micTrigger: Int,
    vm: AriseViewModel
) {
    val context = LocalContext.current
    var listening by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Tap the microphone, then say “Hey Kanji” followed by your request.") }
    var speechRecognizer by remember { mutableStateOf<SpeechRecognizer?>(null) }
    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    var ttsReady by remember { mutableStateOf(false) }
    var geminiPlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var speechAllowed by remember { mutableStateOf(true) }
    var wakeMode by remember {
        mutableStateOf(
            (context.getSystemService(android.content.Context.ACTIVITY_SERVICE) as ActivityManager)
                .getRunningServices(Int.MAX_VALUE)
                .any { it.service.className == KanjiWakeWordService::class.java.name }
        )
    }

    val startWakeWordService = {
        if (listening) {
            speechRecognizer?.cancel()
            listening = false
        }
        ContextCompat.startForegroundService(context, Intent(context, KanjiWakeWordService::class.java))
        wakeMode = true
        status = "Hey Kanji mode is active. Use the ongoing notification to stop listening."
    }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startWakeWordService()
        else status = "Notification permission is needed so Android can clearly show when KANJI is listening."
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            status = "Microphone permission granted. Choose TALK TO KANJI or ENABLE HEY KANJI."
        } else {
            status = "Microphone permission was denied. You can still type to Kanji."
        }
    }

    DisposableEffect(context) {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context).also { recognizer ->
                recognizer.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) { status = "Listening for Kanji…" }
                    override fun onBeginningOfSpeech() { status = "Listening…" }
                    override fun onRmsChanged(rmsdB: Float) = Unit
                    override fun onBufferReceived(buffer: ByteArray?) = Unit
                    override fun onEndOfSpeech() { listening = false; status = "Processing voice command…" }
                    override fun onError(error: Int) {
                        listening = false
                        status = "Couldn't hear that clearly. Tap the microphone and try again."
                    }
                    override fun onResults(results: Bundle?) {
                        listening = false
                        val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull().orEmpty()
                        val command = spoken.replace(Regex("(?i)^\\s*(hey\\s+)?kanji[, ]*"), "").trim()
                        if (command.isNotBlank()) {
                            status = "Command received."
                            onRecognized(command)
                        } else {
                            status = "Say “Hey Kanji” and then your request."
                        }
                    }
                    override fun onPartialResults(partialResults: Bundle?) = Unit
                    override fun onEvent(eventType: Int, params: Bundle?) = Unit
                })
            }
        } else {
            status = "Speech recognition is unavailable on this device."
        }
        tts = TextToSpeech(context) { result ->
            ttsReady = result == TextToSpeech.SUCCESS
            if (result == TextToSpeech.SUCCESS) {
                tts?.let { KanjiVoiceProfile.apply(it) }
            }
        }
        onDispose {
            speechRecognizer?.destroy()
            speechRecognizer = null
            tts?.stop()
            tts?.shutdown()
            tts = null
            runCatching { geminiPlayer?.stop() }
            geminiPlayer?.release()
            geminiPlayer = null
        }
    }

    LaunchedEffect(latestReply, wakeMode) {
        if (!wakeMode && !latestReply.isNullOrBlank()) {
            runCatching { geminiPlayer?.stop() }
            geminiPlayer?.release()
            geminiPlayer = null
            speechAllowed = true

            // Ask Gemini TTS for a short first segment rather than the whole reply.
            // This reduces time-to-first-audio for long assistant responses.
            val chunks = splitKanjiSpeech(latestReply)
            var firstChunk = true
            for (chunk in chunks) {
                if (!speechAllowed) break
                val audio = vm.synthesizeKanjiSpeech(chunk)
                if (!speechAllowed) break
                if (audio != null && audio.isNotEmpty()) {
                    playKanjiAudioChunk(context, audio) { player -> geminiPlayer = player }
                } else if (firstChunk) {
                    tts?.speak(latestReply, TextToSpeech.QUEUE_FLUSH, null, "kanji_reply_fallback")
                    break
                }
                firstChunk = false
            }
        }
    }
    LaunchedEffect(micTrigger) {
        if (micTrigger > 0 && !busy && !wakeMode) {
            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
            if (!granted) permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            else if (speechRecognizer != null && !listening) {
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN")
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
                    putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to KANJI")
                }
                listening = true
                speechRecognizer?.startListening(intent)
            }
        }
    }

    HolographicPanel {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("KANJI VOICE LINK", color = AriseColors.IcyCyan, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Voice input · Spoken replies · English (India)", color = AriseColors.TextMuted, style = MaterialTheme.typography.bodySmall)
                }
                Button(
                    onClick = {
                        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                        if (!granted) permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        else if (listening) {
                            speechRecognizer?.stopListening()
                            listening = false
                            status = "Voice input stopped."
                        } else if (!busy && !wakeMode && speechRecognizer != null) {
                            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN")
                                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
                                putExtra(RecognizerIntent.EXTRA_PROMPT, "Say: Hey Kanji, followed by your request")
                            }
                            listening = true
                            speechRecognizer?.startListening(intent)
                        }
                    },
                    enabled = !busy && !wakeMode,
                    colors = ButtonDefaults.buttonColors(containerColor = if (listening) AriseColors.IcyCyan else AriseColors.ElectricBlue, contentColor = AriseColors.Background)
                ) {
                    Text(if (listening) "STOP" else "TALK TO KANJI")
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(
                    onClick = {
                        speechAllowed = false
                        tts?.stop()
                        runCatching { geminiPlayer?.stop() }
                        geminiPlayer?.release()
                        geminiPlayer = null
                        onStopGlobalSpeech()
                        status = "KANJI stopped speaking."
                    },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = AriseColors.IcyCyan)
                ) {
                    Text("STOP SPEAKING")
                }
                Button(
                    onClick = {
                        if (wakeMode) {
                            context.stopService(Intent(context, KanjiWakeWordService::class.java))
                            wakeMode = false
                            status = "Hey Kanji mode stopped. The microphone is off."
                        } else {
                            val micGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                            if (!micGranted) permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            else if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                startWakeWordService()
                            }
                        }
                    },
                    enabled = !busy,
                    colors = ButtonDefaults.buttonColors(containerColor = if (wakeMode) AriseColors.IcyCyan else AriseColors.SurfaceSolid, contentColor = if (wakeMode) AriseColors.Background else AriseColors.IcyCyan)
                ) {
                    Text(if (wakeMode) "STOP HEY KANJI" else "ENABLE HEY KANJI")
                }
                Text(if (wakeMode) "Listening mode on" else "Wake word off", color = AriseColors.TextMuted, style = MaterialTheme.typography.labelSmall)
            }
            Text(status, color = AriseColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
            Text("Wake-word mode uses a visible ongoing Android notification with a Stop action. Only phrases starting with “Hey Kanji” or “Kanji” are sent to ARISE. Tap-to-talk is paused while wake-word mode is on.", color = AriseColors.TextMuted, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AssistantScreen(
    messages: List<AssistantMessage>,
    vaultUnlocked: Boolean,
    aiBusy: Boolean,
    assistantError: String?,
    vm: AriseViewModel,
    onStopGlobalSpeech: () -> Unit
) {
    var shareContext by remember { mutableStateOf(true) }
    var input by remember { mutableStateOf("") }
    var micTrigger by remember { mutableIntStateOf(0) }
    val latestReply = messages.lastOrNull { it.role == "assistant" }?.content


    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("AI System Assistant", color = AriseColors.TextPrimary, style = MaterialTheme.typography.headlineMedium)
                Text("Analytical guidance across training & quests", color = AriseColors.TextMuted, style = MaterialTheme.typography.bodySmall)
            }
            AriseOutlinedButton(text = "AI Vault", onClick = { vm.navigateTo(AriseDestination.AiControl) })
        }

        if (!vaultUnlocked) {
            OwnerVaultPromptBanner(
                title = "Owner Vault Locked",
                message = "Unlock the AI Control Center with your Owner passcode and configure a Gemini, Claude, or OpenAI key.",
                onOpenControlCenter = { vm.navigateTo(AriseDestination.AiControl) }
            )
        }

        HolographicPanel {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { shareContext = !shareContext },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Share approved profile, training & quest snapshot for personalized analysis",
                    color = AriseColors.TextMuted,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = shareContext,
                    onCheckedChange = { shareContext = it },
                    colors = SwitchDefaults.colors(checkedThumbColor = AriseColors.Background, checkedTrackColor = AriseColors.ElectricBlue)
                )
            }
        }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                "Analyze my weekly progress",
                "Suggest a recovery session",
                "Help me organize today's quests"
            ).forEach { prompt ->
                Box(
                    modifier = Modifier
                        .clip(AriseShapes.SmallCut)
                        .background(AriseColors.SurfaceSolid)
                        .border(1.dp, AriseColors.BorderSubtle, AriseShapes.SmallCut)
                        .clickable(enabled = !aiBusy) { vm.sendAssistantMessage(prompt, shareContext) }
                        .padding(horizontal = 12.dp, vertical = 9.dp)
                ) {
                    Text(prompt, color = AriseColors.IcyCyan, style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        KanjiVoiceControls(
            busy = aiBusy,
            latestReply = latestReply,
            onRecognized = { command -> vm.sendAssistantMessage(command, shareContext) },
            onStopGlobalSpeech = onStopGlobalSpeech,
            micTrigger = micTrigger,
            vm = vm
        )

        HolographicPanel(elevated = true) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(modifier = Modifier.size(38.dp).clip(androidx.compose.foundation.shape.CircleShape).background(AriseColors.ElectricBlueDim), contentAlignment = Alignment.Center) {
                    Text("K", color = AriseColors.IcyCyan, fontWeight = FontWeight.Bold)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("KANJI", color = AriseColors.TextPrimary, fontWeight = FontWeight.Bold)
                    Text(if (aiBusy) "typing…" else "AI assistant", color = AriseColors.TextMuted, style = MaterialTheme.typography.labelSmall)
                }
                Text("●", color = AriseColors.IcyCyan, style = MaterialTheme.typography.labelSmall)
            }
            HorizontalDivider(color = AriseColors.BorderSubtle)
            Column(modifier = Modifier.fillMaxWidth().heightIn(min = 220.dp, max = 460.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                messages.forEach { msg ->
                    val isUser = msg.role == "user"
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start) {
                        Column(
                            modifier = Modifier.widthIn(max = 300.dp)
                                .clip(androidx.compose.foundation.shape.RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = if (isUser) 18.dp else 4.dp, bottomEnd = if (isUser) 4.dp else 18.dp))
                                .background(if (isUser) AriseColors.ElectricBlueDim else AriseColors.SurfaceSolid)
                                .padding(horizontal = 13.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(msg.content, color = AriseColors.TextPrimary, style = MaterialTheme.typography.bodyMedium)
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                if (!msg.meta.isNullOrBlank()) Text(msg.meta, color = AriseColors.TextMuted, style = MaterialTheme.typography.labelSmall)
                                Text(if (isUser) "  ✓✓" else "  KANJI", color = AriseColors.TextMuted, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
                if (aiBusy) Text("KANJI is typing…", color = AriseColors.IcyCyan, style = MaterialTheme.typography.labelSmall)
            }
        }

        if (!assistantError.isNullOrBlank()) {
            AriseStatusBanner(assistantError, isError = true)
        }

        Row(modifier = Modifier.fillMaxWidth().clip(androidx.compose.foundation.shape.RoundedCornerShape(28.dp))
            .background(AriseColors.SurfaceSolid).border(1.dp, AriseColors.BorderSubtle, androidx.compose.foundation.shape.RoundedCornerShape(28.dp))
            .padding(horizontal = 7.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(value = input, onValueChange = { input = it }, placeholder = { Text("Message KANJI…") },
                singleLine = true, colors = ariseTextFieldColors(), modifier = Modifier.weight(1f),
                shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp))
            IconButton(onClick = { micTrigger++ }, enabled = !aiBusy, modifier = Modifier.size(44.dp)) {
                Icon(Icons.Default.Mic, contentDescription = "Speak message", tint = AriseColors.IcyCyan)
            }
            IconButton(onClick = { val text = input; input = ""; vm.sendAssistantMessage(text, shareContext) },
                enabled = !aiBusy && input.isNotBlank(), modifier = Modifier.size(44.dp)) {
                Icon(Icons.Default.Send, contentDescription = "Send message", tint = AriseColors.IcyCyan)
            }
        }
    }
}

private data class ProviderUiInfo(val name: String, val placeholder: String, val description: String, val keyRequired: Boolean = true)

private val PROVIDER_LABELS = mapOf(
    "gemini" to ProviderUiInfo("Google Gemini", "AIza...", "Google AI Studio · Gemini models"),
    "anthropic" to ProviderUiInfo("Anthropic Claude", "sk-ant-...", "Claude models · Anthropic API"),
    "openai" to ProviderUiInfo("OpenAI", "sk-...", "GPT models · OpenAI API"),
    "openrouter" to ProviderUiInfo("OpenRouter", "sk-or-...", "Multi-provider model gateway"),
    "kilo" to ProviderUiInfo("Kilo Gateway", "API key...", "Kilo AI model gateway"),
    "ovh" to ProviderUiInfo("OVHcloud AI", "API key...", "OVH AI Endpoints"),
    "aihorde" to ProviderUiInfo("AI Horde", "No key required", "Community-hosted models · shared queue", keyRequired = false),
    "groq" to ProviderUiInfo("Groq", "gsk_...", "Fast inference · Groq API"),
    "sambanova" to ProviderUiInfo("SambaNova Cloud", "API key...", "SambaCloud inference API"),
    "zai" to ProviderUiInfo("Z.ai · GLM", "API key...", "GLM models · Z.ai API"),
    "vercel" to ProviderUiInfo("Vercel AI Gateway", "API key...", "Multi-provider model gateway · Vercel")
)

@Composable
fun AiControlCenterScreen(
    apiBaseUrl: String,
    ownerStatus: OwnerStatusResponse?,
    vaultUnlocked: Boolean,
    vaultOverview: VaultOverview?,
    aiBusy: Boolean,
    vaultMessage: String?,
    vaultError: String?,
    vm: AriseViewModel
) {
    var passcode by remember { mutableStateOf("") }
    var serverUrlInput by remember(apiBaseUrl) { mutableStateOf(apiBaseUrl) }
    var providerKeys by remember { mutableStateOf(emptyMap<String, String>()) }

    LaunchedEffect(vaultUnlocked) {
        vm.refreshOwnerStatus()
        if (vaultUnlocked) {
            vm.refreshVaultProviders()
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("AI Control Center", color = AriseColors.TextPrimary, style = MaterialTheme.typography.headlineMedium)
                Text("AES-256-GCM server vault & live model discovery", color = AriseColors.TextMuted, style = MaterialTheme.typography.bodySmall)
            }
            if (vaultUnlocked) {
                AriseOutlinedButton(text = "Lock Vault", onClick = { vm.logoutOwner() })
            }
        }

        HolographicPanel {
            AriseSectionHeader("HTTPS Server Endpoint")
            Text(
                text = "API keys never ship in the APK. Connect via HTTPS to your deployed ARISE Node backend.",
                color = AriseColors.TextMuted,
                style = MaterialTheme.typography.bodySmall
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = serverUrlInput,
                    onValueChange = { serverUrlInput = it },
                    placeholder = { Text("https://your-arise-server.com") },
                    singleLine = true,
                    colors = ariseTextFieldColors(),
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = { vm.updateBackendUrl(serverUrlInput) },
                    shape = AriseShapes.SmallCut,
                    colors = ButtonDefaults.buttonColors(containerColor = AriseColors.ElectricBlueDim, contentColor = AriseColors.IcyCyan),
                    modifier = Modifier.height(52.dp)
                ) {
                    Text("Apply")
                }
            }
        }

        if (!vaultMessage.isNullOrBlank()) {
            AriseStatusBanner(vaultMessage)
        }
        if (!vaultError.isNullOrBlank()) {
            AriseStatusBanner(vaultError, isError = true)
        }

        if (!vaultUnlocked) {
            val isSetup = ownerStatus?.setupRequired ?: true
            HolographicPanel(elevated = true) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Key, contentDescription = null, tint = AriseColors.ElectricBlue)
                    Column {
                        Text(
                            text = if (isSetup) "Claim Owner Passcode" else "Unlock Owner Vault",
                            color = AriseColors.TextPrimary,
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = if (isSetup) {
                                "Create a 6+ character passcode to protect server AI credentials."
                            } else {
                                "Enter your Owner passcode to manage keys and AI routing."
                            },
                            color = AriseColors.TextMuted,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                OutlinedTextField(
                    value = passcode,
                    onValueChange = { passcode = it },
                    label = { Text("Owner Passcode (min 6 characters)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    colors = ariseTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = {
                        val code = passcode
                        passcode = ""
                        vm.submitOwnerPasscode(code)
                    },
                    enabled = !aiBusy && passcode.length >= 6,
                    shape = AriseShapes.SmallCut,
                    colors = ButtonDefaults.buttonColors(containerColor = AriseColors.ElectricBlue, contentColor = AriseColors.Background),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Default.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = when {
                            aiBusy -> "Verifying..."
                            isSetup -> "Initialize Owner Vault"
                            else -> "Unlock AI Control Center"
                        },
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        } else if (vaultOverview != null) {
            HolographicPanel {
                AriseSectionHeader("Default AI Provider")
                val configuredProviders = vaultOverview.providers.filter { it.configured }
                if (configuredProviders.isEmpty()) {
                    Text("Save and verify at least one provider below to enable AI routing.", color = AriseColors.TextMuted, style = MaterialTheme.typography.bodySmall)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        configuredProviders.forEach { provider ->
                            val info = PROVIDER_LABELS[provider.id]
                            val label = info?.name ?: provider.id
                            val selected = vaultOverview.defaultProvider == provider.id
                            Row(
                                modifier = Modifier.fillMaxWidth()
                                    .clip(AriseShapes.SmallCut)
                                    .background(if (selected) AriseColors.ElectricBlueDim else AriseColors.Background)
                                    .border(1.dp, if (selected) AriseColors.ElectricBlue else AriseColors.BorderSubtle, AriseShapes.SmallCut)
                                    .clickable { vm.updateDefaultProvider(provider.id) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(label, color = if (selected) AriseColors.IcyCyan else AriseColors.TextPrimary, style = MaterialTheme.typography.labelMedium)
                                if (selected) Icon(Icons.Default.VerifiedUser, contentDescription = "Default provider", tint = AriseColors.IcyCyan, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }

            vaultOverview.providers.forEach { p ->
                val providerInfo = PROVIDER_LABELS[p.id]
                val displayName = providerInfo?.name ?: p.id
                val placeholder = providerInfo?.placeholder ?: "API key..."
                val keyRequired = providerInfo?.keyRequired ?: true
                val keyText = providerKeys[p.id].orEmpty()
                val setKeyText: (String) -> Unit = { value ->
                    providerKeys = providerKeys + (p.id to value)
                }
                var modelMenuExpanded by remember(p.id) { mutableStateOf(false) }

                HolographicPanel(elevated = true) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(displayName, color = AriseColors.TextPrimary, style = MaterialTheme.typography.titleLarge)
                            Text(providerInfo?.description ?: "Custom provider connection", color = AriseColors.TextMuted, style = MaterialTheme.typography.labelSmall)
                            Text(
                                text = "${if (p.configured) if (keyRequired) "Stored: ${p.maskedKey}" else "Enabled · no key stored" else if (keyRequired) "Not configured" else "Available · enable below"} · ${if (p.verified) "Verified Live" else "Unverified"}",
                                color = if (p.verified) AriseColors.IcyCyan else AriseColors.AmberWarning,
                                style = MaterialTheme.typography.bodySmall
                            )
                            if (!p.lastStatusMessage.isNullOrBlank()) {
                                Text(p.lastStatusMessage, color = AriseColors.TextMuted, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        if (p.configured) {
                            IconButton(onClick = { vm.removeProviderKey(p.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Remove key", tint = AriseColors.TextMuted)
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = keyText,
                            onValueChange = setKeyText,
                            placeholder = { Text(if (!keyRequired) "No API key required" else if (p.configured) "Enter new key to rotate..." else placeholder) },
                            enabled = keyRequired,
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            colors = ariseTextFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                val raw = keyText.trim()
                                setKeyText("")
                                vm.saveProviderKey(p.id, raw)
                            },
                            enabled = !aiBusy && (if (keyRequired) keyText.trim().length >= 10 else !p.configured),
                            shape = AriseShapes.SmallCut,
                            colors = ButtonDefaults.buttonColors(containerColor = AriseColors.ElectricBlue, contentColor = AriseColors.Background),
                            modifier = Modifier.height(52.dp)
                        ) {
                            Text(if (keyRequired) "Save Key" else "Enable")
                        }
                    }

                    if (p.configured) {
                        Box {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(AriseShapes.SmallCut)
                                    .background(AriseColors.Background)
                                    .border(1.dp, AriseColors.BorderSubtle, AriseShapes.SmallCut)
                                    .clickable { modelMenuExpanded = true }
                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Model: ${p.selectedModel}", color = AriseColors.TextPrimary, style = MaterialTheme.typography.bodySmall)
                                Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = AriseColors.ElectricBlue)
                            }
                            DropdownMenu(
                                expanded = modelMenuExpanded,
                                onDismissRequest = { modelMenuExpanded = false },
                                containerColor = AriseColors.SurfaceSolid
                            ) {
                                p.models.forEach { m ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = "${m.label} ${if (m.verified) "(Verified)" else "(Unverified)"}",
                                                color = AriseColors.TextPrimary,
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                        },
                                        onClick = {
                                            modelMenuExpanded = false
                                            vm.testProviderConnection(p.id, m.id)
                                        }
                                    )
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            AriseOutlinedButton(
                                text = "Discover Models",
                                onClick = { vm.discoverProviderModels(p.id) },
                                enabled = !aiBusy,
                                modifier = Modifier.weight(1f)
                            )
                            AriseOutlinedButton(
                                text = "Test Connection",
                                onClick = { vm.testProviderConnection(p.id, p.selectedModel) },
                                enabled = !aiBusy,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            HolographicPanel {
                AriseSectionHeader("Per-Feature Routing")
                listOf(
                    "coach" to "Fitness Coach",
                    "meals" to "AI Meal Generator",
                    "assistant" to "System Assistant",
                    "analytics" to "Progress Insights"
                ).forEach { (slot, label) ->
                    val current = vaultOverview.featureRouting[slot]
                    val currentProv = current?.provider ?: vaultOverview.defaultProvider
                    val provModels = vaultOverview.providers.find { it.id == currentProv }?.models.orEmpty()
                    val currentModel = current?.model ?: provModels.firstOrNull()?.id.orEmpty()
                    var modelPicker by remember(slot) { mutableStateOf(false) }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(AriseShapes.SmallCut)
                            .background(AriseColors.Background)
                            .border(1.dp, AriseColors.BorderSubtle, AriseShapes.SmallCut)
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(label, color = AriseColors.TextPrimary, style = MaterialTheme.typography.titleMedium)
                        val routingProviders = vaultOverview.providers.filter { it.configured }
                        if (routingProviders.isEmpty()) {
                            Text("Configure a provider above to route this feature.", color = AriseColors.TextMuted, style = MaterialTheme.typography.labelSmall)
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                                routingProviders.forEach { provider ->
                                    val selected = currentProv == provider.id
                                    Row(
                                        modifier = Modifier.fillMaxWidth()
                                            .clip(AriseShapes.SmallCut)
                                            .background(if (selected) AriseColors.ElectricBlueDim else AriseColors.SurfaceSolid)
                                            .border(1.dp, if (selected) AriseColors.ElectricBlue else AriseColors.BorderSubtle, AriseShapes.SmallCut)
                                            .clickable {
                                                val defaultModel = provider.selectedModel.ifBlank { provider.models.firstOrNull()?.id.orEmpty() }
                                                vm.updateFeatureRouting(slot, provider.id, defaultModel)
                                            }
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(PROVIDER_LABELS[provider.id]?.name ?: provider.id, color = if (selected) AriseColors.IcyCyan else AriseColors.TextMuted, style = MaterialTheme.typography.labelSmall)
                                        if (selected) Icon(Icons.Default.VerifiedUser, contentDescription = "Selected provider", tint = AriseColors.IcyCyan, modifier = Modifier.size(14.dp))
                                    }
                                }
                            }
                        }
                        Box {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(AriseShapes.SmallCut)
                                    .background(AriseColors.SurfaceSolid)
                                    .border(1.dp, AriseColors.BorderSubtle, AriseShapes.SmallCut)
                                    .clickable { modelPicker = true }
                                    .padding(horizontal = 10.dp, vertical = 9.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Model: $currentModel", color = AriseColors.IcyCyan, style = MaterialTheme.typography.labelSmall)
                                Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = AriseColors.ElectricBlue, modifier = Modifier.size(18.dp))
                            }
                            DropdownMenu(
                                expanded = modelPicker,
                                onDismissRequest = { modelPicker = false },
                                containerColor = AriseColors.SurfaceSolid
                            ) {
                                provModels.forEach { m ->
                                    DropdownMenuItem(
                                        text = { Text(m.id, color = AriseColors.TextPrimary, style = MaterialTheme.typography.bodySmall) },
                                        onClick = {
                                            modelPicker = false
                                            vm.updateFeatureRouting(slot, currentProv, m.id)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
