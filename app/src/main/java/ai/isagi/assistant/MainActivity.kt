package ai.isagi.assistant

import android.animation.ValueAnimator
import android.app.Activity
import android.app.AlertDialog
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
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
    private val memoryStore by lazy { MemoryStore(this) }
    private var refreshMemoryAction: (() -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)
        buildInterface()
        if (intent.getBooleanExtra(EXTRA_START_VOICE, false)) {
            window.decorView.post { startVoiceInput() }
        }
    }

    private fun buildInterface() {
        val scroll = ScrollView(this).apply {
            setBackgroundColor(Color.rgb(8, 8, 13))
            isFillViewport = true
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(22), dp(28), dp(22), dp(30))
        }
        scroll.addView(root)

        val eyebrow = TextView(this).apply {
            text = "PERSONAL INTELLIGENCE"
            textSize = 10f
            letterSpacing = 0.24f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(166, 145, 255))
        }
        val title = TextView(this).apply {
            text = "ISAGI"
            textSize = 38f
            letterSpacing = 0.12f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setPadding(0, dp(5), 0, 0)
            typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
        }
        val subtitle = TextView(this).apply {
            text = "Your second self. Think clearly. Act deliberately."
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(181, 178, 193))
            setPadding(0, dp(6), 0, dp(12))
        }
        root.addView(eyebrow)
        root.addView(title)
        root.addView(subtitle)

        root.addView(PulseOrb(this), LinearLayout.LayoutParams(dp(176), dp(176)).apply {
            gravity = Gravity.CENTER
            topMargin = dp(8)
            bottomMargin = dp(4)
        })
        root.addView(TextView(this).apply {
            text = "TAP TO SPEAK  ·  MICROPHONE ONLY STARTS WHEN YOU ASK"
            textSize = 9f
            letterSpacing = 0.08f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(150, 143, 169))
            setPadding(0, 0, 0, dp(18))
        })

        output = TextView(this).apply {
            text = "ISAGI is ready. Start a voice session or type a request. Your saved notes stay on this phone."
            textSize = 14f
            setTextColor(Color.WHITE)
            setPadding(dp(16), dp(16), dp(16), dp(16))
            background = panelBackground()
        }
        root.addView(output, fullWidth().apply { bottomMargin = dp(14) })

        root.addView(actionButton("TALK TO ISAGI", true) { startVoiceInput() }, buttonParams())
        root.addView(actionButton("OPEN AI CHAT", false) {
            startActivity(Intent(this, LocalAiChatActivity::class.java))
        }, buttonParams())
        root.addView(actionButton("SET AS DEFAULT ASSISTANT", false) { requestAssistantRole() }, buttonParams())
        root.addView(actionButton("CALL ASSISTANT SETTINGS", false) {
            startActivity(Intent(this, CallAssistantActivity::class.java))
        }, buttonParams())

        root.addView(TextView(this).apply {
            text = "PRIVATE MEMORY"
            textSize = 12f
            letterSpacing = 0.14f
            setTextColor(Color.rgb(196, 188, 221))
            setPadding(0, dp(22), 0, dp(8))
        })
        val memoryInput = EditText(this).apply {
            hint = "A goal, preference, or note to remember"
            setTextColor(Color.WHITE)
            setHintTextColor(Color.rgb(137, 132, 151))
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = panelBackground()
            minLines = 2
            maxLines = 3
        }
        root.addView(memoryInput, fullWidth().apply { bottomMargin = dp(10) })
        root.addView(actionButton("SAVE TO PRIVATE MEMORY", false) {
            if (memoryStore.add(memoryInput.text.toString())) {
                memoryInput.text.clear()
                refreshMemoryAction?.invoke()
                output.text = "Saved privately on this phone."
            } else output.text = "Enter a note of up to 500 characters."
        }, buttonParams())

        val memoryView = TextView(this).apply {
            textSize = 13f
            setTextColor(Color.rgb(185, 180, 198))
            setPadding(0, dp(10), 0, dp(8))
        }
        root.addView(memoryView, fullWidth())
        fun refresh() {
            val saved = memoryStore.all()
            memoryView.text = if (saved.isEmpty()) "No saved notes yet." else
                saved.mapIndexed { index, note -> "${index + 1}. $note" }.joinToString("\n")
        }
        refreshMemoryAction = { refresh() }
        refresh()
        root.addView(actionButton("CLEAR SAVED MEMORY", false) {
            AlertDialog.Builder(this)
                .setTitle("Clear private memory?")
                .setMessage("This removes all saved notes from this app on this phone.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Clear") { _, _ ->
                    memoryStore.clear()
                    refresh()
                    output.text = "Saved notes cleared."
                }.show()
        }, buttonParams())
        setContentView(scroll)
    }

    private fun panelBackground() = GradientDrawable().apply {
        setColor(Color.rgb(25, 22, 34))
        cornerRadius = dp(16).toFloat()
        setStroke(dp(1), Color.rgb(53, 45, 72))
    }

    private fun actionButton(label: String, primary: Boolean, action: () -> Unit) =
        android.widget.Button(this).apply {
            text = label
            isAllCaps = false
            textSize = 13f
            letterSpacing = 0.04f
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                setColor(if (primary) Color.rgb(105, 76, 220) else Color.rgb(39, 35, 50))
                cornerRadius = dp(16).toFloat()
                if (!primary) setStroke(dp(1), Color.rgb(73, 62, 97))
            }
            setPadding(dp(12), dp(10), dp(12), dp(10))
            minHeight = dp(54)
            setOnClickListener { action() }
        }

    private fun buttonParams() = fullWidth().apply { topMargin = dp(9) }
    private fun fullWidth() = LinearLayout.LayoutParams(-1, -2)
    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun requestAssistantRole() {
        try {
            val manager = getSystemService(Context.ROLE_SERVICE) as RoleManager
            if (!manager.isRoleAvailable(RoleManager.ROLE_ASSISTANT)) {
                output.text = "This Android build does not expose the assistant role. You can still use ISAGI from its app icon."
                return
            }
            if (manager.isRoleHeld(RoleManager.ROLE_ASSISTANT)) {
                output.text = "ISAGI is already your default assistant."
                return
            }
            @Suppress("DEPRECATION")
            startActivityForResult(manager.createRequestRoleIntent(RoleManager.ROLE_ASSISTANT), requestAssistant)
        } catch (error: Exception) {
            output.text = "Android could not open the assistant-role screen: ${error.message}"
        }
    }

    private fun startVoiceInput() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            output.text = "Speech recognition is not available on this phone. You can still use text chat."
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
        try {
            @Suppress("DEPRECATION")
            startActivityForResult(intent, requestSpeech)
        } catch (_: Exception) {
            output.text = "Could not start speech recognition. Check that a speech service is installed."
        }
    }

    private fun openAiChat(prompt: String) {
        startActivity(Intent(this, LocalAiChatActivity::class.java).apply {
            putExtra(LocalAiChatActivity.EXTRA_INITIAL_PROMPT, prompt)
        })
    }

    @Deprecated("Android activity result callback")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == requestAssistant) {
            output.text = if (resultCode == RESULT_OK) {
                "ISAGI is now selected as your default assistant. Android controls when it can be invoked."
            } else "Assistant selection was cancelled. You can choose ISAGI later in Android Default apps."
        } else if (requestCode == requestSpeech && resultCode == RESULT_OK) {
            val phrase = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty()
            if (phrase.isNotBlank()) {
                output.text = "Heard: $phrase\nOpening ISAGI chat…"
                openAiChat(phrase)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(EXTRA_START_VOICE, false)) startVoiceInput()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == requestAudio && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
            startVoiceInput()
        } else if (requestCode == requestAudio) {
            output.text = "Microphone permission was not granted. Text chat remains available."
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) tts?.language = Locale.getDefault()
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_START_VOICE = "ai.isagi.assistant.START_VOICE"
    }
}

