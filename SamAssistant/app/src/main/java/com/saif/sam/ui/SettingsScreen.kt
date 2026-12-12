package com.saif.sam.ui

import android.speech.tts.Voice
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saif.sam.core.AppLanguage
import com.saif.sam.core.MemoryStore
import com.saif.sam.core.Mood
import com.saif.sam.core.Prefs
import com.saif.sam.core.SamState
import com.saif.sam.core.ThemeMode
import com.saif.sam.core.UnlockType
import com.saif.sam.core.VoiceGender
import com.saif.sam.service.SamService
import com.saif.sam.voice.VoiceOutput
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen() {
    val ctx = LocalContext.current
    val p = LocalSam.current
    val name by Prefs.userName.collectAsState()
    val key by Prefs.apiKey.collectAsState()
    val autoLang by Prefs.autoLanguage.collectAsState()
    val silentBeep by Prefs.silentBeep.collectAsState()
    val rate by Prefs.speechRate.collectAsState()
    val volume by Prefs.voiceVolume.collectAsState()
    val theme by Prefs.theme.collectAsState()
    val lang by Prefs.language.collectAsState()
    val gender by Prefs.gender.collectAsState()
    val bubble by Prefs.bubble.collectAsState()
    var memTick by remember { mutableIntStateOf(0) }

    // A private TTS engine for voice previews.
    var ttsReady by remember { mutableStateOf(false) }
    val tts = remember { VoiceOutput(ctx) { ttsReady = true } }
    DisposableEffect(Unit) { onDispose { tts.shutdown() } }

    Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp)) {
        Text("Settings", fontSize = 30.sp, fontWeight = FontWeight.Black, color = p.text)
        Text("Make SAM yours", fontSize = 13.sp, color = p.textDim)
        Spacer(Modifier.height(18.dp))

        Section("Appearance", Icons.Rounded.Palette) {
            Segmented(listOf("☀  Light", "🌙  Dark", "Auto"), when (theme) { ThemeMode.LIGHT -> 0; ThemeMode.DARK -> 1; ThemeMode.SYSTEM -> 2 }, Modifier.fillMaxWidth()) {
                Prefs.setTheme(listOf(ThemeMode.LIGHT, ThemeMode.DARK, ThemeMode.SYSTEM)[it])
            }
        }

        Section("Language", Icons.Rounded.Language) {
            Segmented(AppLanguage.entries.map { it.nativeName }, AppLanguage.entries.indexOf(lang), Modifier.fillMaxWidth()) { Prefs.setLanguage(AppLanguage.entries[it]) }
            Spacer(Modifier.height(6.dp))
            Toggle("Auto-detect language", "Reply in Bengali / Hindi whenever you speak it", autoLang) { Prefs.setAutoLanguage(it) }
        }

        Section("Voice", Icons.Rounded.RecordVoiceOver) {
            Segmented(listOf("♀  Girl", "♂  Boy"), if (gender == VoiceGender.FEMALE) 0 else 1, Modifier.fillMaxWidth()) {
                Prefs.setGender(if (it == 0) VoiceGender.FEMALE else VoiceGender.MALE)
            }
            Spacer(Modifier.height(12.dp))
            if (ttsReady) {
                VoicePicker(tts, lang, VoiceGender.FEMALE, "Girl voice · ${lang.nativeName}")
                Spacer(Modifier.height(8.dp))
                VoicePicker(tts, lang, VoiceGender.MALE, "Boy voice · ${lang.nativeName}")
            } else Text("Loading voices…", color = p.textDim, fontSize = 13.sp)
            Spacer(Modifier.height(12.dp))
            SliderRow("Voice volume", "${(volume * 100).toInt()}%", volume, 0.4f..1f) { Prefs.setVoiceVolume(it) }
            SliderRow("Speaking speed", "${"%.1f".format(rate)}x", rate, 0.6f..1.6f) { Prefs.setSpeechRate(it) }
            Spacer(Modifier.height(6.dp))
            PrimaryButton("Test voice") {
                if (ttsReady) tts.speakWith(sample(lang), lang, Mood.HAPPY, tts.pickVoice(lang, gender).first)
            }
        }

        Section("Listening", Icons.Rounded.Hearing) {
            Toggle("Floating bubble", "Tap the bubble from any app to talk to SAM (needs “Display over other apps”)", bubble) { Prefs.setBubble(it) }
            Toggle("Silent listening", "Hide the beep some phones play when listening restarts", silentBeep) { Prefs.setSilentBeep(it) }
        }

        Section("Personal", Icons.Rounded.Person) {
            var n by remember { mutableStateOf(name) }
            OutlinedTextField(n, { n = it; Prefs.setUserName(it) }, label = { Text("What should SAM call you?") }, singleLine = true,
                modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = fieldColors())
        }

        Section("AI brain", Icons.Rounded.Psychology) {
            val provider by Prefs.provider.collectAsState()
            val orKey by Prefs.openRouterKey.collectAsState()
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.clip(RoundedCornerShape(50)).background(p.accentBrush).padding(horizontal = 12.dp, vertical = 6.dp)) {
                    Text("Claude Haiku 5.5", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
                Spacer(Modifier.width(8.dp))
                Text("fastest replies", color = p.textDim, fontSize = 12.sp)
            }
            Spacer(Modifier.height(12.dp))
            Segmented(listOf("OpenRouter", "Anthropic"), if (provider == com.saif.sam.core.AiProvider.OPENROUTER) 0 else 1, Modifier.fillMaxWidth()) {
                Prefs.setProvider(if (it == 0) com.saif.sam.core.AiProvider.OPENROUTER else com.saif.sam.core.AiProvider.CLAUDE)
            }
            Spacer(Modifier.height(10.dp))
            var show by remember { mutableStateOf(false) }
            if (provider == com.saif.sam.core.AiProvider.OPENROUTER) {
                Text("openrouter.ai › sign in › Credits (add $5) › Keys › Create key. Paste it below. Phone commands work offline and use no credit.",
                    color = p.textDim, fontSize = 12.sp, lineHeight = 17.sp)
                Spacer(Modifier.height(10.dp))
                var k by remember { mutableStateOf(orKey) }
                OutlinedTextField(
                    value = k, onValueChange = { k = it; Prefs.setOpenRouterKey(it) }, label = { Text("OpenRouter key (sk-or-…)") },
                    singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
                    visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = { IconButton(onClick = { show = !show }) { Icon(if (show) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, null) } },
                    colors = fieldColors()
                )
                if (orKey.isNotBlank()) {
                    var balance by remember { mutableStateOf("") }
                    val scope = androidx.compose.runtime.rememberCoroutineScope()
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PrimaryButton("Check balance") {
                            balance = "Checking…"
                            scope.launch {
                                val left = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { com.saif.sam.brain.OpenRouterBrain.remainingCredit() }
                                balance = left?.let { "$" + "%.2f".format(it) + " left" } ?: "Couldn't read balance: check key / internet"
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(balance.ifBlank { "✓ Key saved" }, color = p.good, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            } else {
                Text("Direct Anthropic key (needs Anthropic account verification).", color = p.textDim, fontSize = 12.sp, lineHeight = 17.sp)
                Spacer(Modifier.height(10.dp))
                var k by remember { mutableStateOf(key) }
                OutlinedTextField(
                    value = k, onValueChange = { k = it; Prefs.setApiKey(it) }, label = { Text("API key (sk-ant-…)") },
                    singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
                    visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = { IconButton(onClick = { show = !show }) { Icon(if (show) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, null) } },
                    colors = fieldColors()
                )
                if (key.isNotBlank()) Text("✓ Key saved", color = p.good, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp))
            }
        }

        Section("Memory", Icons.Rounded.Memory) {
            val facts = remember(memTick) { MemoryStore.facts() }
            val aliases = remember(memTick) { MemoryStore.aliases() }
            val learned = remember(memTick) { MemoryStore.learnedCount() }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Stat("$learned", "Learned", Modifier.weight(1f)); Stat("${facts.size}", "Facts", Modifier.weight(1f)); Stat("${aliases.size}", "Shortcuts", Modifier.weight(1f))
            }
            Text("Teach: “When I say good night, turn off the flashlight”", color = p.textDim, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp))
            aliases.forEach { (t, c) ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
                    Text("“$t” → $c", color = p.text, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    IconButton(onClick = { MemoryStore.removeAlias(t); memTick++ }) { Icon(Icons.Rounded.Close, "Remove", tint = p.textDim) }
                }
            }
            facts.takeLast(10).forEach { Text("• $it", color = p.textDim, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp)) }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GhostButton("Clear history", p.text) { SamState.clearChat(); SamState.setLastCommand("") }
                GhostButton("Erase memory", p.bad) { MemoryStore.forgetAll(); memTick++ }
            }
        }

        UnlockSection()

        CrashCard()

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun CrashCard() {
    val p = LocalSam.current
    var report by remember { mutableStateOf(com.saif.sam.SamApp.lastCrash()) }
    val clip = androidx.compose.ui.platform.LocalClipboardManager.current
    val r = report ?: return
    Column(
        Modifier.fillMaxWidth().padding(bottom = 14.dp).clip(RoundedCornerShape(24.dp)).background(p.bad.copy(alpha = 0.08f))
            .border(1.dp, p.bad.copy(alpha = 0.3f), RoundedCornerShape(24.dp)).padding(18.dp)
    ) {
        Text("Last error report", color = p.bad, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        Text("Copy and send this so it can be fixed.", color = p.textDim, fontSize = 12.sp)
        Spacer(Modifier.height(8.dp))
        Text(r.take(900), color = p.text, fontSize = 10.sp, lineHeight = 13.sp)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PrimaryButton("Copy") { clip.setText(androidx.compose.ui.text.AnnotatedString(r)) }
            GhostButton("Clear", p.text) { com.saif.sam.SamApp.clearCrash(); report = null }
        }
    }
}

