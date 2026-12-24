
package com.arya.jarvic

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import java.util.Locale

private val Navy = Color(0xFF080D18)
private val Panel = Color(0xFF121C2D)
private val Cyan = Color(0xFF36C8F4)

class MainActivity : ComponentActivity() {

    private var tts: TextToSpeech? = null
    private var ttsReady = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val result = tts?.setLanguage(Locale("hi", "IN"))
                ttsReady = result != TextToSpeech.LANG_MISSING_DATA &&
                        result != TextToSpeech.LANG_NOT_SUPPORTED
            }
        }

        setContent {
            HurryScreen(
                onSpeak = { speak(it) }
            )
        }
    }

    private fun speak(text: String) {
        if (ttsReady) {
            tts?.speak(
                text,
                TextToSpeech.QUEUE_FLUSH,
                null,
                "hurry_reply"
            )
        }
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        super.onDestroy()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HurryScreen(
    onSpeak: (String) -> Unit,
    vm: JarvicViewModel = viewModel()
) {
    val context = LocalContext.current

    val messages by vm.messages.collectAsState()
    val busy by vm.busy.collectAsState()

    var input by remember { mutableStateOf("") }
    var speakReplies by remember { mutableStateOf(true) }
    var wakeEnabled by remember { mutableStateOf(true) }

    var micPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val wakeEngine = remember {
        WakeWordEngine(context.assets)
    }

    var startSpeech by remember { mutableStateOf(false) }

    val speechLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.StartActivityForResult()
        ) { result ->

            val spoken = result.data
                ?.getStringArrayListExtra(
                    RecognizerIntent.EXTRA_RESULTS
                )
                ?.firstOrNull()

            if (!spoken.isNullOrBlank()) {
                vm.send(spoken)
            } else {
                Log.d("HURRY", "No speech recognised")
            }
        }

    val permissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            micPermission = granted
        }

    fun openSpeechRecognition() {
        wakeEngine.stop()

        val intent = Intent(
            RecognizerIntent.ACTION_RECOGNIZE_SPEECH
        ).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE,
                "hi-IN"
            )
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE,
                "hi-IN"
            )
            putExtra(
                RecognizerIntent.EXTRA_PROMPT,
                "HURRY is listening. Speak now."
            )
        }

        try {
            speechLauncher.launch(intent)
        } catch (error: Exception) {
            Log.e("HURRY", "Speech recognition launch failed", error)
        }
    }

    LaunchedEffect(Unit) {
        if (!micPermission) {
            permissionLauncher.launch(
                Manifest.permission.RECORD_AUDIO
            )
        }
    }

    DisposableEffect(
        wakeEngine,
        wakeEnabled,
        micPermission,
        busy
    ) {
        wakeEngine.onWake = {
            startSpeech = true
        }

        if (wakeEnabled && micPermission && !busy) {
            wakeEngine.start()
        } else {
            wakeEngine.stop()
        }

        onDispose {
            wakeEngine.stop()
            wakeEngine.onWake = null
        }
    }

    LaunchedEffect(startSpeech) {
        if (startSpeech) {
            startSpeech = false
            openSpeechRecognition()
        }
    }

    // Automatically speak every new assistant reply.
    LaunchedEffect(messages, busy, speakReplies) {
        val latest = messages.lastOrNull()

        if (
            !busy &&
            speakReplies &&
            messages.size > 1 &&
            latest != null &&
            !latest.fromUser
        ) {
            onSpeak(latest.text)
        }
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Cyan,
            background = Navy,
            surface = Panel,
            onBackground = Color.White,
            onSurface = Color.White
        )
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xFF101E34),
                            Navy
                        )
                    )
                )
        ) {

            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = 20.dp,
                        vertical = 18.dp
                    ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "HURRY",
                        color = Cyan,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Black
                    )

                    Text(
                        "PERSONAL AI ASSISTANT",
                        color = Color.LightGray,
                        style = MaterialTheme.typography.labelSmall
                    )
                }

                Text(
                    if (wakeEnabled && micPermission && !busy)
                        "● LISTENING"
                    else
                        "● READY",
                    color = Color(0xFF69E6A6),
                    style = MaterialTheme.typography.labelMedium
                )
            }

            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .background(
                        Panel,
                        RoundedCornerShape(18.dp)
                    )
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "Voice & chat mode",
                        fontWeight = FontWeight.SemiBold
                    )

                    Text(
                        "Hindi + English • Say HURRY to wake",
                        color = Color.LightGray,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                Switch(
                    checked = wakeEnabled,
                    onCheckedChange = {
                        wakeEnabled = it
                    }
                )
            }

            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Voice replies",
                    color = Color.LightGray,
                    modifier = Modifier.weight(1f)
                )

                Switch(
                    checked = speakReplies,
                    onCheckedChange = {
                        speakReplies = it
                    }
                )
            }

            LazyColumn(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                contentPadding = PaddingValues(vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                itemsIndexed(messages) { _, msg ->

                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement =
                            if (msg.fromUser)
                                Arrangement.End
                            else
                                Arrangement.Start
                    ) {
                        Column(
                            Modifier
                                .widthIn(max = 310.dp)
                                .background(
                                    if (msg.fromUser)
                                        Color(0xFF164D68)
                                    else
                                        Panel,
                                    RoundedCornerShape(18.dp)
                                )
                                .padding(14.dp)
                        ) {
                            Text(
                                if (msg.fromUser) "YOU" else "HURRY",
                                color = if (msg.fromUser)
                                    Color(0xFF9DEBFF)
                                else
                                    Cyan,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )

                            Spacer(Modifier.height(5.dp))

                            Text(
                                msg.text,
                                color = Color.White
                            )

                            if (!msg.fromUser && speakReplies) {
                                TextButton(
                                    onClick = {
                                        onSpeak(msg.text)
                                    },
                                    contentPadding = PaddingValues(0.dp)
                                ) {
                                    Text(
                                        "▶ Listen",
                                        color = Cyan
                                    )
                                }
                            }
                        }
                    }
                }

                if (busy) {
                    item {
                        Text(
                            "HURRY is thinking…",
                            color = Cyan,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }
            }

            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    modifier = Modifier.weight(1f),
                    placeholder = {
                        Text("Ask HURRY anything…")
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(28.dp),
                    keyboardOptions = KeyboardOptions(
                        imeAction = ImeAction.Send
                    ),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (input.isNotBlank() && !busy) {
                                vm.send(input)
                                input = ""
                            }
                        }
                    )
                )

                Spacer(Modifier.width(6.dp))

                IconButton(
                    onClick = {
                        if (micPermission) {
                            openSpeechRecognition()
                        } else {
                            permissionLauncher.launch(
                                Manifest.permission.RECORD_AUDIO
                            )
                        }
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .background(Panel, CircleShape)
                ) {
                    Icon(
                        Icons.Default.Mic,
                        "Speak",
                        tint = Cyan
                    )
                }

                Spacer(Modifier.width(4.dp))

                IconButton(
                    onClick = {
                        if (input.isNotBlank() && !busy) {
                            vm.send(input)
                            input = ""
                        }
                    },
                    enabled = input.isNotBlank() && !busy,
                    modifier = Modifier
                        .size(48.dp)
                        .background(Cyan, CircleShape)
                ) {
                    Icon(
                        Icons.Default.Send,
                        "Send",
                        tint = Navy
                    )
                }
            }

            Text(
                "HURRY can make mistakes. Review actions before confirming.",
                color = Color.Gray,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(bottom = 8.dp)
            )
        }
    }
}
