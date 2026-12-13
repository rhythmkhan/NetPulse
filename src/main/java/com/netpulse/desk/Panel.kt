package com.netpulse.desk

import android.content.Context
import android.graphics.*
import android.view.View
import android.text.format.DateFormat
import java.util.Date
import kotlin.math.*

val mint=0xff67f2bd.toInt()
val blue=0xff87bdff.toInt()
val grey=0xffa7babc.toInt()
val paper=0xfff0f7f5.toInt()
val surface=0xff101d21.toInt()
val base=0xff050d10.toInt()
val amber=0xffffbc77.toInt()

class Panel(context:Context,val m:Meter):View(context){
    var status="Connecting"
    var battery="—"
    var warning=""
    var small=false
    var bytes=false

    var valid=true
    private val pen=Paint(Paint.ANTI_ALIAS_FLAG)
    private val path=Path()
    private val regular=Typeface.create("sans-serif",Typeface.NORMAL)
    private val medium=Typeface.create("sans-serif-medium",Typeface.NORMAL)

    private val font=resources.configuration.fontScale.coerceIn(.9f,1.35f)
    val unit get()=if(bytes)"MB/s" else "Mbps"
    fun rate(d:Double)=if(valid)fmt("%.2f",d*(if(bytes)1 else 8)/1e6) else "—"
    fun duration()=fmt("%02d:%02d:%02d",m.seconds/3600,m.seconds/60%60,m.seconds%60)
    private fun Canvas.label(s:String,x:Float,y:Float,size:Float,color:Int,max:Float,right:Boolean=false,bold:Boolean=false){
        pen.apply{
            shader=null;style=Paint.Style.FILL;this.color=color;typeface=if(bold)medium else regular
            textSize=size*(if(size<19)font else 1f)
            textAlign=if(right)Paint.Align.RIGHT else Paint.Align.LEFT
            val measured=measureText(s)
            if(measured>max)textSize*=max/measured
        }
        drawText(s,x,y-(pen.descent()+pen.ascent())/2,pen)
    }
    private fun Canvas.card(x:Float,y:Float,w:Float,h:Float){
        pen.shader=null;pen.style=Paint.Style.FILL;pen.color=surface
        drawRoundRect(x,y,x+w,y+h,18f,18f,pen)
    }
    private fun Canvas.graph(x:Float,y:Float,w:Float,h:Float){
        val maxY=maxOf(m.line.maxOrNull()?:0.0,m.uplink.maxOrNull()?:0.0,1000.0)*1.08
        pen.color=0xff28363b.toInt();pen.strokeWidth=1f
        for(i in 0..3)drawLine(x,y+i*h/3,x+w,y+i*h/3,pen)
        fun trace(a:DoubleArray,col:Int){
            path.reset()
            for(i in a.indices){
                val yy=y+h-(h*a[i]/maxY).toFloat()
                if(i==0)path.moveTo(x,yy) else path.lineTo(x+w*i/59,yy)
            }
            pen.style=Paint.Style.STROKE;pen.strokeWidth=2.2f;pen.strokeJoin=Paint.Join.ROUND
            pen.color=col;drawPath(path,pen)
            path.lineTo(x+w,y+h);path.lineTo(x,y+h);path.close()
            pen.style=Paint.Style.FILL
            pen.shader=LinearGradient(0f,y,0f,y+h,(col and 0xffffff) or 0x48000000,col and 0xffffff,Shader.TileMode.CLAMP)
            drawPath(path,pen);pen.shader=null
        }
        trace(m.line,mint);trace(m.uplink,blue)
    }
    private val time12=java.text.SimpleDateFormat("hh:mm",java.util.Locale.US)
    private val time24=java.text.SimpleDateFormat("HH:mm",java.util.Locale.US)
    private val seconds=java.text.SimpleDateFormat("ss",java.util.Locale.US)
    private val period=java.text.SimpleDateFormat("a",java.util.Locale.US)
    private val calendar=java.text.SimpleDateFormat("EEEE",java.util.Locale.US)
    private val fullDate=java.text.SimpleDateFormat("dd MMMM yyyy",java.util.Locale.US)
    private val bengali=java.util.Locale.forLanguageTag("bn-BD")
    private val dayBn=java.text.SimpleDateFormat("EEEE",bengali)
    private val dateBn=java.text.SimpleDateFormat("dd MMMM yyyy",bengali)
    var bangla=true
    private var use24=DateFormat.is24HourFormat(context)
    private val now=Date()
    private var hour=""
    private var sec=""
    private var am=""
    private var day=""
    private var date=""
    private var second=0
    var onSecond:()->Unit={}
    private var lastMinute=-1L
    fun refreshDate(){lastMinute=-1L}
    private val clockTick=object:Runnable{
        override fun run(){
            val ms=System.currentTimeMillis()
            now.time=ms
            if(lastMinute!=ms/60000){
                lastMinute=ms/60000
                val tz=java.util.TimeZone.getDefault()
                if(time12.timeZone.id!=tz.id){
                    listOf(time12,time24,seconds,period,calendar,fullDate,dayBn,dateBn).forEach{it.timeZone=tz}
                }
                use24=DateFormat.is24HourFormat(context)
                hour=(if(use24)time24 else time12).format(now)
                am=if(use24)"SEC" else period.format(now)
                day=(if(bangla)dayBn else calendar).format(now)
                date=(if(bangla)dateBn else fullDate).format(now)
            }
            sec=seconds.format(now)
            second=sec.toInt()
            onSecond()
            invalidate()
            postDelayed(this,1000-System.currentTimeMillis()%1000)
        }
    }
    fun startClock(){removeCallbacks(clockTick);refreshDate();postDelayed(clockTick,1000-System.currentTimeMillis()%1000)}
    fun stopClock(){removeCallbacks(clockTick)}
    fun spokenTime()="$hour:$sec $am, $day $date"

