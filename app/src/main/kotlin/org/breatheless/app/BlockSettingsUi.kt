package org.breatheless.app

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.mudita.mmd.components.text.TextMMD
import com.wanderwildwood.nikka.sit.Breath
import com.wanderwildwood.nikka.sit.BreathCue
import com.wanderwildwood.nikka.ui.*

fun breathingCueName(cue:Int)=when(cue){BreathCue.TONE->"Sound";BreathCue.BOTH->"Sound and vibration";BreathCue.SCREEN->"Screen only";else->"Vibration"}

@Composable
fun BreathPatternDialog(initial:Breath,onDismiss:()->Unit,onSet:(Breath)->Unit) {
    var value by remember{mutableStateOf(initial)}
    var field by remember{mutableIntStateOf(-1)}
    val labels=listOf("Breathe in","Hold full","Breathe out","Hold empty")
    val seconds=listOf(value.inSec,value.holdSec,value.outSec,value.restSec)
    EInkDialog(onDismiss=onDismiss) {
        TextMMD(text="Breathing pattern",style=MaterialTheme.typography.titleMedium)
        labels.forEachIndexed{index,label->SettingRow(label,"${seconds[index]} sec"){field=index}}
        DialogButtons("Cancel","Confirm",onDismiss,{onSet(value)})
    }
    if(field>=0)PatternSecondsDialog(labels[field],seconds[field],if(field in listOf(0,2))1..Breath.MAX_SEC else 0..Breath.MAX_SEC,{field=-1}){next->
        val copy=seconds.toMutableList();copy[field]=next;value=Breath(copy[0],copy[1],copy[2],copy[3]);field=-1
    }
}

@Composable
fun BreatheBlockDialog(initial:BreathingBlock,onDismiss:()->Unit,maxSeconds:Int=14400,onSet:(BreathingBlock)->Unit) {
    var value by remember{mutableStateOf(initial)}
    var pattern by remember{mutableStateOf(false)};var length by remember{mutableStateOf(false)};var cue by remember{mutableStateOf(false)}
    EInkDialog(onDismiss=onDismiss) {
        TextMMD(text="Breathe",style=MaterialTheme.typography.titleMedium)
        TextMMD(text=value.pattern.figure(),style=MaterialTheme.typography.headlineSmall)
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            Breath.PRESETS.forEach{preset->HouseButton(if(preset==Breath.BOX)"Box"else preset.phases.joinToString("-"){it.sec.toString()},{value=value.copy(pattern=preset)},Modifier.weight(1f),on=value.pattern==preset,compact=true)}
            HouseButton("Other",{pattern=true},Modifier.weight(1f),on=value.pattern !in Breath.PRESETS,compact=true)
        }
        SettingRow("Length",Durations.label(value.seconds)){length=true}
        TextMMD(text="${value.rounds} ${if(value.rounds==1)"round"else"rounds"} · ${Durations.label(value.actualSeconds)}",style=MaterialTheme.typography.labelSmall)
        SettingRow("Cue",breathingCueName(value.cue)){cue=true}
        DialogButtons("Cancel","Confirm",onDismiss,{onSet(value)})
    }
    if(pattern)BreathPatternDialog(value.pattern,{pattern=false}){value=value.copy(pattern=it);pattern=false}
    if(length)DurationDialog("Breathing length",value.seconds,{length=false},15..maxSeconds){value=value.copy(seconds=it);length=false}
    if(cue)OptionsDialog("Cue",BreathCue.ALL.map{it to breathingCueName(it)},value.cue,{value=value.copy(cue=it)},{cue=false})
}

@Composable
fun SitWarmupDialog(initial:SittingBlock,onDismiss:()->Unit,onSet:(SittingBlock)->Unit) {
    val context=LocalContext.current
    val defaultBreathing=remember{val prefs=com.wanderwildwood.nikka.data.Prefs(context);BreathingBlock(120,prefs.breath,prefs.breathCue)}
    var mode by remember{mutableStateOf<String?>(null)}
    if(mode==null)OptionsDialog("Warm-up",listOf("none" to "None","settle" to "Settle","breathe" to "Breathe"),if(initial.breathingWarmup!=null)"breathe"else if(initial.warmupSeconds>0)"settle"else"none",{selected->
        if(selected=="none"){onSet(initial.copy(warmupSeconds=0,breathingWarmup=null));onDismiss()}else mode=selected
    },{if(mode==null)onDismiss()})
    if(mode=="settle")DurationDialog("Settling time",initial.warmupSeconds.takeIf{it>0} ?:30,{mode=null},0..3600){onSet(initial.copy(warmupSeconds=it,breathingWarmup=null));onDismiss()}
    if(mode=="breathe")BreatheBlockDialog(initial.breathingWarmup ?:defaultBreathing,{mode=null},3600){onSet(initial.copy(warmupSeconds=0,breathingWarmup=it));onDismiss()}
}

@Composable
fun SitBlockDialog(initial:SittingBlock,onDismiss:()->Unit,maxSeconds:Int=14400,onSet:(SittingBlock)->Unit) {
    var value by remember{mutableStateOf(initial)}
    var length by remember{mutableStateOf(false)};var warmup by remember{mutableStateOf(false)};var interval by remember{mutableStateOf(false)}
    var error by remember{mutableStateOf<String?>(null)}
    EInkDialog(onDismiss=onDismiss) {
        TextMMD(text="Sit",style=MaterialTheme.typography.titleMedium)
        SettingRow("Length",Durations.label(value.seconds)){length=true}
        SettingRow("Warm-up",value.breathingWarmup?.let{"Breathe · ${Durations.label(it.actualSeconds)}"} ?:Durations.label(value.warmupSeconds)){warmup=true}
        SettingRow("Interval bell",if(value.intervalSeconds==0)"None"else"Every ${Durations.label(value.intervalSeconds)}"){interval=true}
        error?.let{TextMMD(text=it,style=MaterialTheme.typography.labelSmall)}
        DialogButtons("Cancel","Confirm",onDismiss,{if(value.actualSeconds>maxSeconds)error="The step can be up to ${Durations.label(maxSeconds)}, including its warm-up."else onSet(value)})
    }
    if(length)DurationDialog("Sitting length",value.seconds,{length=false},15..maxSeconds){value=value.copy(seconds=it);length=false}
    if(warmup)SitWarmupDialog(value,{warmup=false}){value=it;warmup=false}
    if(interval)DurationDialog("Interval bell",value.intervalSeconds,{interval=false},0..36000){value=value.copy(intervalSeconds=it);interval=false}
}
