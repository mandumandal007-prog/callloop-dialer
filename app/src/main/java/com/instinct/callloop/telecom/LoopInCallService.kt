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
            IncomingRinger.stop(this)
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

            // Notification only for both incoming and loop calls (never auto-launch activity)
            if (isIncoming) {
                val caller = call.details?.handle?.schemeSpecificPart ?: "Unknown Number"
                IncomingRinger.start(this)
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
                IncomingRinger.stop(this)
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
