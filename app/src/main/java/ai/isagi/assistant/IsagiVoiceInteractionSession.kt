package ai.isagi.assistant

import android.service.voice.VoiceInteractionSession
import android.view.Gravity
import android.view.View
import android.widget.TextView

class IsagiVoiceInteractionSession(context: android.content.Context) : VoiceInteractionSession(context) {
    override fun onCreateContentView(): View = TextView(context).apply {
        text = "ISAGI\n\nYour assistant is ready. Open ISAGI to start a voice conversation."
        textSize = 20f
        gravity = Gravity.CENTER
        setPadding(40, 48, 40, 48)
        setTextColor(android.graphics.Color.WHITE)
        setBackgroundColor(android.graphics.Color.rgb(18, 16, 25))
    }
}
