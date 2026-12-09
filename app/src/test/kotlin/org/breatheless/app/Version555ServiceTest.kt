package org.breatheless.app

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.media.MediaPlayer
import android.os.Looper
import android.util.AtomicFile
import androidx.test.core.app.ApplicationProvider
import com.wanderwildwood.nikka.data.Prefs
import com.wanderwildwood.nikka.data.Store as MeditationStore
import com.wanderwildwood.nikka.sit.Breath
import org.json.JSONObject
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ServiceController
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode
import org.robolectric.shadows.ShadowAlarmManager
import org.robolectric.shadows.ShadowMediaPlayer
import org.robolectric.shadows.ShadowSystemClock
import java.io.FileOutputStream
import java.io.IOException
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[31])
@LooperMode(LooperMode.Mode.PAUSED)
class Version555ServiceTest {
    private lateinit var context:Context
    private var practiceController:ServiceController<PracticeService>?=null
    private var reminderController:ServiceController<HoldReminderService>?=null
    private lateinit var service:PracticeService
    private lateinit var originalZone:TimeZone
    private var wall=0L
    private var players=0
    @Before fun prepare() {
        originalZone=TimeZone.getDefault();TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
        context=ApplicationProvider.getApplicationContext()
        for(clazz in listOf(Store::class.java,MeditationStore::class.java))clazz.getDeclaredField("instance").apply{isAccessible=true;(get(null) as? android.database.sqlite.SQLiteOpenHelper)?.close();set(null,null)}
        context.filesDir.listFiles().orEmpty().forEach{it.deleteRecursively()};context.databaseList().forEach{context.deleteDatabase(it)}
        for(name in listOf("nikka","hold-reminder"))context.getSharedPreferences(name,0).edit().clear().commit()
        PracticeService.live=null;PracticeService.active.value=false;PracticeService.result.value=null;PracticeService.snapshot.value=null
        HoldReminder.status.value=null;HoldReminder.error.value=null
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        ShadowMediaPlayer.setMediaInfoProvider{ShadowMediaPlayer.MediaInfo(4675,0)}
        ShadowMediaPlayer.setCreateListener{_,_->players++}
        Store.get(context).settings.put("sound",false).put("haptic",false);Store.get(context).save()
    }
    @After fun clean(){practiceController?.destroy();reminderController?.destroy();HoldReminder.stop(context);TimeZone.setDefault(originalZone)}
    private fun at(value:String)=Instant.parse("2026-12-09T${value}Z").toEpochMilli()
    private fun setWall(value:Long){wall=value;service.wallClock=Clock.fixed(Instant.ofEpochMilli(value),ZoneId.of("UTC"))}
    private fun start(p:Protocol,time:String="08:00:00") {
        practiceController=Robolectric.buildService(PracticeService::class.java).create();service=practiceController!!.get();setWall(at(time))
        service.onStartCommand(Intent(context,PracticeService::class.java).setAction("START").putExtra("protocol",Codec.protocol(p).toString()),0,1)
    }
    private fun cp(valid:Boolean=true,volume:Boolean=false) {service.startCp();ShadowSystemClock.advanceBy(Duration.ofSeconds(4));setWall(wall+4000);service.stopCp(volume);service.review(valid)}
    private fun advance(seconds:Long){shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(seconds));setWall(wall+seconds*1000)}
    private fun reminder():HoldReminderService {reminderController=Robolectric.buildService(HoldReminderService::class.java).create();return reminderController!!.get()}
    @Test fun initialCpAfterSettlingCountsAndFinalCpDoesNot() {
        start(Protocol("custom","Practice","",listOf(Phase(Kind.REST,15),Phase(Kind.CP),Phase(Kind.REDUCE,15),Phase(Kind.CP))))
        advance(15);cp();assertTrue(Store.get(context).entries.isEmpty());advance(15);cp()
        val saved=Store.get(context).entries.single();assertEquals(listOf(true,false),saved.cps.map{it.morning});assertEquals(1,MorningCp.readings(listOf(saved)).size)
    }
    @Test fun cpAfterBreathingIsImpromptuEvenDuringMorning() {start(Protocol("custom","Practice","",listOf(Phase(Kind.REDUCE,15),Phase(Kind.CP))));advance(15);cp();assertEquals(false,Store.get(context).entries.single().cps.single().morning)}
    @Test fun lateReviewUsesMeasurementTimeInsteadOfReviewTime() {
        start(Presets.morning,"10:59:50");service.startCp();ShadowSystemClock.advanceBy(Duration.ofSeconds(4));setWall(at("10:59:54"));service.stopCp();setWall(at("12:00:00"));service.review(true)
        val cp=Store.get(context).entries.single().cps.single();assertEquals(at("10:59:54"),cp.timestamp);assertEquals(true,cp.morning)
    }
    @Test fun measurementEndingAt1100IsImpromptu() {start(Presets.morning,"10:59:56");cp();val e=Store.get(context).entries.single();assertEquals(false,e.cps.single().morning);assertEquals("Impromptu CP",e.name);assertEquals("Impromptu",e.context)}
    @Test fun anotherMorningReadingCannotReplaceTheFirst() {Store.get(context).upsert(Entry("first",at("07:00:00"),"Morning",4,"Completed",listOf(CpValue(20.0,at("07:00:00"),true,"Morning",true))));start(Presets.morning);cp();assertEquals(1,Store.get(context).entries.flatMap{it.cps}.count{it.morning==true});assertEquals(20.0,MorningCp.readings(Store.get(context).entries).single().seconds,0.0)}
    @Test fun excludedMorningCpDoesNotUseTheDailySlot() {start(Presets.morning);cp(false);assertFalse(MorningCp.alreadyTaken(Store.get(context).entries,at("08:05:00")));assertEquals(false,Store.get(context).entries.single().cps.single().morning)}
    @Test fun quittingAfterInitialCpDoesNotUseTheMorningSlot() {start(Protocol("custom","Practice","",listOf(Phase(Kind.CP),Phase(Kind.REST,60))));cp();assertTrue(service.cps.single().morning==true);service.discard();assertTrue(Store.get(context).entries.isEmpty());assertTrue(MorningCp.available(Store.get(context).entries,at("08:05:00")))}
    @Test fun volumeStopShowsReviewHintsOnlyUntilReviewed() {start(Protocol("custom","Practice","",listOf(Phase(Kind.CP),Phase(Kind.REST,60))));assertFalse(PracticeService.snapshot.value!!.volumeReview);service.startCp();ShadowSystemClock.advanceBy(Duration.ofSeconds(4));service.stopCp(true);assertTrue(PracticeService.snapshot.value!!.volumeReview);service.review(true);assertFalse(PracticeService.snapshot.value!!.volumeReview)}
    @Test fun touchStopAndInterruptedHoldsDoNotShowVolumeHints() {start(Protocol("custom","Practice","",listOf(Phase(Kind.MP_LIGHT),Phase(Kind.MP_MEDIUM))));service.startCp();ShadowSystemClock.advanceBy(Duration.ofSeconds(4));service.stopCp();assertFalse(PracticeService.snapshot.value!!.volumeReview);service.review(true);service.startCp();service.backgroundCp();assertFalse(PracticeService.snapshot.value!!.volumeReview)}
    @Test fun mixedPracticeRunsThroughBreathingAndMeditationWithoutSeparateRecords() {
        val b=BreathingBlock(15);val s=SittingBlock(30,15,15)
        val prefs=Prefs(context);val beforePattern=prefs.breath;val beforeLength=prefs.sitSeconds
        start(Protocol("custom","Mixed practice","",listOf(Phase(Kind.CP),Phase(Kind.BREATHE,b.actualSeconds,breathing=b),Phase(Kind.SIT,s.actualSeconds,sitting=s),Phase(Kind.CP))))
        cp();assertEquals("Breathe in",PracticeService.snapshot.value!!.block!!.title);advance(16);assertEquals("Settling",PracticeService.snapshot.value!!.block!!.title);advance(15);assertEquals("Sitting",PracticeService.snapshot.value!!.block!!.title);advance(30);cp()
        assertEquals(1,Store.get(context).entries.size);assertEquals(2,Store.get(context).entries.single().cps.size);assertTrue(MeditationStore.get(context).sessions().isEmpty());assertEquals(beforePattern,prefs.breath);assertEquals(beforeLength,prefs.sitSeconds)
    }
    @Test fun quittingEmbeddedMeditationDoesNotSaveAPartialSession() {val s=SittingBlock(60);start(Protocol("custom","Mixed","",listOf(Phase(Kind.SIT,60,sitting=s))));advance(15);service.discard();assertTrue(Store.get(context).entries.isEmpty());assertTrue(MeditationStore.get(context).sessions().isEmpty())}
    @Test fun backupPreservesBlockSettingsMorningFlagsAndPreciseDurations() {
        val b=BreathingBlock(75,Breath(300,0,1,0));val s=SittingBlock(75,intervalSeconds=15)
        val p=Protocol("saved","Mixed","",listOf(Phase(Kind.BREATHE,b.actualSeconds,breathing=b),Phase(Kind.SIT,s.actualSeconds,sitting=s)),true,2)
        val store=Store.get(context);store.saveTemplate(p);store.saveFreestyle(p)
        val e=Entry("entry",at("08:00:00"),"Test",4,"Completed",listOf(CpValue(20.0,at("08:00:00"),true,"Morning",true)));store.upsert(e)
        Prefs(context).sitSeconds=75;Prefs(context).breathSeconds=45;Prefs(context).breath=b.pattern
        val raw=UnifiedBackup.write(context);store.deleteEntry(e.id);store.deleteTemplate(p.id);Prefs(context).sitSeconds=600
        UnifiedBackup.restore(context,raw);assertEquals(e,store.entries.single());assertEquals(p,store.protocols.single());assertEquals(p.phases,store.freestylePlan().phases);assertEquals(75,Prefs(context).sitSeconds);assertEquals(45,Prefs(context).breathSeconds);assertEquals(300,Prefs(context).breath.inSec)
    }
    @Test fun malformedNewBackupLeavesExistingDataAndPreferencesUntouched() {
        val store=Store.get(context);val e=Entry("original",at("08:00:00"),"Existing",60,"Completed");store.upsert(e);Prefs(context).sitSeconds=75
        val raw=JSONObject(UnifiedBackup.write(context));raw.getJSONObject("preferences").put("sit_seconds",-5)
        assertTrue(runCatching{UnifiedBackup.restore(context,raw.toString())}.isFailure);assertEquals(listOf(e),store.entries);assertEquals(75,Prefs(context).sitSeconds)
    }
    @Test fun failedReplacementRestoresTheInMemoryData() {
        val store=Store.get(context);val e=Entry("original",at("08:00:00"),"Existing",60,"Completed");store.upsert(e)
        val field=Store::class.java.getDeclaredField("file").apply{isAccessible=true};val original=field.get(store)
        val failing=object:AtomicFile(java.io.File(context.filesDir,"synthetic-failure.json")){override fun startWrite():FileOutputStream{throw IOException("Synthetic write failure")};override fun failWrite(stream:FileOutputStream?){}}
        val changed=JSONObject(store.json().toString()).put("entries",org.json.JSONArray())
        field.set(store,failing);assertTrue(runCatching{store.replace(changed.toString())}.isFailure);assertEquals(listOf(e),store.entries);field.set(store,original)
        Store::class.java.getDeclaredField("instance").apply{isAccessible=true;set(null,null)};assertEquals(listOf(e),Store.get(context).entries)
    }
    @Test fun invalidNewRecordCannotMakeTheSavedFileUnreadable() {
        val store=Store.get(context);val e=Entry("original",at("08:00:00"),"Existing",60,"Completed");store.upsert(e)
        assertTrue(runCatching{store.upsert(e.copy(id="invalid",duration=-1))}.isFailure);assertEquals(listOf(e),store.entries)
        Store::class.java.getDeclaredField("instance").apply{isAccessible=true;set(null,null)};assertEquals(listOf(e),Store.get(context).entries)
    }
    @Test fun reminderRejectsBadIntervalsAndMissingPermission() {for(n in listOf(-1,0,14,86401))assertTrue(runCatching{HoldReminder.arm(context,n)}.isFailure);ShadowAlarmManager.setCanScheduleExactAlarms(false);assertTrue(runCatching{HoldReminder.start(context,15)}.isFailure);assertNull(HoldReminder.current(context));assertTrue(shadowOf(context.getSystemService(AlarmManager::class.java)).scheduledAlarms.isEmpty())}
    @Test fun reminderUsesAnExactAlarmAtTheChosenInterval() {val now=System.currentTimeMillis();val state=HoldReminder.arm(context,75,now);assertEquals(now+75000,state.nextAt);assertEquals(state.nextAt,context.getSystemService(AlarmManager::class.java).nextAlarmClock.triggerTime);assertTrue(Store.get(context).entries.isEmpty())}
    @Test fun customShortSitIntervalsAlsoAvoidIdleAlarmThrottling() {
        val now=System.currentTimeMillis();val prefs=Prefs(context);prefs.running=com.wanderwildwood.nikka.sit.Plan(now,0,1800,135);prefs.rung=0
        com.wanderwildwood.nikka.sit.Sitting.schedule(context)
        assertEquals(now+135000,context.getSystemService(AlarmManager::class.java).nextAlarmClock.triggerTime)
        prefs.running=null
    }
    @Test fun changingReminderIntervalReplacesThePreviousAlarm() {HoldReminder.arm(context,15);val changed=HoldReminder.arm(context,90);val alarms=shadowOf(context.getSystemService(AlarmManager::class.java)).scheduledAlarms;assertEquals(1,alarms.size);assertEquals(changed.nextAt,alarms.single().triggerAtTime)}
    @Test fun staleAndEarlyReminderEventsAreIgnored() {val now=System.currentTimeMillis();val state=HoldReminder.arm(context,30,now);assertFalse(HoldReminder.accepts(context,state.nextAt-1,state.nextAt));assertFalse(HoldReminder.accepts(context,state.nextAt,state.nextAt-2000));assertTrue(HoldReminder.accepts(context,state.nextAt,state.nextAt))}
    @Test fun delayedReminderPlaysOnceAndDoesNotBurst() {
        val due=HoldReminder.arm(context,15,System.currentTimeMillis()-60000).nextAt;val s=reminder();val intent=Intent(context,HoldReminderService::class.java).setAction("FIRE").putExtra("due",due)
        s.onStartCommand(intent,0,1);val next=HoldReminder.current(context)!!.nextAt;assertTrue(next>System.currentTimeMillis());assertEquals(1,players)
        s.onStartCommand(intent,0,2);assertEquals(1,players);assertEquals(next,HoldReminder.current(context)!!.nextAt);assertTrue(Store.get(context).entries.isEmpty())
    }
    @Test fun stoppingReminderCancelsItsAlarmAndPersistentState() {val s=reminder();s.onStartCommand(Intent(context,HoldReminderService::class.java).setAction("START").putExtra("interval",30),0,1);assertNotNull(HoldReminder.current(context));s.onStartCommand(Intent(context,HoldReminderService::class.java).setAction("STOP"),0,2);assertNull(HoldReminder.current(context));assertNull(HoldReminder.status.value);assertTrue(shadowOf(context.getSystemService(AlarmManager::class.java)).scheduledAlarms.isEmpty())}
    @Test fun reminderProcessRestartKeepsItsNextScheduledTime() {val existing=HoldReminder.arm(context,75);reminder().onStartCommand(null,0,1);assertEquals(existing,HoldReminder.current(context));assertEquals(75,HoldReminder.current(context)!!.intervalSeconds)}
    @Test fun notificationMeasurementEntryIsPrivate() {
        val info=context.packageManager.getActivityInfo(android.content.ComponentName(context,MorningCpEntryActivity::class.java),0)
        assertFalse(info.exported)
        Store.get(context).settings.put("morningReminder",true)
        MorningReminder().onReceive(context,Intent(MorningReminder.ACTION))
        val notification=shadowOf(context.getSystemService(android.app.NotificationManager::class.java)).getNotification(82)
        assertEquals(MorningCpEntryActivity::class.java.name,shadowOf(notification.contentIntent).savedIntent.component!!.className)
    }
}
