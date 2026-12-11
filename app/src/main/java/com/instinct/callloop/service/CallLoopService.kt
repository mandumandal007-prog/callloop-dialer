package com.instinct.callloop.service

import android.Manifest
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.telecom.TelecomManager
import androidx.core.content.ContextCompat
import com.instinct.callloop.CallLoopApp
import com.instinct.callloop.data.PreferencesManager
import com.instinct.callloop.model.LoopConfig
import com.instinct.callloop.model.LoopRuntimeState
import com.instinct.callloop.model.TimerMode
import com.instinct.callloop.model.formatCountdown
import com.instinct.callloop.telecom.CallManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class CallLoopService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var loopJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private lateinit var prefs: PreferencesManager

    override fun onCreate() {
        super.onCreate()
        try {
            prefs = PreferencesManager.getInstance(this)
            NotificationHelper.createChannels(this)
            bindCallManagerHooks()
        } catch (t: Throwable) {
            CallLoopApp.saveCrashLog(this, t)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START_LOOP -> startLoop()
            ACTION_STOP_LOOP -> stopLoop()
            ACTION_TOGGLE_MUTE -> {
                CallManager.toggleMute()
                refreshNotification()
            }
            ACTION_TOGGLE_SPEAKER -> {
                CallManager.toggleSpeaker()
                refreshNotification()
            }
            ACTION_CUT_CALL -> {
                CallManager.disconnectPrimaryCall()
                refreshNotification()
            }
            ACTION_ANSWER_INCOMING -> {
                CallManager.answerIncomingCall(this)
                refreshNotification()
            }
            ACTION_DECLINE_INCOMING -> {
                CallManager.declineIncomingCall(this)
                refreshNotification()
            }
            ACTION_REFRESH_NOTIFICATION -> refreshNotification()
        }
        return START_STICKY
    }

    private fun bindCallManagerHooks() {
        CallManager.onLoopCallConnected = {
            val cfg = prefs.loadConfig()
            // Apply automatic switches on loop call connect
            if (cfg.autoMuteEnabled) CallManager.setMuted(true)
            if (cfg.autoSpeakerEnabled) CallManager.setSpeaker(true)
            if (cfg.autoHoldEnabled) CallManager.setHold(true)
            refreshNotification()
        }

        CallManager.onCallStateChanged = {
            if (_runtimeState.value.isRunning) {
                refreshNotification()
            }
        }

        CallManager.onIncomingCallArrived = { caller ->
            NotificationHelper.showIncomingCallBanner(this, caller)
            if (_runtimeState.value.isRunning) {
                _runtimeState.value = _runtimeState.value.copy(
                    isPausedForIncoming = true,
                    statusText = "Incoming call — loop ruka hai"
                )
                refreshNotification()
            }
        }

        CallManager.onIncomingCallDismissed = {
            NotificationHelper.dismissIncomingCallBanner(this)
            if (_runtimeState.value.isRunning && !CallManager.hasAnyIncomingOrExternalCall()) {
                _runtimeState.value = _runtimeState.value.copy(isPausedForIncoming = false)
                refreshNotification()
            }
        }
    }

    private fun startLoop() {
        val cfg = prefs.loadConfig()
        if (cfg.phoneNumber.isBlank()) {
            _runtimeState.value = LoopRuntimeState(
                isRunning = false,
                statusText = "Pehle phone number daalein"
            )
            return
        }

        acquireWakeLock()
        prefs.setLoopRunningFlag(true)

        _runtimeState.value = LoopRuntimeState(
            isRunning = true,
            callCount = 0,
            secondsRemaining = 0L,
            statusText = "Loop shuru ho raha hai..."
        )

        val notif = NotificationHelper.buildLoopNotification(
            this,
            _runtimeState.value,
            CallManager.uiState.value
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NotificationHelper.NOTIF_ID_LOOP,
                notif,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_PHONE_CALL
            )
        } else {
            startForeground(NotificationHelper.NOTIF_ID_LOOP, notif)
        }

        loopJob?.cancel()
        loopJob = serviceScope.launch {
            runCallLoop()
        }
    }

    private suspend fun runCallLoop() {
        var completedCalls = 0

        while (serviceScope.isActive && _runtimeState.value.isRunning) {
            val cfg = prefs.loadConfig()

            // Stop if maxCalls limit reached (0 = infinite)
            if (cfg.maxCalls > 0 && completedCalls >= cfg.maxCalls) {
                stopLoop("Target poora hua ($completedCalls calls)")
                return
            }

            // RULE 5: Pause while any incoming / external call is active
            if (CallManager.hasAnyIncomingOrExternalCall()) {
                _runtimeState.value = _runtimeState.value.copy(
                    isPausedForIncoming = true,
                    statusText = "Incoming call — loop ruka hai"
                )
                refreshNotification()
                delay(1000L)
                continue
            } else if (_runtimeState.value.isPausedForIncoming) {
                _runtimeState.value = _runtimeState.value.copy(isPausedForIncoming = false)
            }

            // Data Check switch
            if (cfg.dataCheckEnabled && !isInternetAvailable()) {
                _runtimeState.value = _runtimeState.value.copy(
                    isWaitingForData = true,
                    statusText = "Data band hai — intezaar..."
                )
                refreshNotification()
                delay(3000L)
                continue
            } else if (_runtimeState.value.isWaitingForData) {
                _runtimeState.value = _runtimeState.value.copy(isWaitingForData = false)
            }

            // Place the loop call
            completedCalls += 1
            val intervalSeconds = (cfg.intervalMinutes * 60.0).toLong().coerceAtLeast(5L)

            _runtimeState.value = _runtimeState.value.copy(
                callCount = completedCalls,
                secondsRemaining = if (cfg.timerMode == TimerMode.ON_CALL_START) intervalSeconds else 0L,
                statusText = if (cfg.timerMode == TimerMode.ON_CALL_START) {
                    "Agli call ${formatCountdown(intervalSeconds)} me (#${completedCalls + 1})"
                } else {
                    "Call #$completedCalls chal rahi hai..."
                }
            )
            refreshNotification()

            val placed = placeOutgoingCall(cfg.phoneNumber)
            if (!placed) {
                stopLoop("Call permission nahi mili")
                return
            }

            // Give Telecom a moment to register the outgoing call
            delay(2000L)

            if (cfg.timerMode == TimerMode.ON_CALL_START) {
                // Mode (b): Timer starts WITH the call
                runCountdown(
                    totalSeconds = intervalSeconds,
                    nextCallNumber = completedCalls + 1,
                    cfg = cfg,
                    allowAutoCutAtEnd = true
                )
            } else {
                // Mode (a): Wait for call to end, THEN start timer
                var callElapsed = 0L
                while (serviceScope.isActive && _runtimeState.value.isRunning && CallManager.hasActiveLoopCall()) {
                    if (CallManager.hasAnyIncomingOrExternalCall()) {
                        // Never auto-cut while incoming call is active
                        delay(1000L)
                        continue
                    }
                    callElapsed += 1
                    val liveCfg = prefs.loadConfig()
                    if (liveCfg.autoCutEnabled && callElapsed >= intervalSeconds) {
                        CallManager.disconnectLoopCallIfSafe()
                        break
                    }
                    _runtimeState.value = _runtimeState.value.copy(
                        secondsRemaining = 0L,
                        statusText = "Call #$completedCalls chal rahi hai"
                    )
                    refreshNotification()
                    delay(1000L)
                }

                // Now start post-call countdown
                if (serviceScope.isActive && _runtimeState.value.isRunning) {
                    runCountdown(
                        totalSeconds = intervalSeconds,
                        nextCallNumber = completedCalls + 1,
                        cfg = prefs.loadConfig(),
                        allowAutoCutAtEnd = false
                    )
                }
            }
        }
    }

    private suspend fun runCountdown(
        totalSeconds: Long,
        nextCallNumber: Int,
        cfg: LoopConfig,
        allowAutoCutAtEnd: Boolean
    ) {
        var remaining = totalSeconds
        while (remaining > 0 && serviceScope.isActive && _runtimeState.value.isRunning) {
            if (CallManager.hasAnyIncomingOrExternalCall()) {
                // RULE 5: Pause countdown & disable auto-cut while user is on an incoming call
                _runtimeState.value = _runtimeState.value.copy(
                    isPausedForIncoming = true,
                    statusText = "Incoming call — loop ruka hai"
                )
                refreshNotification()
                delay(1000L)
                continue
            }

            _runtimeState.value = _runtimeState.value.copy(
                isPausedForIncoming = false,
                secondsRemaining = remaining,
                statusText = "Agli call ${formatCountdown(remaining)} me (#$nextCallNumber)"
            )
            refreshNotification()
            delay(1000L)
            remaining -= 1
        }

        // Auto-cut ONLY if enabled, safe (no incoming call), and loop still running
        val liveCfg = prefs.loadConfig()
        if (allowAutoCutAtEnd && liveCfg.autoCutEnabled && _runtimeState.value.isRunning) {
            if (!CallManager.hasAnyIncomingOrExternalCall() && CallManager.hasActiveLoopCall()) {
                CallManager.disconnectLoopCallIfSafe()
                delay(1200L)
            }
        }
    }

    private fun placeOutgoingCall(rawNumber: String): Boolean {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CALL_PHONE)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        val clean = rawNumber.trim()
        val uri = Uri.fromParts("tel", clean, null)
        CallManager.markExpectingLoopOutgoingCall()

        val telecomManager = getSystemService(TelecomManager::class.java)
        return try {
            if (telecomManager != null) {
                telecomManager.placeCall(uri, null)
            } else {
                val intent = Intent(Intent.ACTION_CALL, uri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                startActivity(intent)
            }
            true
        } catch (_: SecurityException) {
            false
        } catch (_: Exception) {
            false
        }
    }

    private fun isInternetAvailable(): Boolean {
        val cm = getSystemService(ConnectivityManager::class.java) ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    private fun stopLoop(finalStatus: String = "Loop band hai") {
        loopJob?.cancel()
        loopJob = null
        prefs.setLoopRunningFlag(false)
        releaseWakeLock()

        _runtimeState.value = LoopRuntimeState(
            isRunning = false,
            callCount = _runtimeState.value.callCount,
            secondsRemaining = 0L,
            statusText = finalStatus
        )

        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun refreshNotification() {
        if (!_runtimeState.value.isRunning) return
        val nm = getSystemService(NotificationManager::class.java) ?: return
        val notif = NotificationHelper.buildLoopNotification(
            this,
            _runtimeState.value,
            CallManager.uiState.value
        )
        nm.notify(NotificationHelper.NOTIF_ID_LOOP, notif)
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        val pm = getSystemService(PowerManager::class.java)
        wakeLock = pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "CallLoopDialer::LoopWakeLock")?.apply {
            acquire(6 * 60 * 60 * 1000L) // up to 6 hours, released on STOP
        }
    }

    private fun releaseWakeLock() {
        wakeLock?.let {
            if (it.isHeld) it.release()
        }
        wakeLock = null
    }

    override fun onDestroy() {
        releaseWakeLock()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START_LOOP = "com.instinct.callloop.ACTION_START_LOOP"
        const val ACTION_STOP_LOOP = "com.instinct.callloop.ACTION_STOP_LOOP"
        const val ACTION_TOGGLE_MUTE = "com.instinct.callloop.ACTION_TOGGLE_MUTE"
        const val ACTION_TOGGLE_SPEAKER = "com.instinct.callloop.ACTION_TOGGLE_SPEAKER"
        const val ACTION_CUT_CALL = "com.instinct.callloop.ACTION_CUT_CALL"
        const val ACTION_ANSWER_INCOMING = "com.instinct.callloop.ACTION_ANSWER_INCOMING"
        const val ACTION_DECLINE_INCOMING = "com.instinct.callloop.ACTION_DECLINE_INCOMING"
        const val ACTION_REFRESH_NOTIFICATION = "com.instinct.callloop.ACTION_REFRESH_NOTIFICATION"

        private val _runtimeState = MutableStateFlow(LoopRuntimeState())
        val runtimeState: StateFlow<LoopRuntimeState> = _runtimeState.asStateFlow()

        fun startLoop(context: Context) {
            val intent = Intent(context, CallLoopService::class.java).apply {
                action = ACTION_START_LOOP
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stopLoop(context: Context) {
            val intent = Intent(context, CallLoopService::class.java).apply {
                action = ACTION_STOP_LOOP
            }
            context.startService(intent)
        }
    }
}
