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
    var day = ""
    var today = 0L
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
        day=date.format(Date(wall))
        today=prefs.getLong(day,0L)
        val boot=wall-now
        val sameBoot=kotlin.math.abs(boot-prefs.getLong("boot",boot)) < 120000
        val changed = source!=key || reset || !sameBoot || elapsed<0 || start==0L
        val dr=if(sameBoot && r>=rx && rx>=0 && key.substringBefore("|")==source.substringBefore("|")) r-rx else 0L
        val dt=if(sameBoot && t>=tx && tx>=0 && key.substringBefore("|")==source.substringBefore("|")) t-tx else 0L
        if(changed){
            if(start!=0L && key!="offline" && down+up>0){
                val row=stamp.format(Date(prefs.getLong("wall",wall)))+"   "+key.substringAfter("|")+"   "+volume(down+up)
                history=(row+"\n"+history).lines().take(30).joinToString("\n")
            }
            start=now; key=source; down=0; up=0; peak=0.0; reset=false
            line.fill(0.0); uplink.fill(0.0)
        }else{down+=dr; up+=dt}
        if(prefs.getString("day","")==day) today+=dr+dt
        seconds=(now-start)/1000
        speed=if(!changed && elapsed in 1..4000) dr*1000.0/elapsed else 0.0
        send=if(!changed && elapsed in 1..4000) dt*1000.0/elapsed else 0.0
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
        prefs.edit().putLong("boot",boot).putLong("wall",wall).putLong("last",last)
            .putLong("start",start).putString("key",key).putLong("rx",rx).putLong("tx",tx)
            .putLong("down",down).putLong("up",up).putFloat("peak",peak.toFloat())
            .putString("history",history).putString("day",day).putLong(day,today).apply()
    }
    fun period(days:Int):Long {
        val cal=Calendar.getInstance()
        var total=0L
        repeat(days){ total+=prefs.getLong(date.format(cal.time),0L); cal.add(Calendar.DATE,-1) }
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
