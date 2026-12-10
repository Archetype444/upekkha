package org.breatheless.app

import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

/** CP classification follows the system's local date and clock, not a notification time. */
object MorningCp {
    private val opens=LocalTime.of(3,40)
    private val closes=LocalTime.of(11,0)
    fun inWindow(timestamp:Long,zone:ZoneId=ZoneId.systemDefault()):Boolean {
        val time=Instant.ofEpochMilli(timestamp).atZone(zone).toLocalTime()
        return !time.isBefore(opens) && time.isBefore(closes)
    }
    private fun day(timestamp:Long,zone:ZoneId)=Instant.ofEpochMilli(timestamp).atZone(zone).toLocalDate()
    fun readings(entries:List<Entry>,zone:ZoneId=ZoneId.systemDefault()):List<CpValue> = entries
        .flatMap{entry->entry.cps.filter{it.valid && it.seconds>0 && it.seconds.isFinite() && (it.morning ?: (entry.context=="Morning"))}}
        .sortedBy{it.timestamp}.distinctBy{day(it.timestamp,zone)}
    fun alreadyTaken(entries:List<Entry>,timestamp:Long,zone:ZoneId=ZoneId.systemDefault())=readings(entries,zone).any{day(it.timestamp,zone)==day(timestamp,zone)}
    fun available(entries:List<Entry>,timestamp:Long,zone:ZoneId=ZoneId.systemDefault())=inWindow(timestamp,zone) && !alreadyTaken(entries,timestamp,zone)
    fun protocol(entries:List<Entry>,timestamp:Long,zone:ZoneId=ZoneId.systemDefault()) = if(available(entries,timestamp,zone))Presets.morning else Presets.morning.copy(id="impromptu",name="Impromptu CP")
    fun qualifies(protocol:Protocol,index:Int,entries:List<Entry>,pending:List<CpValue>,timestamp:Long,zone:ZoneId=ZoneId.systemDefault()) =
        beforeExercises(protocol,index) && available(entries,timestamp,zone) && pending.none{it.valid && it.morning==true && day(it.timestamp,zone)==day(timestamp,zone)}
    fun beforeExercises(protocol:Protocol,index:Int):Boolean {
        val phases=protocol.expanded().phases
        if(index !in phases.indices || phases[index].kind!=Kind.CP)return false
        return phases.take(index).none{phase->when(phase.kind){
            Kind.REDUCE,Kind.LISTEN,Kind.MP_LIGHT,Kind.MP_MEDIUM,Kind.MP_FULL,Kind.EXTENDED,Kind.VERY_SHALLOW,Kind.SUPPRESS,Kind.DIMINISHED,Kind.BREATHE->true
            Kind.SIT->phase.sitting?.breathingWarmup!=null
            else->false
        }}
    }
}
