package com.saif.sam.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saif.sam.core.MemoryStore
import com.saif.sam.core.Prefs
import com.saif.sam.core.SamState
import com.saif.sam.service.SamService

@Composable
fun SettingsScreen() {
    val ctx = LocalContext.current
    val name by Prefs.userName.collectAsState()
    val key by Prefs.apiKey.collectAsState()
    val model by Prefs.model.collectAsState()
    val autoLang by Prefs.autoLanguage.collectAsState()
    val silentBeep by Prefs.silentBeep.collectAsState()
    val rate by Prefs.speechRate.collectAsState()
    var memTick by remember { mutableIntStateOf(0) }

    Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(20.dp)) {
        Text("Settings", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Color.White)
        Spacer(Modifier.height(16.dp))

        Card("Personal") {
            var n by remember { mutableStateOf(name) }
            Field("What should SAM call you?", n) { n = it; Prefs.setUserName(it) }
        }

        Card("AI brain (Claude)") {
            Text("Phone commands work offline. For natural human conversation in all 3 languages, paste your Anthropic API key (console.anthropic.com › API keys). It's stored only on this phone.",
                color = SamColors.TextDim, fontSize = 12.sp, lineHeight = 17.sp)
            Spacer(Modifier.height(10.dp))
            var k by remember { mutableStateOf(key) }
            var show by remember { mutableStateOf(false) }
            OutlinedTextField(
                value = k, onValueChange = { k = it; Prefs.setApiKey(it) }, label = { Text("API key") },
                singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp),
                visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                trailingIcon = { IconButton(onClick = { show = !show }) { Icon(if (show) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, null) } },
                colors = fieldColors()
            )
            Spacer(Modifier.height(12.dp))
            Text("Model", color = SamColors.TextDim, fontSize = 12.sp)
            Spacer(Modifier.height(6.dp))
            Prefs.MODELS.forEach { (id, label) ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(12.dp))
                        .background(if (id == model) SamColors.Accent.copy(alpha = 0.22f) else Color.Transparent)
                        .border(1.dp, if (id == model) SamColors.Accent else SamColors.Stroke, RoundedCornerShape(12.dp))
                        .clickable { Prefs.setModel(id) }.padding(12.dp)
                ) { Text(label, color = Color.White, fontSize = 14.sp) }
            }
        }

        Card("Voice & listening") {
            Toggle("Auto-detect language", "Reply in Bengali / Hindi when you speak it, even if another language is selected", autoLang) { Prefs.setAutoLanguage(it) }
            Toggle("Silent listening", "Hide the beep some phones play each time listening restarts", silentBeep) { Prefs.setSilentBeep(it) }
            Spacer(Modifier.height(8.dp))
            Text("Speaking speed: ${"%.1f".format(rate)}x", color = Color.White, fontSize = 14.sp)
            Slider(
                value = rate, onValueChange = { Prefs.setSpeechRate(it) }, valueRange = 0.6f..1.6f,
                colors = SliderDefaults.colors(thumbColor = SamColors.Cyan, activeTrackColor = SamColors.Accent)
            )
            Text("For the most natural voice install Google “Speech Services” and download Bengali & Hindi voices in Settings › Text-to-speech, and the offline speech packs in the Google app.",
                color = SamColors.TextDim, fontSize = 12.sp, lineHeight = 17.sp)
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = { SamService.start(ctx, SamService.ACTION_TEXT, "hello") }) { Text("Test voice") }
        }

        Card("Memory (stored on this phone)") {
            val facts = remember(memTick) { MemoryStore.facts() }
            val aliases = remember(memTick) { MemoryStore.aliases() }
            val learned = remember(memTick) { MemoryStore.learnedCount() }
            Text("Learned phrases: $learned   ·   Facts: ${facts.size}   ·   Shortcuts: ${aliases.size}", color = Color.White, fontSize = 13.sp)
            Text("Teach a shortcut by saying: “When I say good night, turn off the flashlight”.", color = SamColors.TextDim, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
            aliases.forEach { (t, c) ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
                    Text("“$t” → $c", color = Color.White, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    IconButton(onClick = { MemoryStore.removeAlias(t); memTick++ }) { Icon(Icons.Rounded.Close, "Remove", tint = SamColors.TextDim) }
                }
            }
            facts.takeLast(10).forEach { Text("• $it", color = SamColors.TextDim, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp)) }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = { SamState.clearChat() }) { Text("Clear chat") }
                OutlinedButton(onClick = { MemoryStore.forgetAll(); memTick++ }) { Text("Erase memory", color = SamColors.Bad) }
            }
        }
        Spacer(Modifier.height(24.dp))
        Text("SAM 1.0 · Kotlin + Jetpack Compose", color = SamColors.TextDim, fontSize = 12.sp, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun Card(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(bottom = 14.dp).clip(RoundedCornerShape(20.dp)).background(SamColors.Surface)
            .border(1.dp, SamColors.Stroke, RoundedCornerShape(20.dp)).padding(16.dp)
    ) {
        Text(title.uppercase(), color = SamColors.Cyan, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
        Spacer(Modifier.height(10.dp))
        content()
    }
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = SamColors.Accent, unfocusedBorderColor = SamColors.Stroke,
    focusedContainerColor = SamColors.Bg, unfocusedContainerColor = SamColors.Bg,
)

@Composable
private fun Field(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(value = value, onValueChange = onChange, label = { Text(label) }, singleLine = true,
        modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), colors = fieldColors())
}

@Composable
private fun Toggle(title: String, sub: String, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 14.sp)
            Text(sub, color = SamColors.TextDim, fontSize = 12.sp, lineHeight = 16.sp)
        }
        Spacer(Modifier.width(10.dp))
        Switch(value, onChange, colors = SwitchDefaults.colors(checkedTrackColor = SamColors.Accent))
    }
}