// ---------------- phone unlock ----------------

@Composable
private fun UnlockSection() {
    val p = LocalSam.current
    val configured by Prefs.unlockConfigured.collectAsState()
    var type by remember { mutableStateOf(Prefs.unlockType.value) }
    var code by remember { mutableStateOf("") }
    var pattern by remember { mutableStateOf("") }
    var secret by remember { mutableStateOf(Prefs.unlockSecret.value) }
    var message by remember { mutableStateOf("") }
    var showCode by remember { mutableStateOf(false) }

    Section("Phone unlock", Icons.Rounded.LockOpen) {
        Text("Say “unlock phone” · “ফোন আনলক করো” · “फ़ोन अनलॉक करो” and SAM unlocks your screen.", color = p.text, fontSize = 13.sp, lineHeight = 18.sp)
        Spacer(Modifier.height(12.dp))
        Text("Your phone's screen lock", color = p.textDim, fontSize = 12.sp)
        Spacer(Modifier.height(6.dp))
        Segmented(UnlockType.entries.map { it.label }, UnlockType.entries.indexOf(type), Modifier.fillMaxWidth()) { type = UnlockType.entries[it]; message = "" }
        Spacer(Modifier.height(12.dp))
        when (type) {
            UnlockType.SWIPE -> Text("No PIN needed: SAM just wakes and swipes the lock screen open.", color = p.textDim, fontSize = 13.sp)
            UnlockType.PIN, UnlockType.PASSWORD -> OutlinedTextField(
                value = code, onValueChange = { code = if (type == UnlockType.PIN) it.filter { c -> c.isDigit() }.take(16) else it },
                label = { Text(if (type == UnlockType.PIN) "Your PIN" else "Your password") }, singleLine = true,
                modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
                visualTransformation = if (showCode) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = if (type == UnlockType.PIN) KeyboardType.NumberPassword else KeyboardType.Password),
                trailingIcon = { IconButton(onClick = { showCode = !showCode }) { Icon(if (showCode) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, null) } },
                colors = fieldColors()
            )
            UnlockType.PATTERN -> Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (pattern.isEmpty()) "Draw your unlock pattern" else "Pattern recorded (${pattern.length} dots) ✓", color = if (pattern.isEmpty()) p.textDim else p.good, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Box(Modifier.padding(8.dp).clip(RoundedCornerShape(24.dp)).background(p.surfaceHi).padding(10.dp)) { PatternPad { pattern = it } }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(p.surfaceHi).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Fingerprint, null, tint = p.accent)
            Spacer(Modifier.width(10.dp))
            Text("Fingerprint & face unlock can't be used by any app. Keep them on, and SAM uses your backup PIN / pattern / password.", color = p.textDim, fontSize = 12.sp, lineHeight = 16.sp)
        }
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = secret, onValueChange = { secret = it }, label = { Text("Secret word (recommended)") }, singleLine = true,
            supportingText = { Text("If set, say it too: “unlock phone ${secret.ifBlank { "mango" }}”. Stops others unlocking with their voice.") },
            modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = fieldColors()
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            PrimaryButton("Save unlock") {
                val value = when (type) { UnlockType.PATTERN -> pattern; UnlockType.SWIPE -> ""; else -> code }
                message = when {
                    type == UnlockType.PIN && value.length < 4 -> "PIN must be at least 4 digits"
                    type == UnlockType.PATTERN && value.length < 4 -> "Draw a pattern with at least 4 dots"
                    type == UnlockType.PASSWORD && value.isBlank() -> "Enter your password"
                    else -> { Prefs.setUnlock(type, value, secret); code = ""; "Saved ✓ (encrypted on this phone)" }
                }
            }
            if (configured) GhostButton("Remove", p.bad) { Prefs.clearUnlock(); message = "Unlock removed" }
        }
        if (message.isNotBlank()) Text(message, color = if (message.contains("✓") || message.contains("removed")) p.good else p.warn, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
        if (configured) Text("Active: ${Prefs.unlockType.value.label} unlock", color = p.good, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp))
        Text("Needs Accessibility control. If the code is wrong SAM won't retry, so your phone never gets locked out.", color = p.textDim, fontSize = 11.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 8.dp))
    }
}

