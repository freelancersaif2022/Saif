package com.nimbusforge.stratodive

import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.nimbusforge.stratodive.audio.SoundManager
import com.nimbusforge.stratodive.data.Prefs
import com.nimbusforge.stratodive.ui.GameScreen
import com.nimbusforge.stratodive.ui.LevelSelectScreen
import com.nimbusforge.stratodive.ui.LocalSound
import com.nimbusforge.stratodive.ui.MenuScreen
import com.nimbusforge.stratodive.ui.PrivacyScreen
import com.nimbusforge.stratodive.ui.SplashScreen

enum class Screen { SPLASH, MENU, LEVELS, GAME, PRIVACY }

class MainActivity : ComponentActivity() {
    private lateinit var sound: SoundManager
    private lateinit var prefs: Prefs
    private val appPaused = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        hideBars()
        prefs = Prefs(this)
        sound = SoundManager(this).apply { soundOn = prefs.soundOn; musicOn = prefs.musicOn }
        setContent {
            CompositionLocalProvider(LocalSound provides sound) {
                App(prefs, sound, appPaused.value) { finish() }
            }
        }
    }

    private fun hideBars() {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideBars()
    }

    override fun onPause() {
        super.onPause()
        appPaused.value = true
        sound.onPause()
    }

    override fun onResume() {
        super.onResume()
        appPaused.value = false
        sound.onResume()
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isFinishing) sound.release()
    }
}

@Composable
fun App(prefs: Prefs, sound: SoundManager, appPaused: Boolean, onExit: () -> Unit) {
    var screen by remember { mutableStateOf(Screen.SPLASH) }
    var level by remember { mutableIntStateOf(1) }
    var run by remember { mutableIntStateOf(0) }
    Box(Modifier.fillMaxSize().background(Color(0xFF050816))) {
        Crossfade(screen, animationSpec = tween(380), label = "screens") { s ->
            when (s) {
                Screen.SPLASH -> SplashScreen { screen = Screen.MENU }
                Screen.MENU -> MenuScreen(
                    prefs, sound,
                    onPlay = { level = prefs.unlocked.coerceIn(1, 10); run++; screen = Screen.GAME },
                    onLevels = { screen = Screen.LEVELS },
                    onPrivacy = { screen = Screen.PRIVACY },
                    onExit = onExit
                )
                Screen.LEVELS -> LevelSelectScreen(prefs, onBack = { screen = Screen.MENU }) { level = it; run++; screen = Screen.GAME }
                Screen.PRIVACY -> PrivacyScreen { screen = Screen.MENU }
                Screen.GAME -> key(level, run) {
                    GameScreen(
                        level, prefs, sound, appPaused,
                        onRestart = { run++ },
                        onMenu = { screen = Screen.MENU },
                        onNext = { level = it; run++ }
                    )
                }
            }
        }
    }
}
