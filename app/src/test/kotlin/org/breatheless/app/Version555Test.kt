package org.breatheless.app

import com.wanderwildwood.nikka.sit.Breath
import com.wanderwildwood.nikka.sit.BreathCue
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class Version555Test {
    private val zone=ZoneId.of("Europe/London")
    private fun time(value:String)=Instant.parse("2026-12-09T${value}Z").toEpochMilli()
    private fun entry(cp:CpValue,context:String="Practice")=Entry("test-${cp.timestamp}",cp.timestamp,"Test",30,"Completed",listOf(cp),context=context)
    private fun reject(action:()->Unit){assertTrue(runCatching(action).isFailure)}
    @Test fun morningStartsAt0340Inclusive(){assertFalse(MorningCp.inWindow(time("03:39:59"),zone));assertTrue(MorningCp.inWindow(time("03:40:00"),zone))}
    @Test fun morningEndsAt1100Exclusive(){assertTrue(MorningCp.inWindow(time("10:59:59"),zone));assertFalse(MorningCp.inWindow(time("11:00:00"),zone))}
    @Test fun afternoonAndNightAreImpromptu(){for(hour in listOf("00:00:00","03:00:00","12:00:00","23:59:59"))assertEquals("Impromptu CP",MorningCp.protocol(emptyList(),time(hour),zone).name)}
    @Test fun morningUsesTheSystemLocalClock(){val timestamp=time("08:00:00");assertTrue(MorningCp.inWindow(timestamp,zone));assertFalse(MorningCp.inWindow(timestamp,ZoneId.of("America/New_York")))}
    @Test fun morningWindowFollowsSummerTime(){val t=Instant.parse("2026-07-01T02:40:00Z").toEpochMilli();assertTrue(MorningCp.inWindow(t,zone));assertFalse(MorningCp.inWindow(t-1,zone))}
    @Test fun firstMorningReadingSwitchesTheButton(){val cp=CpValue(20.0,time("08:00:00"),true,"Morning CP",true);assertEquals("Morning CP",MorningCp.protocol(emptyList(),time("09:00:00"),zone).name);assertEquals("Impromptu CP",MorningCp.protocol(listOf(entry(cp)),time("09:00:00"),zone).name)}
    @Test fun nextDayBecomesAvailableAgain(){val cp=CpValue(20.0,time("08:00:00")-86400000,true,"Morning CP",true);assertTrue(MorningCp.available(listOf(entry(cp)),time("08:00:00"),zone))}
    @Test fun excludedAndImpromptuValuesDoNotBlockMorning(){val at=time("08:00:00");val excluded=entry(CpValue(20.0,at,false,"Excluded",true));val impromptu=entry(CpValue(21.0,at+1,true,"CP",false),"Morning");assertTrue(MorningCp.available(listOf(excluded,impromptu),at+1000,zone))}
    @Test fun oldMorningRecordsRemainReadable(){val cp=CpValue(14.8,time("08:00:00"),true,"CP 1");assertEquals(listOf(cp),MorningCp.readings(listOf(entry(cp,"Morning")),zone));assertEquals(cp,Codec.readEntry(Codec.entry(entry(cp,"Morning"))).cps.single())}
    @Test fun morningTrendUsesOneReadingPerDay(){val a=CpValue(20.0,time("08:00:00"),true,"Morning",true);val b=a.copy(seconds=30.0,timestamp=time("09:00:00"));assertEquals(listOf(a),MorningCp.readings(listOf(entry(b),entry(a)),zone))}
    @Test fun eachBuiltInProgramCanQualifyItsFirstCp(){for(p in Presets.all){val i=p.phases.indexOfFirst{it.kind==Kind.CP};assertTrue(p.name,MorningCp.beforeExercises(p,i))}}
    @Test fun postExerciseCpsDoNotQualify(){for(p in listOf(Presets.listening,Presets.classical,Presets.diminished))assertFalse(p.name,MorningCp.beforeExercises(p,p.phases.indexOfLast{it.kind==Kind.CP}))}
    @Test fun quietSitBeforeCpCanQualify(){val sit=SittingBlock(60);val p=Protocol("test","Test","",listOf(Phase(Kind.SIT,sit.actualSeconds,sitting=sit),Phase(Kind.CP)));assertTrue(MorningCp.beforeExercises(p,1))}
    @Test fun breathingWarmupBeforeCpCannotQualify(){val sit=SittingBlock(60,breathingWarmup=BreathingBlock(15));val p=Protocol("test","Test","",listOf(Phase(Kind.SIT,sit.actualSeconds,sitting=sit),Phase(Kind.CP)));assertFalse(MorningCp.beforeExercises(p,1))}
    @Test fun pacedBreathingBeforeCpCannotQualify(){val b=BreathingBlock(30);val p=Protocol("test","Test","",listOf(Phase(Kind.BREATHE,b.actualSeconds,breathing=b),Phase(Kind.CP)));assertFalse(MorningCp.beforeExercises(p,1))}
    @Test fun secondRoundCannotPretendToBeBeforeExercise(){val p=Protocol("test","Test","",listOf(Phase(Kind.CP),Phase(Kind.REDUCE,60)),rounds=2);assertFalse(MorningCp.beforeExercises(p,2))}
    @Test fun pendingMorningCpBlocksAnotherInTheSameSession(){val at=time("08:00:00");val cp=CpValue(20.0,at,true,"Morning",true);assertFalse(MorningCp.qualifies(Presets.morning,0,emptyList(),listOf(cp),at+1000,zone))}
    @Test fun newMorningFlagsRoundTripWithoutChangingValues(){for(flag in listOf(true,false,null)){val cp=CpValue(21.35,time("08:00:00"),true,"CP 1",flag);assertEquals(cp,Codec.readEntry(Codec.entry(entry(cp))).cps.single())}}
    @Test fun morningFlagRequiresAnActualBoolean(){val o=Codec.entry(entry(CpValue(20.0,time("08:00:00"),true,"CP")));o.getJSONArray("cps").getJSONObject(0).put("morning","true");reject{Codec.readEntry(o)}}
    @Test fun durationAdjustmentsPreserveSecondsAndClamp(){assertEquals(75,DurationMath.adjust(60,15,5..3600));assertEquals(60,DurationMath.adjust(75,-15,5..3600));assertEquals(5,DurationMath.adjust(10,-600,5..3600));assertEquals(3600,DurationMath.adjust(3590,600,5..3600))}
    @Test fun intervalControlsCanReachNone(){assertEquals(0,DurationMath.adjust(15,-15,0..36000));assertEquals(15,DurationMath.adjust(0,15,0..36000))}
    @Test fun durationArithmeticDoesNotOverflow(){assertEquals(36000,DurationMath.adjust(Int.MAX_VALUE,600,15..36000))}
    @Test fun breathingSupports300SecondsPerPart(){assertTrue(Breath(300,300,300,300).valid());assertFalse(Breath(301,0,4,0).valid());assertFalse(Breath(4,301,4,0).valid());assertTrue(Breath(1,0,1,0).valid());assertFalse(Breath(0,1,1,0).valid())}
    @Test fun breathingBlocksFinishWholeRounds(){val b=BreathingBlock(75,Breath.BOX);assertEquals(5,b.rounds);assertEquals(80,b.actualSeconds)}
    @Test fun embeddedSettingsRoundTripWithTheirOwnCues(){val b=BreathingBlock(75,Breath(3,5,7,9),BreathCue.SCREEN);val s=SittingBlock(600,intervalSeconds=75,breathingWarmup=b);val p=Protocol("saved","Practice","",listOf(Phase(Kind.BREATHE,b.actualSeconds,breathing=b),Phase(Kind.SIT,s.actualSeconds,sitting=s)),true,2);assertEquals(p,Codec.readProtocol(Codec.protocol(p)))}
    @Test fun forgedEmbeddedDurationIsRejected(){val b=BreathingBlock(75);val p=Protocol("test","Test","",listOf(Phase(Kind.BREATHE,b.actualSeconds,breathing=b)));val o=Codec.protocol(p);o.getJSONArray("phases").getJSONObject(0).put("seconds",1);reject{Codec.readProtocol(o)}}
    @Test fun embeddedMetadataCannotHideOnAnOrdinaryStep(){val o=Codec.protocol(Protocol("test","Test","",listOf(Phase(Kind.REST,60))));o.getJSONArray("phases").getJSONObject(0).put("breathing",Codec.breathing(BreathingBlock()));reject{Codec.readProtocol(o)}}
    @Test fun invalidPatternAndCueAreRejected(){reject{BreathingBlock(30,Breath(0,0,4,0))};reject{BreathingBlock(30,Breath.BOX,99)};reject{BreathingBlock(0)}}
    @Test fun warmupsCannotBothRunAtOnce(){reject{SittingBlock(60,30,0,BreathingBlock(30))}}
    @Test fun mixedPracticeStillRespectsTheFourHourLimit(){val s=SittingBlock(14400,15);reject{Codec.readProtocol(Codec.protocol(Protocol("test","Test","",listOf(Phase(Kind.SIT,s.actualSeconds,sitting=s)))))}}
    @Test fun sittingSettlesThenRingsAtItsOwnIntervals(){val s=SittingBlock(35,10,15);val p=Phase(Kind.SIT,s.actualSeconds,sitting=s);assertEquals("Settling",BlockTiming.at(p,0)!!.title);assertEquals("sit:0",BlockTiming.at(p,10000)!!.key);assertEquals("sit:1",BlockTiming.at(p,25000)!!.key);assertEquals("sit:1",BlockTiming.at(p,40000)!!.key);assertNull(BlockTiming.at(p,45000))}
    @Test fun embeddedBreathingReportsTheCurrentPhase(){val b=BreathingBlock(30,Breath.BOX);val p=Phase(Kind.BREATHE,b.actualSeconds,breathing=b);assertEquals("Breathe in",BlockTiming.at(p,0)!!.title);assertEquals("Hold",BlockTiming.at(p,4000)!!.title);assertEquals("Breathe out",BlockTiming.at(p,8000)!!.title);assertEquals(2,BlockTiming.at(p,16000)!!.round)}
    @Test fun interruptedEmbeddedPhaseKeepsItsPosition(){val b=BreathingBlock(30);val p=Protocol("test","Test","",listOf(Phase(Kind.BREATHE,b.actualSeconds,breathing=b)));val e=Engine(p,0);e.pause(5000);assertEquals(27,e.snapshot(50000).remainingSeconds.toInt());assertEquals("Hold",e.snapshot(50000).block!!.title);e.resume(55000);assertEquals("Hold",e.snapshot(56000).block!!.title)}
    @Test fun excessiveJsonNestingIsRejectedBeforeParsing(){reject{JsonLimits.check("[".repeat(33)+"]".repeat(33),1000)}}
    @Test fun jsonBracesInsideQuotedNotesDoNotCountAsNesting(){JsonLimits.check(JSONObject().put("note","{ [ \\\" } ]").toString(),1000)}
    @Test fun jsonSizeLimitCountsUtf8Bytes(){reject{JsonLimits.check(JSONObject().put("note","ā".repeat(100)).toString(),150)}}
    @Test fun incompleteJsonCannotReachTheBackupReader(){reject{JsonLimits.check("{\"note\":\"unfinished",1000)}}
    @Test fun oversizedNumbersAreRejectedBeforeJsonParsing(){reject{JsonLimits.check("{\"version\":"+"9".repeat(129)+"}",1000)}}
    @Test fun longQuotedCommentsAndNormalTimestampsRemainReadable(){JsonLimits.check(JSONObject().put("note","a".repeat(1000)).put("timestamp",1796800000000L).toString(),2000)}
}
