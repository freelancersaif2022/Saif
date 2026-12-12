package com.saif.sam.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.saif.sam.core.AppLanguage
import com.saif.sam.core.AssistantStatus
import com.saif.sam.core.ChatLine
import com.saif.sam.core.Prefs
import com.saif.sam.core.SamState
import com.saif.sam.core.VoiceGender
import com.saif.sam.service.SamService

@Composable
fun HomeScreen(onOpenSetup: () -> Unit) {
    val ctx = LocalContext.current
    val status by SamState.status.collectAsState()
    val mood by SamState.mood.collectAsState()
    val rms by SamState.rms.collectAsState()
    val partial by SamState.partial.collectAsState()
    val chat by SamState.chat.collectAsState()
    val running by SamState.running.collectAsState()
    val lang by Prefs.language.collectAsState()
    val gender by Prefs.gender.collectAsState()
    var micGranted by remember { mutableStateOf(ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        micGranted = res[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (micGranted) SamService.start(ctx)
    }
    fun ensureRunning(action: String? = null, text: String? = null) {
        if (!micGranted) { permLauncher.launch(PermissionCenter.allRuntime()); return }
        SamService.start(ctx, action, text)
    }

    Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
        // ---------- header ----------
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("SAM", fontSize = 28.sp, fontWeight = FontWeight.Black, color = Color.White, letterSpacing = 6.sp)
                Text(if (running) status.label else "Tap power to start", fontSize = 13.sp, color = SamColors.TextDim)
            }
            MoodChip(mood.emoji, mood.label, mood.primary)
            Spacer(Modifier.width(10.dp))
            val powerColor by animateColorAsState(if (running) SamColors.Good else SamColors.TextDim, label = "pw")
            Box(
                Modifier.size(44.dp).clip(CircleShape).background(SamColors.SurfaceHi)
                    .border(1.dp, powerColor.copy(alpha = 0.6f), CircleShape)
                    .clickable { if (running) SamService.stop(ctx) else ensureRunning() },
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Rounded.PowerSettingsNew, "Power", tint = powerColor) }
        }

        if (!micGranted) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp).clip(RoundedCornerShape(16.dp))
                    .background(SamColors.Warn.copy(alpha = 0.12f)).clickable { onOpenSetup() }.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Warning, null, tint = SamColors.Warn)
                Spacer(Modifier.width(10.dp))
                Text("Finish setup: give SAM microphone & control permissions", color = SamColors.Warn, fontSize = 13.sp)
            }
        }

        // ---------- orb ----------
        Box(Modifier.fillMaxWidth().height(290.dp), contentAlignment = Alignment.Center) {
            SamOrb(status, mood, rms, Modifier.fillMaxSize().clickable(remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, null) { ensureRunning(SamService.ACTION_WAKE) })
        }
        Text(
            text = when {
                partial.isNotBlank() -> "“$partial”"
                status == AssistantStatus.SLEEPING -> when (lang) {
                    AppLanguage.ENGLISH -> "Say “Hey Sam”"; AppLanguage.BENGALI -> "বলো “হেই স্যাম”"; AppLanguage.HINDI -> "बोलिए “हे सैम”"
                }
                else -> ""
            },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).height(44.dp),
            textAlign = TextAlign.Center, color = Color.White.copy(alpha = 0.9f), fontSize = 17.sp, maxLines = 2
        )

        // ---------- conversation ----------
        val listState = rememberLazyListState()
        LaunchedEffect(chat.size) { if (chat.isNotEmpty()) listState.animateScrollToItem(chat.lastIndex) }
        LazyColumn(
            state = listState, modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (chat.isEmpty()) item { EmptyHints(lang) }
            items(chat) { Bubble(it) }
        }

        // ---------- language + voice ----------
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Segmented(AppLanguage.entries.map { it.nativeName }, AppLanguage.entries.indexOf(lang), Modifier.weight(1f)) { Prefs.setLanguage(AppLanguage.entries[it]) }
            Spacer(Modifier.width(8.dp))
            Segmented(listOf("♀ Girl", "♂ Boy"), if (gender == VoiceGender.FEMALE) 0 else 1, Modifier.width(132.dp)) {
                Prefs.setGender(if (it == 0) VoiceGender.FEMALE else VoiceGender.MALE)
            }
        }

        // ---------- input ----------
        var typed by remember { mutableStateOf("") }
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 10.dp, top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = typed, onValueChange = { typed = it },
                placeholder = { Text("Type a command…", color = SamColors.TextDim) },
                modifier = Modifier.weight(1f), singleLine = true, shape = RoundedCornerShape(24.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { if (typed.isNotBlank()) { ensureRunning(SamService.ACTION_TEXT, typed); typed = "" } }),
                trailingIcon = {
                    IconButton(onClick = { if (typed.isNotBlank()) { ensureRunning(SamService.ACTION_TEXT, typed); typed = "" } }) {
                        Icon(Icons.AutoMirrored.Rounded.Send, "Send", tint = SamColors.Cyan)
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = SamColors.Accent, unfocusedBorderColor = SamColors.Stroke,
                    focusedContainerColor = SamColors.Surface, unfocusedContainerColor = SamColors.Surface,
                )
            )
            Spacer(Modifier.width(10.dp))
            val listening = status == AssistantStatus.LISTENING
            val scale by animateFloatAsState(if (listening) 1f + rms * 0.18f else 1f, label = "mic")
            Box(
                Modifier.size(58.dp).scale(scale).clip(CircleShape)
                    .background(Brush.linearGradient(listOf(mood.primary, mood.secondary)))
                    .clickable { ensureRunning(SamService.ACTION_WAKE) },
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Rounded.Mic, "Talk", tint = Color.White, modifier = Modifier.size(28.dp)) }
        }
    }
}