    private fun Canvas.desk(x:Float,y:Float,w:Float,h:Float){
        val k=min(w/445f,h/249f)
        val top=y+(h-k*249f)/2
        val left=x+(w-k*445f)/2
        save();translate(left,top);scale(k,k)
        label(day,4f,18f,26f,mint,169f,bold=true)
        label(date,441f,18f,24f,paper,264f,right=true)
        label(hour,0f,115f,148f,paper,358f,bold=true)
        label(am,439f,81f,25f,grey,69f,true,true)
        label(sec,443f,140f,63f,mint,78f,true,true)
        for(i in 0..59){
            val xx=6f+433f*i/59
            val hh=if(i%5==0)16f else 8f
            pen.color=if(i<=second)mint else 0xff34464b.toInt()
            drawRoundRect(xx-1.55f,210f-hh/2,xx+1.55f,210f+hh/2,2f,2f,pen)
        }
        label("00",3f,239f,12f,grey,36f)
        label("15",108f,239f,12f,grey,36f)
        label("30",218f,239f,12f,grey,36f)
        label("45",328f,239f,12f,grey,36f)
        label("60",443f,239f,12f,grey,36f,true)
        restore()
    }
    private fun Canvas.network(x:Float,y:Float,w:Float,h:Float){
        card(x,y,w,h)
        val a=x+18;val z=x+w-18;val mid=x+w*.52f
        val half=w*.43f
        val compact=small || h<230
        val size=min(w*.104f,h*.123f)
        for(i in 0..1){
            val left=if(i==0)a else mid
            val col=if(i==0)mint else blue
            label(if(i==0)"↓  DOWN" else "↑  UP",left,y+h*.098f,13f,col,half,bold=true)
            label(rate(if(i==0)m.speed else m.send),left,y+h*.218f,size,col,half,bold=true)
            label(unit,left,y+h*.322f,12f,grey,half)
        }
        if(!compact)graph(a,y+h*.40f,w-36,h*.15f)
        val dy=if(compact).43f else .62f
        val rest=h*(1-dy)
        val top=y+h*dy
        pen.color=0xff314044.toInt();pen.strokeWidth=1f
        drawLine(a,top,z,top,pen)
        label("SESSION",a,top+rest*.20f,13f,grey,half,bold=true)
        label(duration(),z,top+rest*.20f,14f,grey,half,true)
        label(if(valid)volume(m.down+m.up) else "Unavailable",a,top+rest*.48f,min(31f,rest*.28f),paper,w-36,bold=true)
        label("Today",a,top+rest*.80f,14f,grey,half)
        label(volume(m.today),z,top+rest*.80f,16f,paper,half,true,true)
    }
    override fun onDraw(c:Canvas)=with(c){
        if(width==0 || height==0)return@with
        val wide=width>height
        val scale=if(wide)min(width/790f,height/324f) else min(width/366f,height/570f)
        save();scale(scale,scale)
        val w=width/scale;val h=height/scale
        val pad=20f
        pen.color=mint;pen.style=Paint.Style.FILL
        drawCircle(pad+4,23f,3.8f,pen)
        label(status,pad+16,23f,14f,grey,w*.53f)
        label(battery,w-pad,23f,16f,if(warning.isEmpty())paper else amber,w*.37f,true,true)
        val bottom=h-if(warning.isEmpty())16f else 36f
        val area=bottom-47
        if(wide){
            val split=w*.612f
            desk(pad,47f,split-pad-24,area)
            network(split,47f,w-pad-split,area)
        }else{
            val timeH=area*.445f
            desk(pad,46f,w-2*pad,timeH-8)
            network(pad,47f+timeH,w-2*pad,area-timeH)
        }
        if(warning.isNotEmpty())label(warning,pad,h-18,14f,amber,w-pad*2)
        restore()
    }
}
