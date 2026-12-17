package cn.banxu

import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*

import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect

enum class LockStep { FULL_SCREEN, XIAOMI }

internal val isMi get()=devicePhone.mi

// HyperOS-specific checks are optional. An unavailable vendor API is not a denial.
fun Context.miLockAllowed():Boolean?{
    if(!isMi)return null
    return runCatching{
        val manager=getSystemService(AppOpsManager::class.java)
        val check=AppOpsManager::class.java.getMethod("checkOpNoThrow",
            Integer.TYPE,Integer.TYPE,String::class.java)
        val modes=listOf(10020,10021).map{check.invoke(manager,it,applicationInfo.uid,packageName) as Int}
        when{
            modes.all{it==AppOpsManager.MODE_ALLOWED}->true
            modes.any{it==AppOpsManager.MODE_IGNORED || it==AppOpsManager.MODE_ERRORED}->false
            else->null
        }
    }.getOrNull()
}

fun Context.openLockAccess(step:LockStep){
    val uri=Uri.fromParts("package",packageName,null)
    val target=if(step==LockStep.XIAOMI)
        Intent("miui.intent.action.APP_PERM_EDITOR").setPackage("com.miui.securitycenter")
            .putExtra("extra_pkgname",packageName)
    else if(Build.VERSION.SDK_INT>=34)Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,uri)
    else Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,uri)
    runCatching{startActivity(target)}.onFailure{
        launch(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,uri))
    }
}

@Composable fun XiaomiLockLine(){
    if(!isMi)return
    val c=LocalContext.current
    var status by remember{mutableStateOf<Boolean?>(null)}
    LifecycleResumeEffect(Unit){
        status=c.miLockAllowed()
        onPauseOrDispose{}
    }
    Line("锁屏显示与后台弹窗",Icons.Rounded.Lock,when(status){
        true->"已允许"
        false->"去开启"
        null->"查看设置"
    }){c.openLockAccess(LockStep.XIAOMI)}
}
