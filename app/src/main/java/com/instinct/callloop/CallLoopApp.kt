package com.instinct.callloop

import android.app.Application
import android.content.Context
import com.instinct.callloop.service.NotificationHelper
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter

class CallLoopApp : Application() {

    override fun onCreate() {
        super.onCreate()
        try {
            installCrashHandler()
            NotificationHelper.createChannels(this)
        } catch (t: Throwable) {
            saveCrashLog(this, t)
        }
    }

    private fun installCrashHandler() {
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                saveCrashLog(this, throwable)
            } catch (_: Throwable) {
                // Never crash while logging a crash
            } finally {
                previousHandler?.uncaughtException(thread, throwable)
            }
        }
    }

    companion object {
        private const val CRASH_FILE = "last_crash.txt"

        fun saveCrashLog(context: Context, throwable: Throwable) {
            try {
                val sw = StringWriter()
                throwable.printStackTrace(PrintWriter(sw))
                val file = File(context.filesDir, CRASH_FILE)
                file.writeText(sw.toString(), Charsets.UTF_8)
            } catch (_: Throwable) {
            }
        }

        fun readCrashLog(context: Context): String? {
            return try {
                val file = File(context.filesDir, CRASH_FILE)
                if (file.exists()) file.readText(Charsets.UTF_8).takeIf { it.isNotBlank() } else null
            } catch (_: Throwable) {
                null
            }
        }

        fun clearCrashLog(context: Context) {
            try {
                val file = File(context.filesDir, CRASH_FILE)
                if (file.exists()) file.delete()
            } catch (_: Throwable) {
            }
        }
    }
}
