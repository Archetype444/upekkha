package com.wanderwildwood.nikka.ui

import org.breatheless.app.Durations
import org.breatheless.app.*
import android.app.Activity
import android.app.AlarmManager
import android.content.Intent
import android.net.Uri
import android.provider.Settings as AndroidSettings
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.mudita.mmd.components.buttons.ButtonMMD
import com.mudita.mmd.components.divider.HorizontalDividerMMD
import com.mudita.mmd.components.text.TextMMD
import com.mudita.mmd.components.top_app_bar.TopAppBarMMD
import com.wanderwildwood.nikka.R
import com.wanderwildwood.nikka.data.Prefs
import com.wanderwildwood.nikka.data.Stats
import com.wanderwildwood.nikka.sit.Breathing
import com.wanderwildwood.nikka.sit.Plan
import com.wanderwildwood.nikka.sit.Sitting
import kotlinx.coroutines.delay
import java.time.ZoneId

private const val MAX_MINUTES = 600
private val PRESETS = listOf(5, 10, 15, 20, 30, 45, 60)
private val WARMUPS = listOf(0, 10, 30, 60, 120)
// Breathing as the warm-up, in minutes. In the Warm-up choices these stand as their negatives,
// beside the timed warm-ups' seconds.
private val BREATHE_FIRST = listOf(2, 5)
private val INTERVALS = Durations.interval

