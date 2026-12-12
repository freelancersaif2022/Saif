package com.saif.sam.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.saif.sam.core.Prefs

/**
 * Restarts SAM after reboot / app update. (On Android 14+ the microphone service may only start
 * once SAM's accessibility service binds, which it does automatically right after boot.)
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        runCatching { Prefs.init(context.applicationContext) }
        if (Prefs.serviceEnabled) runCatching { SamService.start(context) }
    }
}
