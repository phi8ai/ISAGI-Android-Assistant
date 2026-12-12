package ai.isagi.assistant

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.service.voice.VoiceInteractionSession
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class IsagiVoiceInteractionSession(context: android.content.Context) : VoiceInteractionSession(context) {
    override fun onCreateContentView(): View {
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(28, 30, 28, 30)
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.rgb(20, 16, 34), Color.rgb(8, 8, 13))
            )
        }
        root.addView(TextView(context).apply {
            text = "Φ"
            textSize = 58f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(184, 160, 255))
            typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
        })
        root.addView(TextView(context).apply {
            text = "ISAGI"
            textSize = 26f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setPadding(0, 8, 0, 4)
        })
        root.addView(TextView(context).apply {
            text = "Your assistant is ready."
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(Color.LTGRAY)
            setPadding(0, 0, 0, 20)
        })
        root.addView(Button(context).apply {
            text = "TAP TO TALK"
            isAllCaps = false
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                setColor(Color.rgb(105, 76, 220))
                cornerRadius = 48f
            }
            setOnClickListener {
                startVoiceActivity(Intent(context, MainActivity::class.java).apply {
                    putExtra(MainActivity.EXTRA_START_VOICE, true)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                })
            }
        }, LinearLayout.LayoutParams(-1, 58))
        return root
    }
}
