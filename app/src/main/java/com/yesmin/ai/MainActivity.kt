package com.yesmin.ai

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

private val Bg = Color(0xFF090711)
private val Panel = Color(0xFF171225)
private val Purple = Color(0xFFA855F7)
private val Pale = Color(0xFFE9D5FF)

class MainActivity : ComponentActivity(), TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = null
    private var speech: SpeechRecognizer? = null
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)
        setContent { YesminApp(
            speak = { say(it) },
            listen = { callback -> startListening(callback) }
        ) }
    }
    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) tts?.language = Locale("hi", "IN")
    }
    private fun say(text: String) { tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "yesmin") }
    private fun startListening(onText: (String) -> Unit) {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) { onText("इस फोन में Speech Recognition उपलब्ध नहीं है।"); return }
        speech?.destroy()
        speech = SpeechRecognizer.createSpeechRecognizer(this)
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "hi-IN")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "YESMIN सुन रही है...")
        }
        speech?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onError(error: Int) { onText("आवाज़ समझ नहीं आई। फिर कोशिश करें।") }
            override fun onResults(results: Bundle?) {
                onText(results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty())
            }
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        speech?.startListening(intent)
    }
    override fun onDestroy() {
        speech?.destroy()
        tts?.shutdown()
        super.onDestroy()
    }
}

