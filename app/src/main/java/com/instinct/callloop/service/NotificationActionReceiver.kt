package com.instinct.callloop.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.instinct.callloop.CallLoopApp
import com.instinct.callloop.telecom.CallManager
import com.instinct.callloop.telecom.IncomingRinger

/**
 * Handles all notification button clicks without ever starting an Activity.
 * Calls the exact same mute / speaker / cut / answer / decline / stop paths
 * used by the in-call screen, then re-posts the notification immediately.
 */
class NotificationActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        try {
            when (intent?.action) {
                CallLoopService.ACTION_TOGGLE_MUTE -> {
                    CallManager.toggleMute()
                    NotificationHelper.repostLoopNotificationIfRunning(context)
                }
                CallLoopService.ACTION_TOGGLE_SPEAKER -> {
                    CallManager.toggleSpeaker()
                    NotificationHelper.repostLoopNotificationIfRunning(context)
                }
                CallLoopService.ACTION_CUT_CALL -> {
                    IncomingRinger.stop(context)
                    CallManager.disconnectPrimaryCall()
                    NotificationHelper.repostLoopNotificationIfRunning(context)
                }
                CallLoopService.ACTION_ANSWER_INCOMING -> {
                    IncomingRinger.stop(context)
                    CallManager.answerIncomingCall(context)
                    NotificationHelper.dismissIncomingCallBanner(context)
                    NotificationHelper.repostLoopNotificationIfRunning(context)
                }
                CallLoopService.ACTION_DECLINE_INCOMING -> {
                    IncomingRinger.stop(context)
                    CallManager.declineIncomingCall(context)
                    NotificationHelper.dismissIncomingCallBanner(context)
                    NotificationHelper.repostLoopNotificationIfRunning(context)
                }
                CallLoopService.ACTION_STOP_LOOP -> {
                    CallLoopService.stopLoop(context)
                }
            }
        } catch (t: Throwable) {
            CallLoopApp.saveCrashLog(context, t)
        }
    }
}
