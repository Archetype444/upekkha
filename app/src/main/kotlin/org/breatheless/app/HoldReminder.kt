package org.breatheless.app

import android.app.*
import android.content.*
import android.media.*
import android.net.Uri
import android.os.*
import android.provider.Settings
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.mudita.mmd.components.text.TextMMD
import com.wanderwildwood.nikka.MainActivity
import com.wanderwildwood.nikka.R
import com.wanderwildwood.nikka.ui.*
import kotlinx.coroutines.flow.MutableStateFlow
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

data class HoldReminderStatus(val intervalSeconds:Int,val nextAt:Long)

object HoldReminder {
    const val FIRE="org.breatheless.app.HOLD_REMINDER"
    private const val REQUEST=555
    val status=MutableStateFlow<HoldReminderStatus?>(null)
    val error=MutableStateFlow<String?>(null)
    private fun prefs(c:Context)=c.getSharedPreferences("hold-reminder",Context.MODE_PRIVATE)
    fun current(c:Context):HoldReminderStatus? {
        val p=prefs(c);if(!p.getBoolean("enabled",false))return null
        val interval=p.getInt("interval",0);val due=p.getLong("next",0)
        return if(interval in 15..86400 && due>0)HoldReminderStatus(interval,due)else null
    }
    fun refresh(c:Context){status.value=current(c)}
    fun exactAllowed(c:Context)=c.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
    fun start(c:Context,seconds:Int) {
        require(seconds in 15..86400);check(exactAllowed(c)){"Allow alarms and reminders before starting."}
        val store=Store.get(c);val before=store.settings
        store.settings=org.json.JSONObject(before.toString()).put("holdReminderInterval",seconds)
        try{store.save()}catch(e:Exception){store.settings=before;throw e}
        error.value=null
        c.startForegroundService(Intent(c,HoldReminderService::class.java).setAction("START").putExtra("interval",seconds))
    }
    internal fun arm(c:Context,seconds:Int,now:Long=System.currentTimeMillis()):HoldReminderStatus {
        require(seconds in 15..86400);check(exactAllowed(c)){"Allow alarms and reminders before starting."}
        val due=now+seconds*1000L
        val alarms=c.getSystemService(AlarmManager::class.java)
        PendingIntent.getBroadcast(c,REQUEST,Intent(c,HoldReminderReceiver::class.java).setAction(FIRE),PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)?.let{alarms.cancel(it)}
        val pending=PendingIntent.getBroadcast(c,REQUEST,Intent(c,HoldReminderReceiver::class.java).setAction(FIRE).putExtra("due",due),PendingIntent.FLAG_CANCEL_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val open=PendingIntent.getActivity(c,REQUEST,Intent(c,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        // Alarm-clock scheduling avoids the idle-mode rate limit for short intervals.
        alarms.setAlarmClock(AlarmManager.AlarmClockInfo(due,open),pending)
        try{check(prefs(c).edit().putBoolean("enabled",true).putInt("interval",seconds).putLong("next",due).commit()){"The reminder could not be saved."}}
        catch(e:Exception){c.getSystemService(AlarmManager::class.java).cancel(pending);throw e}
        return HoldReminderStatus(seconds,due).also{status.value=it}
    }
    internal fun accepts(c:Context,due:Long,now:Long=System.currentTimeMillis()):Boolean=current(c)?.let{it.nextAt==due && now>=due-1000} ?:false
    fun stop(c:Context) {
        val pending=PendingIntent.getBroadcast(c,REQUEST,Intent(c,HoldReminderReceiver::class.java).setAction(FIRE),PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)
        pending?.let{c.getSystemService(AlarmManager::class.java).cancel(it);it.cancel()}
        prefs(c).edit().clear().commit();status.value=null
        c.stopService(Intent(c,HoldReminderService::class.java))
    }
    fun reschedule(c:Context) {
        val current=current(c) ?:return
        runCatching{check(exactAllowed(c));c.startForegroundService(Intent(c,HoldReminderService::class.java).setAction("START").putExtra("interval",current.intervalSeconds))}
            .onFailure{stop(c);error.value="The breath hold reminder stopped. Check its alarm permission before restarting."}
    }
}

class HoldReminderReceiver:BroadcastReceiver() {
    override fun onReceive(context:Context,intent:Intent) {
        val due=intent.getLongExtra("due",-1)
        if(intent.action!=HoldReminder.FIRE || !HoldReminder.accepts(context,due))return
        runCatching{context.startForegroundService(Intent(context,HoldReminderService::class.java).setAction("FIRE").putExtra("due",due))}
            .onFailure{HoldReminder.stop(context);HoldReminder.error.value="The reminder could not run. Open the app and start it again."}
    }
}

class HoldReminderService:Service() {
    private var player:MediaPlayer?=null
    private var focus:AudioFocusRequest?=null
    private var wake:PowerManager.WakeLock?=null
    private val handler=Handler(Looper.getMainLooper())
    override fun onBind(intent:Intent?):IBinder?=null
    override fun onCreate(){super.onCreate();getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel("hold_reminder","Breath hold reminder",NotificationManager.IMPORTANCE_LOW).apply{setSound(null,null);enableVibration(false)})}
    override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int {
        if(intent?.action=="STOP"){HoldReminder.stop(this);stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();return START_NOT_STICKY}
        val previous=HoldReminder.current(this)
        val seconds=if(intent?.action=="START")intent.getIntExtra("interval",0)else previous?.intervalSeconds ?:0
        startForeground(REQUEST,notification(previous))
        if(seconds !in 15..86400 || (intent?.action=="FIRE" && !HoldReminder.accepts(this,intent.getLongExtra("due",-1)))) {
            if(previous==null){stopForeground(STOP_FOREGROUND_REMOVE);stopSelf()}
            return START_NOT_STICKY
        }
        try {
            val now=System.currentTimeMillis()
            val anchor=if(intent==null && previous!=null && previous.nextAt>now)previous.nextAt-seconds*1000L else now
            val next=HoldReminder.arm(this,seconds,anchor)
            getSystemService(NotificationManager::class.java).notify(REQUEST,notification(next))
            if(intent?.action=="FIRE")playEffect()
        }catch(e:Exception){HoldReminder.error.value="The reminder stopped. Check alarm permission and try again.";HoldReminder.stop(this);stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();return START_NOT_STICKY}
        return START_STICKY
    }
    private fun playEffect() {
        releaseAudio()
        val manager=getSystemService(AudioManager::class.java)
        val attributes=SoundRoute.attributes(this)
        focus=AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK).setAudioAttributes(attributes).setOnAudioFocusChangeListener{change->if(change==AudioManager.AUDIOFOCUS_LOSS || change==AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)releaseAudio()}.build()
        if(manager.requestAudioFocus(focus!!)!=AudioManager.AUDIOFOCUS_REQUEST_GRANTED){releaseAudio();return}
        try {
            wake=getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"Upekkhā:hold-reminder").apply{acquire(10000)}
            val p=MediaPlayer();player=p
            p.setAudioAttributes(attributes)
            resources.openRawResourceFd(R.raw.hold_reminder).use{p.setDataSource(it.fileDescriptor,it.startOffset,it.length)}
            p.setOnCompletionListener{releaseAudio()};p.setOnErrorListener{_,_,_->releaseAudio();HoldReminder.error.value="The reminder sound could not play.";true}
            p.prepare();val volume=Store.get(this).int("cueVolume",45)/100f;p.setVolume(volume,volume);p.start()
            handler.postDelayed({if(player===p)releaseAudio()},10000)
        }catch(e:Exception){releaseAudio();HoldReminder.error.value="The reminder sound could not play."}
    }
    private fun releaseAudio(){player?.let{runCatching{it.release()}};player=null;focus?.let{getSystemService(AudioManager::class.java).abandonAudioFocusRequest(it)};focus=null;if(wake?.isHeld==true)wake?.release();wake=null}
    private fun notification(state:HoldReminderStatus?):Notification {
        val open=PendingIntent.getActivity(this,REQUEST,Intent(this,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val stop=PendingIntent.getService(this,REQUEST,Intent(this,HoldReminderService::class.java).setAction("STOP"),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val text=state?.let{"Every ${Durations.label(it.intervalSeconds)} · next ${DateTimeFormatter.ofPattern("HH:mm").format(Instant.ofEpochMilli(it.nextAt).atZone(ZoneId.systemDefault()))}"} ?:"Starting reminder"
        return Notification.Builder(this,"hold_reminder").setSmallIcon(R.drawable.ic_notification).setContentTitle("Breath hold reminder").setContentText(text).setContentIntent(open).setOngoing(true).setOnlyAlertOnce(true).setVisibility(Notification.VISIBILITY_PRIVATE).addAction(Notification.Action.Builder(null,"Stop reminder",stop).build()).build()
    }
    override fun onDestroy(){handler.removeCallbacksAndMessages(null);releaseAudio();super.onDestroy()}
    companion object{private const val REQUEST=555}
}

@Composable
fun HoldReminderDialog(onDismiss:()->Unit) {
    val context=LocalContext.current
    val active by HoldReminder.status.collectAsState()
    var pending by remember{mutableStateOf<Int?>(null)}
    var problem by remember{mutableStateOf<String?>(null)}
    DurationDialog("Breath hold reminder",active?.intervalSeconds ?:Store.get(context).settings.optInt("holdReminderInterval",1800),onDismiss,15..86400,extra={
        if(active!=null)DialogButton("Stop reminder"){HoldReminder.stop(context);onDismiss()}
        problem?.let{TextMMD(text=it)}
    }){seconds->
        if(!HoldReminder.exactAllowed(context))pending=seconds
        else runCatching{HoldReminder.start(context,seconds);onDismiss()}.onFailure{problem=it.message}
    }
    if(pending!=null)EInkDialog(onDismiss={pending=null}) {
        TextMMD(text="Allow alarms and reminders, then confirm the interval again.")
        DialogButton("Open alarm settings",true){runCatching{context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,Uri.parse("package:"+context.packageName)))}.onFailure{problem="Alarm settings could not be opened."};pending=null}
        DialogButton("Cancel"){pending=null}
    }
}
