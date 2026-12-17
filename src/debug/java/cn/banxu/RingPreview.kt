package cn.banxu

import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalConfiguration

// Debug-only visual inspection. Never start Sound, change alarms or bypass the lock screen.
class RingPreview : ComponentActivity() {
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        enableEdgeToEdge()
        val mode = if (intent.getBooleanExtra("night", true))
            Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
        setContent {
            val config = Configuration(LocalConfiguration.current).apply {
                uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or mode
            }
            CompositionLocalProvider(LocalConfiguration provides config) {
                BanxuTheme { RingFace("上午班 · 静默预览   09:00", ::finish, ::finish) }
            }
        }
    }
}
