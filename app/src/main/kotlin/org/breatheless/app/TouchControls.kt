package org.breatheless.app

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.mudita.mmd.components.text.TextMMD
import com.wanderwildwood.nikka.ui.*

@Composable
fun NumberStepper(label:String,value:Int,onChange:(Int)->Unit,range:IntRange,step:Int=1) {
    Column(Modifier.fillMaxWidth().padding(vertical=8.dp)) {
        TextMMD(text=label,style=MaterialTheme.typography.labelSmall)
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween) {
            HouseButton("−",{onChange((value-step).coerceIn(range))},enabled=value>range.first)
            TextMMD(text=value.toString(),style=MaterialTheme.typography.headlineMedium)
            HouseButton("+",{onChange((value+step).coerceIn(range))},enabled=value<range.last)
        }
    }
}
@Composable
fun NumberDialog(title:String,initial:Int,range:IntRange,onDismiss:()->Unit,onSet:(Int)->Unit) {
    var value by remember { mutableIntStateOf(initial.coerceIn(range)) }
    EInkDialog(onDismiss=onDismiss) {
        NumberStepper(title,value,{value=it},range)
        if(range.last-range.first>30) Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)) {
            HouseButton("−10",{value=(value-10).coerceIn(range)},Modifier.weight(1f))
            HouseButton("+10",{value=(value+10).coerceIn(range)},Modifier.weight(1f))
        }
        DialogButtons("Cancel","Set",onDismiss,{onSet(value)})
    }
}
@Composable
fun DurationDialog(title:String,current:Int,onDismiss:()->Unit,range:IntRange=15..36000,extra:@Composable ()->Unit={},onSet:(Int)->Unit) {
    var value by remember(title,current){mutableIntStateOf(current.coerceIn(range))}
    EInkDialog(onDismiss=onDismiss) {
        TextMMD(text=title,style=MaterialTheme.typography.titleMedium)
        TextMMD(text=Durations.label(value),style=MaterialTheme.typography.headlineMedium,modifier=Modifier.padding(vertical=8.dp).testTag("duration_value"))
        listOf(15 to "15 sec",60 to "1 min",600 to "10 min").forEach{(amount,label)->
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                HouseButton("−$label",{value=DurationMath.adjust(value,-amount,range)},Modifier.weight(1f).testTag("duration_minus_$amount"),enabled=value>range.first,compact=true)
                HouseButton("+$label",{value=DurationMath.adjust(value,amount,range)},Modifier.weight(1f).testTag("duration_plus_$amount"),enabled=value<range.last,compact=true)
            }
        }
        extra()
        DialogButtons("Cancel","Confirm",onDismiss,{onSet(value)})
    }
}
object DurationMath {
    fun adjust(current:Int,amount:Int,range:IntRange)=(current.toLong()+amount).coerceIn(range.first.toLong(),range.last.toLong()).toInt()
}
@Composable
fun PatternSecondsDialog(title:String,current:Int,range:IntRange,onDismiss:()->Unit,onSet:(Int)->Unit) {
    var value by remember(title,current){mutableIntStateOf(current.coerceIn(range))}
    EInkDialog(onDismiss=onDismiss) {
        TextMMD(text=title,style=MaterialTheme.typography.titleMedium)
        TextMMD(text="$value sec",style=MaterialTheme.typography.headlineMedium,modifier=Modifier.padding(vertical=8.dp))
        listOf(1,5).forEach{amount->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)) {
            HouseButton("−$amount sec",{value=DurationMath.adjust(value,-amount,range)},Modifier.weight(1f),enabled=value>range.first,compact=true)
            HouseButton("+$amount sec",{value=DurationMath.adjust(value,amount,range)},Modifier.weight(1f),enabled=value<range.last,compact=true)
        }}
        DialogButtons("Cancel","Confirm",onDismiss,{onSet(value)})
    }
}
