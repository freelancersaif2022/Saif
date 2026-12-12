package com.saif.sam.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Accessibility
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Assistant
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.SettingsSuggest
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saif.sam.service.SamService

private fun iconFor(id: String): ImageVector = when (id) {
    "mic" -> Icons.Rounded.Mic
    "notif" -> Icons.Rounded.Notifications
    "phone" -> Icons.Rounded.Call
    "bt" -> Icons.Rounded.Bluetooth
    "camera" -> Icons.Rounded.PhotoCamera
    "a11y" -> Icons.Rounded.Accessibility
    "admin" -> Icons.Rounded.AdminPanelSettings
    "write" -> Icons.Rounded.SettingsSuggest
    "dnd" -> Icons.Rounded.DoNotDisturbOn
    "nl" -> Icons.Rounded.NotificationsActive
    "overlay" -> Icons.Rounded.Layers
    "battery" -> Icons.Rounded.BatteryChargingFull
    else -> Icons.Rounded.Assistant
}

@Composable
fun SetupScreen(activity: MainActivity) {
    val ctx = LocalContext.current
    val p = LocalSam.current
    val tick by activity.resumeTick.collectAsState()
    var localTick by remember { mutableIntStateOf(0) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        localTick++
        if (PermissionCenter.items().first().granted(ctx)) SamService.start(ctx)
    }
    val items = remember(tick, localTick) { PermissionCenter.items() }
    val states = remember(tick, localTick) { items.map { it.granted(ctx) } }
    val done = states.count { it }
    val progress by animateFloatAsState(done / items.size.toFloat(), tween(600), label = "prog")

    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            // ---------- hero ----------
            Row(
                Modifier.fillMaxWidth().shadow(20.dp, RoundedCornerShape(28.dp), ambientColor = p.accent, spotColor = p.accent)
                    .clip(RoundedCornerShape(28.dp)).background(p.deepBrush).padding(22.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Full phone control", fontSize = 24.sp, fontWeight = FontWeight.Black, color = Color.White)
                    Spacer(Modifier.height(6.dp))
                    Text("Grant these once. Everything stays on your phone.", color = Color.White.copy(alpha = 0.75f), fontSize = 13.sp, lineHeight = 18.sp)
                }
                Spacer(Modifier.width(12.dp))
                Box(Modifier.size(84.dp), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) {
                        drawArc(Color.White.copy(alpha = 0.15f), 0f, 360f, false, style = Stroke(9f))
                        drawArc(Brush.sweepGradient(listOf(Color(0xFF5CFFCB), Color(0xFF1EE38C), Color(0xFF5CFFCB))), -90f, 360f * progress, false, style = Stroke(9f, cap = StrokeCap.Round))
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("$done/${items.size}", color = Color.White, fontWeight = FontWeight.Black, fontSize = 18.sp)
                        Text("done", color = Color.White.copy(alpha = 0.7f), fontSize = 10.sp)
                    }
                }
            }
        }
        item {
            Box(
                Modifier.fillMaxWidth().height(54.dp)
                    .shadow(14.dp, RoundedCornerShape(18.dp), ambientColor = p.accent, spotColor = p.accent)
                    .clip(RoundedCornerShape(18.dp)).background(p.accentBrush)
                    .clickable { launcher.launch(PermissionCenter.allRuntime()) },
                contentAlignment = Alignment.Center
            ) { Text("Grant all basic permissions", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp) }
        }
        items(items.indices.toList()) { i ->
            val item = items[i]; val ok = states[i]
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(p.surface)
                    .border(1.dp, if (ok) p.good.copy(alpha = 0.35f) else p.stroke, RoundedCornerShape(22.dp))
                    .clickable(enabled = !ok) {
                        if (item.kind == PermissionCenter.Kind.RUNTIME) launcher.launch(item.runtime.toTypedArray())
                        else item.open(ctx)?.let { intent ->
                            runCatching { ctx.startActivity(intent) }.onFailure { runCatching { ctx.startActivity(PermissionCenter.appDetails(ctx)) } }
                        }
                    }
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier.size(46.dp).clip(RoundedCornerShape(15.dp))
                        .background(if (ok) p.good.copy(alpha = 0.14f) else p.surfaceHi),
                    contentAlignment = Alignment.Center
                ) { Icon(iconFor(item.id), null, tint = if (ok) p.good else p.accentDeep.takeIf { !p.isDark } ?: p.accent, modifier = Modifier.size(24.dp)) }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(item.title, color = p.text, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1)
                    if (item.required && !ok) { Spacer(Modifier.height(4.dp)); Chip("REQUIRED", p.warn) }
                    Spacer(Modifier.height(3.dp))
                    Text(item.why, color = p.textDim, fontSize = 12.sp, lineHeight = 16.sp)
                }
                Spacer(Modifier.width(10.dp))
                if (ok) {
                    Box(Modifier.size(32.dp).clip(CircleShape).background(p.good), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                } else {
                    Box(Modifier.clip(RoundedCornerShape(50)).background(p.accentBrush).padding(horizontal = 16.dp, vertical = 8.dp)) {
                        Text("Allow", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, softWrap = false)
                    }
                }
            }
        }
        item {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(p.surfaceHi)
                    .clickable { runCatching { ctx.startActivity(PermissionCenter.appDetails(ctx)) } }.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Verified, null, tint = p.accent)
                Spacer(Modifier.width(10.dp))
                Text(
                    "Xiaomi / Oppo / Vivo / Realme / Samsung: also enable Autostart and set Battery to “No restrictions” in App info so SAM keeps listening with the screen off.",
                    color = p.textDim, fontSize = 12.sp, lineHeight = 17.sp
                )
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}
