package cn.banxu

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*

data class AlarmAccess(val notify:Boolean,val precise:Boolean,val full:Boolean,val mi:Boolean?,val xiaomi:Boolean,val lowChannel:Boolean=false){
    val missing get()=listOfNotNull(
        if(!notify)"闹钟通知" else null,
        if(!precise)"精确闹钟" else null,
        if(!full)"全屏提醒" else null,
        if(xiaomi && mi==false)"锁屏显示与后台弹窗" else null
    )
    val summary get()=when{
        missing.isNotEmpty()->"${missing.size} 项待开启"
        lowChannel->"检查通知"
        else->"状态与自检"
    }
}
fun Context.alarmAccess()=AlarmAccess(visibleAlarm,exact,Build.VERSION.SDK_INT<34 ||
    notices.canUseFullScreenIntent(),miLockAllowed(),isMi,notices.getNotificationChannel("bell")?.importance in 1..3)

private fun Context.openGuideSetting(intent:Intent){
    runCatching{startActivity(intent)}.onFailure{
        launch(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:$packageName")))
    }
}

private fun Context.vendorSettings(phone:Phone,power:Boolean){
    val steps=when{
        phone==Phone.OPPO && power->listOf(
            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
            Intent(Intent.ACTION_POWER_USAGE_SUMMARY))
        phone.vivo && !power->listOf(
            Intent().setClassName("com.vivo.permissionmanager","com.vivo.permissionmanager.activity.BgStartUpManagerActivity"),
            Intent().setClassName("com.iqoo.secure","com.iqoo.secure.ui.phoneoptimize.BgStartUpManager"),
            Intent().setClassName("com.iqoo.secure","com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity"))
        phone.vivo->listOf(
            Intent(Intent.ACTION_POWER_USAGE_SUMMARY),
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:$packageName")))
        phone.mi && power->listOf(Intent().setClassName("com.miui.powerkeeper","com.miui.powerkeeper.ui.HiddenAppsConfigActivity")
            .putExtra("package_name",packageName).putExtra("package_label",getString(R.string.app_name)))
        phone.mi->listOf(Intent("miui.intent.action.OP_AUTO_START").setPackage("com.miui.securitycenter"))
        else->emptyList()
    }
    for(target in steps)if(runCatching{startActivity(target)}.isSuccess)return
    openGuideSetting(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:$packageName")))
}

@Composable private fun GuideRow(icon:ImageVector,title:String,sub:String,allowed:Boolean?,action:String="去设置",click:()->Unit){
    val accent=if(allowed==false)colors.error else colors.primary
    Row(Modifier.fillMaxWidth().clickable(onClick=click).padding(vertical=9.dp),verticalAlignment=Alignment.CenterVertically){
        Box(Modifier.size(36.dp).background(accent.copy(.09f),RoundedCornerShape(12.dp)),contentAlignment=Alignment.Center){
            Icon(icon,null,Modifier.size(21.dp),tint=accent)
        }
        Column(Modifier.weight(1f).padding(horizontal=10.dp)){
            Text(title,fontWeight=FontWeight.SemiBold,fontSize=15.sp)
            Text(sub,color=colors.onSurfaceVariant,fontSize=12.sp,lineHeight=17.sp)
        }
        Text(if(allowed==true)"已允许" else action,color=accent,fontSize=13.sp,fontWeight=FontWeight.Medium)
        Icon(if(allowed==true)Icons.Rounded.Check else Icons.Rounded.ChevronRight,null,Modifier.size(17.dp),tint=accent)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun AlarmGuide(access:AlarmAccess,hasAlarms:Boolean,refresh:()->Unit,close:()->Unit){
    val c=LocalContext.current
    val uri=Uri.parse("package:"+c.packageName)
    val prefs=remember{c.getSharedPreferences("onboarding",Context.MODE_PRIVATE)}
    val request=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){refresh()}
    var showLock by rememberSaveable{mutableStateOf(false)}
    val scroll=rememberScrollState()
    LaunchedEffect(showLock){if(showLock){kotlinx.coroutines.delay(320);scroll.animateScrollTo(scroll.maxValue)}}
    val appName=c.getString(R.string.app_name)
    val phone=devicePhone
    val mi=access.xiaomi
    ModalBottomSheet(onDismissRequest=close,sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true),
        containerColor=colors.background,contentColor=colors.onSurface,dragHandle=null,
        contentWindowInsets={WindowInsets.safeDrawing.union(WindowInsets.mandatorySystemGestures)}){
        Column(Modifier.fillMaxWidth().heightIn(max=850.dp).padding(bottom=8.dp)){
            Box(Modifier.align(Alignment.CenterHorizontally).padding(vertical=10.dp).size(40.dp,4.dp)
                .background(colors.onSurface.copy(.16f),CircleShape))
            Row(Modifier.fillMaxWidth().padding(start=22.dp,end=10.dp),verticalAlignment=Alignment.CenterVertically){
                Text("闹钟与后台运行",Modifier.weight(1f),fontSize=23.sp,fontWeight=FontWeight.Bold)
                IconButton(close){Icon(Icons.Rounded.Close,"稍后再说")}
            }
            Text(when{
                !access.notify || !access.precise->"请先开启通知和精确闹钟，「${appName}」才能安排响铃。"
                access.missing.isNotEmpty()->"响铃权限已开启，请继续检查锁屏显示。"
                !hasAlarms->"暂无启用的闹钟，请到「闹钟」添加或开启提醒。"
                else->"响铃权限已开启，请再手动检查后台设置。"
            },Modifier.padding(start=22.dp,end=22.dp,bottom=10.dp),fontSize=14.sp,color=colors.onSurfaceVariant)
            Column(Modifier.weight(1f,false).verticalScroll(scroll)){
                AlarmStatus(access,hasAlarms,refresh)
                Panel{
                    Text("响铃与锁屏",color=colors.primary,fontWeight=FontWeight.Bold)
                    GuideRow(Icons.Rounded.Notifications,"闹钟通知","显示正在响铃的闹钟和操作按钮",access.notify){
                        if(Build.VERSION.SDK_INT>=33 && c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED &&
                            !prefs.getBoolean("notification_requested",false)){
                            prefs.edit().putBoolean("notification_requested",true).apply()
                            request.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }else{
                            val channel=c.notices.areNotificationsEnabled() && (phone==Phone.OPPO || access.lowChannel || c.notices.getNotificationChannel("bell")?.importance==0)
                            c.openGuideSetting(Intent(if(channel)Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS
                                else Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(Settings.EXTRA_APP_PACKAGE,c.packageName).putExtra(Settings.EXTRA_CHANNEL_ID,"bell"))
                        }
                    }
                    if(Build.VERSION.SDK_INT>=31)GuideRow(Icons.Rounded.Schedule,"精确闹钟","按班表准时触发",access.precise){
                        c.openGuideSetting(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,uri))
                    }
                    if(Build.VERSION.SDK_INT>=34)GuideRow(Icons.Rounded.Fullscreen,"全屏提醒","熄屏时唤起响铃页",access.full){
                        c.openLockAccess(LockStep.FULL_SCREEN)
                    }
                    if(phone==Phone.OPPO){
                        GuideRow(Icons.Rounded.NotificationsActive,"ColorOS 横幅与锁屏",
                            "允许横幅和锁屏通知，在「上班闹钟」中关闭静默。熄屏不亮时，在系统设置搜索「锁屏通知亮屏」。",null,"手动检查"){
                            c.openGuideSetting(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,c.packageName))
                        }
                        GuideRow(Icons.Rounded.Fullscreen,"兼容悬浮窗（可选）",
                            "仍只响不弹时，可允许显示在其他应用上层。仅响铃时显示操作卡，锁屏时尝试唤起响铃页。可随时撤销。",
                            if(Settings.canDrawOverlays(c))true else null){
                            c.openGuideSetting(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,uri))
                        }
                    }
                    if(phone.vivo)GuideRow(Icons.Rounded.NotificationsActive,"锁屏与悬浮通知",
                        "通知与状态栏 → 应用通知管理 → 「${appName}」，允许锁屏和悬浮通知；按需开启锁屏通知亮屏。",null,"手动检查"){
                        c.openGuideSetting(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,c.packageName))
                    }
                    if(mi)GuideRow(Icons.Rounded.Lock,"锁屏显示与后台弹窗","两项都选「始终允许」",access.mi,
                        if(access.mi==null)"手动检查" else "去设置"){c.openLockAccess(LockStep.XIAOMI)}
                }
                Panel{
                    Text(phone.display+" 后台运行  ·  手动检查",color=colors.primary,fontWeight=FontWeight.Bold)
                    Text("请勿上滑清除「${appName}」。若已清除，请重新打开并检查下次响铃时间。",Modifier.padding(top=6.dp),fontSize=13.sp,lineHeight=18.sp,color=colors.onSurfaceVariant)
                    GuideRow(Icons.Rounded.PowerSettingsNew,"后台自启动",when{
                        phone.vivo->"设置 → 应用与权限 → 权限管理 → 自启动，允许「${appName}」。也可搜索「自启动」。"
                        phone==Phone.OPPO->"在应用信息中允许后台活动。若系统提供「自启动」或「后台弹出界面」，请一并允许。"
                        mi->"启动管理 → 自启动，打开「${appName}」的开关"
                        else->"在系统的启动管理中允许「${appName}」自启动"
                    },null){c.vendorSettings(phone,false)}
                    GuideRow(Icons.Rounded.BatteryChargingFull,"省电策略",if(phone.vivo)
                        "设置 → 电池 → 后台耗电管理 → 「${appName}」，允许后台耗电或后台高耗电。"
                        else if(phone==Phone.OPPO)"在全部应用中找到「${appName}」，选择不优化。若找不到，请在设置里搜索「应用耗电管理」，允许后台活动。"
                        else "在「${appName}」的耗电管理中选择「无限制」或允许后台运行",null){c.vendorSettings(phone,true)}
                    GuideRow(Icons.Rounded.Lock,"后台任务锁定","减少一键清理时误关「${appName}」的情况",null,
                        if(showLock)"收起" else "看步骤"){showLock=!showLock}
                    AnimatedVisibility(showLock){
                        Text(if(phone.vivo)"在最近任务中下滑「${appName}」卡片，确认出现小锁。部分系统需点卡片菜单并选择「锁定」。"
                            else if(mi)"打开最近任务 → 长按「${appName}」卡片 → 点锁形图标。回到最近任务，检查卡片上是否有小锁。"
                            else "打开最近任务，点「${appName}」卡片的菜单，选择「锁定」或「保留」。不同机型的入口可能不同。",
                            Modifier.fillMaxWidth().background(colors.surfaceContainerHigh,tiny).padding(12.dp),fontSize=14.sp)
                    }
                }
            }
            Button(close,Modifier.fillMaxWidth().padding(horizontal=16.dp,vertical=6.dp).height(50.dp)){
                Text(if(access.missing.isEmpty())"我知道了" else "稍后设置",fontSize=16.sp)
            }
        }
    }
}
