package cn.banxu

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import java.time.LocalDate

@Composable internal fun CustomCycle(p:Plan,today:LocalDate,save:Save){
    var slot by rememberSaveable{mutableIntStateOf(if(p.active<0)0 else p.active)}
    val original=p.rotations.getOrNull(slot)
    var name by rememberSaveable(slot){mutableStateOf(original?.name.orEmpty())}
    var days by rememberSaveable(slot){mutableStateOf<List<Shift>>(original?.days.orEmpty())}
    var position by rememberSaveable(slot,today){mutableIntStateOf(original?.position(today)?:-1)}
    var menu by remember{mutableStateOf(false)}
    var remove by remember{mutableStateOf(false)}
    var editing by remember(slot){mutableIntStateOf(-1)}
    val focus=LocalFocusManager.current
    val title=name.trim().ifEmpty{"我的轮班 ${slot+1}"}
    val duplicate=p.rotations.withIndex().any{it.index!=slot && it.value.name==title}
    val candidate=remember(p,slot,title,days,today,position){
        if(duplicate || position !in days.indices)null
        else p.withRotation(slot,Rotation(title,days,today.minusDays(position.toLong())))
    }
    fun drop(i:Int){
        days=days.filterIndexed{index,_->index!=i}
        position=when{
            i==position->-1
            i<position->position-1
            else->position
        }
    }
    Panel{
        Row(verticalAlignment=Alignment.CenterVertically){
            Box(Modifier.weight(1f)){
                Row(Modifier.clip(tiny).clickable{menu=true}.padding(vertical=8.dp),
                    verticalAlignment=Alignment.CenterVertically){
                    Text(original?.name?:"新建模板",Modifier.weight(1f,false),fontSize=18.sp,
                        fontWeight=FontWeight.Bold,maxLines=1,overflow=TextOverflow.Ellipsis)
                    Icon(Icons.Rounded.ExpandMore,"选择模板",tint=colors.primary)
                }
                DropdownMenu(expanded=menu,onDismissRequest={menu=false}){
                    p.rotations.forEachIndexed{i,item->
                        DropdownMenuItem(text={Text(item.name+" · "+item.days.size+" 天"+if(i==p.active)"  使用中" else "")},
                            onClick={slot=i;menu=false})
                    }
                    DropdownMenuItem(text={Text("新建模板")},onClick={slot=p.rotations.size;menu=false})
                }
            }
            if(original!=null && slot!=p.active)IconButton({remove=true}){Icon(Icons.Rounded.DeleteOutline,"删除模板")}
            if(original!=null)TextButton({slot=p.rotations.size}){
                Icon(Icons.Rounded.Add,null,Modifier.size(18.dp));Text("新建")
            }
        }
        OutlinedTextField(name,{if(it.length<=24)name=it},Modifier.fillMaxWidth(),singleLine=true,
            label={Text("模板名称")},placeholder={Text("我的轮班 ${slot+1}")},shape=tiny,isError=duplicate,
            keyboardOptions=KeyboardOptions(imeAction=ImeAction.Done),keyboardActions=KeyboardActions(onDone={focus.clearFocus()}))
        if(duplicate)Text("名称已被使用，请换个名字",color=colors.error,fontSize=13.sp)
    }
    Panel{
        Row(verticalAlignment=Alignment.CenterVertically){
            Text("轮班顺序",Modifier.weight(1f),fontWeight=FontWeight.Bold,fontSize=18.sp)
            Text("${days.size} 天一轮",color=colors.primary,fontWeight=FontWeight.SemiBold)
            IconButton({drop(days.lastIndex)},enabled=days.isNotEmpty()){Icon(Icons.Rounded.Backspace,"撤回最后一天")}
        }
        Text("按顺序点班次添加每一天，最后一天结束后从头循环。",color=colors.onSurfaceVariant,fontSize=13.sp)
        Row(Modifier.padding(vertical=12.dp),horizontalArrangement=Arrangement.spacedBy(6.dp)){
            Shift.entries.forEach{s->
                Box(Modifier.weight(1f).clip(tiny).background(s.chip).clickable{
                    focus.clearFocus()
                    days=days+s
                }.height(46.dp),contentAlignment=Alignment.Center){
                    Text(s.title,color=s.text,fontSize=14.sp,fontWeight=FontWeight.Bold)
                }
            }
        }
        if(days.isNotEmpty()){
            HorizontalDivider(color=colors.outlineVariant)
            Text("今天是第几天？",Modifier.padding(top=15.dp),fontWeight=FontWeight.Bold,fontSize=17.sp)
            Text(today.label()+" · 点选今天，再点一次可修改该天",fontSize=12.sp,color=colors.onSurfaceVariant)
            FiveColumns(days.size){i->
                val s=days[i]
                val selected=position==i
                Column(Modifier.fillMaxWidth().clip(tiny).background(if(selected)colors.primary else colors.background)
                    .clickable{if(selected)editing=i else position=i}.padding(vertical=9.dp),
                    horizontalAlignment=Alignment.CenterHorizontally){
                    Text(if(selected)"今天" else "第${i+1}天",fontSize=11.sp,
                        color=if(selected)colors.onPrimary else colors.onSurfaceVariant)
                    Text(s.title,fontSize=13.sp,fontWeight=FontWeight.SemiBold,
                        color=if(selected)colors.onPrimary else s.text)
                }
            }
        }
    }
    if(candidate!=null){
        CyclePreview(candidate,today,maxOf(10,days.size*2))
    }
    Generate(candidate,save)
    if(editing in days.indices){
        AlertDialog(onDismissRequest={editing=-1},title={Text("第 ${editing+1} 天")},text={
            Column{
                Shift.entries.forEach{s->
                    Text(s.title,Modifier.fillMaxWidth().clickable{
                        days=days.mapIndexed{index,old->if(index==editing)s else old}
                        editing=-1
                    }.padding(12.dp),color=s.text,fontWeight=FontWeight.Bold)
                }
            }
        },confirmButton={TextButton({editing=-1}){Text("取消")}},
            dismissButton={TextButton({drop(editing);editing=-1}){Text("删除这一天",color=colors.error)}})
    }
    if(remove && original!=null && slot!=p.active)Confirm("删除「${original.name}」？",{remove=false}){
        save(p.copy(rotations=p.rotations.filterIndexed{i,_->i!=slot},active=if(p.active>slot)p.active-1 else p.active))
    }
}

