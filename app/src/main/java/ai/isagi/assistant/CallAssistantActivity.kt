package ai.isagi.assistant

import android.app.Activity
import android.app.role.RoleManager
import android.content.Context
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView

class CallAssistantActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var busySwitch: Switch

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 28, 24, 24)
            setBackgroundColor(Color.rgb(10, 10, 14))
        }
        val title = TextView(this).apply {
            text = "ISAGI · CALL ASSISTANT"
            textSize = 23f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setPadding(0, 8, 0, 20)
        }
        status = TextView(this).apply {
            textSize = 15f
            setTextColor(Color.LTGRAY)
            setPadding(0, 12, 0, 18)
        }
        busySwitch = Switch(this).apply {
            text = "Busy mode · screen incoming calls"
            setTextColor(Color.WHITE)
            isChecked = callPrefs().getBoolean(KEY_BUSY_MODE, false)
            setOnCheckedChangeListener { _, enabled ->
                callPrefs().edit().putBoolean(KEY_BUSY_MODE, enabled).apply()
                refreshStatus()
            }
        }
        val explanation = TextView(this).apply {
            text = "When Busy mode is on and ISAGI is selected as your call-screening app, Android can decline incoming calls. If your mobile carrier routes declined calls to voicemail, callers may be able to leave a message there. Voicemail availability and behaviour depend on your carrier. ISAGI cannot answer a normal cellular call or play a custom spoken greeting from this screening service."
            textSize = 14f
            setTextColor(Color.LTGRAY)
            setPadding(0, 18, 0, 18)
        }
        root.addView(title)
        root.addView(status)
        root.addView(busySwitch)
        root.addView(explanation)
        root.addView(makeButton("Set ISAGI as call-screening app") { requestCallScreeningRole() })
        root.addView(makeButton("Open ISAGI main screen") { finish() })
        setContentView(root)
        refreshStatus()
    }

    private fun callPrefs() = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun refreshStatus() {
        val manager = getSystemService(Context.ROLE_SERVICE) as RoleManager
        val roleHeld = manager.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING) &&
            manager.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)
        val busy = callPrefs().getBoolean(KEY_BUSY_MODE, false)
        status.text = when {
            !manager.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING) ->
                "This Android device does not expose the call-screening role."
            !roleHeld ->
                "Call-screening permission not granted. Busy mode is saved but cannot screen calls yet."
            busy -> "Call screening is enabled. Incoming calls will be declined while Busy mode is on."
            else -> "ISAGI is registered for call screening. Busy mode is currently off; calls pass through normally."
        }
    }

    private fun requestCallScreeningRole() {
        val manager = getSystemService(Context.ROLE_SERVICE) as RoleManager
        if (!manager.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING)) {
            status.text = "Call screening is not supported by this Android device."
            return
        }
        if (manager.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)) {
            status.text = "ISAGI already has the call-screening role."
            return
        }
        @Suppress("DEPRECATION")
        startActivityForResult(
            manager.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING),
            REQUEST_CALL_ROLE
        )
    }

    @Deprecated("Android activity result callback")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: android.content.Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_CALL_ROLE) {
            refreshStatus()
            if (resultCode == RESULT_OK) status.text = "ISAGI is now selected for call screening. Turn Busy mode on only when you want calls declined."
        }
    }

    private fun makeButton(label: String, action: () -> Unit): Button = Button(this).apply {
        text = label
        setOnClickListener { action() }
    }

    companion object {
        const val PREFS_NAME = "isagi_call_settings"
        const val KEY_BUSY_MODE = "busy_mode_enabled"
        private const val REQUEST_CALL_ROLE = 5101
    }
}
