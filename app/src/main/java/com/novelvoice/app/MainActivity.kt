package com.novelvoice.app

import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.mediapipe.tasks.audio.texttospeech.TextToSpeech
import com.google.mediapipe.tasks.audio.texttospeech.TextToSpeechOptions
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.Executors
import org.apache.poi.xwpf.usermodel.XWPFDocument

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme(colorScheme = darkColorScheme()) { NovelVoiceScreen() } }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NovelVoiceScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var novelTitle by remember { mutableStateOf("My novel") }
    var novelText by remember { mutableStateOf("") }
    var voice by remember { mutableStateOf("af_heart") }
    var speed by remember { mutableFloatStateOf(1f) }
    var modelReady by remember { mutableStateOf(ModelManager.isReady(context)) }
    var progress by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Download the voice model once to begin.") }
    var controller by remember { mutableStateOf<MediaController?>(null) }
    var showVoices by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        future.addListener({ try { controller = future.get() } catch (_: Exception) {} }, Executors.newSingleThreadExecutor())
        onDispose { MediaController.releaseFuture(future) }
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) scope.launch {
            try {
                val mime = context.contentResolver.getType(uri).orEmpty()
                val input = context.contentResolver.openInputStream(uri) ?: error("Cannot open selected file")
                novelText = input.use {
                    if (mime.contains("wordprocessingml") || uri.toString().endsWith(".docx", ignoreCase = true)) {
                        XWPFDocument(it).use { doc -> doc.paragraphs.joinToString("\n\n") { paragraph -> paragraph.text } }
                    } else it.bufferedReader().readText()
                }
                novelTitle = uri.lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.') ?: "Imported novel"
                status = "Document imported. Review it, then press Play."
            } catch (e: Exception) { status = "Could not read that file: ${e.message}" }
        }
    }

    Scaffold(topBar = { TopAppBar(title = { Column {
        Text("NovelVoice", fontWeight = FontWeight.Bold)
        Text("Private · Offline · AI audiobook reader", style = MaterialTheme.typography.labelSmall)
    } }) }) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("VOICE MODEL", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Text(if (modelReady) "READY" else "NOT INSTALLED", color = if (modelReady) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                    }
                    Text("Kokoro-82M · English + Hindi · ~295 MB")
                    if (!modelReady) {
                        Button(enabled = !busy, onClick = { scope.launch {
                            busy = true; status = "Downloading model…"
                            try { ModelManager.download(context) { progress = it }; modelReady = true; status = "Model ready. You can now listen offline." }
                            catch (e: Exception) { status = "Download failed: ${e.message}" }
                            busy = false
                        } }) { Icon(Icons.Default.Download, null); Spacer(Modifier.width(8.dp)); Text("Download free voice model") }
                        if (busy) LinearProgressIndicator(progress = { progress / 100f }, Modifier.fillMaxWidth())
                    } else Text("Model stored on this phone. Internet is not needed for speech generation.", style = MaterialTheme.typography.bodySmall)
                }
            }

            OutlinedTextField(value = novelTitle, onValueChange = { novelTitle = it }, label = { Text("Novel / chapter title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { importLauncher.launch(arrayOf("text/plain", "application/vnd.openxmlformats-officedocument.wordprocessingml.document")) }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.FolderOpen, null); Spacer(Modifier.width(6.dp)); Text("Import TXT / DOCX")
                }
                OutlinedButton(onClick = { novelText = "" }, modifier = Modifier.weight(1f)) { Icon(Icons.Default.Delete, null); Spacer(Modifier.width(6.dp)); Text("Clear text") }
            }
            OutlinedTextField(value = novelText, onValueChange = { novelText = it }, label = { Text("Paste your novel or chapter here") }, placeholder = { Text("Paste Hindi or English text…") }, minLines = 9, modifier = Modifier.fillMaxWidth())
            Text("${novelText.length} characters · ${TextChunker.split(novelText).size} speech chunks", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

            Text("VOICE", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            ExposedDropdownMenuBox(expanded = showVoices, onExpandedChange = { showVoices = !showVoices }) {
                OutlinedTextField(value = voiceLabel(voice), onValueChange = {}, readOnly = true, label = { Text("Choose a neural voice") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = showVoices) }, modifier = Modifier.menuAnchor().fillMaxWidth())
                ExposedDropdownMenu(expanded = showVoices, onDismissRequest = { showVoices = false }) {
                    listOf("af_heart", "am_adam", "bf_emma", "bm_george", "hf_alpha", "hf_beta", "hm_omega", "hm_psi").forEach { id ->
                        DropdownMenuItem(text = { Text(voiceLabel(id)) }, onClick = { voice = id; showVoices = false })
                    }
                }
            }
            Text("Speaking speed: ${"%.2f".format(speed)}×")
            Slider(value = speed, onValueChange = { speed = it }, valueRange = 0.75f..1.4f)

            Button(enabled = modelReady && !busy && novelText.isNotBlank() && controller != null, onClick = {
                scope.launch {
                    busy = true; status = "Preparing speech…"
                    try {
                        val chunks = TextChunker.split(novelText)
                        val tts = withContext(Dispatchers.IO) {
                            val options = TextToSpeechOptions(
                                baseOptions = BaseOptions.builder().setModelAssetPath(ModelManager.modelFile(context).absolutePath).setDelegate(Delegate.GPU).build(),
                                defaultVoiceId = voice,
                                defaultSpeakingRate = speed,
                                cacheDir = context.cacheDir.absolutePath
                            )
                            TextToSpeech.create(options)
                        }
                        val audioDir = File(context.filesDir, "audio").apply { mkdirs() }
                        val items = mutableListOf<MediaItem>()
                        chunks.forEachIndexed { index, chunk ->
                            status = "Generating ${index + 1} of ${chunks.size}…"
                            val samples = withContext(Dispatchers.IO) { tts.synthesizeAsync(chunk).samples }
                            val wav = File(audioDir, "chapter_${System.currentTimeMillis()}_$index.wav")
                            withContext(Dispatchers.IO) { WavWriter.writeFloatPcm(wav, samples) }
                            items += MediaItem.Builder().setUri(Uri.fromFile(wav)).setMediaMetadata(MediaMetadata.Builder().setTitle("$novelTitle · Part ${index + 1}").build()).build()
                        }
                        tts.close()
                        controller?.setMediaItems(items); controller?.prepare(); controller?.play()
                        status = "Playing your audiobook. Playback continues with the screen locked."
                    } catch (e: Exception) { status = "Speech generation failed: ${e.message}" }
                    busy = false
                }
            }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.PlayArrow, null); Spacer(Modifier.width(8.dp)); Text("Generate & play audiobook")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(enabled = controller != null, onClick = { controller?.pause() }, modifier = Modifier.weight(1f)) { Icon(Icons.Default.Pause, null); Text("Pause") }
                OutlinedButton(enabled = controller != null, onClick = { controller?.play() }, modifier = Modifier.weight(1f)) { Icon(Icons.Default.PlayArrow, null); Text("Resume") }
                OutlinedButton(enabled = controller != null, onClick = { controller?.seekToPreviousMediaItem() }, modifier = Modifier.weight(1f)) { Icon(Icons.Default.SkipPrevious, null); Text("Back") }
            }
            Text(status, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
            Text("Tip: For long novels, import or paste one chapter at a time. Keep the app open while speech is being generated; once playback starts, Android's media session keeps audio playing in the background.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("NovelVoice is an independent personal project. Kokoro model and MediaPipe runtime are third-party open-source components; see included licences.", style = MaterialTheme.typography.labelSmall)
        }
    }
}

private fun voiceLabel(id: String) = when (id) {
    "af_heart" -> "English · Female · Heart"
    "am_adam" -> "English · Male · Adam"
    "bf_emma" -> "British English · Female · Emma"
    "bm_george" -> "British English · Male · George"
    "hf_alpha" -> "Hindi · Female · Alpha"
    "hf_beta" -> "Hindi · Female · Beta"
    "hm_omega" -> "Hindi · Male · Omega"
    "hm_psi" -> "Hindi · Male · Psi"
    else -> id
}
