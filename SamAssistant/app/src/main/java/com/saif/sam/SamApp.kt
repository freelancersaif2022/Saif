package com.saif.sam

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import com.saif.sam.core.MemoryStore
import com.saif.sam.core.Prefs

class SamApp : Application() {
    override fun onCreate() {
        super.onCreate()
        instance = this
        installCrashRecorder()
        Prefs.init(this)
        MemoryStore.init(this)
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "SAM Assistant", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Keeps SAM listening for \"Hey Sam\""
                setShowBadge(false)
                setSound(null, null)
            }
        )
    }

    /** Saves the last crash to a private file so Settings can show exactly what went wrong. */
    private fun installCrashRecorder() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            record(t, e)
            // A failure on a background thread (network, speech, audio) must never close SAM:
            // that thread ends, SAM keeps running. Only main-thread failures are fatal.
            if (t === android.os.Looper.getMainLooper().thread) previous?.uncaughtException(t, e)
        }
    }

    fun record(t: Thread, e: Throwable) {
            runCatching {
                val sw = java.io.StringWriter(); e.printStackTrace(java.io.PrintWriter(sw))
                java.io.File(filesDir, "last_crash.txt").writeText(
                    "SAM ${BuildConfig.VERSION_NAME} · Android ${android.os.Build.VERSION.RELEASE} · ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}\n" +
                        "Thread: ${t.name}\n\n$sw"
                )
            }
    }

    companion object {
        fun lastCrash(): String? = runCatching { java.io.File(instance.filesDir, "last_crash.txt").takeIf { it.exists() }?.readText() }.getOrNull()
        fun clearCrash() { runCatching { java.io.File(instance.filesDir, "last_crash.txt").delete() } }

        const val CHANNEL_ID = "sam_assistant"
        lateinit var instance: SamApp
            private set
    }
}
