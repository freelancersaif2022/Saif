package com.saif.sam.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.saif.sam.core.Prefs
import com.saif.sam.service.SamService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    /** Bumped every time we come back to the app so permission cards refresh. */
    val resumeTick = MutableStateFlow(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT), navigationBarStyle = SystemBarStyle.dark(0xFF05060F.toInt()))
        lifecycleScope.launch { repeatOnLifecycle(Lifecycle.State.RESUMED) { resumeTick.value++ } }
        if (Prefs.serviceEnabled) runCatching { SamService.start(this) }
        handleAssist(intent)

        setContent {
            SamTheme {
                var tab by rememberSaveable { mutableIntStateOf(0) }
                Scaffold(
                    containerColor = SamColors.Bg,
                    bottomBar = {
                        NavigationBar(containerColor = SamColors.Surface.copy(alpha = 0.96f), tonalElevation = 0.dp) {
                            val items = listOf("Assistant" to Icons.Rounded.GraphicEq, "Setup" to Icons.Rounded.Shield, "Settings" to Icons.Rounded.Tune)
                            items.forEachIndexed { i, (label, icon) ->
                                NavigationBarItem(
                                    selected = tab == i, onClick = { tab = i },
                                    icon = { Icon(icon, null) }, label = { Text(label) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = Color.White, selectedTextColor = Color.White,
                                        indicatorColor = SamColors.Accent.copy(alpha = 0.35f),
                                        unselectedIconColor = SamColors.TextDim, unselectedTextColor = SamColors.TextDim,
                                    )
                                )
                            }
                        }
                    }
                ) { pad ->
                    Box(
                        Modifier.fillMaxSize()
                            .background(Brush.verticalGradient(listOf(Color(0xFF0B0920), SamColors.Bg, SamColors.Bg)))
                            .padding(pad)
                    ) {
                        AnimatedContent(tab, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "tab") { t ->
                            when (t) {
                                0 -> HomeScreen(onOpenSetup = { tab = 1 })
                                1 -> SetupScreen(this@MainActivity)
                                else -> SettingsScreen()
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleAssist(intent)
    }

    /** Long-press Home (when SAM is the default assistant) wakes SAM immediately. */
    private fun handleAssist(intent: Intent?) {
        if (intent?.action == Intent.ACTION_ASSIST) runCatching { SamService.start(this, SamService.ACTION_WAKE) }
    }
}

