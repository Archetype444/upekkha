package org.breatheless.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** Approximate centres of the two rocker halves in the supplied Kompakt photograph. */
object ReviewKeyPosition { const val KEEP=0.14f;const val DISCARD=0.25f }

@Composable
fun BoxScope.PauseReviewKeys(session:PracticeSnapshot,onKeep:()->Unit,onDiscard:()->Unit) {
    if(!session.volumeReview || session.state !in PracticeService.reviewStates || session.ending)return
    BoxWithConstraints(Modifier.matchParentSize()) {
        if(!session.interrupted)ReviewSymbol(true,Modifier.align(Alignment.TopEnd).offset(y=maxHeight*ReviewKeyPosition.KEEP-22.dp),onKeep)
        ReviewSymbol(false,Modifier.align(Alignment.TopEnd).offset(y=maxHeight*ReviewKeyPosition.DISCARD-22.dp),onDiscard)
    }
}
@Composable
private fun ReviewSymbol(keep:Boolean,modifier:Modifier,onClick:()->Unit) {
    Box(modifier.size(44.dp).testTag(if(keep)"volume_keep"else"volume_discard").semantics{contentDescription=if(keep)"Keep measurement, volume up"else"Discard measurement, volume down"}.clickable(role=Role.Button,onClick=onClick),contentAlignment=Alignment.Center) {
        Canvas(Modifier.size(18.dp)) {
            val path=Path()
            if(keep){path.moveTo(size.width*.12f,size.height*.52f);path.lineTo(size.width*.40f,size.height*.80f);path.lineTo(size.width*.90f,size.height*.18f)}
            else{path.moveTo(size.width*.20f,size.height*.20f);path.lineTo(size.width*.80f,size.height*.80f);path.moveTo(size.width*.80f,size.height*.20f);path.lineTo(size.width*.20f,size.height*.80f)}
            drawPath(path,Color.Black,style=Stroke(width=2.dp.toPx(),cap=StrokeCap.Round,join=StrokeJoin.Round))
        }
    }
}
