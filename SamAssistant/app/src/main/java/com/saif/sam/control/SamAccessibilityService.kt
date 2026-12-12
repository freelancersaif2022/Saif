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
import android.app.KeyguardManager
import com.saif.sam.core.Prefs
import com.saif.sam.core.UnlockType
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
            // Remember the app you're actually using (ignore SAM's own overlay and the system UI).
            if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && it != packageName &&
                !it.contains("systemui") && it != "android" && !it.contains("inputmethod")) currentPackage = it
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

    /** Types a query into the open app's own search box (taps its search icon first if needed). */
    fun inAppSearch(query: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val field = allNodes(root).firstOrNull { it.isEditable && it.isVisibleToUser }
        if (field == null) {
            val btn = findByText(root, listOf("search", "সার্চ", "খুঁজুন", "অনুসন্ধান", "खोजें", "सर्च", "खोज")) ?: return false
            clickNode(btn)
        }
        addTask(Task("insearch", null, 6_000) { r ->
            val f = allNodes(r).firstOrNull { it.isEditable && it.isVisibleToUser && it.isFocused }
                ?: allNodes(r).firstOrNull { it.isEditable && it.isVisibleToUser } ?: return@Task false
            f.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
            f.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, Bundle().apply { putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, query) })
            main.postDelayed({
                val ok = if (Build.VERSION.SDK_INT >= 30) f.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id) else false
                if (!ok) rootInActiveWindow?.let { rr -> findByText(rr, listOf("search", "সার্চ", "खोजें"), exact = true)?.let { clickNode(it) } }
            }, 300)
            true
        })
        return true
    }

    // ---------------- messaging apps: open / message / call a chat ----------------

    enum class ChatMode { OPEN, SEND, CALL, VIDEO }

    private fun screenRect(n: AccessibilityNodeInfo) = Rect().also { n.getBoundsInScreen(it) }

    /** Rows of the chat list, top to bottom (WhatsApp by id, every other app by list structure). */
    private fun chatRows(root: AccessibilityNodeInfo, pkg: String): List<AccessibilityNodeInfo> {
        val (w, h) = screen()
        if (pkg.startsWith("com.whatsapp")) {
            val names = root.findAccessibilityNodeInfosByViewId("$pkg:id/conversations_row_contact_name")
                .ifEmpty { root.findAccessibilityNodeInfosByViewId("$pkg:id/contact_row_container") }
                .filter { it.isVisibleToUser }
            if (names.isNotEmpty()) return names.sortedBy { screenRect(it).top }
        }
        val lists = allNodes(root).filter { n ->
            n.isVisibleToUser && n.isScrollable && screenRect(n).let { r -> r.width() > w * 0.6f && r.height() > h * 0.3f }
        }
        val list = lists.maxByOrNull { screenRect(it).let { r -> r.width() * r.height() } } ?: return emptyList()
        val skip = listOf("archived", "archive", "search", "stories", "story", "requests", "notes", "your note", "ask meta",
            "আর্কাইভ", "সার্চ", "স্টোরি", "आर्काइव", "खोज", "स्टोरी", "new chat", "communities", "broadcast")
        val rows = (0 until list.childCount).mapNotNull { list.getChild(it) }.filter { c ->
            if (!c.isVisibleToUser) return@filter false
            val r = screenRect(c)
            val text = allNodes(c).joinToString(" ") { ((it.text ?: "").toString() + " " + (it.contentDescription ?: "")) }.lowercase()
            r.height() in (h * 0.045f).toInt()..(h * 0.22f).toInt() && r.width() > w * 0.6f &&
                !c.isScrollable && text.isNotBlank() && skip.none { text.trim().startsWith(it) || text.contains("$it ") && text.length < 30 }
        }
        return rows.sortedBy { screenRect(it).top }
    }

    private fun messageBox(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        val (_, h) = screen()
        return allNodes(root).filter { it.isEditable && it.isVisibleToUser && screenRect(it).top > h * 0.55f }
            .maxByOrNull { screenRect(it).top }
    }

    private fun sendButton(root: AccessibilityNodeInfo, pkg: String): AccessibilityNodeInfo? {
        root.findAccessibilityNodeInfosByViewId("$pkg:id/send").firstOrNull { it.isVisibleToUser }?.let { return it }
        val nodes = allNodes(root).filter { it.isVisibleToUser }
        val words = setOf("send", "send message", "পাঠান", "পাঠাও", "भेजें", "भेजो")
        return nodes.firstOrNull { n -> nodeText(n).lowercase() in words }
            ?: nodes.firstOrNull { n -> nodeText(n).lowercase().startsWith("send") && !nodeText(n).lowercase().contains("like") }
    }

    private fun callButton(root: AccessibilityNodeInfo, video: Boolean): AccessibilityNodeInfo? {
        val nodes = allNodes(root).filter { it.isVisibleToUser }
        val (_, h) = screen()
        val top = nodes.filter { screenRect(it).top < h * 0.2f } // call buttons live in the chat's top bar
        val words = if (video) listOf("video call", "start a video call", "ভিডিও কল", "वीडियो कॉल", "video")
        else listOf("voice call", "audio call", "start a voice call", "start an audio call", "call", "ভয়েস কল", "অডিও কল", "কল", "वॉइस कॉल", "ऑडियो कॉल", "कॉल")
        for (wd in words) top.firstOrNull { n -> val t = nodeText(n).lowercase(); t == wd || (t.contains(wd) && (video || !t.contains("video"))) }?.let { return it }
        return null
    }

    /**
     * Opens a messaging app's chat by position (1 = top) or by person name, then optionally types and
     * sends a message or starts a voice / video call. Works step by step as the screens appear.
     */
    fun chatFlow(pkg: String, position: Int, name: String, text: String, mode: ChatMode, onDone: (Boolean) -> Unit = {}) {
        var stage = if (name.isNotBlank()) 10 else 0
        var stageAt = System.currentTimeMillis()
        fun next(s: Int) { stage = s; stageAt = System.currentTimeMillis() }
        addTask(Task("chat", setOf(pkg), 30_000, onTimeout = { onDone(false) }) { root ->
            val since = System.currentTimeMillis() - stageAt
            when (stage) {
                // --- pick the Nth chat in the list ---
                0 -> {
                    if (since < 700) return@Task false // let the app finish opening
                    val rows = chatRows(root, pkg)
                    val idx = (position.coerceAtLeast(1)) - 1
                    if (rows.size > idx) { clickNode(rows[idx]); next(1) }
                    false
                }
                // --- find a person by name with the app's search ---
                10 -> {
                    if (since < 700) return@Task false
                    val field = allNodes(root).firstOrNull { it.isEditable && it.isVisibleToUser && screenRect(it).top < screen().second * 0.4f }
                    if (field == null) {
                        findByText(root, listOf("search", "সার্চ", "খুঁজুন", "खोजें", "सर्च"))?.let { clickNode(it) }
                    } else {
                        field.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
                        field.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, Bundle().apply { putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, name) })
                        next(11)
                    }
                    false
                }
                11 -> {
                    if (since < 1300) return@Task false // wait for search results
                    val (_, h) = screen()
                    val match = allNodes(root).firstOrNull { n ->
                        n.isVisibleToUser && screenRect(n).top > h * 0.12f && !n.isEditable &&
                            nodeText(n).lowercase().contains(name.lowercase().split(' ').first())
                    }
                    val target = match ?: chatRows(root, pkg).firstOrNull()
                    if (target != null) { clickNode(target); next(1) }
                    false
                }
                // --- inside the chat ---
                1 -> {
                    if (since < 600) return@Task false
                    when (mode) {
                        ChatMode.OPEN -> { onDone(true); true }
                        ChatMode.SEND -> {
                            val box = messageBox(root) ?: return@Task false
                            box.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                            box.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, Bundle().apply { putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text) })
                            next(2); false
                        }
                        ChatMode.CALL, ChatMode.VIDEO -> {
                            val btn = callButton(root, mode == ChatMode.VIDEO) ?: return@Task false
                            clickNode(btn); next(3); false
                        }
                    }
                }
                2 -> {
                    if (since < 350) return@Task false
                    val send = sendButton(root, pkg) ?: return@Task false
                    clickNode(send); onDone(true); true
                }
                // WhatsApp asks "Start voice call?" — confirm it.
                3 -> {
                    val confirm = findByText(root, listOf("call", "voice call", "video call", "কল করুন", "कॉल करें", "start call"), exact = true)
                    if (confirm != null && since > 400) { clickNode(confirm); onDone(true); return@Task true }
                    if (since > 3_000) { onDone(true); return@Task true }
                    false
                }
                else -> true
            }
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

    // ---------------- voice unlock ----------------

    private fun keyguardRoot(): AccessibilityNodeInfo? {
        var fallback: AccessibilityNodeInfo? = null
        for (w in runCatching { windows }.getOrDefault(emptyList())) {
            val r = w.root ?: continue
            val p = r.packageName?.toString() ?: ""
            if (p == packageName) continue // never our own helper window
            if (p.contains("systemui") || p.contains("keyguard") || p.contains("lockscreen")) return r
            if (fallback == null && w.type == android.view.accessibility.AccessibilityWindowInfo.TYPE_SYSTEM) fallback = r
        }
        rootInActiveWindow?.let { r -> if (r.packageName?.toString() != packageName) return r }
        return fallback
    }

    private fun nodeText(n: AccessibilityNodeInfo): String =
        (n.text?.toString()?.trim() ?: "").ifEmpty { n.contentDescription?.toString()?.trim() ?: "" }

    private fun bounds(n: AccessibilityNodeInfo) = Rect().also { n.getBoundsInScreen(it) }

    /** A PIN key looks like "5", "5 JKL", "5\nJKL" or "5,JKL" — never "1:34" (clock) or "84%" (battery). */
    private val pinKey = Regex("^(\\d)(?:[\\s,]+[A-Za-z+ ]*)?$")

    /**
     * Fills in the lock screen with your saved PIN / pattern / password.
     *  - waits until the keypad / pattern grid has stopped animating (same position twice) before touching it
     *  - makes exactly ONE attempt (never retries) so a mistake can't cause a lockout
     */
    fun unlock(type: UnlockType, code: String, onResult: (Boolean) -> Unit = {}) {
        val km = getSystemService(KEYGUARD_SERVICE) as KeyguardManager
        val start = System.currentTimeMillis()
        var entered = false
        var lastSwipe = 0L
        var lastSignature = ""
        val step = object : Runnable {
            override fun run() {
                val now = System.currentTimeMillis()
                if (!km.isKeyguardLocked) { onResult(true); return }
                if (now - start > 14_000) { onResult(false); return }
                if (!entered) {
                    val nodes = keyguardRoot()?.let { allNodes(it).filter { n -> n.isVisibleToUser } }.orEmpty()
                    val target = when (type) {
                        UnlockType.SWIPE -> null
                        UnlockType.PIN -> pinTargets(nodes, code)
                        UnlockType.PASSWORD -> passwordField(nodes)?.let { listOf(it) }
                        UnlockType.PATTERN -> patternView(nodes)?.let { listOf(it) }
                    }
                    if (target != null && target.isNotEmpty()) {
                        val sig = target.joinToString("|") { bounds(it).flattenToString() }
                        if (sig == lastSignature) {
                            entered = true
                            when (type) {
                                UnlockType.PIN -> enterPin(target, code)
                                UnlockType.PASSWORD -> enterPassword(target[0], code)
                                UnlockType.PATTERN -> drawPattern(bounds(target[0]), code)
                                UnlockType.SWIPE -> Unit
                            }
                        } else lastSignature = sig // keypad still moving: check again next tick
                    } else if (now - lastSwipe > 1_800 && now - start > 600) {
                        // Bouncer not visible yet: swipe up to reveal it (also opens a swipe-only lock).
                        lastSwipe = now; swipeUp()
                    }
                    // Pattern view not exposed by this phone's lock screen: use the standard grid position once.
                    if (!entered && type == UnlockType.PATTERN && now - start > 5_000) {
                        entered = true
                        val (w, h) = screen(); val size = (w * 0.78f).toInt()
                        val left = ((w - size) / 2).toInt(); val top = (h * 0.5f).toInt()
                        drawPattern(Rect(left, top, left + size, top + size), code)
                    }
                }
                main.postDelayed(this, 300)
            }
        }
        main.postDelayed(step, 450)
    }

    /** The node for each digit of the PIN (lowest on screen wins, i.e. the keypad, not the clock). */
    private fun pinTargets(nodes: List<AccessibilityNodeInfo>, code: String): List<AccessibilityNodeInfo>? {
        val digits = code.filter { it.isDigit() }
        if (digits.isEmpty()) return null
        val keys = HashMap<Char, AccessibilityNodeInfo>()
        for (n in nodes) {
            val t = nodeText(n)
            val m = pinKey.matchEntire(t) ?: continue
            val d = m.groupValues[1][0]
            val prev = keys[d]
            if (prev == null || bounds(n).centerY() > bounds(prev).centerY()) keys[d] = n
        }
        // A real keypad shows all ten digits.
        if (keys.size < 10 && !digits.all { keys.containsKey(it) }) return null
        if (!digits.all { keys.containsKey(it) }) return null
        return digits.map { keys[it]!! }
    }

    private fun press(n: AccessibilityNodeInfo) {
        val ok = if (n.isClickable) n.performAction(AccessibilityNodeInfo.ACTION_CLICK) else false
        if (!ok) { val r = bounds(n); tap(r.exactCenterX(), r.exactCenterY()) }
    }

    private fun enterPin(keys: List<AccessibilityNodeInfo>, code: String) {
        keys.forEachIndexed { i, k -> main.postDelayed({ press(k) }, 160L * i) }
        main.postDelayed({ pressEnter() }, 160L * keys.size + 300)
    }

    private fun pressEnter() {
        for (w in runCatching { windows }.getOrDefault(emptyList())) {
            val r = w.root ?: continue
            if (r.packageName?.toString() == packageName) continue
            val enter = allNodes(r).firstOrNull { n ->
                val t = nodeText(n).lowercase(); val id = (n.viewIdResourceName ?: "").lowercase()
                n.isVisibleToUser && (t in setOf("enter", "ok", "done", "go", "confirm", "✓") || id.contains("key_enter") || id.contains("ok_button"))
            }
            if (enter != null) { press(enter); return }
        }
    }

    private fun passwordField(nodes: List<AccessibilityNodeInfo>): AccessibilityNodeInfo? =
        nodes.firstOrNull { it.isPassword && it.isEditable } ?: nodes.firstOrNull { it.isEditable }

    private fun enterPassword(field: AccessibilityNodeInfo, code: String) {
        field.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        field.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        main.postDelayed({
            val args = Bundle().apply { putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, code) }
            field.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
            main.postDelayed({
                val ok = if (Build.VERSION.SDK_INT >= 30) field.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id) else false
                if (!ok) pressEnter()
            }, 350)
        }, 250)
    }

    /** The pattern grid: prefer the real LockPatternView, else the most square "pattern" node. */
    private fun patternView(nodes: List<AccessibilityNodeInfo>): AccessibilityNodeInfo? {
        val candidates = nodes.filter { n ->
            val cls = n.className?.toString() ?: ""; val id = n.viewIdResourceName ?: ""
            cls.contains("LockPatternView") || cls.contains("PatternView") || id.contains("lockPatternView", true) || id.contains("pattern", true)
        }.filter { !bounds(it).isEmpty }
        candidates.firstOrNull { (it.className?.toString() ?: "").contains("LockPatternView") }?.let { return it }
        return candidates.minByOrNull { n ->
            val r = bounds(n); val ratio = r.width().toFloat() / r.height().coerceAtLeast(1)
            kotlin.math.abs(1f - ratio) * 10 - r.width() / 10000f
        }?.takeIf { val r = bounds(it); val ratio = r.width().toFloat() / r.height().coerceAtLeast(1); ratio in 0.7f..1.4f }
    }

    /** Draws the pattern through the 3×3 grid (each dot sits at the centre of its third of the view). */
    private fun drawPattern(r: Rect, code: String) {
        val dots = code.filter { it in '1'..'9' }.map { it - '1' }
        if (dots.size < 2 || r.isEmpty) return
        val path = Path()
        dots.forEachIndexed { i, d ->
            val x = r.left + r.width() * ((d % 3) + 0.5f) / 3f
            val y = r.top + r.height() * ((d / 3) + 0.5f) / 3f
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        val dur = (220L * dots.size + 250).coerceAtMost(4000)
        dispatchGesture(GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(path, 0, dur)).build(), null, null)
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
