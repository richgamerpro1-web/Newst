package id.newst

import android.content.Context
import android.media.AudioManager
import androidx.test.core.app.ApplicationProvider
import id.newst.ui.components.desktop.HeroVoices
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Jalur suaranya tidak pernah membuat aplikasi berhenti, diminta atau tidak, dan saat dihentikan di tengah. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HeroVoicesTest {
    @Test
    fun prayersPlayOnlyWhenAskedAndNeverCrash() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val audio = context.getSystemService(AudioManager::class.java)
        val failures = mutableListOf<Throwable>()
        val job = SupervisorJob()
        val voices = HeroVoices(context, CoroutineScope(job + CoroutineExceptionHandler { _, e -> synchronized(failures) { failures += e } }))
        voices.pray(9, asked = false)
        voices.snap(asked = false)
        assertEquals("tidak diminta: diam", 0, job.children.count())
        audio.ringerMode = AudioManager.RINGER_MODE_SILENT
        voices.pray(9, asked = true)
        assertEquals("HP senyap: diam", 0, job.children.count())
        audio.ringerMode = AudioManager.RINGER_MODE_NORMAL
        voices.snap(asked = true)
        for (id in 1..14) voices.pray(id, asked = true)
        voices.stop()
        voices.pray(10, asked = true)
        runBlocking { withTimeout(10_000) { job.children.forEach { it.join() } } }
        assertEquals(emptyList<Throwable>(), failures)
    }
}