data class ChatLine(val fromUser: Boolean, val text: String)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun YesminApp(speak: (String) -> Unit, listen: ((String) -> Unit) -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("yesmin_settings", 0) }
    var apiKey by remember { mutableStateOf(prefs.getString("gemini_key", "") ?: "") }
    var model by remember { mutableStateOf(prefs.getString("gemini_model", "gemini-2.0-flash") ?: "gemini-2.0-flash") }
    var page by remember { mutableStateOf("Home") }
    var input by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Ready") }
    val scope = rememberCoroutineScope()
    val chats = remember { mutableStateListOf(ChatLine(false, "नमस्ते! मैं YESMIN हूँ। बताइए, आज क्या करना है?")) }
    val skills = listOf("Calculator", "Translator", "Study Assistant", "Coding Studio", "Notes", "Weather Search", "App Launcher", "YouTube")

    fun openApp(query: String): Boolean {
        val q = query.lowercase(Locale.ROOT)
        val names = mapOf(
            "youtube" to listOf("youtube"),
            "whatsapp" to listOf("whatsapp"),
            "instagram" to listOf("instagram"),
            "chrome" to listOf("chrome"),
            "camera" to listOf("camera"),
            "maps" to listOf("maps")
        )
        val target = names.entries.firstOrNull { (key, words) -> q.contains(key) || words.any { q.contains(it) } }?.key
        if (target == null) return false
        if (target == "youtube") {
            val search = q.substringAfter("youtube", "").replace("par", "").replace("play", "").trim()
            val url = if (search.isBlank() || search == "kholo" || search == "open") "https://www.youtube.com" else
                "https://www.youtube.com/results?search_query=" + URLEncoder.encode(search, "UTF-8")
            context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url)))
            return true
        }
        val packages = mapOf("whatsapp" to "com.whatsapp", "instagram" to "com.instagram.android",
            "chrome" to "com.android.chrome", "camera" to "com.sec.android.app.camera", "maps" to "com.google.android.apps.maps")
        val pkg = packages[target] ?: return false
        val launch = context.packageManager.getLaunchIntentForPackage(pkg)
        if (launch != null) { context.startActivity(launch); return true }
        return false
    }

    fun send(text: String) {
        if (text.isBlank() || busy) return
        chats.add(ChatLine(true, text))
        input = ""
        val lower = text.lowercase(Locale.ROOT)
        if (lower.contains("open ") || lower.contains(" kholo") || lower.contains("खोलो") || lower.contains("youtube")) {
            if (openApp(text)) {
                val reply = "ठीक है, मैंने ऐप खोलने की कोशिश की है।"
                chats.add(ChatLine(false, reply)); speak(reply); return
            }
        }
        if (apiKey.isBlank()) {
            val reply = "पहले Settings में Gemini API key डाल दीजिए।"
            chats.add(ChatLine(false, reply)); speak(reply); return
        }
        busy = true
        scope.launch {
            val result = withContext(Dispatchers.IO) { GeminiClient.generate(apiKey, model, chats.takeLast(12), text) }
            busy = false
            chats.add(ChatLine(false, result))
            speak(result)
        }
    }

    MaterialTheme(colorScheme = darkColorScheme(primary = Purple, background = Bg, surface = Panel)) {
        Scaffold(containerColor = Bg, topBar = {
            TopAppBar(
                title = { Column { Text("YESMIN AI", color = Color.White, fontWeight = FontWeight.Bold); Text("Your Personal AI Companion", color = Pale, fontSize = 11.sp) } },
                actions = { IconButton(onClick = { page = "Settings" }) { Icon(Icons.Default.Settings, "Settings", tint = Color.White) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Bg)
            )
        }, bottomBar = {
            NavigationBar(containerColor = Panel) {
                listOf("Home", "Chat", "Skills", "Coding", "Settings").forEach { item ->
                    NavigationBarItem(selected = page == item, onClick = { page = item },
                        icon = { Icon(when(item) { "Home" -> Icons.Default.Home; "Chat" -> Icons.Default.Chat; "Skills" -> Icons.Default.GridView; "Coding" -> Icons.Default.Code; else -> Icons.Default.Settings }, item) },
                        label = { Text(item) })
                }
            }
        }) { padding ->
            Column(Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
                when (page) {
                    "Home" -> {
                        Spacer(Modifier.height(24.dp))
                        Box(Modifier.fillMaxWidth().height(180.dp).background(Panel, RoundedCornerShape(28.dp)), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("✦", color = Purple, fontSize = 58.sp)
                                Text("Hello, I'm YESMIN", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                                Text("Your AI companion is ready", color = Pale)
                            }
                        }
                        Spacer(Modifier.height(18.dp))
                        Text("Quick actions", color = Color.White, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        listOf("Open YouTube", "Open WhatsApp", "Open Instagram", "Coding Studio").forEach { action ->
                            Button(onClick = { if (action == "Coding Studio") page = "Coding" else send(action) },
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Panel)) { Text(action, color = Pale) }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text("Tip: Settings में अपनी Gemini API key जोड़ें।", color = Pale)
                    }
                    "Chat" -> {
                        LazyColumn(Modifier.weight(1f).fillMaxWidth(), reverseLayout = false) {
                            items(chats) { line ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = if (line.fromUser) Arrangement.End else Arrangement.Start) {
                                    Box(Modifier.padding(vertical = 5.dp).background(if (line.fromUser) Color(0xFF4C1D95) else Panel, RoundedCornerShape(16.dp)).padding(12.dp).widthIn(max = 300.dp)) {
                                        Text(line.text, color = Color.White)
                                    }
                                }
                            }
                            if (busy) item { Text("YESMIN सोच रही है…", color = Pale) }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(value = input, onValueChange = { input = it }, modifier = Modifier.weight(1f), placeholder = { Text("YESMIN से बात करें…") })
                            IconButton(onClick = { listen { recognized -> if (recognized.isNotBlank()) send(recognized) } }) { Icon(Icons.Default.Mic, "Speak", tint = Purple) }
                            IconButton(onClick = { send(input) }) { Icon(Icons.Default.Send, "Send", tint = Purple) }
                        }
                    }
                    "Skills" -> {
                        Text("YESMIN Skills", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        skills.forEach { skill ->
                            Card(Modifier.fillMaxWidth().padding(vertical = 5.dp), colors = CardDefaults.cardColors(containerColor = Panel), onClick = {
                                page = if (skill == "Coding Studio") "Coding" else "Chat"
                                if (skill != "Coding Studio") input = "Help me with $skill"
                            }) { Text(skill, Modifier.padding(18.dp), color = Pale) }
                        }
                    }
                    "Coding" -> {
                        Text("AI Coding Studio", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        Text("कोड बनाने, समझाने या error ठीक करने के लिए लिखें।", color = Pale)
                        OutlinedTextField(value = input, onValueChange = { input = it }, modifier = Modifier.fillMaxWidth().height(130.dp), placeholder = { Text("Create an HTML website...") })
                        Button(onClick = { send("You are a coding tutor. Generate complete code and explain it simply: $input") }, modifier = Modifier.fillMaxWidth()) { Text("Generate with Gemini") }
                    }
                    "Settings" -> {
                        Text("Settings", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                        Text("Gemini API Configuration", color = Pale)
                        OutlinedTextField(value = apiKey, onValueChange = { apiKey = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Gemini API Key") })
                        OutlinedTextField(value = model, onValueChange = { model = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Gemini model ID") })
                        Button(onClick = {
                            prefs.edit().putString("gemini_key", apiKey.trim()).putString("gemini_model", model.trim()).apply()
                            status = "Settings saved"
                        }, modifier = Modifier.fillMaxWidth()) { Text("Save Settings") }
                        Text(status, color = Pale)
                        Text("API key इस फोन के app storage में सेव होती है। इसे किसी के साथ शेयर न करें।", color = Pale, fontSize = 12.sp)
                    }
                    else -> Text("Coming soon", color = Color.White)
                }
            }
        }
    }
}

object GeminiClient {
    fun generate(apiKey: String, model: String, history: List<ChatLine>, prompt: String): String {
        return try {
            val url = URL("https://generativelanguage.googleapis.com/v1beta/models/${model}:generateContent?key=${URLEncoder.encode(apiKey, "UTF-8")}")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"; connectTimeout = 20000; readTimeout = 30000
                setRequestProperty("Content-Type", "application/json")
                doOutput = true
            }
            val contents = JSONArray()
            val system = "You are YESMIN, a friendly, respectful female AI assistant. Speak naturally in the user's language, usually Hindi or Hinglish. You are an AI, not a human partner. Be warm, helpful and honest about limitations."
            contents.put(JSONObject().put("role", "user").put("parts", JSONArray().put(JSONObject().put("text", system))))
            history.takeLast(10).forEach { line ->
                contents.put(JSONObject().put("role", if (line.fromUser) "user" else "model")
                    .put("parts", JSONArray().put(JSONObject().put("text", line.text))))
            }
            contents.put(JSONObject().put("role", "user").put("parts", JSONArray().put(JSONObject().put("text", prompt))))
            val body = JSONObject().put("contents", contents).toString()
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
            val response = stream.bufferedReader().use { it.readText() }
            if (conn.responseCode !in 200..299) "Gemini API error (${conn.responseCode}): ${JSONObject(response).optJSONObject("error")?.optString("message") ?: response.take(300)}"
            else {
                val candidates = JSONObject(response).optJSONArray("candidates")
                candidates?.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts")?.optJSONObject(0)?.optString("text")
                    ?: "Gemini से खाली जवाब मिला।"
            }
        } catch (e: Exception) { "कनेक्शन में समस्या: ${e.message ?: "Unknown error"}" }
    }
}