// ---------------- voice picker ----------------

private fun sample(lang: AppLanguage) = when (lang) {
    AppLanguage.ENGLISH -> "Hi Boss, I'm Sam. How do I sound?"
    AppLanguage.BENGALI -> "হাই বস, আমি স্যাম। আমার গলা কেমন লাগছে?"
    AppLanguage.HINDI -> "हाय बॉस, मैं सैम हूँ। मेरी आवाज़ कैसी लग रही है?"
}

private fun voiceLabel(v: Voice, index: Int): String {
    val code = Regex("-x-([a-z]{3})").find(v.name)?.groupValues?.get(1)?.uppercase()
    val kind = if (v.isNetworkConnectionRequired) "HD · online" else "offline"
    return "Voice ${index + 1}${code?.let { " ($it)" } ?: ""} · $kind"
}

@Composable
private fun VoicePicker(tts: VoiceOutput, lang: AppLanguage, gender: VoiceGender, title: String) {
    val p = LocalSam.current
    val overrides by Prefs.voiceOverrides.collectAsState()
    var open by remember { mutableStateOf(false) }
    val voices = remember(lang) { tts.voicesFor(lang) }
    val chosen = remember(overrides, lang, gender) { tts.pickVoice(lang, gender).first }
    val isManual = Prefs.voiceOverride(lang, gender) != null

    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(p.surfaceHi)) {
        Row(Modifier.fillMaxWidth().clickable { open = !open }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, color = p.text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text(
                    chosen?.let { voiceLabel(it, voices.indexOf(it).coerceAtLeast(0)) + if (isManual) " · chosen" else " · auto" } ?: "No voice installed: download in Text-to-speech settings",
                    color = p.textDim, fontSize = 12.sp
                )
            }
            Icon(if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, tint = p.textDim)
        }
        AnimatedVisibility(open, enter = expandVertically(tween(200)) + fadeIn(tween(200)), exit = shrinkVertically(tween(160)) + fadeOut(tween(120))) {
            Column(Modifier.padding(start = 8.dp, end = 8.dp, bottom = 8.dp)) {
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { Prefs.setVoiceOverride(lang, gender, null) }.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Radio(!isManual); Spacer(Modifier.width(10.dp)); Text("Automatic", color = p.text, fontSize = 13.sp)
                }
                voices.forEachIndexed { i, v ->
                    val sel = isManual && chosen?.name == v.name
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { Prefs.setVoiceOverride(lang, gender, v.name) }.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Radio(sel); Spacer(Modifier.width(10.dp))
                        Text(voiceLabel(v, i), color = p.text, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        IconButton(onClick = { tts.speakWith(sample(lang), lang, Mood.NORMAL, v) }) {
                            Box(Modifier.size(32.dp).clip(CircleShape).background(p.accentBrush), contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.PlayArrow, "Preview", tint = Color.White, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
                Text("Tap ▶ to hear, tap a row to choose it.", color = p.textDim, fontSize = 11.sp, modifier = Modifier.padding(8.dp))
            }
        }
    }
}

// ---------------- building blocks ----------------

@Composable
private fun Radio(on: Boolean) {
    val p = LocalSam.current
    Box(Modifier.size(20.dp).clip(CircleShape).border(2.dp, if (on) p.accent else p.textDim, CircleShape), contentAlignment = Alignment.Center) {
        if (on) Box(Modifier.size(10.dp).clip(CircleShape).background(p.accent))
    }
}

@Composable
private fun Section(title: String, icon: ImageVector, content: @Composable ColumnScope.() -> Unit) {
    val p = LocalSam.current
    Column(
        Modifier.fillMaxWidth().padding(bottom = 14.dp).clip(RoundedCornerShape(24.dp)).background(p.surface)
            .border(1.dp, p.stroke, RoundedCornerShape(24.dp)).padding(18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(34.dp).clip(RoundedCornerShape(11.dp)).background(p.accentBrush), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = Color.White, modifier = Modifier.size(19.dp))
            }
            Spacer(Modifier.width(12.dp))
            Text(title, color = p.text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(14.dp))
        content()
    }
}

