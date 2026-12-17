package cn.banxu

import android.app.Activity
import android.content.Context
import android.content.res.Configuration
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.*
import androidx.compose.ui.platform.*
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.delay
import java.time.LocalDateTime

internal const val SUN_PREF="beijing_daylight"
val LocalDaylight=staticCompositionLocalOf{Daylight(0,0)}
val LocalSunMode=staticCompositionLocalOf<MutableState<Boolean>>{error("缺少主题设置")}

@Composable fun DayTheme(content:@Composable ()->Unit){
    val c=LocalContext.current
    val mode=remember{mutableStateOf(c.store.getBoolean(SUN_PREF,true))}
    var now by remember{mutableStateOf(LocalDateTime.now(beijingZone))}
    LifecycleResumeEffect(Unit){
        now=LocalDateTime.now(beijingZone)
        onPauseOrDispose{}
    }
    LaunchedEffect(Unit){
        while(true){
            delay(60000-System.currentTimeMillis()%60000+30)
            now=LocalDateTime.now(beijingZone)
        }
    }
    val sun=remember(now.toLocalDate()){beijingSun(now.toLocalDate())}
    val dark=if(mode.value)sun.darkAt(now.toLocalTime()) else isSystemInDarkTheme()
    val base=LocalConfiguration.current
    val config=remember(base,dark){
        Configuration(base).apply{
            val style=if(dark)Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
            uiMode=(uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or style
        }
    }
    val view=LocalView.current
    SideEffect{
        (c as? Activity)?.let{
            WindowCompat.getInsetsController(it.window,view).apply{
                isAppearanceLightStatusBars=!dark
                isAppearanceLightNavigationBars=!dark
            }
        }
    }
    CompositionLocalProvider(LocalConfiguration provides config,LocalDaylight provides sun,LocalSunMode provides mode){
        BanxuTheme(content)
    }
}

fun Context.setSunMode(enabled:Boolean){
    store.edit().putBoolean(SUN_PREF,enabled).apply()
    refreshWidgets(this,readPlan())
}
