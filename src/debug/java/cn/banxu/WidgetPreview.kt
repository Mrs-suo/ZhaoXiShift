package cn.banxu

import android.app.Activity
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import java.time.LocalDateTime
import kotlin.math.roundToInt

// Apply the production RemoteViews without binding, moving or updating launcher widgets.
class WidgetPreview:Activity(){
    private fun dp(n:Int)=(resources.displayMetrics.density*n).roundToInt()
    override fun onCreate(state:Bundle?){
        super.onCreate(state)
        val page=LinearLayout(this).apply{
            orientation=LinearLayout.VERTICAL
            gravity=Gravity.CENTER_HORIZONTAL
            setBackgroundColor(0xff12243b.toInt())
            setPadding(dp(14),dp(12),dp(14),dp(16))
        }
        val scroll=ScrollView(this).apply{addView(page);isFillViewport=true}
        WindowCompat.setDecorFitsSystemWindows(window,false)
        scroll.setBackgroundColor(0xff12243b.toInt())
        ViewCompat.setOnApplyWindowInsetsListener(scroll){v,insets->
            val bars=insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            v.setPadding(bars.left,bars.top,bars.right,bars.bottom)
            insets
        }
        setContentView(scroll)
        val plan=readPlan()
        val modes=WidgetPeriod.entries.toMutableList()
        val theme=Button(this).apply{
            isAllCaps=false
            background=android.graphics.drawable.GradientDrawable().apply{
                cornerRadius=dp(20).toFloat()
                setColor(0xff233a50.toInt())
            }
            setTextColor(0xffe0f5ed.toInt())
        }
        page.addView(theme,LinearLayout.LayoutParams(-1,dp(36)))
        val cards=modes.map{
            FrameLayout(this).also { page.addView(it,LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(10)}) }
        }
        var dark=intent.getBooleanExtra("night",widgetNight())
        fun render(){
            theme.text=if(dark)"桌面组件预览   ·   切换浅色" else "桌面组件预览   ·   切换深色"
            val width=(page.width-dp(28))/resources.displayMetrics.density
            cards.forEachIndexed{i,card->
                val mode=modes[i]
                val height=when(mode){WidgetPeriod.MONTH->347;WidgetPeriod.WEEK->150;WidgetPeriod.TWO_WEEKS->206}
                val remote=widgetViews(plan,mode,LocalDateTime.now(),width.toInt(),height,dark)
                val view=remote.apply(this,card)
                card.removeAllViews()
                card.addView(view,-1,dp(height))
                for(id in listOf(R.id.previous,R.id.mode,R.id.next)){
                    view.findViewById<View>(id).setOnClickListener{
                        modes[i]=mode.next(if(id==R.id.previous)-1 else 1)
                        render()
                    }
                }
            }
        }
        theme.setOnClickListener{dark=!dark;render()}
        page.post{render()}
    }
}
