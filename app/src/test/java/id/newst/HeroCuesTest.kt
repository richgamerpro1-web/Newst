package id.newst

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import id.newst.ui.components.FeedSignals
import id.newst.ui.components.HeroCue
import id.newst.ui.components.HeroCues
import id.newst.ui.components.HeroSpot
import id.newst.ui.components.HeroStageController
import id.newst.ui.components.HeroStageEvent
import id.newst.ui.components.press
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Tombol dan perubahan di feed menjadi kejadian untuk hero, masing-masing sekali, dan tidak pernah saat aplikasi baru dibuka. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HeroCuesTest {
    @get:Rule
    val compose = createComposeRule()

    private val stage = HeroStageController()
    private val heard = mutableListOf<HeroStageEvent>()
    private val job = Job()
    private var readyAt by mutableLongStateOf(Long.MAX_VALUE)

    private fun signals(
        tab: String = "ALL", category: String = "FOR_YOU", sort: String = "NEWEST", place: String = "jakarta", filters: Boolean = false, hidden: Any? = null,
        reading: Boolean = false, end: Boolean = false, music: Boolean = false, playing: Boolean = false, song: String? = null,
    ) = FeedSignals(tab, category, sort, place, filters, hidden, reading, { end }, music, playing, song)

    private var now by mutableStateOf(signals())

    @Before fun listen() {
        CoroutineScope(Dispatchers.Unconfined + job).launch { stage.events.collect { heard += it } }
        compose.setContent { HeroCues(stage, readyAt, now) }
        compose.waitForIdle()
    }

    @After fun stop() = job.cancel()

    private fun change(next: FeedSignals): List<HeroCue> {
        heard.clear()
        compose.runOnIdle { now = next }
        compose.waitForIdle()
        return heard.map { (it as HeroStageEvent.Cue).cue }
    }

    @Test
    fun eachChangeIsReportedOnce() {
        assertEquals("isi database yang baru termuat bukan tombol", emptyList<HeroCue>(), change(signals(sort = "HOT", place = "bandung")))
        compose.runOnIdle { readyAt = -1L; now = signals() }
        compose.waitForIdle()

        assertEquals(listOf(HeroCue.CATEGORY), change(signals(category = "MALL")))
        assertEquals("sama saja: diam", emptyList<HeroCue>(), change(signals(category = "MALL")))
        assertEquals("ganti tab ditanggapi penjaga tabnya", emptyList<HeroCue>(), change(signals(tab = "MAKAN")))
        assertEquals(emptyList<HeroCue>(), change(signals()))
        assertEquals(listOf(HeroCue.SORT), change(signals(sort = "HOT")))
        assertEquals(listOf(HeroCue.SORT, HeroCue.PLACE), change(signals(place = "bandung")))
        assertEquals("filter dibuka", listOf(HeroCue.FILTER), change(signals(place = "bandung", filters = true)))
        assertEquals("ditutup lagi: diam", emptyList<HeroCue>(), change(signals(place = "bandung")))
        assertEquals(listOf(HeroCue.HIDDEN), change(signals(place = "bandung", hidden = "kartu 1")))
        assertEquals(emptyList<HeroCue>(), change(signals(place = "bandung")))
        assertEquals("membuka artikel", emptyList<HeroCue>(), change(signals(place = "bandung", reading = true)))
        assertEquals("kembali dari artikel", listOf(HeroCue.CAME_BACK), change(signals(place = "bandung")))
        change(signals(place = "bandung", end = true))
        compose.waitUntil("sampai ujung", 5_000) { heard == listOf(HeroStageEvent.Cue(HeroCue.FEED_END)) }
    }

    @Test
    fun musicButtonsAreHeardButNotTheReconnectedSession() {
        compose.runOnIdle { readyAt = -1L }
        compose.waitForIdle()
        assertEquals("sesi lama tersambung lagi", emptyList<HeroCue>(), change(signals(music = true, song = "a")))
        assertEquals(listOf(HeroCue.PLAY), change(signals(music = true, playing = true, song = "a")))
        assertEquals(listOf(HeroCue.NEXT_SONG), change(signals(music = true, playing = true, song = "b")))
        assertEquals(listOf(HeroCue.PAUSE), change(signals(music = true, song = "b")))
        assertEquals("pemutar ditutup", emptyList<HeroCue>(), change(signals()))
    }

    @Test
    fun aPressedButtonKnocksFirstAndIsThenAnswered() {
        heard.clear()
        stage.press(HeroSpot.ADD, HeroCue.ADD)
        assertEquals(listOf(HeroStageEvent.Press(HeroSpot.ADD), HeroStageEvent.Cue(HeroCue.ADD)), heard)
    }
}
