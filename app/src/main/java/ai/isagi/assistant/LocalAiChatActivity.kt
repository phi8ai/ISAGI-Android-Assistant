package ai.isagi.assistant

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import dev.ffmpegkit.llama.Llama
import dev.ffmpegkit.llama.LlamaConfig
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

class LocalAiChatActivity : Activity(), TextToSpeech.OnInitListener {
    private val activityScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var tts: TextToSpeech? = null
    private lateinit var status: TextView
    private lateinit var transcript: TextView
    private lateinit var promptInput: EditText
    private lateinit var downloadButton: Button
    private lateinit var sendButton: Button
    private val conversation = mutableListOf<Pair<String, String>>()
    private val memoryStore by lazy { MemoryStore(this) }

    private val modelFile: File
        get() = File(File(filesDir, "models"), MODEL_FILE_NAME)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        loadConversation()
        tts = TextToSpeech(this, this)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(22, 24, 22, 22)
            setBackgroundColor(Color.rgb(10, 10, 14))
        }
        val title = TextView(this).apply {
            text = "ISAGI · OFFLINE BRAIN"
            textSize = 22f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setPadding(0, 8, 0, 12)
        }
        status = TextView(this).apply {
            textSize = 13f
            setTextColor(Color.LTGRAY)
            text = if (isModelReady()) "Offline model ready on this phone." else "One-time model download required · about 484 MB."
            setPadding(8, 12, 8, 12)
        }
        transcript = TextView(this).apply {
            textSize = 15f
            setTextColor(Color.WHITE)
            setPadding(16, 18, 16, 18)
            setBackgroundColor(Color.rgb(28, 25, 36))
            text = if (conversation.isEmpty()) {
                "ISAGI can answer offline after the model is installed. This compact model is a first step; difficult coding and complex reasoning will be limited."
            } else {
                conversation.joinToString("\n\n") { (user, assistant) -> "You:\n$user\n\nISAGI:\n$assistant" }
            }
        }
        val chatScroll = ScrollView(this).apply { addView(transcript) }
        downloadButton = Button(this).apply {
            text = if (isModelReady()) "Offline model installed" else "Download offline model"
            isEnabled = !isModelReady()
            setOnClickListener { downloadModel() }
        }
        promptInput = EditText(this).apply {
            hint = "Ask ISAGI anything…"
            setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY)
            setPadding(14, 12, 14, 12)
            setBackgroundColor(Color.rgb(28, 25, 36))
        }
        sendButton = Button(this).apply {
            text = "Ask ISAGI"
            isEnabled = isModelReady()
            setOnClickListener { sendPrompt() }
        }
        root.addView(title)
        root.addView(status)
        root.addView(chatScroll, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(downloadButton)
        val voiceButton = Button(this).apply {
            text = "TALK · USE VOICE"
            setOnClickListener { startVoiceInput() }
        }
        root.addView(voiceButton)
        root.addView(promptInput)
        root.addView(sendButton)
        setContentView(root)

        val initialPrompt = intent.getStringExtra(EXTRA_INITIAL_PROMPT).orEmpty()
        if (initialPrompt.isNotBlank()) {
            promptInput.setText(initialPrompt)
            if (isModelReady()) sendPrompt()
            else status.text = "Your question is ready. Download the offline model, then tap Ask ISAGI."
        }
    }

    private fun isModelReady(): Boolean =
        modelFile.exists() && modelFile.length() >= MIN_MODEL_BYTES && hasGgufHeader(modelFile)

    private fun downloadModel() {
        downloadButton.isEnabled = false
        sendButton.isEnabled = false
        status.text = "Connecting to the model host…"
        activityScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    downloadModelFile { received, total ->
                        launch(Dispatchers.Main) {
                            val percent = if (total > 0L) (received * 100L / total).toInt() else 0
                            status.text = "Downloading offline model… $percent%"
                        }
                    }
                }
                status.text = "Model downloaded and verified. Offline chat is ready."
                downloadButton.text = "Offline model installed"
                sendButton.isEnabled = true
                if (promptInput.text.isNotBlank()) sendPrompt()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                status.text = "Download failed: ${error.message ?: "unknown error"}. Check your connection and try again."
                downloadButton.isEnabled = true
                sendButton.isEnabled = false
            }
        }
    }

    private fun downloadModelFile(onProgress: (Long, Long) -> Unit) {
        val directory = modelFile.parentFile ?: throw IOException("Could not create model folder")
        if (!directory.exists() && !directory.mkdirs()) throw IOException("Could not create model folder")
        val partial = File(directory, "$MODEL_FILE_NAME.part")
        val connection = (URL(MODEL_URL).openConnection() as HttpURLConnection).apply {
            connectTimeout = 20_000
            readTimeout = 60_000
            instanceFollowRedirects = true
            requestMethod = "GET"
        }
        try {
            connection.connect()
            if (connection.responseCode !in 200..299) throw IOException("Model host returned HTTP ${connection.responseCode}")
            val total = connection.contentLengthLong
            connection.inputStream.use { input ->
                FileOutputStream(partial).use { output ->
                    val buffer = ByteArray(1024 * 1024)
                    var received = 0L
                    var lastReportedPercent = -1
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        output.write(buffer, 0, count)
                        received += count
                        val percent = if (total > 0L) (received * 100L / total).toInt() else -1
                        if (percent != lastReportedPercent) {
                            lastReportedPercent = percent
                            onProgress(received, total)
                        }
                    }
                    output.fd.sync()
                }
            }
            if (partial.length() < MIN_MODEL_BYTES || !hasGgufHeader(partial)) {
                partial.delete()
                throw IOException("The downloaded file failed its GGUF integrity check")
            }
            if (modelFile.exists() && !modelFile.delete()) throw IOException("Could not replace the previous model")
            if (!partial.renameTo(modelFile)) throw IOException("Could not finalise the model file")
        } finally {
            connection.disconnect()
        }
    }

    private fun hasGgufHeader(file: File): Boolean {
        if (!file.isFile || file.length() < 4L) return false
        return try {
            file.inputStream().use { input ->
                input.read() == 'G'.code &&
                    input.read() == 'G'.code &&
                    input.read() == 'U'.code &&
                    input.read() == 'F'.code
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun sendPrompt() {
        val prompt = promptInput.text.toString().trim()
        if (prompt.isBlank()) {
            status.text = "Type a question first."
            return
        }
        if (!isModelReady()) {
            status.text = "Download the offline model before chatting."
            return
        }

        val explicitSearch = OnlineResearch.extractExplicitQuery(prompt)
        val researchQuery = explicitSearch ?: prompt.takeIf { OnlineResearch.needsFreshInformation(it) }
        if (researchQuery == null) {
            val commandResult = CommandRouter(this, memoryStore).handle(prompt)
            if (commandResult != null) {
                promptInput.text.clear()
                appendMessage("You", prompt)
                appendMessage("ISAGI", commandResult.message)
                conversation.add(prompt to commandResult.message)
                trimAndSaveConversation()
                status.text = if (commandResult.launchedSystemUi) "Opened the requested Android/search screen." else "Handled using an approved on-device command."
                speakResponse(commandResult.message)
                return
            }
        }

        promptInput.text.clear()
        appendMessage("You", prompt)
        sendButton.isEnabled = false
        downloadButton.isEnabled = false
        status.text = if (researchQuery != null) "Searching online, then checking the results…" else "ISAGI is planning and thinking locally…"
        activityScope.launch {
            try {
                val memory = memoryStore.all()
                val recent = conversation.takeLast(5)
                val history = recent.joinToString("\n") { (user, assistant) ->
                    "Earlier user: $user\nEarlier ISAGI: $assistant"
                }
                val research = if (researchQuery != null) {
                    OnlineResearch.search(researchQuery)
                } else null

                if (research != null && research.sources.isEmpty()) {
                    val fallback = CommandRouter(this@LocalAiChatActivity, memoryStore)
                        .handle("search online for $researchQuery")
                    val message = fallback?.message
                        ?: "The quick-answer search found no useful snippets. Try a broader query."
                    conversation.add(prompt to message)
                    trimAndSaveConversation()
                    appendMessage("ISAGI", message)
                    status.text = if (fallback?.launchedSystemUi == true) "No instant answer found; opened full browser search." else "No online answer was found."
                    speakResponse(message)
                    return@launch
                }

                val planContext = AgentPlanner.buildSystemContext(prompt, memory)
                val researchContext = research?.promptContext().orEmpty()
                val answer = withContext(Dispatchers.IO) {
                    val model = Llama.loadModel(
                        modelPath = modelFile.absolutePath,
                        config = LlamaConfig(contextSize = 3072, threads = 4)
                    )
                    try {
                        Llama.complete(
                            model,
                            prompt = buildString {
                                if (history.isNotBlank()) appendLine(history)
                                appendLine("Current request: $prompt")
                                if (researchContext.isNotBlank()) {
                                    appendLine()
                                    appendLine(researchContext)
                                }
                                appendLine("Follow the work-mode checklist in your system instructions. Give the user the answer, not hidden reasoning.")
                            },
                            systemPrompt = LOCAL_SYSTEM_PROMPT + "\n\n" + planContext,
                            maxTokens = 420
                        ).text
                    } finally {
                        Llama.releaseModel(model)
                    }
                }.trim()

                val sourceSuffix = if (research != null && research.sources.isNotEmpty()) {
                    "\n\nSources checked:\n" + research.sourceList()
                } else ""
                val finalAnswer = (answer.ifBlank { "I couldn't produce a response. Try asking in a simpler way." } + sourceSuffix)
                conversation.add(prompt to finalAnswer)
                trimAndSaveConversation()
                appendMessage("ISAGI", finalAnswer)
                speakResponse(finalAnswer)
                status.text = if (research != null) {
                    "Answered using online snippets · check the linked sources for full context."
                } else {
                    "Answered on-device · your prompt was not sent to a server."
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                status.text = "ISAGI error: ${error.message ?: "unknown error"}"
                appendMessage("ISAGI", "I couldn't complete that request. Check your connection if it needed online research, or try again.")
            } finally {
                sendButton.isEnabled = isModelReady()
                downloadButton.isEnabled = !isModelReady()
            }
        }
    }

    private fun appendMessage(speaker: String, message: String) {
        transcript.append("\n\n$speaker:\n$message")
    }

    private fun loadConversation() {
        val stored = getSharedPreferences(CHAT_PREFS, MODE_PRIVATE).getString(CHAT_HISTORY, null) ?: return
        try {
            val array = JSONArray(stored)
            for (index in 0 until array.length()) {
                val item = array.getJSONObject(index)
                conversation.add(item.optString("user") to item.optString("assistant"))
            }
        } catch (_: Exception) {
            conversation.clear()
        }
    }

    private fun trimAndSaveConversation() {
        while (conversation.size > MAX_TURNS) conversation.removeAt(0)
        val array = JSONArray()
        conversation.forEach { (user, assistant) ->
            array.put(JSONObject().put("user", user).put("assistant", assistant))
        }
        getSharedPreferences(CHAT_PREFS, MODE_PRIVATE).edit().putString(CHAT_HISTORY, array.toString()).apply()
    }

    private fun startVoiceInput() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to ISAGI")
        }
        try {
            @Suppress("DEPRECATION")
            startActivityForResult(intent, REQUEST_VOICE)
        } catch (_: Exception) {
            status.text = "No speech recognition app is available. You can still type."
        }
    }

    @Deprecated("Android activity result callback")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_VOICE && resultCode == RESULT_OK) {
            val phrase = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty()
            if (phrase.isNotBlank()) {
                promptInput.setText(phrase)
                sendPrompt()
            }
        }
    }

    private fun speakResponse(message: String) {
        if (message.isNotBlank()) tts?.speak(message, TextToSpeech.QUEUE_FLUSH, null, "isagi-answer")
    }

    override fun onInit(statusCode: Int) {
        if (statusCode == TextToSpeech.SUCCESS) tts?.language = Locale.getDefault()
    }

    override fun onDestroy() {
        activityScope.cancel()
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_INITIAL_PROMPT = "ai.isagi.assistant.INITIAL_PROMPT"
        private const val CHAT_PREFS = "isagi_chat_history"
        private const val CHAT_HISTORY = "turns"
        private const val MAX_TURNS = 12
        private const val REQUEST_VOICE = 5201
        private const val MODEL_FILE_NAME = "qwen2.5-0.5b-instruct-q4_k_m.gguf"
        private const val MIN_MODEL_BYTES = 350_000_000L
        private const val MODEL_URL =
            "https://huggingface.co/bartowski/Qwen2.5-0.5B-Instruct-GGUF/resolve/main/Qwen2.5-0.5B-Instruct-Q4_K_M.gguf"
        private val LOCAL_SYSTEM_PROMPT = IsagiCoreIdentity.SYSTEM_PROMPT + """

INDEPENDENT ASSISTANT BEHAVIOUR
Always try to give a useful answer to the user's request. If the request is unclear, state the assumption or ask one concise clarification. Think through the goal, alternatives, risks and practical next step before answering. Offer an original idea when it genuinely improves the result. For app and design requests, consider visual hierarchy, purposeful motion, accessibility, performance and delightful details. For code, explain assumptions and include test ideas. Do not pretend to browse, execute code, edit files, control apps or complete tasks. This local model cannot access the internet or execute code; say so when relevant unless an online research context is provided. Do not reveal hidden chain-of-thought; give a concise explanation of conclusions.
"""
    }
}
