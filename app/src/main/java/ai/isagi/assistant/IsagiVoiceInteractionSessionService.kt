package ai.isagi.assistant

import android.service.voice.VoiceInteractionSession
import android.service.voice.VoiceInteractionSessionService

class IsagiVoiceInteractionSessionService : VoiceInteractionSessionService() {
    override fun onNewSession(args: android.os.Bundle): VoiceInteractionSession = IsagiVoiceInteractionSession(this)
}