@Composable private fun FiveColumns(count:Int,cell:@Composable (Int)->Unit){
    repeat((count+4)/5){row->
        Row(Modifier.fillMaxWidth().padding(top=8.dp),horizontalArrangement=Arrangement.spacedBy(5.dp)){
            repeat(5){col->
                val i=row*5+col
                Box(Modifier.weight(1f),contentAlignment=Alignment.Center){if(i<count)cell(i)}
            }
        }
    }
}

@Composable internal fun CyclePreview(plan:Plan,today:LocalDate,count:Int){
    var start by remember(count,plan.active){mutableIntStateOf(0)}
    Panel{
        Row(verticalAlignment=Alignment.CenterVertically){
            Text("班表预览",Modifier.weight(1f),fontWeight=FontWeight.Bold,fontSize=18.sp)
            if(count>10){
                IconButton({start-=10},enabled=start>0){Icon(Icons.Rounded.ChevronLeft,"上一页")}
                Text("${start/10+1} / ${(count+9)/10}",fontSize=13.sp)
                IconButton({start+=10},enabled=start+10<count){Icon(Icons.Rounded.ChevronRight,"下一页")}
            }
        }
        Text("保留已有临时调班和备注",fontSize=13.sp,color=colors.onSurfaceVariant)
        FiveColumns(minOf(10,count-start)){i->
            val day=today.plusDays((start+i).toLong())
            val s=plan.shift(day)
            Column(horizontalAlignment=Alignment.CenterHorizontally){
                Text("${day.monthValue}/${day.dayOfMonth}",fontSize=13.sp)
                Text(s.title,Modifier.padding(top=3.dp).background(s.chip,tiny).padding(horizontal=5.dp,vertical=3.dp),
                    fontSize=12.sp,color=s.text)
            }
        }
        HorizontalDivider(Modifier.padding(vertical=12.dp),color=colors.outlineVariant)
        Text(if(plan.groups.isEmpty())"全周期休息，不安排闹钟" else
            "闹钟分组  ·  "+plan.groups.joinToString("、"){it.title},color=colors.primary,fontSize=13.sp)
        if(plan.groups.size<work.size)Text("未使用的分组会隐藏并暂停，原有闹钟保留。",fontSize=12.sp,color=colors.onSurfaceVariant)
    }
}

@Composable internal fun Generate(plan:Plan?,save:Save){
    Button({plan?.let(save)},Modifier.fillMaxWidth().padding(16.dp).height(55.dp),enabled=plan!=null){
        Text(if(plan?.custom!=null)"保存模板并生成到日历" else "生成到日历",fontSize=17.sp)
    }
}
