package com.saif.sam.service

import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.saif.sam.core.AssistantStatus
import com.saif.sam.core.SamState
import com.saif.sam.ui.LocalSam
import com.saif.sam.ui.SamOrb
import com.saif.sam.ui.SamTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.math.roundToInt

/** Lets Compose run inside a WindowManager overlay (no Activity). */
private class OverlayOwner : SavedStateRegistryOwner {
    private val registry = LifecycleRegistry(this)
    private val ctrl = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry: SavedStateRegistry get() = ctrl.savedStateRegistry
    fun start() {
        ctrl.performRestore(null)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }
    fun stop() { registry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY) }
}

/**
 * The floating SAM bubble (drag anywhere, tap to talk) and the centre-screen assistant panel
 * with a dimmed "shadow" behind it, shown over any app.
 */
class OverlayManager(private val ctx: Context, private val onBubbleTap: () -> Unit, private val onPanelClose: () -> Unit) {
    private val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val main = Handler(Looper.getMainLooper())

    private var bubbleView: ComposeView? = null
    private var bubbleOwner: OverlayOwner? = null
    private var bubbleParams: WindowManager.LayoutParams? = null

    private var panelView: ComposeView? = null
    private var panelOwner: OverlayOwner? = null
    private val panelVisible = MutableStateFlow(false)

    fun canDraw() = Settings.canDrawOverlays(ctx)

    private val overlayType get() = if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
    else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE

    private fun compose(owner: OverlayOwner, content: @Composable () -> Unit) = ComposeView(ctx).apply {
        setViewTreeLifecycleOwner(owner)
        setViewTreeSavedStateRegistryOwner(owner)
        setContent { SamTheme(content) }
    }

    // ---------------- bubble ----------------

    fun showBubble() {
        if (bubbleView != null || !canDraw()) return
        val dm = ctx.resources.displayMetrics
        val size = (64 * dm.density).toInt()
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT, overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START; x = dm.widthPixels - size - (8 * dm.density).toInt(); y = (dm.heightPixels * 0.42f).toInt() }
        val owner = OverlayOwner().also { it.start() }
        val view = compose(owner) {
            Bubble(
                onTap = onBubbleTap,
                onDrag = { dx, dy ->
                    bubbleParams?.let { p -> p.x += dx.roundToInt(); p.y += dy.roundToInt(); runCatching { wm.updateViewLayout(bubbleView, p) } }
                },
                onDragEnd = {
                    bubbleParams?.let { p ->
                        val w = ctx.resources.displayMetrics.widthPixels
                        p.x = if (p.x + size / 2 < w / 2) (6 * dm.density).toInt() else w - size - (6 * dm.density).toInt()
                        runCatching { wm.updateViewLayout(bubbleView, p) }
                    }
                }
            )
        }
        runCatching { wm.addView(view, params) }.onSuccess {
            bubbleView = view; bubbleOwner = owner; bubbleParams = params
        }.onFailure { owner.stop() }
    }

    fun hideBubble() {
        bubbleView?.let { v -> runCatching { wm.removeView(v) } }
        bubbleOwner?.stop()
        bubbleView = null; bubbleOwner = null; bubbleParams = null
    }

    // ---------------- centre panel ----------------

    fun showPanel() {
        if (!canDraw()) return
        main.removeCallbacks(removePanel)
        if (panelView == null) {
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT, overlayType,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_DIM_BEHIND,
                PixelFormat.TRANSLUCENT
            ).apply { gravity = Gravity.CENTER; dimAmount = 0.5f; windowAnimations = android.R.style.Animation_Dialog }
            val owner = OverlayOwner().also { it.start() }
            val view = compose(owner) { Panel(panelVisible, onClose = onPanelClose) }
            runCatching { wm.addView(view, params) }.onSuccess { panelView = view; panelOwner = owner }.onFailure { owner.stop(); return }
        }
        bubbleView?.visibility = View.GONE
        panelVisible.value = true
    }

    private val removePanel = Runnable {
        panelView?.let { v -> runCatching { wm.removeView(v) } }
        panelOwner?.stop()
        panelView = null; panelOwner = null
        bubbleView?.visibility = View.VISIBLE
    }

    fun hidePanel() {
        if (panelView == null) return
        panelVisible.value = false
        main.removeCallbacks(removePanel)
        main.postDelayed(removePanel, 220)
    }

    val isPanelShown get() = panelView != null && panelVisible.value

    fun destroy() { main.removeCallbacks(removePanel); removePanel.run(); hideBubble() }
}

