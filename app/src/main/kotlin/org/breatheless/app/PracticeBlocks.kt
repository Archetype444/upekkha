package org.breatheless.app

import com.wanderwildwood.nikka.sit.Breath
import com.wanderwildwood.nikka.sit.BreathCue

/** A copy of the Breathe controls, owned by a single saved step. */
data class BreathingBlock(val seconds:Int=300,val pattern:Breath=Breath.BOX,val cue:Int=BreathCue.BOTH) {
    init { require(seconds in 15..36000 && pattern.valid() && cue in BreathCue.ALL) }
    val rounds get()=pattern.roundsForSeconds(seconds)
    val actualSeconds get()=rounds*pattern.roundSec
}

/** The meditation length excludes its optional settling/breathing warm-up. */
data class SittingBlock(val seconds:Int=1200,val warmupSeconds:Int=0,val intervalSeconds:Int=0,val breathingWarmup:BreathingBlock?=null) {
    init {
        require(seconds in 15..36000 && warmupSeconds in 0..36000 && intervalSeconds in 0..36000)
        require(warmupSeconds==0 || breathingWarmup==null)
        require(seconds.toLong()+warmupSeconds+(breathingWarmup?.actualSeconds ?:0)<=43200)
    }
    val preparationSeconds get()=warmupSeconds+(breathingWarmup?.actualSeconds ?:0)
    val actualSeconds get()=seconds+preparationSeconds
}

data class BlockMoment(val title:String,val secondsLeft:Int,val key:String,val breathKind:Breath.Kind?=null,val round:Int=0,val rounds:Int=0,val sittingBell:Boolean=false)

object BlockTiming {
    private fun breathing(block:BreathingBlock,elapsed:Long,prefix:String):BlockMoment? {
        val at=block.pattern.at(elapsed,block.rounds) ?:return null
        val title=when(at.phase.kind){Breath.Kind.IN->"Breathe in";Breath.Kind.OUT->"Breathe out";Breath.Kind.HOLD->"Hold";Breath.Kind.REST->"Rest"}
        return BlockMoment(title,((at.leftMs+999)/1000).toInt(),"$prefix:${at.round}:${at.phaseIndex}",at.phase.kind,at.round+1,block.rounds)
    }
    fun at(phase:Phase,elapsedMillis:Long):BlockMoment? {
        val elapsed=elapsedMillis.coerceAtLeast(0)
        if(phase.kind==Kind.BREATHE)return breathing(requireNotNull(phase.breathing),elapsed,"breathe")
        if(phase.kind!=Kind.SIT)return null
        val block=requireNotNull(phase.sitting)
        if(elapsed>=block.actualSeconds*1000L)return null
        block.breathingWarmup?.let{warmup->if(elapsed<warmup.actualSeconds*1000L)return breathing(warmup,elapsed,"warmup")}
        val preparation=block.preparationSeconds*1000L
        if(elapsed<preparation)return BlockMoment("Settling",((preparation-elapsed+999)/1000).toInt(),"settling")
        val into=(elapsed-preparation)/1000
        // An interval within five seconds of the end is omitted, as in the main Sit timer.
        val intervals=if(block.intervalSeconds==0)0 else ((block.seconds-6).coerceAtLeast(0)/block.intervalSeconds)
        val bell=if(block.intervalSeconds==0)0 else (into/block.intervalSeconds).toInt().coerceAtMost(intervals)
        return BlockMoment("Sitting",(block.seconds-into).toInt(),"sit:$bell",sittingBell=true)
    }
}

object JsonLimits {
    fun check(text:String,maxBytes:Int) {
        require(text.length<=maxBytes && text.toByteArray(Charsets.UTF_8).size<=maxBytes){"Backup is too large."}
        var depth=0;var quoted=false;var escaped=false;var scalarLength=0
        for(c in text) {
            if(quoted){if(escaped)escaped=false else if(c=='\\')escaped=true else if(c=='\"')quoted=false}
            else {
                if(c.isWhitespace() || c in ":,[]{}\"")scalarLength=0
                else {scalarLength++;require(scalarLength<=128){"A backup number is too long."}}
                when(c){'\"'->quoted=true;'[','{'->{depth++;require(depth<=32){"Backup nesting is too deep."}};']','}'->{depth--;require(depth>=0){"Invalid backup structure."}}}
            }
        }
        require(!quoted && depth==0){"Incomplete backup."}
    }
}
