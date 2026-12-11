package com.instinct.callloop.telecom

import android.os.Build
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.InCallService
import com.instinct.callloop.CallLoopApp
import com.instinct.callloop.service.NotificationHelper

class LoopInCallService : InCallService() {

    override fun onCreate() {
        super.onCreate()
        try {
            CallManager.attachService(this)
        } catch (t: Throwable) {
            CallLoopApp.saveCrashLog(this, t)
        }
    }

    override fun onDestroy() {
        try {
            CallManager.detachService()
        } catch (t: Throwable) {
            CallLoopApp.saveCrashLog(this, t)
        }
        super.onDestroy()
    }

    override fun onCallAdded(call: Call) {
        super.onCallAdded(call)
        try {
            CallManager.onCallAdded(call)

            val isIncoming = call.state == Call.STATE_RINGING ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                    call.details.callDirection == Call.Details.DIRECTION_INCOMING)

            // RULE 2: Never open any screen by itself — notification only for both incoming and loop calls.
            if (isIncoming) {
                val caller = call.details?.handle?.schemeSpecificPart ?: "Unknown Number"
                NotificationHelper.showIncomingCallBanner(this, caller)
            } else {
                NotificationHelper.repostLoopNotificationIfRunning(this)
            }
        } catch (t: Throwable) {
            CallLoopApp.saveCrashLog(this, t)
        }
    }

    override fun onCallRemoved(call: Call) {
        super.onCallRemoved(call)
        try {
            CallManager.onCallRemoved(call)
            if (!CallManager.uiState.value.isIncomingRinging) {
                NotificationHelper.dismissIncomingCallBanner(this)
            }
            NotificationHelper.repostLoopNotificationIfRunning(this)
        } catch (t: Throwable) {
            CallLoopApp.saveCrashLog(this, t)
        }
    }

    override fun onCallAudioStateChanged(audioState: CallAudioState) {
        super.onCallAudioStateChanged(audioState)
        try {
            CallManager.onAudioStateChanged(audioState)
            NotificationHelper.repostLoopNotificationIfRunning(this)
        } catch (t: Throwable) {
            CallLoopApp.saveCrashLog(this, t)
        }
    }
}
