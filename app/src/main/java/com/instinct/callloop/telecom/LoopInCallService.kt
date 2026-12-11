package com.instinct.callloop.telecom

import android.content.Intent
import android.os.Build
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.InCallService
import com.instinct.callloop.CallActivity
import com.instinct.callloop.data.PreferencesManager
import com.instinct.callloop.model.LoopScreenMode
import com.instinct.callloop.service.CallLoopService
import com.instinct.callloop.service.NotificationHelper

class LoopInCallService : InCallService() {

    override fun onCreate() {
        super.onCreate()
        CallManager.attachService(this)
    }

    override fun onDestroy() {
        CallManager.detachService()
        super.onDestroy()
    }

    override fun onCallAdded(call: Call) {
        super.onCallAdded(call)
        CallManager.onCallAdded(call)

        val isIncoming = call.state == Call.STATE_RINGING ||
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                call.details.callDirection == Call.Details.DIRECTION_INCOMING)

        if (isIncoming) {
            // RULE 5: Kabhi full screen apne aap na khule. Sirf upar notification banner aaye!
            val caller = call.details?.handle?.schemeSpecificPart ?: "Unknown Number"
            NotificationHelper.showIncomingCallBanner(this, caller)
        } else {
            // Outgoing call: open CallActivity ONLY if loop is running AND user chose Full Card
            val prefs = PreferencesManager.getInstance(this).loadConfig()
            val loopRunning = CallLoopService.runtimeState.value.isRunning
            if (loopRunning && prefs.loopScreenMode == LoopScreenMode.FULL_CARD) {
                val intent = Intent(this, CallActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                }
                startActivity(intent)
            }
        }
    }

    override fun onCallRemoved(call: Call) {
        super.onCallRemoved(call)
        CallManager.onCallRemoved(call)
        if (!CallManager.uiState.value.isIncomingRinging) {
            NotificationHelper.dismissIncomingCallBanner(this)
        }
    }

    override fun onCallAudioStateChanged(audioState: CallAudioState) {
        super.onCallAudioStateChanged(audioState)
        CallManager.onAudioStateChanged(audioState)
    }
}
