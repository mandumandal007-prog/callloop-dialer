package com.instinct.callloop.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.instinct.callloop.CallLoopApp
import com.instinct.callloop.data.PreferencesManager

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        try {
            val action = intent?.action ?: return
            if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_LOCKED_BOOT_COMPLETED) {
                val prefs = PreferencesManager.getInstance(context)
                val cfg = prefs.loadConfig()
                if (cfg.autoStartOnBoot && cfg.phoneNumber.isNotBlank() && prefs.wasLoopRunningBeforeReboot()) {
                    CallLoopService.startLoop(context)
                }
            }
        } catch (t: Throwable) {
            CallLoopApp.saveCrashLog(context, t)
        }
    }
}
