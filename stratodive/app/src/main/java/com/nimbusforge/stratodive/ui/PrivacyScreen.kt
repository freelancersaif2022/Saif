package com.nimbusforge.stratodive.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object PrivacyText {
    const val TITLE = "Privacy Policy"
    const val UPDATED = "Effective date: December 18, 2026"
    val sections = listOf(
        "Overview" to "This Privacy Policy explains how Stratodive: Freefall Odyssey (\"the Game\") handles information. We respect your privacy. The Game is designed to be enjoyed completely offline and without sharing any personal data.",
        "Information We Collect" to "The Game does not collect, store, transmit or sell any personal information. There is no account, no sign-in and no registration. We do not collect your name, email address, phone number, location, contacts, photos, device identifiers or any other personal data.",
        "Data Stored on Your Device" to "To remember your progress, the Game saves a small amount of information only on your own device: unlocked levels, stars earned, best scores and your sound and music settings. This data never leaves your device and is not accessible to us. It is removed when you clear the app data or uninstall the Game.",
        "Internet and Permissions" to "The Game does not require an internet connection and does not request any special permissions. It does not access your camera, microphone, location, contacts, storage files or other personal content.",
        "Advertising and Analytics" to "The Game contains no advertisements, no analytics tools and no third-party services that collect data about you.",
        "Children's Privacy" to "The Game is suitable for players of all ages. Because the Game does not collect any personal information, it does not knowingly collect information from children under the age of 13 or from anyone else.",
        "Security" to "Since no personal data is collected or transmitted, there is no personal data that could be exposed. Your local game progress is protected by the standard security of your Android device.",
        "Changes to This Policy" to "We may update this Privacy Policy from time to time. Any changes will be published in an updated version of the Game and on its store listing. Continued use of the Game after an update means you accept the revised policy.",
        "Contact" to "If you have any questions about this Privacy Policy, please reach out through the developer contact options available on the Game's Google Play store page.",
    )

    fun asPlainText(): String = buildString {
        appendLine("Stratodive: Freefall Odyssey - $TITLE")
        appendLine(UPDATED)
        appendLine()
        sections.forEachIndexed { i, (h, b) -> appendLine("${i + 1}. $h"); appendLine(b); appendLine() }
    }
}

@Composable
fun PrivacyScreen(onBack: () -> Unit) {
    BackHandler { onBack() }
    Box(Modifier.fillMaxSize()) {
        MenuBackground(showDiver = false)
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RoundButton(onBack) { backIcon() }
                Spacer(Modifier.width(14.dp))
                Title3D("PRIVACY POLICY", 26.sp)
            }
            Spacer(Modifier.height(12.dp))
            val shape = RoundedCornerShape(22.dp)
            Column(
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(shape)
                    .background(Color(0xE60C1438))
                    .border(2.dp, Color(0x669FDCFF), shape)
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp)
            ) {
                Label("Stratodive: Freefall Odyssey", 18.sp, weight = FontWeight.Black, align = TextAlign.Start, color = Color(0xFFFFD27A))
                Label(PrivacyText.UPDATED, 13.sp, color = Color(0xAAFFFFFF), align = TextAlign.Start, weight = FontWeight.Medium, shadow = false)
                Spacer(Modifier.height(12.dp))
                PrivacyText.sections.forEachIndexed { i, (h, b) ->
                    Label("${i + 1}. $h", 16.sp, weight = FontWeight.ExtraBold, align = TextAlign.Start)
                    Spacer(Modifier.height(4.dp))
                    Label(b, 14.sp, color = Color(0xE6FFFFFF), weight = FontWeight.Normal, align = TextAlign.Start, shadow = false)
                    Spacer(Modifier.height(14.dp))
                }
            }
        }
    }
}
