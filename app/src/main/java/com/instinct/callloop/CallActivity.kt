package com.instinct.callloop

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.instinct.callloop.data.PreferencesManager
import com.instinct.callloop.service.CallLoopService
import com.instinct.callloop.telecom.CallManager
import com.instinct.callloop.ui.InCallScreen
import com.instinct.callloop.ui.theme.CallLoopTheme

class CallActivity : ComponentActivity() {

    private lateinit var prefs: PreferencesManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        window.addFlags(
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        )

        prefs = PreferencesManager.getInstance(this)

        setContent {
            val config by prefs.config.collectAsState()
            val callState by CallManager.uiState.collectAsState()
            val loopState by CallLoopService.runtimeState.collectAsState()

            // Close CallActivity automatically once no active call remains
            LaunchedEffect(callState.hasActiveCall) {
                if (!callState.hasActiveCall) {
                    finish()
                }
            }

            CallLoopTheme(themeMode = config.themeMode) {
                InCallScreen(
                    callState = callState,
                    loopState = loopState,
                    onToggleMute = { CallManager.toggleMute() },
                    onToggleSpeaker = { CallManager.toggleSpeaker() },
                    onToggleHold = { CallManager.toggleHold() },
                    onCutCall = { CallManager.disconnectPrimaryCall() },
                    onStopLoop = { CallLoopService.stopLoop(this) },
                    onDtmfDigit = { digit -> CallManager.playDtmf(digit) }
                )
            }
        }
    }
}
