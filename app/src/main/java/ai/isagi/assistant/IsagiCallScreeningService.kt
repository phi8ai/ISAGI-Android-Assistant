package ai.isagi.assistant

import android.telecom.Call
import android.telecom.CallScreeningService

/**
 * Uses Android's user-selected call-screening role.
 * Busy mode is opt-in and disabled by default.
 */
class IsagiCallScreeningService : CallScreeningService() {
    override fun onScreenCall(callDetails: Call.Details) {
        val isIncoming = callDetails.callDirection == Call.Details.DIRECTION_INCOMING
        val busyMode = getSharedPreferences(
            CallAssistantActivity.PREFS_NAME,
            MODE_PRIVATE
        ).getBoolean(CallAssistantActivity.KEY_BUSY_MODE, false)

        val shouldDecline = isIncoming && busyMode
        val response = CallResponse.Builder()
            .setDisallowCall(shouldDecline)
            .setRejectCall(shouldDecline)
            .setSkipCallLog(false)
            .setSkipNotification(false)
            .build()

        respondToCall(callDetails, response)
    }
}
