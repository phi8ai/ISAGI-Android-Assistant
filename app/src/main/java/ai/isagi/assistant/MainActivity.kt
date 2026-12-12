package ai.isagi.assistant

import android.app.Activity
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.util.Locale

class MainActivity : Activity(), TextToSpeech.OnInitListener {
    private lateinit var output: TextView
    private var tts: TextToSpeech? = null
    private val requestAssistant = 4101
    private val requestAudio = 4102
    private val requestSpeech = 4103

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(28, 36, 28, 28)
            setBackgroundColor(android.graphics.Color.rgb(10, 10, 14))
        }
        val title = TextView(this).apply {
            text = "ISAGI"
            textSize = 34f
            setTextColor(android.graphics.Color.WHITE)
            gravity = Gravity.CENTER
        }
        val subtitle = TextView(this).apply {
            text = "Your second self. Think clearly. Act deliberately."
            textSize = 15f
            gravity = Gravity.CENTER
            setTextColor(android.graphics.Color.LTGRAY)
            setPadding(0, 12, 0, 28)
        }
        output = TextView(this).apply {
            text = "ISAGI is ready. Voice starts only when you tap the button. Your saved notes stay on this device."
            textSize = 17f
            setTextColor(android.graphics.Color.WHITE)
            setPadding(18, 22, 18, 22)
            setBackgroundColor(android.graphics.Color.rgb(28, 25, 36))
        }
        val scroll = ScrollView(this).apply { addView(output) }
        root.addView(title)
        root.addView(subtitle)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(makeButton("Set as default assistant") { requestAssistantRole() })
        root.addView(makeButton("Speak to ISAGI") { startVoiceInput() })
        root.addView(makeButton("Open offline AI chat") {
            startActivity(Intent(this, LocalAiChatActivity::class.java))
        })
        val commandInput = EditText(this).apply {
            hint = "Type a command… e.g. Remember my goal is to practise daily"
            setTextColor(android.graphics.Color.WHITE)
            setHintTextColor(android.graphics.Color.GRAY)
            setSingleLine(false)
            minLines = 2
            setPadding(18, 14, 18, 14)
            setBackgroundColor(android.graphics.Color.rgb(28, 25, 36))
        }
        root.addView(commandInput)
        root.addView(makeButton("Send command") {
            val phrase = commandInput.text.toString().trim()
            if (phrase.isBlank()) {
                output.text = "Type a command first."
            } else {
                val result = CommandRouter(this, MemoryStore(this)).handle(phrase)
                if (result != null) {
                    output.text = "You: $phrase\n\nISAGI: ${result.message}"
                    speak(result.message)
                } else {
                    output.text = "You: $phrase\n\nISAGI: I can handle saved-memory commands and opening the alarm screen right now. Open-ended AI chat is available in the offline AI chat screen."
                    speak("Open the offline AI chat screen for a conversational response.")
                }
            }
        })
        root.addView(makeButton("Read response aloud") { speak(output.text.toString()) })

        val memoryTitle = TextView(this).apply {
            text = "PRIVATE MEMORY · STORED ON THIS PHONE"
            textSize = 13f
            setTextColor(android.graphics.Color.LTGRAY)
            setPadding(0, 24, 0, 8)
        }
        val memoryInput = EditText(this).apply {
            hint = "A goal, preference, or note to remember"
            setTextColor(android.graphics.Color.WHITE)
            setHintTextColor(android.graphics.Color.GRAY)
            setSingleLine(false)
            setBackgroundColor(android.graphics.Color.rgb(28, 25, 36))
        }
        val memoryStore = MemoryStore(this)
        val memoryView = TextView(this).apply {
            textSize = 14f
            setTextColor(android.graphics.Color.LTGRAY)
            setPadding(0, 8, 0, 8)
        }
        fun refreshMemory() {
            val saved = memoryStore.all()
            memoryView.text = if (saved.isEmpty()) "No saved notes yet." else saved.mapIndexed { index, note -> "${index + 1}. $note" }.joinToString("\n")
        }
        root.addView(memoryTitle)
        root.addView(memoryInput)
        root.addView(makeButton("Save to private memory") {
            val note = memoryInput.text.toString()
            if (memoryStore.add(note)) {
                memoryInput.text.clear()
                refreshMemory()
                output.text = "Saved on this phone. You can review or clear your notes here."
            } else {
                output.text = "Enter a note of up to 500 characters."
            }
        })
        root.addView(memoryView)
        root.addView(makeButton("Clear all saved memory") {
            memoryStore.clear()
            refreshMemory()
            output.text = "Your saved notes were cleared from this app."
        })
        refreshMemory()
        setContentView(root)
    }

    private fun makeButton(label: String, action: () -> Unit): Button = Button(this).apply {
        text = label
        setOnClickListener { action() }
    }

    private fun requestAssistantRole() {
        val manager = getSystemService(Context.ROLE_SERVICE) as RoleManager
        if (!manager.isRoleAvailable(RoleManager.ROLE_ASSISTANT)) {
            output.text = "This Android version does not expose the assistant role. You can still use ISAGI from its app icon."
            return
        }
        if (manager.isRoleHeld(RoleManager.ROLE_ASSISTANT)) {
            output.text = "ISAGI is already your default assistant."
            return
        }
        @Suppress("DEPRECATION")
        startActivityForResult(manager.createRequestRoleIntent(RoleManager.ROLE_ASSISTANT), requestAssistant)
    }

    private fun startVoiceInput() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            output.text = "Speech recognition is not available on this device."
            return
        }
        if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(android.Manifest.permission.RECORD_AUDIO), requestAudio)
            return
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to ISAGI")
        }
        @Suppress("DEPRECATION")
        startActivityForResult(intent, requestSpeech)
    }

    @Deprecated("Android activity result callback")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == requestAssistant && resultCode == RESULT_OK) {
            output.text = "ISAGI is now selected as your default assistant. Android controls when it can be invoked."
        } else if (requestCode == requestSpeech && resultCode == RESULT_OK) {
            val phrase = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty()
            if (phrase.isNotBlank()) {
                val commandResult = CommandRouter(this, MemoryStore(this)).handle(phrase)
                if (commandResult != null) {
                    output.text = "You said: $phrase\n\n${commandResult.message}"
                    speak(commandResult.message)
                } else {
                    output.text = "You said: $phrase\n\nOpen the offline AI chat screen for a conversational response."
                    speak("Open the offline AI chat screen for a conversational response.")
                }
            }
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == requestAudio && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) startVoiceInput()
        else if (requestCode == requestAudio) output.text = "Microphone permission was not granted. Text and memory features remain available."
    }

    private fun speak(message: String) {
        tts?.speak(message, TextToSpeech.QUEUE_FLUSH, null, "isagi-response")
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) tts?.language = Locale.getDefault()
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}
