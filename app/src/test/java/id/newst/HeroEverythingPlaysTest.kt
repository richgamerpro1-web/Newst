package id.newst

import id.newst.ui.components.HeroCue
import id.newst.ui.components.HeroStageMath
import id.newst.ui.components.desktop.ActKind
import id.newst.ui.components.desktop.HeroAct
import id.newst.ui.components.desktop.HeroActData
import id.newst.ui.components.desktop.HeroGame
import id.newst.ui.components.desktop.HeroMoveData
import id.newst.ui.components.desktop.HeroReplies
import id.newst.ui.components.desktop.Move
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/** Tidak ada animasi yang hanya tersimpan: semua yang ada di repo benar-benar dimainkan selama aplikasinya dipakai. */
class HeroEverythingPlaysTest : HeroWorldTestBase() {
    @Test
    fun everyActAndEveryMoveIsPlayedWhileTheAppIsUsed() {
        val seen = HashSet<HeroAct>()
        val moves = HashSet<Pair<Int, Move>>()
        for (seed in 1..3) {
            val world = world(seed = seed, heroOfDay = seed * 4)
            val replies = HeroReplies(world, seed)
            fun play(ms: Int) = world.run(ms) {
                replies.step()
                for (i in world.roster) {
                    val b = world.bodies[i]
                    b.act?.let(seen::add)
                    if (b.act == null) moves += world.heroes[i] to b.move
                }
            }
            // Ditinggal sendirian beberapa menit, lalu dipakai: tombol, ketukan, usapan, dan semua permainan.
            play(360_000)
            for (cue in HeroCue.entries) { replies.cue(cue); play(4_000) }
            for (i in world.roster) for (tap in HeroStageMath.TapMove.entries) { world.tapped(i, tap); play(7_000) }
            // Yang terbang baru kegelian sampai terduduk bila sedang berpijak; di udara ia hanya menggeliat.
            for (i in world.roster) {
                repeat(12) { if (world.bodies[i].aloft) { world.joinOnFoot(i, w / 2); play(2_500) } }
                world.tickle(i)
                play(2_500)
            }
            for (game in HeroGame.entries) { world.play.start(game); play(42_000) }
            // Bolanya dilempar ke segala arah, supaya semua hero kebagian.
            repeat(6) {
                world.play.start(HeroGame.BALL)
                repeat(10) { n ->
                    if (world.play.grab(world.play.ballX, world.play.ballY)) {
                        world.play.drag(w * (0.15f + 0.08f * n), world.floor.top - dp(60f))
                        world.play.release(0f, 0f)
                    }
                    play(3_500)
                }
            }
            world.assemble(); play(12_000)
        }
        val missing = HeroStageMath.HERO_IDS.flatMap { id -> HeroActData.of(id).values.filter { it.kind != ActKind.SWIPE && it !in seen }.map { "$id ${it.kind}" } }
        assertEquals("aksi yang tidak pernah dimainkan", emptyList<String>(), missing)
        val still = HeroStageMath.HERO_IDS.flatMap { id -> Move.entries.filter { it in HeroMoveData.of(id) && (id to it) !in moves }.map { "$id $it" } }
        assertEquals("gerak yang tidak pernah dimainkan", emptyList<String>(), still)
    }

    /** Setiap lembar aksi di assets punya pemakainya di kode, dan sebaliknya. */
    @Test
    fun everyActSheetInTheAssetsBelongsToAnAct() {
        val files = File("src/main/assets/atlas/aksi").list().orEmpty().filter { it.endsWith(".png") }.map { it.removeSuffix(".png") }.sorted()
        val code = File("src/main/java").walk().filter { it.extension == "kt" }.joinToString("\n") { it.readText() }
        assertEquals("lembar tanpa pemakai", emptyList<String>(), files.filter { "aksi/$it" !in code && "\"$it\"" !in code })
    }
}
