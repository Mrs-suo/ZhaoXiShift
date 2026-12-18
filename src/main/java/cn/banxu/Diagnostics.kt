package cn.banxu

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.*
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalMaterial3Api::class)
@Composable internal fun Diagnostics(hasAlarms:Boolean,settings:()->Unit,close:()->Unit){
    val c=LocalContext.current
    val scope=rememberCoroutineScope()
    var resume by remember{mutableIntStateOf(0)}
    LifecycleResumeEffect(Unit){resume++;onPauseOrDispose{}}
    val access=remember(resume){c.alarmAccess()}
    val guard by guardState.collectAsState()
    val status=remember(resume,guard){
        runCatching{c.alarmChecks()}.getOrElse{listOf(Finding("系统状态","读取失败",true))}
    }
    val device=remember{
        val version=c.packageManager.getPackageInfo(c.packageName,0).versionName
        "${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE} · v$version"
    }
    val revision by traceVersion.collectAsState()
    val events=remember(revision,resume){c.traceLines()}
    var clear by remember{mutableStateOf(false)}
    var expanded by rememberSaveable{mutableStateOf(false)}
    var pending by rememberSaveable{mutableStateOf("")}
    val export=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")){uri->
        val report=pending
        pending=""
        if(uri!=null && report.isNotBlank())scope.launch{
            val ok=withContext(Dispatchers.IO){
                runCatching{requireNotNull(c.contentResolver.openOutputStream(uri,"wt")).bufferedWriter().use{it.write(report)}}.isSuccess
            }
            c.say(if(ok)"诊断报告已保存" else "保存失败，请更换目录")
        }
    }
    ModalBottomSheet(onDismissRequest=close,sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true),
        containerColor=colors.background,contentColor=colors.onSurface,dragHandle=null,
        contentWindowInsets={WindowInsets.safeDrawing.union(WindowInsets.mandatorySystemGestures)}){
        Column(Modifier.fillMaxSize()){
            Row(Modifier.padding(start=20.dp,end=6.dp,top=10.dp),verticalAlignment=Alignment.CenterVertically){
                Text("闹钟诊断",Modifier.weight(1f),fontWeight=FontWeight.Bold,fontSize=23.sp)
                TextButton(settings){Text("权限设置")}
                IconButton(close){Icon(Icons.Rounded.Close,"关闭")}
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())){
                Text(device,Modifier.padding(horizontal=20.dp),color=colors.onSurfaceVariant,fontSize=13.sp)
                AlarmStatus(access,hasAlarms,{c.schedule(c.readPlan());resume++})
                Panel{
                    val warnings=status.count{it.warning}
                    Text(if(warnings>0)"建议检查 $warnings 项" else "当前系统状态",fontWeight=FontWeight.Bold,fontSize=17.sp)
                    status.forEach{f->
                        Row(Modifier.fillMaxWidth().padding(top=10.dp),verticalAlignment=Alignment.CenterVertically){
                            Text(f.name,Modifier.weight(1f),fontSize=14.sp)
                            Text(f.value,color=if(f.warning)colors.error else colors.primary,fontWeight=FontWeight.Medium,fontSize=14.sp)
                        }
                    }
                    if(devicePhone==Phone.OPPO)Text("ColorOS · 先切到其他应用测试横幅，再单独熄屏测试亮屏。若只有声音，请在权限设置中检查锁屏通知、全屏提醒和兼容悬浮窗。厂商后台开关需手动核对。",
                        Modifier.padding(top=12.dp).background(colors.secondaryContainer,RoundedCornerShape(14.dp)).padding(12.dp),
                        color=colors.onSecondaryContainer,fontSize=13.sp,lineHeight=19.sp)
                }
                Panel{
                    Row(verticalAlignment=Alignment.CenterVertically){
                        Text("最近事件",Modifier.weight(1f),fontWeight=FontWeight.Bold,fontSize=17.sp)
                        TextButton({clear=true},enabled=events.isNotBlank()){Text("清空")}
                    }
                    if(events.isBlank())Text("还没有记录。开始自检后，可在这里查看触发、播放和亮屏过程。",color=colors.onSurfaceVariant)
                    else{
                        val rows=events.lines().asReversed()
                        rows.take(if(expanded)100 else 6).forEach{row->
                            Text(row.substringBefore("  "),color=colors.primary,fontSize=12.sp,modifier=Modifier.padding(top=8.dp))
                            Text(row.substringAfter("  "),fontSize=14.sp,lineHeight=20.sp)
                        }
                        if(rows.size>6)TextButton({expanded=!expanded}){Text(if(expanded)"收起" else "查看全部 ${rows.size} 条")}
                    }
                }
            }
            Text("仅本机保留最近 100 条。报告含机型、系统版本、权限和响铃时间，不含班表、备注或设备唯一标识。",
                Modifier.padding(horizontal=20.dp,vertical=6.dp),color=colors.onSurfaceVariant,fontSize=12.sp,lineHeight=16.sp)
            Button({
                pending=diagnosticText(device+" · "+Build.DISPLAY+" · "+ZoneId.systemDefault().id+" · "+System.currentTimeMillis().localStamp(),status,events)
                export.launch("朝夕班表-闹钟诊断-${LocalDate.now()}.txt")
            },Modifier.fillMaxWidth().padding(horizontal=16.dp,vertical=8.dp).heightIn(min=48.dp)){
                Icon(Icons.Rounded.FileDownload,null)
                Text("导出诊断报告")
            }
        }
    }
    if(clear)Confirm("清空本机诊断记录？排班和闹钟将保留。",{clear=false}){c.clearTrace()}
}
