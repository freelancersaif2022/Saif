package com.saif.sam.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.saif.sam.core.AppLanguage
import com.saif.sam.core.AssistantStatus
import com.saif.sam.core.Prefs
import com.saif.sam.core.SamState
import com.saif.sam.service.SamService

@Composable
fun HomeScreen(onOpenSetup: () -> Unit) {
    val ctx = LocalContext.current
    val p = LocalSam.current
    val status by SamState.status.collectAsState()
    val mood by SamState.mood.collectAsState()
    val rms by SamState.rms.collectAsState()
    val partial by SamState.partial.collectAsState()
    val lastCommand by SamState.lastCommand.collectAsState()
    val running by SamState.running.collectAsState()
    val lang by Prefs.language.collectAsState()
    var micGranted by remember { mutableStateOf(ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        micGranted = ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (micGranted) SamService.start(ctx)
    }
    fun ensureRunning(action: String? = null) {
        if (!micGranted) { permLauncher.launch(PermissionCenter.allRuntime()); return }
        SamService.start(ctx, action)
    }

    Column(Modifier.fillMaxSize().statusBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        // ---------- header ----------
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("SAM", style = TextStyle(brush = Brush.linearGradient(listOf(p.accentDeep, p.accent, p.accent2)), fontSize = 34.sp, fontWeight = FontWeight.Black, letterSpacing = 8.sp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StatusDot(running, status)
                    Spacer(Modifier.width(8.dp))
                    AnimatedContent(if (running) status.label else "Offline · tap power", transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(120)) }, label = "st") {
                        Text(it, fontSize = 13.sp, color = p.textDim, fontWeight = FontWeight.Medium)
                    }
                }
            }
            val glow by animateColorAsState(if (running) p.accent else p.textDim, label = "pw")
            Box(
                Modifier.size(52.dp)
                    .shadow(if (running) 16.dp else 4.dp, CircleShape, ambientColor = glow, spotColor = glow)
                    .clip(CircleShape)
                    .background(if (running) p.accentBrush else SolidColor(p.surface))
                    .border(1.dp, if (running) Color.Transparent else p.stroke, CircleShape)
                    .clickable { if (running) SamService.stop(ctx) else ensureRunning() },
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Rounded.PowerSettingsNew, "Power", tint = if (running) Color.White else p.textDim, modifier = Modifier.size(26.dp)) }
        }

        AnimatedVisibility(!micGranted) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 24.dp).clip(RoundedCornerShape(18.dp))
                    .background(p.warn.copy(alpha = 0.12f)).border(1.dp, p.warn.copy(alpha = 0.3f), RoundedCornerShape(18.dp))
                    .clickable { onOpenSetup() }.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Warning, null, tint = p.warn)
                Spacer(Modifier.width(10.dp))
                Text("Finish setup: give SAM microphone & control permissions", color = p.text, fontSize = 13.sp)
            }
        }

        Spacer(Modifier.weight(0.25f))

        // ---------- orb ----------
        Box(
            Modifier.fillMaxWidth().height(340.dp)
                .clickable(remember { MutableInteractionSource() }, null) { ensureRunning(SamService.ACTION_WAKE) },
            contentAlignment = Alignment.Center
        ) { SamOrb(status, mood, rms, Modifier.fillMaxSize()) }

        val hint = when {
            !running -> "Tap the orb or power to start"
            status == AssistantStatus.SLEEPING -> when (lang) {
                AppLanguage.ENGLISH -> "Say “Hey Sam”"; AppLanguage.BENGALI -> "বলো “হেই স্যাম”"; AppLanguage.HINDI -> "बोलिए “हे सैम”"
            }
            else -> status.label
        }
        AnimatedContent(hint, transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) }, label = "hint") {
            Text(it, color = p.textDim, fontSize = 15.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.5.sp)
        }

        Spacer(Modifier.height(22.dp))

        // ---------- what you said (stays until the next command) ----------
        val shown = partial.ifBlank { lastCommand }
        AnimatedVisibility(shown.isNotBlank(), enter = fadeIn(tween(200)) + slideInVertically(tween(220)) { it / 2 }, exit = fadeOut()) {
            AnimatedContent(shown, transitionSpec = { (fadeIn(tween(160)) + scaleIn(tween(160), initialScale = 0.96f)) togetherWith fadeOut(tween(100)) }, label = "cmd") { text ->
                Box(
                    Modifier.padding(horizontal = 28.dp)
                        .shadow(18.dp, RoundedCornerShape(26.dp), ambientColor = p.accent, spotColor = p.accent)
                        .clip(RoundedCornerShape(26.dp)).background(p.deepBrush)
                        .padding(horizontal = 22.dp, vertical = 16.dp)
                ) {
                    Text(
                        "“$text”", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center, lineHeight = 26.sp, modifier = Modifier.alpha(if (partial.isNotBlank()) 0.85f else 1f)
                    )
                }
            }
        }
        Spacer(Modifier.weight(0.4f))
    }
}

@Composable
private fun StatusDot(running: Boolean, status: AssistantStatus) {
    val p = LocalSam.current
    val inf = rememberInfiniteTransition(label = "dot")
    val a by inf.animateFloat(0.35f, 1f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "a")
    val color = when {
        !running -> p.textDim
        status == AssistantStatus.LISTENING -> p.accent
        status == AssistantStatus.SPEAKING -> p.accent2
        status == AssistantStatus.THINKING -> p.warn
        else -> p.accent.copy(alpha = 0.6f)
    }
    Box(Modifier.size(9.dp).alpha(if (running && status != AssistantStatus.SLEEPING) a else 1f).clip(CircleShape).background(color))
}