@Composable
private fun Stat(value: String, label: String, modifier: Modifier) {
    val p = LocalSam.current
    Column(modifier.clip(RoundedCornerShape(16.dp)).background(p.surfaceHi).padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = p.accent, fontSize = 22.sp, fontWeight = FontWeight.Black)
        Text(label, color = p.textDim, fontSize = 11.sp)
    }
}

@Composable
private fun PrimaryButton(text: String, onClick: () -> Unit) {
    val p = LocalSam.current
    Box(Modifier.clip(RoundedCornerShape(50)).background(p.accentBrush).clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 11.dp)) {
        Text(text, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
    }
}

@Composable
private fun GhostButton(text: String, color: Color, onClick: () -> Unit) {
    val p = LocalSam.current
    Box(Modifier.clip(RoundedCornerShape(50)).border(1.dp, p.stroke, RoundedCornerShape(50)).background(SolidColor(p.surfaceHi)).clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 10.dp)) {
        Text(text, color = color, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
    }
}

@Composable
private fun fieldColors(): androidx.compose.material3.TextFieldColors {
    val p = LocalSam.current
    return OutlinedTextFieldDefaults.colors(
        focusedBorderColor = p.accent, unfocusedBorderColor = p.stroke,
        focusedContainerColor = p.surfaceHi, unfocusedContainerColor = p.surfaceHi,
        focusedLabelColor = p.accent, cursorColor = p.accent,
        focusedTextColor = p.text, unfocusedTextColor = p.text,
    )
}

@Composable
private fun SliderRow(title: String, value: String, v: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    val p = LocalSam.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = p.text, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Text(value, color = p.accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
    Slider(v, onChange, valueRange = range, colors = SliderDefaults.colors(thumbColor = p.accent, activeTrackColor = p.accent, inactiveTrackColor = p.stroke))
}

@Composable
private fun Toggle(title: String, sub: String, value: Boolean, onChange: (Boolean) -> Unit) {
    val p = LocalSam.current
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = p.text, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(sub, color = p.textDim, fontSize = 12.sp, lineHeight = 16.sp)
        }
        Spacer(Modifier.width(10.dp))
        Switch(value, onChange, colors = SwitchDefaults.colors(checkedTrackColor = p.accent, checkedThumbColor = Color.White))
    }
}
