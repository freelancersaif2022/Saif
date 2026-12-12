package com.saif.sam.control

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.saif.sam.core.Prefs
import com.saif.sam.service.SamService

/**
 * SAM's "hands": reads the screen and taps, swipes, scrolls and types like a human would.
 * Used for things Android doesn't offer an API for: tapping Install in Play Store, playing the
 * first YouTube result, pressing Send in WhatsApp, toggling Wi-Fi/Bluetooth switches, lock, screenshots…
 */
class SamAccessibilityService : AccessibilityService() {

    /** A small automation step that runs on every screen change until it reports done or times out. */
    class Task(
        val name: String,
        val packages: Set<String>?,
        val timeoutMs: Long,
        val onTimeout: () -> Unit = {},
        val step: SamAccessibilityService.(AccessibilityNodeInfo) -> Boolean,
    ) { val deadline = System.currentTimeMillis() + timeoutMs }

    private val main = Handler(Looper.getMainLooper())
    private val tasks = mutableListOf<Task>()
    var currentPackage: String = ""
        private set

    private val ticker = object : Runnable {
        override fun run() {
            runTasks()
            if (tasks.isNotEmpty()) main.postDelayed(this, 450)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        // After a reboot Android re-binds this service automatically: use it to bring SAM back to life.
        if (Prefs.serviceEnabled) runCatching { SamService.start(this) }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        event ?: return
        event.packageName?.toString()?.let {
            if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) currentPackage = it
        }
        if (tasks.isNotEmpty()) runTasks()
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        if (instance === this) instance = null
        main.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    // ---------------- task engine ----------------

    fun addTask(task: Task) {
        main.post {
            tasks.removeAll { it.name == task.name }
            tasks += task
            main.removeCallbacks(ticker)
            main.postDelayed(ticker, 600)
        }
    }

    private fun runTasks() {
        if (tasks.isEmpty()) return
        val root = rootInActiveWindow ?: return
        val pkg = root.packageName?.toString() ?: ""
        val now = System.currentTimeMillis()
        val iter = tasks.iterator()
        while (iter.hasNext()) {
            val t = iter.next()
            if (now > t.deadline) { iter.remove(); t.onTimeout(); continue }
            if (t.packages != null && pkg !in t.packages) continue
            val done = runCatching { t.step(this, root) }.getOrDefault(false)
            if (done) iter.remove()
        }
    }

    // ---------------- node helpers ----------------

    fun allNodes(root: AccessibilityNodeInfo): List<AccessibilityNodeInfo> {
        val out = ArrayList<AccessibilityNodeInfo>(256)
        val stack = ArrayDeque<AccessibilityNodeInfo>()
        stack.addLast(root)
        while (stack.isNotEmpty() && out.size < 3000) {
            val n = stack.removeLast()
            out += n
            for (i in n.childCount - 1 downTo 0) n.getChild(i)?.let { stack.addLast(it) }
        }
        return out
    }

    private fun label(n: AccessibilityNodeInfo): String =
        ((n.text?.toString() ?: "") + " | " + (n.contentDescription?.toString() ?: "")).lowercase()

    fun findByText(root: AccessibilityNodeInfo, texts: List<String>, exact: Boolean = false): AccessibilityNodeInfo? {
        val wanted = texts.map { it.lowercase().trim() }
        val nodes = allNodes(root).filter { it.isVisibleToUser }
        if (exact) {
            for (w in wanted) nodes.firstOrNull {
                it.text?.toString()?.lowercase()?.trim() == w || it.contentDescription?.toString()?.lowercase()?.trim() == w
            }?.let { return it }
            return null
        }
        for (w in wanted) nodes.firstOrNull { label(it).contains(w) }?.let { return it }
        return null
    }

    fun clickNode(node: AccessibilityNodeInfo): Boolean {
        var n: AccessibilityNodeInfo? = node
        while (n != null) {
            if (n.isClickable && n.isEnabled) return n.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            n = n.parent
        }
        val r = Rect(); node.getBoundsInScreen(r)
        if (r.isEmpty) return false
        tap(r.exactCenterX(), r.exactCenterY())
        return true
    }

    fun clickText(texts: List<String>, exact: Boolean = false): Boolean {
        val root = rootInActiveWindow ?: return false
        val n = findByText(root, texts, exact) ?: return false
        return clickNode(n)
    }

    fun tap(x: Float, y: Float) {
        val p = Path().apply { moveTo(x, y) }
        dispatchGesture(GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(p, 0, 60)).build(), null, null)
    }