@Composable
private fun Bubble(onTap: () -> Unit, onDrag: (Float, Float) -> Unit, onDragEnd: () -> Unit) {
    val status by SamState.status.collectAsState()
    val mood by SamState.mood.collectAsState()
    val rms by SamState.rms.collectAsState()
    val p = LocalSam.current
    val inf = rememberInfiniteTransition(label = "b")
    val pulse by inf.animateFloat(0.92f, 1.06f, infiniteRepeatable(tween(1300), RepeatMode.Reverse), label = "pulse")
    val active = status != AssistantStatus.SLEEPING && status != AssistantStatus.OFF
    Box(
        Modifier.padding(4.dp).size(60.dp).scale(if (active) pulse + rms * 0.12f else 1f)
            .shadow(14.dp, CircleShape, ambientColor = mood.primary, spotColor = mood.primary)
            .clip(CircleShape).background(p.surface).border(2.dp, mood.primary.copy(alpha = 0.7f), CircleShape)
            .pointerInput(Unit) { detectTapGestures(onTap = { onTap() }) }
            .pointerInput(Unit) { detectDragGestures(onDragEnd = onDragEnd) { change, drag -> change.consume(); onDrag(drag.x, drag.y) } },
        contentAlignment = Alignment.Center
    ) { SamOrb(status, mood, rms, Modifier.size(100.dp)) }
}

@Composable
private fun Panel(visible: MutableStateFlow<Boolean>, onClose: () -> Unit) {
    val show by visible.collectAsState()
    val status by SamState.status.collectAsState()
    val mood by SamState.mood.collectAsState()
    val rms by SamState.rms.collectAsState()
    val partial by SamState.partial.collectAsState()
    val lastCommand by SamState.lastCommand.collectAsState()
    val reply by SamState.lastReply.collectAsState()
    val p = LocalSam.current
    val appeared = remember { mutableStateOf(false) }
    LaunchedEffect(show) { appeared.value = show }

    AnimatedVisibility(
        appeared.value,
        enter = scaleIn(spring(dampingRatio = 0.7f, stiffness = 500f), initialScale = 0.75f) + fadeIn(tween(150)),
        exit = scaleOut(tween(180), targetScale = 0.85f) + fadeOut(tween(160))
    ) {
        Box(
            Modifier.padding(20.dp).width(310.dp)
                .shadow(40.dp, RoundedCornerShape(36.dp), ambientColor = mood.primary, spotColor = mood.primary)
                .clip(RoundedCornerShape(36.dp)).background(p.surface)
                .border(1.dp, mood.primary.copy(alpha = 0.35f), RoundedCornerShape(36.dp))
        ) {
            Column(Modifier.padding(horizontal = 22.dp, vertical = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(210.dp), contentAlignment = Alignment.Center) { SamOrb(status, mood, rms, Modifier.size(210.dp)) }
                AnimatedContent(status.label, transitionSpec = { fadeIn(tween(140)) togetherWith fadeOut(tween(100)) }, label = "s") {
                    Text(it, color = mood.primary, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                }
                Spacer(Modifier.height(10.dp))
                val said = partial.ifBlank { lastCommand }
                if (said.isNotBlank()) {
                    Box(Modifier.clip(RoundedCornerShape(20.dp)).background(p.deepBrush).padding(horizontal = 16.dp, vertical = 10.dp)) {
                        Text("“$said”", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                    }
                }
                if (reply.isNotBlank() && status == AssistantStatus.SPEAKING) {
                    Spacer(Modifier.height(10.dp))
                    Text(reply, color = p.textDim, fontSize = 13.sp, textAlign = TextAlign.Center, maxLines = 3, lineHeight = 18.sp)
                }
                Spacer(Modifier.height(12.dp))
                Box(
                    Modifier.size(38.dp).clip(CircleShape).background(p.surfaceHi).clickable { onClose() },
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Rounded.Close, "Close", tint = p.textDim, modifier = Modifier.size(20.dp)) }
            }
        }
    }
}
