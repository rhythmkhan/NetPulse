package com.netpulse.desk

import android.content.SharedPreferences
import android.os.SystemClock
import java.text.SimpleDateFormat
import java.util.*

class Meter(private val prefs: SharedPreferences) {
    var start = prefs.getLong("start",0L)
    var key = prefs.getString("key","") ?: ""
    var down = prefs.getLong("down",0L)
    var up = prefs.getLong("up",0L)
    var peak = prefs.getFloat("peak",0f).toDouble()
    var rx = prefs.getLong("rx",-1L)
    var tx = prefs.getLong("tx",-1L)
    var last = prefs.getLong("last",0L)
    var seconds = 0L
    var speed = 0.0
    var send = 0.0
    var reset = false
    var day = prefs.getString("day","") ?: ""
    var today = prefs.getLong(day,0L)
    private var lastSave = 0L
    private var lastWall = prefs.getLong("wall",0L)
    private var lastBoot = prefs.getLong("boot",0L)
    var history = prefs.getString("history","") ?: ""
    val date = SimpleDateFormat("yyyy-MM-dd",Locale.US)
    val stamp = SimpleDateFormat("dd MMM  HH:mm",Locale.US)
    private val rates=ArrayDeque<Triple<Long,Long,Long>>()
    val line = DoubleArray(60)
    val uplink = DoubleArray(60)

    fun sample(source:String, r:Long, t:Long) {
        val now=SystemClock.elapsedRealtime()
        val wall=System.currentTimeMillis()
        val elapsed=now-last
        val nextDay=date.format(Date(wall))
        val rollover=day!=nextDay
        if(rollover){
            save()
            day=nextDay
            today=prefs.getLong(day,0L)
        }
        val boot=wall-now
        val sameBoot=kotlin.math.abs(boot-lastBoot) < 120000
        val changed = source!=key || reset || !sameBoot || elapsed<0 || start==0L
        val dr=if(sameBoot && r>=rx && rx>=0 && key.substringBefore("|")==source.substringBefore("|")) r-rx else 0L
        val dt=if(sameBoot && t>=tx && tx>=0 && key.substringBefore("|")==source.substringBefore("|")) t-tx else 0L
        if(changed){
            if(start!=0L && key!="offline" && down+up>0){
                val row=stamp.format(Date(lastWall))+"   "+key.substringAfter("|")+"   "+volume(down+up)
                history=(row+"\n"+history).lines().take(30).joinToString("\n")
            }
            start=now; key=source; down=0; up=0; peak=0.0; reset=false
            line.fill(0.0); uplink.fill(0.0)
        }else{down+=dr; up+=dt}
        if(!rollover) today+=dr+dt
        seconds=(now-start)/1000
        if(changed || elapsed !in 1..4000) rates.clear()
        else rates.addLast(Triple(dr,dt,elapsed))
        if(rates.size>10) rates.removeFirst()
        val time=rates.sumOf{it.third}.coerceAtLeast(1)
        speed=rates.sumOf{it.first}*1000.0/time
        send=rates.sumOf{it.second}*1000.0/time
        peak=maxOf(peak,speed)
        line.copyInto(line,0,1); uplink.copyInto(uplink,0,1)
        line[59]=speed; uplink[59]=send
        rx=r;tx=t;last=now
        lastBoot=boot;lastWall=wall
        if(changed || rollover || now-lastSave>=30000)save()
    }
    fun save(){
        if(last==0L || day.isEmpty())return
        lastSave=last
        prefs.edit().putLong("boot",lastBoot).putLong("wall",lastWall).putLong("last",last)
            .putLong("start",start).putString("key",key).putLong("rx",rx).putLong("tx",tx)
            .putLong("down",down).putLong("up",up).putFloat("peak",peak.toFloat())
            .putString("history",history).putString("day",day).putLong(day,today).apply()
    }
    fun period(days:Int):Long {
        val cal=Calendar.getInstance()
        var total=today
        repeat(days-1){ cal.add(Calendar.DATE,-1);total+=prefs.getLong(date.format(cal.time),0L) }
        return total
    }
}
fun fmt(pattern:String,vararg args:Any)=String.format(Locale.US,pattern,*args)
fun volume(b:Long)=when{
    b>=1000000000 -> fmt("%.2f GB",b/1e9)
    b>=1000000 -> fmt("%.2f MB",b/1e6)
    b>=1000 -> fmt("%.1f KB",b/1e3)
    else -> "$b B"
}