    fun swipe(x1: Float, y1: Float, x2: Float, y2: Float, ms: Long = 280) {
        val p = Path().apply { moveTo(x1, y1); lineTo(x2, y2) }
        dispatchGesture(GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(p, 0, ms)).build(), null, null)
    }

    private fun screen(): Pair<Float, Float> {
        val dm = resources.displayMetrics
        return dm.widthPixels.toFloat() to dm.heightPixels.toFloat()
    }

    fun swipeUp() { val (w, h) = screen(); swipe(w / 2, h * 0.78f, w / 2, h * 0.22f) }
    fun swipeDown() { val (w, h) = screen(); swipe(w / 2, h * 0.25f, w / 2, h * 0.8f) }

    fun scroll(forward: Boolean): Boolean {
        val root = rootInActiveWindow
        val target = root?.let { r -> allNodes(r).filter { it.isScrollable && it.isVisibleToUser }.maxByOrNull { n -> Rect().also { n.getBoundsInScreen(it) }.let { it.width() * it.height() } } }
        val ok = target?.performAction(if (forward) AccessibilityNodeInfo.ACTION_SCROLL_FORWARD else AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD) ?: false
        if (!ok) { if (forward) swipeUp() else swipeDown() }
        return true
    }

    fun typeText(text: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val field = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
            ?: allNodes(root).firstOrNull { it.isEditable && it.isVisibleToUser }
            ?: return false
        val existing = field.text?.toString().orEmpty().takeIf { !field.isShowingHintText }.orEmpty()
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, if (existing.isBlank()) text else "$existing $text")
        }
        field.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        return field.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    fun global(action: Int): Boolean = performGlobalAction(action)

    // ---------------- ready-made automations ----------------

    /** Taps "Install" on a Play Store app page. */
    fun autoInstall(onResult: (Boolean) -> Unit = {}) {
        var clicked = false
        addTask(Task("install", setOf("com.android.vending"), 25_000, onTimeout = { onResult(clicked) }) { root ->
            val install = findByText(root, listOf("install", "ইনস্টল করুন", "ইনস্টল", "इंस्टॉल करें", "इंस्टॉल", "update", "আপডেট", "अपडेट"), exact = true)
            if (install != null && !clicked) { clicked = clickNode(install); if (clicked) { onResult(true); return@Task true } }
            // Already installed?
            findByText(root, listOf("open", "খুলুন", "खोलें", "uninstall"), exact = true) != null && run { onResult(true); true }
        })
    }

    /** Plays the first real (non-ad) video in YouTube search results. */
    fun youtubePlayFirst() {
        addTask(Task("yt", setOf("com.google.android.youtube"), 15_000) { root ->
            val nodes = allNodes(root).filter { it.isVisibleToUser }
            val video = nodes.firstOrNull { n ->
                val d = n.contentDescription?.toString()?.lowercase() ?: return@firstOrNull false
                (d.contains("play video") || (d.contains(" views") && d.contains(" - "))) &&
                    !d.contains("sponsored") && !d.contains(" ad ") && !d.startsWith("ad ")
            } ?: nodes.firstOrNull { (it.viewIdResourceName ?: "").contains("thumbnail") }
            if (video != null) { clickNode(video); true } else false
        })
    }

    /** Presses the Send button in a WhatsApp chat opened with prefilled text. */
    fun whatsappSend() {
        addTask(Task("wa", setOf("com.whatsapp", "com.whatsapp.w4b"), 15_000) { root ->
            val send = root.findAccessibilityNodeInfosByViewId("com.whatsapp:id/send").firstOrNull()
                ?: root.findAccessibilityNodeInfosByViewId("com.whatsapp.w4b:id/send").firstOrNull()
                ?: findByText(root, listOf("send", "পাঠান", "भेजें"), exact = true)
            if (send != null) { clickNode(send); true } else false
        })
    }

    /** Confirms a system dialog (e.g. uninstall) by tapping OK / Uninstall. */
    fun confirmDialog() {
        addTask(Task("confirm", null, 12_000) { root ->
            val pkg = root.packageName?.toString() ?: ""
            if (!pkg.contains("packageinstaller") && !pkg.contains("permissioncontroller") && pkg != "android") return@Task false
            val ok = findByText(root, listOf("ok", "uninstall", "আনইনস্টল", "ঠিক আছে", "अनइंस्टॉल करें", "ठीक है"), exact = true)
            if (ok != null) { clickNode(ok); true } else false
        })
    }

    /** Flips the first on/off switch on the current settings page to the wanted state. */
    fun setSwitch(keywords: List<String>, wantOn: Boolean, onResult: (Boolean) -> Unit = {}) {
        addTask(Task("switch", null, 8_000, onTimeout = { onResult(false) }) { root ->
            val pkg = root.packageName?.toString() ?: ""
            if (!pkg.contains("settings") && !pkg.contains("systemui")) return@Task false
            val nodes = allNodes(root).filter { it.isVisibleToUser }
            val switches = nodes.filter { n ->
                val cls = n.className?.toString() ?: ""
                n.isCheckable && (cls.contains("Switch") || cls.contains("Toggle") || cls.contains("CheckBox") || cls.contains("Button") || cls.contains("Layout"))
            }
            val sw = switches.firstOrNull { s -> keywords.any { label(s).contains(it) || label(s.parent ?: s).contains(it) } } ?: switches.firstOrNull()
                ?: return@Task false
            if (sw.isChecked != wantOn) clickNode(sw)
            onResult(true); true
        })
    }

    /** Presses the shutter in the camera app. */
    fun cameraShutter() {
        addTask(Task("shutter", null, 10_000) { root ->
            val pkg = root.packageName?.toString() ?: ""
            if (!pkg.contains("camera", true)) return@Task false
            val btn = findByText(root, listOf("shutter", "take photo", "take picture", "capture", "ছবি তুলুন", "फ़ोटो लें"))
                ?: allNodes(root).firstOrNull { (it.viewIdResourceName ?: "").contains("shutter", true) }
            if (btn != null) { main.postDelayed({ clickNode(btn) }, 700); true } else false
        })
    }

    companion object {
        @Volatile var instance: SamAccessibilityService? = null
            private set

        fun isEnabled(ctx: Context): Boolean {
            val flat = Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
            val me = ComponentName(ctx, SamAccessibilityService::class.java)
            return flat.split(":").any { ComponentName.unflattenFromString(it) == me }
        }

        fun openSettings(ctx: Context) {
            ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }

        val supportsLockAndScreenshot get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
    }
}