/** The sitting as it will be set going: its length, a warm-up, an interval bell, and Start. */
@Composable
fun SitTab(c: AppState) {
    val context = LocalContext.current
    val prefs = remember { Prefs(context) }
    var v by remember { mutableIntStateOf(0) }
    val seconds = remember(v) { prefs.sitSeconds }
    val minutes = (seconds+59)/60
    val warmup = remember(v) { prefs.warmupSec }
    val breatheFirst = remember(v) { prefs.breatheFirstSeconds }
    val breath = remember(v) { prefs.breath }
    val interval = remember(v) { prefs.intervalSec }
    var pickOther by remember { mutableStateOf(false) }
    var pickWarmup by remember { mutableStateOf(false) }
    var pickInterval by remember { mutableStateOf(false) }

    var checks by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        checks++
        onPauseOrDispose { }
    }
    val exactOn = remember(checks) { context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms() }

    Column(Modifier.fillMaxSize()) {
        PagedColumn(Modifier.weight(1f).fillMaxWidth(),contentPadding=PaddingValues(start=20.dp,end=12.dp)) {
            item {
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.Center,verticalAlignment=Alignment.Bottom) {
                    if(seconds%60==0 || seconds<60) {
                        TextMMD(text=(if(seconds<60)seconds else seconds/60).toString(),fontSize=64.sp,fontWeight=FontWeight.Medium,modifier=Modifier.testTag("minutes"))
                        TextMMD(text=if(seconds<60)"sec"else pluralStringResource(R.plurals.minutes_word,seconds/60),style=MaterialTheme.typography.titleMedium,modifier=Modifier.padding(start=8.dp,bottom=14.dp))
                    } else TextMMD(text=Durations.label(seconds),fontSize=40.sp,fontWeight=FontWeight.Medium,modifier=Modifier.testTag("minutes"))
                }
                Spacer(Modifier.height(6.dp))
            }
            val cells=PRESETS.map { it.toString() }+context.getString(R.string.sit_other)
            cells.chunked(4).forEach { row -> item {
                Row(Modifier.fillMaxWidth().padding(vertical=4.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    for(label in row) {
                        val preset=label.toIntOrNull()
                        val chosen=if(preset!=null)preset*60==seconds else seconds !in PRESETS.map{it*60}
                        Stone(label,chosen,Modifier.weight(1f)) { if(preset!=null){prefs.minutes=preset;v++}else pickOther=true }
                    }
                }
            } }
            item { Spacer(Modifier.height(8.dp));HorizontalDividerMMD(thickness=1.dp) }
            item {
                val warmupValue=if(breatheFirst>0) stringResource(R.string.sit_warmup_breathe_row,breath.figure(),Durations.label(breatheFirst)) else warmupName(warmup)
                SettingRow(stringResource(R.string.sit_warmup),warmupValue){pickWarmup=true}
            }
            item { SettingRow(stringResource(R.string.sit_interval),intervalName(interval)){pickInterval=true} }
            if(!exactOn) item {
                SettingRow(stringResource(R.string.sit_exact),stringResource(R.string.sit_exact_allow)) {
                    runCatching { context.startActivity(Intent(AndroidSettings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,Uri.parse("package:"+context.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                        .onFailure { android.widget.Toast.makeText(context,context.getString(R.string.cannot_open),android.widget.Toast.LENGTH_LONG).show() }
                }
            }
        }
        ButtonMMD(onClick={if(breatheFirst>0)Breathing.startSeconds(context,breatheFirst,thenSit=true)else Sitting.start(context)},modifier=Modifier.padding(horizontal=20.dp,vertical=8.dp).fillMaxWidth().height(56.dp).testTag("start")) {
            TextMMD(text=stringResource(R.string.sit_start),style=MaterialTheme.typography.titleMedium)
        }
        Spacer(Modifier.height(8.dp))
    }

    if (pickOther) DurationDialog("Sitting length",seconds,{pickOther=false}) { prefs.sitSeconds=it;v++;pickOther=false }
    if (pickWarmup) {
        val initial=SittingBlock(seconds,if(breatheFirst>0)0 else warmup,interval,if(breatheFirst>0)BreathingBlock(breatheFirst,breath,prefs.breathCue)else null)
        SitWarmupDialog(initial,{pickWarmup=false}) { next ->
            prefs.warmupSec=next.warmupSeconds
            prefs.breatheFirstSeconds=next.breathingWarmup?.seconds ?:0
            next.breathingWarmup?.let{prefs.breath=it.pattern;prefs.breathCue=it.cue}
            v++;pickWarmup=false
        }
    }
    if (pickInterval) DurationDialog("Interval bell",interval,{pickInterval=false},0..36000) { prefs.intervalSec=it;v++;pickInterval=false }

}

/** A choice: the chosen one a black stone, the others outlined (the house button). */
@Composable
private fun Stone(label: String, chosen: Boolean, modifier: Modifier, onClick: () -> Unit) {
    HouseButton(label, onClick, modifier.testTag("preset_$label"), on = chosen, compact = true)
}

@Composable
private fun warmupName(sec: Int): String = if(sec==0)stringResource(R.string.none)else Durations.label(sec)

@Composable
private fun intervalName(seconds: Int): String = if(seconds==0)stringResource(R.string.none)else "Every ${Durations.label(seconds)}"

/**
 * While you sit: the screen dark, its light down, and nothing on it that changes, so the panel is
 * not redrawn until the warm-up gives way to the sitting or the sitting ends. It turns itself off
 * as it always would. A long press anywhere ends the sitting early; Back leaves it running.
 */
@Composable
fun SessionScreen(plan: Plan) {
    val context = LocalContext.current
    val activity = context as? Activity
    BackHandler { activity?.moveTaskToBack(true) }
    var warming by remember(plan) { mutableStateOf(plan.warmingUp(System.currentTimeMillis())) }
    LaunchedEffect(plan, warming) {
        if (warming) {
            delay((plan.sitStart - System.currentTimeMillis()).coerceAtLeast(0))
            warming = false
        }
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.White)
            .testTag("session")
            .pointerInput(plan) { detectTapGestures(onLongPress = { Sitting.endEarly(context) }) },
    ) {
        Column(Modifier.align(Alignment.Center).padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            TextMMD(
                text = stringResource(if (warming) R.string.session_warming else R.string.session_sitting),
                style = MaterialTheme.typography.titleLarge,
                color = Color.Black,
            )
            Spacer(Modifier.height(8.dp))
            TextMMD(
                text = if (warming) stringResource(R.string.session_first_bell, Words.time(context, plan.sitStart))
                else stringResource(R.string.session_until, Words.time(context, plan.end)),
                style = MaterialTheme.typography.bodyLarge,
                color = Color.Black,
            )
        }
        TextMMD(
            text = stringResource(R.string.session_hold),
            style = MaterialTheme.typography.labelSmall,
            color = Color.Black,
            textAlign = TextAlign.Center,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 32.dp),
        )
    }
}

/** The sitting just ended: how long it was, the streak it keeps, and a line about it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EndScreen(c: AppState, id: Long) {
    val context = LocalContext.current
    val session = remember(id, c.version) { c.store.session(id) }
    var note by remember(id) { mutableStateOf(session?.note.orEmpty()) }
    val done = {
        if (session != null && note.trim() != session.note) c.store.updateSession(id, session.satSec, note.trim())
        Sitting.noteDone(context)
    }
    BackHandler { done() }
    if (session == null) {
        LaunchedEffect(Unit) { Sitting.noteDone(context) }
        return
    }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = { TopAppBarMMD(title = { TextMMD(text = stringResource(R.string.app_name)) }) },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().padding(horizontal = 20.dp)) {
            Spacer(Modifier.height(24.dp))
            TextMMD(
                text = Words.sat(context, session),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.testTag("end_sat"),
            )
            TextMMD(
                text = stringResource(R.string.end_span, Words.time(context, session.start), Words.time(context, session.start + (session.satSec * 1000L))),
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(20.dp))
            Spacer(Modifier.weight(1f))
            ButtonMMD(onClick = done, modifier = Modifier.fillMaxWidth().height(56.dp).testTag("end_done")) {
                TextMMD(text = stringResource(R.string.done), style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}