@Composable
private fun MoodChip(emoji: String, label: String, color: Color) {
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(color.copy(alpha = 0.16f))
            .border(1.dp, color.copy(alpha = 0.45f), RoundedCornerShape(50)).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(emoji, fontSize = 15.sp)
        Spacer(Modifier.width(6.dp))
        Text(label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun Segmented(options: List<String>, selected: Int, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    Row(
        modifier.clip(RoundedCornerShape(50)).background(SamColors.Surface).border(1.dp, SamColors.Stroke, RoundedCornerShape(50)).padding(3.dp)
    ) {
        options.forEachIndexed { i, o ->
            val bg by animateColorAsState(if (i == selected) SamColors.Accent else Color.Transparent, label = "seg")
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(50)).background(bg).clickable { onSelect(i) }.padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) { Text(o, color = if (i == selected) Color.White else SamColors.TextDim, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1) }
        }
    }
}

@Composable
private fun Bubble(line: ChatLine) {
    AnimatedVisibility(visible = true, enter = fadeIn() + slideInVertically { it / 3 }, exit = fadeOut()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = if (line.fromUser) Arrangement.End else Arrangement.Start) {
            val shape = if (line.fromUser) RoundedCornerShape(20.dp, 20.dp, 6.dp, 20.dp) else RoundedCornerShape(20.dp, 20.dp, 20.dp, 6.dp)
            Box(
                Modifier.widthIn(max = 300.dp).clip(shape)
                    .background(
                        if (line.fromUser) Brush.linearGradient(listOf(SamColors.Accent, Color(0xFF5B3CFF)))
                        else Brush.linearGradient(listOf(SamColors.SurfaceHi, SamColors.Surface))
                    )
                    .border(1.dp, if (line.fromUser) Color.Transparent else line.mood.primary.copy(alpha = 0.35f), shape)
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Text(line.text, color = Color.White, fontSize = 15.sp, lineHeight = 21.sp)
            }
        }
    }
}

@Composable
private fun EmptyHints(lang: AppLanguage) {
    val hints = when (lang) {
        AppLanguage.ENGLISH -> listOf("Hey Sam, open YouTube and play lofi music", "Turn on the flashlight", "Set brightness to 40", "Call Mom", "Install Telegram", "Remember my bike is parked on level 2")
        AppLanguage.BENGALI -> listOf("হেই স্যাম, ইউটিউবে গান চালাও", "টর্চ জ্বালাও", "ভলিউম বাড়াও", "ফোন সাইলেন্ট করো", "হোয়াটসঅ্যাপ খোলো", "কটা বাজে?")
        AppLanguage.HINDI -> listOf("हे सैम, यूट्यूब पर गाना चलाओ", "टॉर्च जलाओ", "आवाज़ कम करो", "फ़ोन वाइब्रेट करो", "इंस्टाग्राम खोलो", "कितने बजे हैं?")
    }
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Try saying", color = SamColors.TextDim, fontSize = 12.sp, letterSpacing = 2.sp)
        Spacer(Modifier.height(8.dp))
        hints.forEach {
            Text(
                it, color = Color.White.copy(alpha = 0.85f), fontSize = 14.sp,
                modifier = Modifier.padding(vertical = 3.dp).clip(RoundedCornerShape(50)).background(SamColors.Surface)
                    .border(1.dp, SamColors.Stroke, RoundedCornerShape(50)).padding(horizontal = 14.dp, vertical = 7.dp)
            )
        }
    }
}
