package com.instinct.callloop

import android.app.Application
import com.instinct.callloop.service.NotificationHelper

class CallLoopApp : Application() {
    override fun onCreate() {
        super.onCreate()
        NotificationHelper.createChannels(this)
    }
}
