package cn.banxu

import android.app.*
import android.content.*
import android.os.*
import android.provider.*
import android.widget.Toast
import androidx.activity.*
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.gestures.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.*
import java.time.*
import java.time.temporal.ChronoUnit
import kotlin.math.*
import com.nlf.calendar.Solar
import com.nlf.calendar.util.HolidayUtil

private fun Context.pick(t:Int,dark:Boolean,save:(Int)->Unit){
    val theme=if(dark) android.R.style.Theme_Material_Dialog_Alert else android.R.style.Theme_Material_Light_Dialog_Alert
    TimePickerDialog(this,theme,{_,h,m->save(h*60+m)},t%1440/60,t%60,true).show()
}
@Composable fun Confirm(title:String,close:()->Unit,yes:()->Unit){
    AlertDialog(onDismissRequest=close,title={Text(title)},confirmButton={TextButton({yes();close()}){Text("确定")}},dismissButton={TextButton(close){Text("取消")}})
}
@Composable fun Preferences(p:Plan,save:Save,guide:()->Unit,cycle:()->Unit){
    val c=LocalContext.current
    val dark=isSystemInDarkTheme()
    var pending by remember{mutableStateOf<Plan?>(null)}
    var diagnostics by rememberSaveable{mutableStateOf(false)}
    if(diagnostics)Diagnostics(p.bells.any{it.enabled && it.shift in p.groups},
        {diagnostics=false;guide()},{diagnostics=false})
    val export=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")){uri->
        if(uri!=null)runCatching{requireNotNull(c.contentResolver.openOutputStream(uri,"wt")).bufferedWriter().use{it.write(p.encode())}}.fold({c.say("备份已保存")},{c.say("导出失败")})
    }
    val restore=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->
        if(uri!=null)runCatching{requireNotNull(c.contentResolver.openInputStream(uri)).bufferedReader().use{Plan.decode(it.readText()).individualSwitches()}}.fold({pending=it},{c.say("备份无效，原数据已保留")})
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())){
        Heading("我的","${c.getString(R.string.app_name)}    /    本地存储 · 离线使用")
        Panel{
            Line("闹钟与后台运行",Icons.Rounded.Alarm,"检查设置",guide)
            Line("闹钟诊断",Icons.Rounded.MonitorHeart,"自检与导出"){diagnostics=true}
            HorizontalDivider(color=colors.outlineVariant)
            val sun=LocalDaylight.current
            val mode=LocalSunMode.current
            Row(verticalAlignment=Alignment.CenterVertically){
                Icon(if(dark)Icons.Rounded.DarkMode else Icons.Rounded.LightMode,null,tint=colors.primary)
                Text("按北京日出日落切换",Modifier.weight(1f).padding(start=12.dp),fontSize=15.sp)
                Switch(mode.value,{mode.value=it;c.setSunMode(it)})
            }
            Text(if(mode.value)"今天  ${sun.rise.hm()} 转浅色 · ${sun.set.hm()} 转深色" else "当前跟随系统外观",fontSize=13.sp,color=colors.onSurfaceVariant)
        }
        Panel{
            Line("周期排班",Icons.Rounded.Autorenew,p.cycleTitle,cycle)
            Line("每周第一天",Icons.Rounded.CalendarToday,if(p.monday)"星期一" else "星期日"){save(p.copy(monday=!p.monday))}
        }
        Panel{
            Text("工作时间",fontWeight=FontWeight.Bold,fontSize=19.sp)
            Text("依次选择开始与结束时间，结束 00:00 代表 24:00。固定闹钟时间不变。",fontSize=13.sp,color=colors.onSurfaceVariant)
            work.forEach{s->Line(s.title,Icons.Rounded.Schedule,p.range(s)){
                val h=p.hours(s)
                c.pick(h.first,dark){a->c.pick(h.second,dark){v->
                    val z=if(v==0)1440 else v
                    if(a>=z)c.say("结束时间需晚于开始时间") else save(p.copy(hours=p.hours+(s to (a to z))))
                }}
            }}
        }
        Panel{
            Line("导出备份",Icons.Rounded.FileDownload,"JSON"){export.launch("${c.getString(R.string.app_name)}-${LocalDate.now()}.json")}
            Line("恢复备份",Icons.Rounded.Restore){restore.launch(arrayOf("*/*"))}
            Line("权限管理",Icons.Rounded.Settings){c.launch(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,android.net.Uri.parse("package:"+c.packageName)))}
        }
        Panel{
            Text("桌面小组件",fontWeight=FontWeight.Bold)
            Text("长按桌面，在小组件中选择「${c.getString(R.string.app_name)}」。拖动边缘放大后可查看明日班次和月历。",color=colors.onSurfaceVariant,fontSize=14.sp)
        }
    }
    pending?.let{v->Confirm("用备份覆盖本机班表、备注与闹钟并重新调度？",{pending=null}){save(v)}}
}
