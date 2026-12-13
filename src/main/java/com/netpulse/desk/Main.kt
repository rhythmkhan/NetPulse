package com.netpulse.desk

import android.app.*
import android.os.*
import android.content.*
import android.content.pm.ActivityInfo
import android.net.*
import android.view.*
import android.widget.*
import android.text.InputType
import android.graphics.Color
import android.graphics.drawable.GradientDrawable

class Main:Activity(){
    private val prefs by lazy{getSharedPreferences("meter",MODE_PRIVATE)}
    private val m by lazy{Meter(prefs)}
    private lateinit var panel:Panel
    private val cm by lazy{getSystemService(ConnectivityManager::class.java)}
    private var tether=""
    private var callback:Any?=null
    private var level=100
    private var temp=0.0
    private var dim=false
    private var eco=true
    private var landscape=false
    private var plugged=false

    private var lastNet:Network?=null
    private val batteryReceiver=object:BroadcastReceiver(){
        override fun onReceive(context:Context,i:Intent){
            level=i.getIntExtra("level",0)*100/i.getIntExtra("scale",100).coerceAtLeast(1)
            plugged=i.getIntExtra("plugged",0)!=0
            temp=i.getIntExtra("temperature",0)/10.0
            panel.battery=(if(plugged)"⚡ " else "")+level+"%   ·   "+fmt("%.1f°C",temp)
            brightness()
        }
    }
    private fun brightness(){
        val target=when{
            dim && eco -> .012f
            dim -> .045f
            temp>=42 || level<15 -> .08f
            else -> .24f
        }
        if(window.attributes.screenBrightness!=target)
            window.attributes=window.attributes.apply{screenBrightness=target}
    }
    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.decorView.windowInsetsController?.apply{
            hide(WindowInsets.Type.systemBars())
            systemBarsBehavior=WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        val root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setBackgroundColor(base)}
        root.setOnApplyWindowInsetsListener{v,i->
            val d=i.getInsets(WindowInsets.Type.displayCutout() or WindowInsets.Type.systemBars())
            v.setPadding(d.left,d.top,d.right,d.bottom);i
        }
        panel=Panel(this,m)
        root.addView(panel,LinearLayout.LayoutParams(-1,0,1f))
        val bar=LinearLayout(this)
        panel.bangla=prefs.getBoolean("bangla",true)
        val hide=Runnable{bar.visibility=View.GONE}
        fun showControls(){
            bar.removeCallbacks(hide)
            bar.visibility=View.VISIBLE
            if(!getSystemService(android.view.accessibility.AccessibilityManager::class.java).isTouchExplorationEnabled)
                bar.postDelayed(hide,6500)
        }
        panel.setOnClickListener{if(bar.visibility==View.VISIBLE)bar.visibility=View.GONE else showControls()}
        showControls()
        val dp=resources.displayMetrics.density
        fun button(label:String,action:(Button)->Unit){
            val b=Button(this).apply{
                text=label;isAllCaps=false;setTextColor(mint);textSize=14f;setPadding(0,0,0,0)
                background=GradientDrawable().apply{setColor(surface);cornerRadius=14*dp}
                setOnClickListener{showControls();action(this)}
            }
            bar.addView(b,LinearLayout.LayoutParams(0,(48*dp).toInt(),1f).apply{setMargins((4*dp).toInt(),0,(4*dp).toInt(),0)})
        }
        dim=prefs.getBoolean("dim",false)
        eco=prefs.getBoolean("eco",true)
        panel.onSecond={ sampleNetwork() }
        panel.small=prefs.getBoolean("small",false);panel.bytes=prefs.getBoolean("bytes",false)
        landscape=prefs.getBoolean("wide",false)
        button(if(dim)"Bright" else "Dim"){
            dim=!dim;it.text=if(dim)"Bright" else "Dim";brightness();prefs.edit().putBoolean("dim",dim).apply()
        }
        button("Rotate"){
            landscape=!landscape;rotate();prefs.edit().putBoolean("wide",landscape).apply()
        }
        button("Options"){if(unlocked()) options()}
        button("Close"){finish()}
        bar.setPadding((12*dp).toInt(),0,(12*dp).toInt(),(12*dp).toInt())
        root.addView(bar,LinearLayout.LayoutParams(-1,-2))
        setContentView(root);rotate()
        registerReceiver(batteryReceiver,IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        if(Build.VERSION.SDK_INT>=36) registerSharing()
    }
    private fun unlocked():Boolean{
        if(!getSystemService(KeyguardManager::class.java).isDeviceLocked)return true
        getSystemService(KeyguardManager::class.java).requestDismissKeyguard(this,null)
        return false
    }
    private fun rotate(){
        requestedOrientation=if(landscape)ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
    }
    @android.annotation.TargetApi(36)
    private fun registerSharing(){
        val cb=object:TetheringManager.TetheringEventCallback{
            override fun onTetheredInterfacesChanged(s:Set<TetheringInterface>){
                val names=s.map{it.getInterface()}
                tether=names.map{when{
                    it.startsWith("rndis")||it.startsWith("usb")||it.startsWith("ncm")->"USB"
                    it.startsWith("wlan")||it.startsWith("ap")||it.startsWith("swlan")->"Hotspot"
                    else->"Shared"
                }}.distinct().sorted().joinToString(" + ")
            }
        }
        try{getSystemService(TetheringManager::class.java).registerTetheringEventCallback(mainExecutor,cb);callback=cb}
        catch(_:SecurityException){tether="Sharing unknown"}
    }
    private fun sampleNetwork(){
        val net=cm.activeNetwork
        val caps=cm.getNetworkCapabilities(net)
        val mobile=caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)==true
        val label=when{
            net==null->"Offline"
            mobile->"Mobile"
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)==true->"Wi-Fi"
            else->"Network"
        }
        val lp=if(mobile || net==null)null else cm.getLinkProperties(net)?.interfaceName
        val r=if(mobile)TrafficStats.getMobileRxBytes() else lp?.let{TrafficStats.getRxBytes(it)}?:0L
        val t=if(mobile)TrafficStats.getMobileTxBytes() else lp?.let{TrafficStats.getTxBytes(it)}?:0L
        val link=tether.ifEmpty{"Phone"}
        val key=if(net==null)"offline" else "$label|$link"
        if(lastNet!=null && net!=lastNet)m.reset=true
        lastNet=net
        panel.valid=r>=0 && t>=0
        if(panel.valid)m.sample(key,r,t)
        panel.status=label+if(tether.isEmpty())"" else "   /   "+tether
        val budget=prefs.getLong("budget",0)
        panel.warning=when{
            !panel.valid->"Counters unavailable"
            temp>=42->"Warm battery   •   Screen dimmed"
            level<15->"Low battery   •   Screen dimmed"
            budget>0 && m.today>=budget->"Daily data budget reached"
            budget>0 && m.today>=budget*.8->"80% of daily budget used"
            else->""
        }
        panel.contentDescription=panel.spokenTime()+", "+panel.status+", "+panel.battery+", download "+panel.rate(m.speed)+" "+panel.unit+", upload "+panel.rate(m.send)+" "+panel.unit+", session "+volume(m.down+m.up)+", today "+volume(m.today)
    }
    private fun options(){
        val choices=arrayOf("Usage & history","Use "+if(panel.bytes)"Mbps" else "MB/s",if(panel.small)"Show graph" else "Minimal mode","Daily data budget","Start new session","About the counters",if(panel.bangla)"Date in English" else "বাংলা তারিখ",if(eco)"Dim brightness · switch to standard" else "Dim brightness · switch to eco")
        AlertDialog.Builder(this).setTitle("NetPulse").setItems(choices){_,which->
            when(which){
                0->{
                    val details="Session down    "+volume(m.down)+"\nSession up    "+volume(m.up)+"\nPeak download    "+panel.rate(m.peak)+" "+panel.unit+"\nAverage download    "+panel.rate(m.down.toDouble()/m.seconds.coerceAtLeast(1))+" "+panel.unit+
                        "\n\nToday    "+volume(m.today)+"\nLast 7 days    "+volume(m.period(7))+"\nLast 30 days    "+volume(m.period(30))+
                        "\n\nCompleted sessions\n"+m.history.ifBlank{"No completed sessions yet"}
                    info("Measured usage",details)
                }
                1->{panel.bytes=!panel.bytes;prefs.edit().putBoolean("bytes",panel.bytes).apply()}
                2->{panel.small=!panel.small;prefs.edit().putBoolean("small",panel.small).apply()}
                3->{
                    val input=EditText(this).apply{inputType=InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL;setText((prefs.getLong("budget",0)/1e9).toString())}
                    AlertDialog.Builder(this).setTitle("Daily GB · 0 turns alerts off").setView(input).setPositiveButton("Save"){_,_->
                        input.text.toString().replace(',','.').toDoubleOrNull()?.let{prefs.edit().putLong("budget",(it.coerceIn(0.0,100000.0)*1e9).toLong()).apply()}
                    }.setNegativeButton("Cancel",null).show()
                }
                4->AlertDialog.Builder(this).setMessage("Reset this session? Today's total stays.").setPositiveButton("Reset"){_,_->m.reset=true}.setNegativeButton("Cancel",null).show()
                6->{
                    panel.bangla=!panel.bangla
                    prefs.edit().putBoolean("bangla",panel.bangla).apply()
                    panel.refreshDate()
                }
                7->{
                    eco=!eco
                    prefs.edit().putBoolean("eco",eco).apply()
                    brightness()
                }
                else->info("How it works","Keep this dashboard open. The screen stays awake and may show live totals on the lock screen. Close to stop viewing.\n\nA session begins at first measurement or when the app sees sharing or the network change. Mobile traffic includes phone and tethered devices. Updates can arrive in batches. Speeds use a 10 second average. Data can be delayed or missed with hardware offload, when switching networks or when the app is closed.\n\nDaily totals start when monitoring starts. 1 GB = 1,000 MB. No account or cloud sync.")
            }
        }.setNegativeButton("Done",null).show()
    }
    private fun info(title:String,msg:String){AlertDialog.Builder(this).setTitle(title).setMessage(msg).setPositiveButton("OK",null).show()}
    override fun onStart(){super.onStart();panel.startClock()}
    override fun onStop(){panel.stopClock();m.save();super.onStop()}
    override fun onDestroy(){
        unregisterReceiver(batteryReceiver)
        if(Build.VERSION.SDK_INT>=36)callback?.let{getSystemService(TetheringManager::class.java).unregisterTetheringEventCallback(it as TetheringManager.TetheringEventCallback)}
        super.onDestroy()
    }
}