private class PulseOrb(context: Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var pulse = 1f
    private var animator: ValueAnimator? = null

    init { setLayerType(LAYER_TYPE_SOFTWARE, null) }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        animator = ValueAnimator.ofFloat(0.94f, 1.06f).apply {
            duration = 1900
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener {
                pulse = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
        animator = null
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        val radius = minOf(width, height) * 0.34f
        paint.shader = RadialGradient(cx, cy, radius * 1.9f,
            intArrayOf(Color.argb(90, 135, 98, 255), Color.argb(0, 60, 38, 120)),
            floatArrayOf(0.35f, 1f), Shader.TileMode.CLAMP)
        canvas.drawCircle(cx, cy, radius * 1.9f * pulse, paint)
        paint.shader = null
        paint.color = Color.rgb(112, 82, 230)
        paint.setShadowLayer(24f, 0f, 0f, Color.rgb(113, 82, 240))
        canvas.drawCircle(cx, cy, radius * pulse, paint)
        paint.clearShadowLayer()
        paint.color = Color.rgb(20, 17, 31)
        canvas.drawCircle(cx, cy, radius * 0.72f, paint)
        paint.color = Color.rgb(221, 211, 255)
        canvas.drawRoundRect(cx - radius * 0.12f, cy - radius * 0.52f,
            cx + radius * 0.12f, cy + radius * 0.52f, radius * 0.12f, radius * 0.12f, paint)
        paint.color = Color.rgb(160, 135, 255)
        canvas.drawCircle(cx, cy + radius * 0.66f, radius * 0.08f, paint)
    }
}
