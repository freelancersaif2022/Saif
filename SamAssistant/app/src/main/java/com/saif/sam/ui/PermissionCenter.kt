package com.saif.sam.ui

import android.Manifest
import android.app.NotificationManager
import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.saif.sam.control.SamAccessibilityService
import com.saif.sam.control.SamDeviceAdmin
import com.saif.sam.control.SamNotificationListener

/** Every permission SAM needs for full phone control, with live status and a one-tap way to grant it. */
object PermissionCenter {

    enum class Kind { RUNTIME, SPECIAL }

    data class Item(
        val id: String,
        val title: String,
        val why: String,
        val kind: Kind,
        val required: Boolean,
        val runtime: List<String> = emptyList(),
        val granted: (Context) -> Boolean,
        val open: (Context) -> Intent? = { null },
    )

    private fun has(ctx: Context, p: String) = ContextCompat.checkSelfPermission(ctx, p) == PackageManager.PERMISSION_GRANTED

    fun items(): List<Item> = buildList {
        add(Item("mic", "Microphone", "Hear \"Hey Sam\" and your voice commands", Kind.RUNTIME, true,
            listOf(Manifest.permission.RECORD_AUDIO), { has(it, Manifest.permission.RECORD_AUDIO) }))
        if (Build.VERSION.SDK_INT >= 33) add(Item("notif", "Notifications", "Keep SAM alive in the background", Kind.RUNTIME, true,
            listOf(Manifest.permission.POST_NOTIFICATIONS), { has(it, Manifest.permission.POST_NOTIFICATIONS) }))
        add(Item("phone", "Calls, Contacts & SMS", "Call people by name, answer / end calls, send messages", Kind.RUNTIME, false,
            listOf(Manifest.permission.CALL_PHONE, Manifest.permission.READ_CONTACTS, Manifest.permission.SEND_SMS,
                Manifest.permission.READ_PHONE_STATE, Manifest.permission.ANSWER_PHONE_CALLS),
            { has(it, Manifest.permission.CALL_PHONE) && has(it, Manifest.permission.READ_CONTACTS) && has(it, Manifest.permission.SEND_SMS) }))
        if (Build.VERSION.SDK_INT >= 31) add(Item("bt", "Nearby devices", "Turn Bluetooth on / off", Kind.RUNTIME, false,
            listOf(Manifest.permission.BLUETOOTH_CONNECT), { has(it, Manifest.permission.BLUETOOTH_CONNECT) }))
        add(Item("camera", "Camera", "Open camera and take photos by voice", Kind.RUNTIME, false,
            listOf(Manifest.permission.CAMERA), { has(it, Manifest.permission.CAMERA) }))

        add(Item("a11y", "Accessibility control", "Operate any app: tap, scroll, type, install from Play Store, play YouTube, lock, screenshot. (Android 13+: if blocked, open App info › ⋮ › Allow restricted settings)",
            Kind.SPECIAL, true, granted = { SamAccessibilityService.isEnabled(it) },
            open = { Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS) }))
        add(Item("admin", "Device admin", "Lock the phone instantly", Kind.SPECIAL, false,
            granted = { SamDeviceAdmin.isActive(it) },
            open = { ctx ->
                Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
                    .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, SamDeviceAdmin.component(ctx))
                    .putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION, "SAM uses this only to lock your screen when you say \"lock the phone\".")
            }))
        add(Item("write", "Modify system settings", "Change brightness and auto-rotate", Kind.SPECIAL, false,
            granted = { Settings.System.canWrite(it) },
            open = { Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${it.packageName}")) }))
        add(Item("dnd", "Do Not Disturb access", "Switch silent / vibrate / general and DND", Kind.SPECIAL, false,
            granted = { (it.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).isNotificationPolicyAccessGranted },
            open = { Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS) }))
        add(Item("nl", "Notification access", "Read your notifications aloud", Kind.SPECIAL, false,
            granted = { SamNotificationListener.isEnabled(it) },
            open = { Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS) }))
        add(Item("overlay", "Display over other apps", "Open apps instantly from the background", Kind.SPECIAL, true,
            granted = { Settings.canDrawOverlays(it) },
            open = { Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${it.packageName}")) }))
        add(Item("battery", "Unrestricted battery", "Stay awake and listening smoothly in the background", Kind.SPECIAL, true,
            granted = { (it.getSystemService(Context.POWER_SERVICE) as PowerManager).isIgnoringBatteryOptimizations(it.packageName) },
            open = { Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${it.packageName}")) }))
        add(Item("assistant", "Default assistant (optional)", "Long-press Home / power to open SAM", Kind.SPECIAL, false,
            granted = { ctx ->
                val v = Settings.Secure.getString(ctx.contentResolver, "assistant") ?: ""
                v.contains(ctx.packageName)
            },
            open = { Intent(Settings.ACTION_VOICE_INPUT_SETTINGS) }))
    }

    fun allRuntime(): Array<String> = items().filter { it.kind == Kind.RUNTIME }.flatMap { it.runtime }.toTypedArray()

    fun appDetails(ctx: Context) = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}"))
}
