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

    companion object {
        const val CHANNEL_ID = "sam_assistant"
        lateinit var instance: SamApp
            private set
    }
}
