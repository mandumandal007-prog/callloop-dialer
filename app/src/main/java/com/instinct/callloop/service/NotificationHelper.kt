package com.instinct.callloop.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import com.instinct.callloop.CallActivity
import com.instinct.callloop.MainActivity
import com.instinct.callloop.R
import com.instinct.callloop.model.CallUiState
import com.instinct.callloop.model.LoopRuntimeState
import com.instinct.callloop.model.formatCountdown

object NotificationHelper {

    const val CHANNEL_LOOP_ONGOING = "call_loop_ongoing_channel"
    const val CHANNEL_INCOMING_BANNER = "incoming_call_banner_channel"

    const val NOTIF_ID_LOOP = 1001
    const val NOTIF_ID_INCOMING = 1002

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(NotificationManager::class.java) ?: return

            val ongoing = NotificationChannel(
                CHANNEL_LOOP_ONGOING,
                "Call Loop Controls",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Active call controls aur agli call ka countdown"
                setShowBadge(false)
            }

            val incoming = NotificationChannel(
                CHANNEL_INCOMING_BANNER,
                "Incoming Call Banner",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Call aane par upar notification banner (full screen nahi khulta)"
                enableVibration(true)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }

            nm.createNotificationChannel(ongoing)
            nm.createNotificationChannel(incoming)
        }
    }

    fun buildLoopNotification(
        context: Context,
        loopState: LoopRuntimeState,
        callState: CallUiState
    ): Notification {
        val countdownLabel = when {
            loopState.isPausedForIncoming -> "Incoming call — loop ruka hua hai"
            loopState.isWaitingForData -> "Data band hai — wait kar raha hai"
            loopState.secondsRemaining > 0 ->
                "Agli call ${formatCountdown(loopState.secondsRemaining)} me (#${loopState.callCount + 1})"
            else -> loopState.statusText
        }

        val contentIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, if (callState.hasActiveCall) CallActivity::class.java else MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_LOOP_ONGOING)
            .setSmallIcon(R.drawable.ic_phone)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setContentIntent(contentIntent)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)

        if (callState.hasActiveCall) {
            // Jab call chalu ho: teen gol button - Mute/Unmute, Speaker, Cut
            val views = RemoteViews(context.packageName, R.layout.notification_active_call)
            val titleText = if (callState.displayNumber.isNotBlank()) {
                "Call chalu hai • ${callState.displayNumber}"
            } else {
                "Call chalu hai"
            }
            views.setTextViewText(R.id.tv_notif_title, titleText)
            views.setTextViewText(R.id.tv_notif_countdown, countdownLabel)

            // Mute button state
            if (callState.isMuted) {
                views.setInt(R.id.iv_notif_mute, "setBackgroundResource", R.drawable.bg_notif_circle_active)
                views.setImageViewResource(R.id.iv_notif_mute, R.drawable.ic_mic_off)
                views.setTextViewText(R.id.tv_notif_mute, "Unmute")
            } else {
                views.setInt(R.id.iv_notif_mute, "setBackgroundResource", R.drawable.bg_notif_circle)
                views.setImageViewResource(R.id.iv_notif_mute, R.drawable.ic_mic)
                views.setTextViewText(R.id.tv_notif_mute, "Mute")
            }

            // Speaker button state (filled when ON)
            if (callState.isSpeakerOn) {
                views.setInt(R.id.iv_notif_speaker, "setBackgroundResource", R.drawable.bg_notif_circle_active)
            } else {
                views.setInt(R.id.iv_notif_speaker, "setBackgroundResource", R.drawable.bg_notif_circle)
            }

            views.setOnClickPendingIntent(
                R.id.btn_notif_mute,
                serviceActionIntent(context, CallLoopService.ACTION_TOGGLE_MUTE, 101)
            )
            views.setOnClickPendingIntent(
                R.id.btn_notif_speaker,
                serviceActionIntent(context, CallLoopService.ACTION_TOGGLE_SPEAKER, 102)
            )
            views.setOnClickPendingIntent(
                R.id.btn_notif_cut,
                serviceActionIntent(context, CallLoopService.ACTION_CUT_CALL, 103)
            )

            builder.setCustomContentView(views)
            builder.setCustomBigContentView(views)
        } else {
            // Jab loop ruka ho (agli call ka wait): sirf ek STOP button + countdown
            val views = RemoteViews(context.packageName, R.layout.notification_waiting)
            views.setTextViewText(R.id.tv_wait_title, "Call Loop chalu hai")
            views.setTextViewText(R.id.tv_wait_countdown, countdownLabel)
            views.setOnClickPendingIntent(
                R.id.btn_notif_stop,
                serviceActionIntent(context, CallLoopService.ACTION_STOP_LOOP, 104)
            )

            builder.setCustomContentView(views)
            builder.setCustomBigContentView(views)
        }

        return builder.build()
    }

    /**
     * RULE 5: Call aane par kabhi full screen na khule.
     * Sirf upar notification banner aaye, Answer aur Decline ke saath.
     */
    fun showIncomingCallBanner(context: Context, callerNumber: String) {
        val answerIntent = serviceActionIntent(context, CallLoopService.ACTION_ANSWER_INCOMING, 201)
        val declineIntent = serviceActionIntent(context, CallLoopService.ACTION_DECLINE_INCOMING, 202)

        val notification = NotificationCompat.Builder(context, CHANNEL_INCOMING_BANNER)
            .setSmallIcon(R.drawable.ic_phone)
            .setContentTitle("Incoming call")
            .setContentText(callerNumber)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setOngoing(true)
            .setAutoCancel(false)
            // Intentionally NO setFullScreenIntent(...) so screen never pops open automatically!
            .addAction(R.drawable.ic_phone, "Answer", answerIntent)
            .addAction(R.drawable.ic_call_end, "Decline", declineIntent)
            .build()

        val nm = context.getSystemService(NotificationManager::class.java)
        nm?.notify(NOTIF_ID_INCOMING, notification)
    }

    fun dismissIncomingCallBanner(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm?.cancel(NOTIF_ID_INCOMING)
    }

    private fun serviceActionIntent(context: Context, action: String, reqCode: Int): PendingIntent {
        val intent = Intent(context, CallLoopService::class.java).apply {
            this.action = action
        }
        return PendingIntent.getService(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
