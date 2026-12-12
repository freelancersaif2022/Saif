package com.saif.sam.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saif.sam.service.SamService

@Composable
fun SetupScreen(activity: MainActivity) {
    val ctx = LocalContext.current
    val tick by activity.resumeTick.collectAsState()
    var localTick by remember { mutableIntStateOf(0) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        localTick++
        if (PermissionCenter.items().first().granted(ctx)) SamService.start(ctx)
    }
    val items = remember(tick, localTick) { PermissionCenter.items() }
    val states = remember(tick, localTick) { items.map { it.granted(ctx) } }
    val done = states.count { it }

    Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(12.dp))
        Text("Full phone control", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Color.White)
        Text("Give SAM these permissions once. Everything stays on your phone.", color = SamColors.TextDim, fontSize = 14.sp)
        Spacer(Modifier.height(14.dp))
        LinearProgressIndicator(
            progress = { done / items.size.toFloat() }, modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)),
            color = SamColors.Good, trackColor = SamColors.SurfaceHi,
        )
        Text("$done of ${items.size} granted", color = SamColors.TextDim, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
        Spacer(Modifier.height(10.dp))
        Button(
            onClick = { launcher.launch(PermissionCenter.allRuntime()) },
            modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = SamColors.Accent)
        ) { Text("Grant all basic permissions", fontWeight = FontWeight.SemiBold) }
        Spacer(Modifier.height(12.dp))

        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
            items(items.indices.toList()) { i ->
                val item = items[i]; val ok = states[i]
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(SamColors.Surface)
                        .border(1.dp, if (ok) SamColors.Good.copy(alpha = 0.35f) else SamColors.Stroke, RoundedCornerShape(18.dp))
                        .clickable(enabled = !ok) {
                            if (item.kind == PermissionCenter.Kind.RUNTIME) launcher.launch(item.runtime.toTypedArray())
                            else item.open(ctx)?.let { intent ->
                                runCatching { ctx.startActivity(intent) }.onFailure { runCatching { ctx.startActivity(PermissionCenter.appDetails(ctx)) } }
                            }
                        }
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, null,
                        tint = if (ok) SamColors.Good else if (item.required) SamColors.Warn else SamColors.TextDim,
                        modifier = Modifier.size(26.dp)
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(item.title, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                            if (item.required && !ok) {
                                Spacer(Modifier.width(8.dp))
                                Box(Modifier.clip(CircleShape).background(SamColors.Warn.copy(alpha = 0.18f)).padding(horizontal = 8.dp, vertical = 2.dp)) {
                                    Text("Needed", color = SamColors.Warn, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        Text(item.why, color = SamColors.TextDim, fontSize = 12.sp, lineHeight = 16.sp)
                    }
                    if (!ok) Text("Allow", color = SamColors.Cyan, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
            item {
                Text(
                    "Tip: on Xiaomi / Oppo / Vivo / Realme / Samsung also enable Autostart and set Battery to “No restrictions” for SAM in App info, so it keeps listening when the screen is off.",
                    color = SamColors.TextDim, fontSize = 12.sp, lineHeight = 17.sp,
                    modifier = Modifier.padding(vertical = 12.dp).clickable { runCatching { ctx.startActivity(PermissionCenter.appDetails(ctx)) } }
                )
            }
        }
    }
}
