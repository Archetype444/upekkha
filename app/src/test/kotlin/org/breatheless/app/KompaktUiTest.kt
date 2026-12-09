package org.breatheless.app

import android.media.MediaPlayer
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ServiceController
import org.robolectric.shadows.ShadowMediaPlayer
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration
import android.os.Looper
import android.view.WindowManager
import android.view.KeyEvent
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import com.wanderwildwood.nikka.ui.PageVisibleBottom
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.wanderwildwood.nikka.MainActivity
import com.wanderwildwood.nikka.data.Prefs
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[31],qualifiers="w320dp-h533dp-hdpi")
@LooperMode(LooperMode.Mode.PAUSED)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class KompaktUiTest {
    @get:Rule val compose=createAndroidComposeRule<MainActivity>()
    private var controller:ServiceController<PracticeService>?=null
    private var recording:MediaPlayer?=null
    @Before fun prepare() {
        compose.runOnIdle {
            org.robolectric.shadows.ShadowAlarmManager.setCanScheduleExactAlarms(true)
            HoldReminder.stop(compose.activity);HoldReminder.error.value=null
            ShadowMediaPlayer.setMediaInfoProvider { ShadowMediaPlayer.MediaInfo(1227168,0) }
            ShadowMediaPlayer.setCreateListener { player, _ -> recording=player }
            PracticeService.result.value=null;PracticeService.active.value=false;PracticeService.snapshot.value=null;PracticeService.live=null
            val store=Store.get(compose.activity);store.protocols.clear();store.entries.clear();store.settings.remove("freestyleV4");store.settings.remove("freestyle");store.settings.put("sound",false).put("haptic",false).put("pulsePrompt",false).put("volumeKeys",false);store.save();Prefs(compose.activity).intervalSec=0
        }
        compose.onNodeWithText("Buteyko").performClick()
    }
    private fun screenshot(name:String) {compose.runOnIdle {
        val folder=System.getProperty("upekkha.screenshot.dir") ?: return@runOnIdle
        val view=compose.activity.window.decorView
        val bitmap=android.graphics.Bitmap.createBitmap(view.width,view.height,android.graphics.Bitmap.Config.ARGB_8888)
        val canvas=android.graphics.Canvas(bitmap);view.draw(canvas)
        // Dialogs have separate native windows. Include them instead of capturing only the page behind them.
        val global=Class.forName("android.view.WindowManagerGlobal").getDeclaredMethod("getInstance").invoke(null)
        val views=global.javaClass.getDeclaredField("mViews").apply{isAccessible=true}.get(global) as List<*>
        views.filterIsInstance<android.view.View>().filter{it!==view && it.isShown && it.width>0 && it.height>0}.forEach{overlay->
            val position=IntArray(2);overlay.getLocationOnScreen(position);canvas.save();canvas.translate(position[0].toFloat(),position[1].toFloat());overlay.draw(canvas);canvas.restore()
        }
        java.io.File(folder).mkdirs();java.io.File(folder,name).outputStream().use{bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)};bitmap.recycle()
    }}
    @Test fun homeShowsNewModesWithoutTodayAndHidesStatusBar() {
        listOf(MorningCp.protocol(Store.get(compose.activity).entries,System.currentTimeMillis()).name,"Guided Buteyko","Diminished Breathing","Classical Buteyko","Breath hold reminder","Freestyle").forEach{compose.onNodeWithText(it).assertIsDisplayed()}
        listOf("Today","Diary","Learn","Mindfulness Buteyko").forEach{compose.onNodeWithText(it).assertDoesNotExist()}
        compose.runOnIdle {assertEquals(-1f,compose.activity.window.attributes.screenBrightness,0f);assertTrue(compose.activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_FULLSCREEN!=0)}
        screenshot("v4-home.png")
    }
    @Test fun freestyleDurationUsesSixButtonsAndNeverOpensKeyboard() {
        compose.onNodeWithText("Freestyle").performClick()
        compose.onNodeWithText("1. Initial rest").assertIsDisplayed().performClick()
        compose.onNodeWithText("Duration").performClick()
        compose.onNodeWithTag("duration_minus_60").performClick()
        repeat(3){compose.onNodeWithTag("duration_minus_15").performClick()}
        compose.onNodeWithText("15 sec").assertIsDisplayed()
        compose.onNodeWithText("Confirm").performClick()
        compose.onAllNodes(hasSetTextAction()).assertCountEquals(0)
        compose.onNode(hasText("Duration").and(hasText("15 sec"))).assertIsDisplayed()
        compose.runOnIdle {assertEquals(15,Store.get(compose.activity).freestylePlan().phases.first().seconds)}
        screenshot("v4-duration.png")
    }
    @Test fun stepCanBeMovedAndRemovedWithoutDrag() {
        compose.onNodeWithText("Freestyle").performClick();compose.onNodeWithText("1. Initial rest").performClick()
        compose.onNodeWithText("Move down").performClick()
        compose.runOnIdle {assertEquals(Kind.CP,Store.get(compose.activity).freestylePlan().phases.first().kind)}
        compose.onNodeWithText("Remove step").performClick()
        compose.runOnIdle {assertFalse(Store.get(compose.activity).freestylePlan().phases.any{it.kind==Kind.REST})}
        compose.onAllNodes(hasSetTextAction()).assertCountEquals(0)
    }
    @Test fun sittingOffersShortIntervalsAndPersistsSeconds() {
        compose.onNodeWithText("Sit").performClick()
        compose.onNodeWithTag("start").assertIsDisplayed()
        compose.onRoot().performTouchInput { swipe(androidx.compose.ui.geometry.Offset(200f,500f),androidx.compose.ui.geometry.Offset(200f,250f)) }
        reach("Interval bell").performClick()
        compose.onNodeWithTag("duration_plus_15").performClick()
        compose.onNodeWithText("Confirm").performClick()
        compose.onNodeWithText("Every 15 sec").assertIsDisplayed()
        compose.runOnIdle {assertEquals(15,Prefs(compose.activity).intervalSec)}
        screenshot("v4-sit.png")
    }
    @Test fun trackingCanDeleteLegacyButeykoRecords() {
        compose.runOnIdle {Store.get(compose.activity).upsert(Entry("delete-this",System.currentTimeMillis(),"A completed practice",120,"Completed",listOf(CpValue(22.0,System.currentTimeMillis(),true,"CP 1"))))}
        compose.onNodeWithText("Track").performClick();compose.onNodeWithText("Practice history").performClick()
        compose.onNodeWithText("A completed practice").performClick();compose.onNodeWithText("Delete session").performClick();compose.onNodeWithText("Delete").performClick()
        compose.runOnIdle {assertTrue(Store.get(compose.activity).entries.isEmpty())}
        compose.onNodeWithText("A completed practice").assertDoesNotExist()
    }
    @Test fun instructionsAreAvailableFromSettings() {
        compose.onNodeWithContentDescription("Settings",useUnmergedTree=true).performClick()
        compose.onNodeWithText("Instructions").performClick()
        compose.onNodeWithText("Source instructions from Adam Shand’s breathe-less and the course linked below.").assertIsDisplayed()
        compose.onAllNodes(hasSetTextAction()).assertCountEquals(0)
        screenshot("v4-instructions.png")
    }
    private fun reach(text:String):SemanticsNodeInteraction {
        repeat(12) {
            val node=compose.onNodeWithText(text)
            if(runCatching{
                node.assertIsDisplayed();val target=node.fetchSemanticsNode();var parent=target.parent
                while(parent!=null){val current=parent;val foot=current.config.getOrNull(PageVisibleBottom);if(foot!=null)check(target.boundsInRoot.bottom<=current.boundsInRoot.top+foot+.5f);parent=current.parent}
            }.isSuccess)return node
            compose.onAllNodesWithContentDescription("Next page").onLast().performClick()
        }
        error("Could not reach $text")
    }
    @Test fun savedPracticeCanBeRenamedAndDeletedFromItsHomeButton() {
        compose.runOnIdle { Store.get(compose.activity).saveTemplate(Protocol("saved-ui","Morning ease","",listOf(Phase(Kind.CP),Phase(Kind.RECOVER,15)),true)) }
        compose.onRoot().performTouchInput{swipe(androidx.compose.ui.geometry.Offset(200f,500f),androidx.compose.ui.geometry.Offset(200f,250f))}
        reach("Edit").performClick();reach("Rename practice").performClick()
        compose.onNode(hasSetTextAction()).performTextReplacement("Evening ease");compose.onNodeWithText("Save").performClick()
        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        reach("Evening ease").assertIsDisplayed();reach("Edit").performClick();reach("Delete practice").performClick();compose.onNodeWithText("Delete").performClick()
        compose.runOnIdle { assertTrue(Store.get(compose.activity).protocols.isEmpty()) }
    }
    @Test fun phaseToneSelectionUpdatesItsVisibleRow() {
        compose.onNodeWithContentDescription("Settings",useUnmergedTree=true).performClick();compose.onNodeWithText("Sound, vibration and CP").performClick()
        reach("Rest begins").performClick();reach("Bell").performClick();compose.onNodeWithText("Done").performClick()
        compose.onNode(hasText("Rest begins").and(hasText("Bell"))).assertIsDisplayed()
        compose.runOnIdle { assertEquals("bell",Store.get(compose.activity).str("tone_REST","")) }
    }

    @After fun cleanSession() { compose.runOnIdle { controller?.destroy();PracticeService.result.value=null;PracticeService.active.value=false;PracticeService.snapshot.value=null;PracticeService.live=null } }
    private fun beginGuided() {
        compose.onNodeWithText("Guided Buteyko").performClick()
        compose.onNodeWithText("Before practising").assertDoesNotExist()
        compose.runOnIdle {
            val intent=shadowOf(compose.activity).nextStartedService
            assertNotNull(intent)
            controller=Robolectric.buildService(PracticeService::class.java).create()
            controller!!.get().onStartCommand(intent,0,1)
        }
        compose.onNodeWithText("Start CP").assertIsDisplayed()
    }
    private fun takeCp() {
        compose.onNodeWithText("Start CP").performClick()
        compose.onNodeWithText("Stop CP").assertIsDisplayed()
        compose.runOnIdle { ShadowSystemClock.advanceBy(Duration.ofSeconds(4)) }
        compose.onNodeWithText("Stop CP").performClick()
        compose.onNodeWithText("Keep measurement").assertIsDisplayed().performClick()
    }
    @Test fun guidedTouchControlsFollowAudioRecoveryAndFinalCp() {
        beginGuided();takeCp()
        compose.onNodeWithText("Recording").assertIsDisplayed();compose.onNodeWithText("2 of 4").assertIsDisplayed();compose.onNodeWithText("Playing").assertIsDisplayed()
        screenshot("v4-guided-audio.png")
        compose.runOnIdle { shadowOf(recording!!).invokeCompletionListener() }
        compose.onNodeWithText("Recovery").assertIsDisplayed();compose.onNodeWithText("3 of 4").assertIsDisplayed()
        compose.runOnIdle { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(300)) }
        compose.onNodeWithText("4 of 4").assertIsDisplayed();takeCp()
        compose.runOnIdle { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(2200));val entry=Store.get(compose.activity).entries.single();assertEquals(2,entry.cps.size);assertTrue(entry.cps.all{it.valid}) }
        compose.onNodeWithText("Save and close").assertIsDisplayed()
    }
    @Test fun quittingGuidedAfterItsFirstCpDiscardsEverything() {
        beginGuided();takeCp();compose.onNodeWithText("Recording").assertIsDisplayed()
        reach("Quit session").performClick();compose.onNodeWithText("Quit").performClick()
        compose.runOnIdle { assertTrue(Store.get(compose.activity).entries.isEmpty());assertNull(PracticeService.result.value) }
        compose.onNodeWithText("Guided Buteyko").assertIsDisplayed()
    }

    private fun walkOneHold() {
        compose.onNodeWithText("Freestyle").performClick();reach("Walking exercise").performClick();reach("Begin hold").performClick();reach("Add step").performClick()
        compose.runOnIdle { ShadowSystemClock.advanceBy(Duration.ofSeconds(3)) }
        reach("Release and recover").performClick()
    }
    @Test fun leavingWalkingDoesNotAutosavePartialPractice() {
        walkOneHold();compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() };compose.onNodeWithText("Quit").performClick()
        compose.runOnIdle { assertTrue(Store.get(compose.activity).entries.isEmpty()) }
    }
    @Test fun walkingCanStillBeDeliberatelyCompletedAndSaved() {
        walkOneHold();reach("Finish and save").performClick()
        compose.runOnIdle { val e=Store.get(compose.activity).entries.single();assertEquals("Completed",e.status);assertEquals(1,e.walks.single().steps) }
    }

    @Test fun sittingStartRemainsVisibleWhenPermissionHelpIsShown() {
        compose.onNodeWithText("Sit").performClick();compose.onNodeWithTag("start").assertIsDisplayed();compose.onNodeWithText("Other").assertIsDisplayed()
        screenshot("v4-sit-start.png")
        compose.onNodeWithTag("start").performClick()
        compose.runOnIdle { assertNotNull(Prefs(compose.activity).running);com.wanderwildwood.nikka.sit.Sitting.endEarly(compose.activity);com.wanderwildwood.nikka.sit.Sitting.noteDone(compose.activity) }
    }

    @Test fun topTabsHaveEqualSpacing() {
        val centres=listOf("Sit","Breathe","Buteyko","Track").map{compose.onNodeWithText(it).fetchSemanticsNode().boundsInRoot.center.x}
        val gaps=centres.zipWithNext{a,b->b-a}
        assertTrue(gaps.maxOrNull()!!-gaps.minOrNull()!!<2f)
        val width=compose.onRoot().fetchSemanticsNode().boundsInRoot.width
        assertEquals(width/8f,centres.first(),2f);assertEquals(width*7/8f,centres.last(),2f)
        screenshot("v555-home.png")
    }
    private fun volume(key:Int) {compose.runOnIdle {assertTrue(compose.activity.onKeyDown(key,KeyEvent(KeyEvent.ACTION_DOWN,key)));assertTrue(compose.activity.onKeyUp(key,KeyEvent(KeyEvent.ACTION_UP,key)))}}
    @Test fun volumeStopShowsClickableSymbolsAtTheRockerPositions() {
        beginGuided();compose.runOnIdle {Store.get(compose.activity).settings.put("volumeKeys",true)}
        compose.onNodeWithTag("volume_keep").assertDoesNotExist();volume(KeyEvent.KEYCODE_VOLUME_UP)
        compose.runOnIdle {ShadowSystemClock.advanceBy(Duration.ofSeconds(4))};volume(KeyEvent.KEYCODE_VOLUME_DOWN)
        compose.onNodeWithTag("volume_keep").assertIsDisplayed();compose.onNodeWithTag("volume_discard").assertIsDisplayed()
        val height=compose.onRoot().fetchSemanticsNode().boundsInRoot.height
        assertEquals(ReviewKeyPosition.KEEP,compose.onNodeWithTag("volume_keep").fetchSemanticsNode().boundsInRoot.center.y/height,.02f)
        assertEquals(ReviewKeyPosition.DISCARD,compose.onNodeWithTag("volume_discard").fetchSemanticsNode().boundsInRoot.center.y/height,.02f)
        screenshot("v555-volume-review.png")
        compose.onNodeWithTag("volume_keep").performClick();compose.onNodeWithText("Recording").assertIsDisplayed();compose.onNodeWithTag("volume_keep").assertDoesNotExist()
        compose.runOnIdle {assertTrue(controller!!.get().cps.single().valid)}
    }
    @Test fun volumeDownDiscardsThePauseMeasurement() {
        beginGuided();compose.runOnIdle {Store.get(compose.activity).settings.put("volumeKeys",true)}
        volume(KeyEvent.KEYCODE_VOLUME_UP);compose.runOnIdle {ShadowSystemClock.advanceBy(Duration.ofSeconds(4))};volume(KeyEvent.KEYCODE_VOLUME_UP);volume(KeyEvent.KEYCODE_VOLUME_DOWN)
        compose.onNodeWithText("Recording").assertIsDisplayed();compose.onNodeWithTag("volume_discard").assertDoesNotExist()
        compose.runOnIdle {assertFalse(controller!!.get().cps.single().valid)}
    }
    @Test fun touchStoppedCpDoesNotShowSideSymbols() {beginGuided();compose.onNodeWithText("Start CP").performClick();compose.runOnIdle {ShadowSystemClock.advanceBy(Duration.ofSeconds(4))};compose.onNodeWithText("Stop CP").performClick();compose.onNodeWithTag("volume_keep").assertDoesNotExist();compose.onNodeWithText("Keep measurement").assertIsDisplayed()}
    @Test fun reminderButtonImmediatelyOpensDurationControls() {
        compose.runOnIdle {val s=Store.get(compose.activity);s.settings.put("holdReminderInterval",60);s.save()}
        reach("Breath hold reminder").performClick();compose.onNodeWithTag("duration_plus_15").performClick()
        screenshot("v555-reminder.png")
        compose.onAllNodesWithText("Confirm").onLast().performClick()
        compose.runOnIdle {val intent=shadowOf(compose.activity).nextStartedService;assertEquals(HoldReminderService::class.java.name,intent.component!!.className);assertEquals(75,intent.getIntExtra("interval",0));assertTrue(Store.get(compose.activity).entries.isEmpty())}
    }
    private fun addEmbedded(kind:Kind) {
        reach("Add a step").performClick()
        compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollToIndex)).onLast().performScrollToIndex(kind.ordinal)
        compose.onAllNodesWithText(Phase(kind).title).onLast().performClick()
    }
    @Test fun freestyleEmbedsIndependentlyConfiguredBreathingAndSitting() {
        compose.runOnIdle {val prefs=Prefs(compose.activity);prefs.breath=com.wanderwildwood.nikka.sit.Breath.FOUR_SEVEN_EIGHT;prefs.breathSeconds=300;prefs.sitSeconds=1200;Store.get(compose.activity).saveFreestyle(Protocol("freestyle","Freestyle","",listOf(Phase(Kind.CP)),true))}
        compose.onNodeWithText("Freestyle").performClick();addEmbedded(Kind.BREATHE)
        compose.onNodeWithText("Box").performClick();compose.onNodeWithText("Length").performClick();compose.onNodeWithTag("duration_plus_15").performClick();compose.onAllNodesWithText("Confirm").onLast().performClick();compose.onAllNodesWithText("Confirm").onLast().performClick()
        addEmbedded(Kind.SIT);compose.onNodeWithText("Length").performClick();compose.onNodeWithTag("duration_minus_600").performClick();compose.onAllNodesWithText("Confirm").onLast().performClick()
        compose.onNodeWithText("Interval bell").performClick();compose.onNodeWithTag("duration_plus_15").performClick();compose.onAllNodesWithText("Confirm").onLast().performClick();compose.onAllNodesWithText("Confirm").onLast().performClick()
        compose.runOnIdle {
            val p=Store.get(compose.activity).freestylePlan();assertEquals(listOf(Kind.CP,Kind.BREATHE,Kind.SIT),p.phases.map{it.kind});assertEquals(315,p.phases[1].breathing!!.seconds);assertEquals(com.wanderwildwood.nikka.sit.Breath.BOX,p.phases[1].breathing!!.pattern);assertEquals(600,p.phases[2].sitting!!.seconds);assertEquals(15,p.phases[2].sitting!!.intervalSeconds)
            val prefs=Prefs(compose.activity);assertEquals(com.wanderwildwood.nikka.sit.Breath.FOUR_SEVEN_EIGHT,prefs.breath);assertEquals(300,prefs.breathSeconds);assertEquals(1200,prefs.sitSeconds);assertEquals(0,prefs.intervalSec)
        }
        screenshot("v555-freestyle-mixed.png")
    }
    @Test fun breathingPatternSecondsOfferOneAndFiveSecondButtons() {
        compose.onNodeWithText("Breathe").performClick();compose.onNodeWithText("Other").performClick();compose.onNodeWithText("Hold full").performClick()
        compose.onNodeWithText("+1 sec").assertIsDisplayed();compose.onNodeWithText("−1 sec").assertIsDisplayed();compose.onNodeWithText("+5 sec").performClick();compose.onNodeWithText("−5 sec").assertIsDisplayed()
        compose.onAllNodes(hasSetTextAction()).assertCountEquals(0);screenshot("v555-pattern-seconds.png")
        compose.onAllNodesWithText("Confirm").onLast().performClick();compose.onAllNodesWithText("Confirm").onLast().performClick()
    }

}
