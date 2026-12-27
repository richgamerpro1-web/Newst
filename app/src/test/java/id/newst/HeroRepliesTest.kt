package id.newst

import id.newst.pixelengine.engine.AnimType
import id.newst.ui.components.HeroCue
import id.newst.ui.components.HeroStageMath
import id.newst.ui.components.desktop.ActKind
import id.newst.ui.components.desktop.ActOrder
import id.newst.ui.components.desktop.BodyPhase
import id.newst.ui.components.desktop.DesktopHeroWorld
import id.newst.ui.components.desktop.DesktopMode
import id.newst.ui.components.desktop.HeroActData
import id.newst.ui.components.desktop.HeroGame
import id.newst.ui.components.desktop.HeroReplies
import id.newst.ui.components.desktop.StageFx
import id.newst.ui.discover.PixelFxId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Hero menanggapi tombol dan kejadian di feed: siapa, kalimatnya, dan kapan ia tidak boleh menyela. */
class HeroRepliesTest : HeroWorldTestBase() {
    private val effects = mutableListOf<Pair<Int, String>>()

    private fun HeroReplies.watched() = also { it.onFx = { i, id -> effects += i to id } }

    /** Dunia dan tanggapannya maju bersama, seperti di panggung. */
    private fun DesktopHeroWorld.with(replies: HeroReplies, ms: Int, done: () -> Boolean = { false }): Boolean {
        var t = 0
        while (t < ms) {
            tick(33f)
            replies.step()
            t += 33
            if (done()) return true
        }
        return false
    }

    private fun scene(crowd: Int = everyone, seed: Int = 7): Pair<DesktopHeroWorld, HeroReplies> {
        val world = world(crowd, seed)
        val replies = HeroReplies(world, seed).watched()
        world.with(replies, 1_000)
        return world to replies
    }

    @Test
    fun everyEventHasAHeroWhoCanDoItAndAShortLine() {
        assertEquals(HeroCue.entries.toSet(), HeroReplies.LINES.keys)
        assertEquals(HeroCue.entries.toSet(), HeroReplies.ANYONE.keys)
        assertEquals("semua hero bisa mengobrol", HeroStageMath.HERO_IDS.toSet(), HeroReplies.CHATS.keys)
        for ((cue, replies) in HeroReplies.LINES) {
            assertTrue("$cue bergantian", replies.size >= 2 && replies.map { it.heroId }.toSet().size == replies.size)
            for (r in replies) assertTrue("hero ${r.heroId} punya ${r.kind} untuk $cue", r.kind in HeroActData.of(r.heroId))
        }
        val spoken = HeroReplies.LINES.values.flatten().map { it.line } + HeroReplies.ANYONE.values + HeroReplies.CHATS.values.flatten() +
            HeroReplies.THROWN + HeroReplies.TICKLED + listOf("MALL", "PROMO", "MAKAN", "GRATISAN", "AI", "SAVED", "ALL").map(HeroReplies::tabLine)
        for (line in spoken) assertTrue("\"$line\" muat dalam dua baris", line.length in 4..34)
        assertEquals("semua hero menanggapi sesuatu", HeroStageMath.HERO_IDS.toSet(), HeroReplies.LINES.values.flatten().map { it.heroId }.toSet())
    }

    @Test
    fun aButtonMakesOneHeroActAndSpeak() {
        for (cue in HeroCue.entries) for (turn in 0..1) {
            effects.clear()
            val (world, replies) = scene(seed = 11 + turn)
            world.quiet = true // tanpa obrolan, supaya yang terdengar pasti jawabannya
            repeat(turn) { replies.cue(cue); world.with(replies, if (cue == HeroCue.CAME_BACK) 28_000 else 9_000) }
            effects.clear()
            assertTrue("diam dulu", world.with(replies, 6_000) { world.speaker < 0 })
            val at = world.nowMs
            replies.cue(cue)
            val lines = HeroReplies.LINES.getValue(cue).associate { it.line to it }
            assertTrue("$cue dijawab", world.with(replies, 5_000) { world.speaker >= 0 })
            assertTrue("$cue terasa langsung: ${world.nowMs - at} ms", world.nowMs - at <= 3_000f)
            val said = lines[world.saying]
            if (said == null) {
                assertEquals("semuanya sibuk: siapa pun yang bebas", HeroReplies.ANYONE[cue], world.saying)
                continue
            }
            assertEquals("yang bicara hero itu sendiri", said.heroId, world.heroes[world.speaker])
            assertTrue("sambil beraksi", world.bodies[world.speaker].act != null)
            assertEquals("$cue efeknya", listOfNotNull(said.fx?.let { world.speaker to it }), effects)
            if (said.fx != null) world.bodies[world.speaker].let { b ->
                assertTrue("$cue: efeknya ke sisi yang lega", if (b.facingLeft) b.x >= w * 0.35f else b.x <= w * 0.65f)
            }
            val from = world.nowMs
            assertTrue("lalu diam", world.with(replies, 6_000) { world.speaker < 0 })
            assertTrue("sempat dibaca (${world.nowMs - from} ms)", world.nowMs - from >= 1_500f)
        }
    }

    @Test
    fun theyAnswerInTurnsAndSomeoneElseStepsInForAHeroWhoIsAway() {
        val (world, replies) = scene()
        val heard = List(4) {
            replies.cue(HeroCue.CATEGORY)
            assertTrue(world.with(replies, 5_000) { world.speaker >= 0 })
            world.saying.also { world.with(replies, 9_000) }
        }
        assertEquals("bergantian: $heard", 4, heard.toSet().size)

        val (few, alone) = scene(crowd = 1)
        for (cue in HeroCue.entries) {
            alone.cue(cue)
            assertTrue("$cue walau hanya ada satu hero", few.with(alone, 9_500) { few.speaker >= 0 })
            few.with(alone, 9_000)
        }
    }

    @Test
    fun nobodyInterruptsAGameOrAMourningAndRestMeansRest() {
        val (world, replies) = scene()
        world.play.start(HeroGame.STARS)
        replies.cue(HeroCue.SEARCH)
        world.with(replies, 3_000)
        assertNotEquals("permainan jalan terus", null, world.play.game)
        assertEquals(-1, world.speaker)

        val (calm, still) = scene()
        calm.mode = DesktopMode.REST
        still.cue(HeroCue.SEARCH)
        calm.with(still, 120_000) { calm.speaker >= 0 }.let { assertTrue("diam", !it) }
    }

    /** Adegan yang diminta pengguna tidak disela; jurus yang pendek tidak menahan jawaban hero lain. */
    @Test
    fun aReplyWaitsForASceneTheUserAskedForButNotForASkill() {
        val shows = listOf(Triple(HeroStageMath.ID_THOR, ActKind.ARMS, true), Triple(HeroStageMath.ID_HULK, ActKind.SKILL, false))
        for ((id, kind, waits) in shows) {
            val star = idx(id)
            val (world, replies) = scene()
            world.mode = DesktopMode.REST
            world.perform(star, ActOrder(AnimType.SPECIAL, asked = true, kind = kind))
            assertTrue("$kind dimulai", world.with(replies, 12_000) { world.kind(star) == kind })
            world.mode = DesktopMode.AUTO
            // Tinggal sedikit lagi selesai, supaya jawabannya masih sempat.
            if (waits) world.with(replies, 40_000) { world.bodies[star].let { it.act == null || it.actFrame > it.act!!.size - 60 } }
            replies.cue(HeroCue.SYNC_FAILED)
            assertTrue("$kind dijawab", world.with(replies, 12_000) { world.speaker >= 0 })
            assertEquals("$kind masih berjalan", !waits, world.kind(star) == kind)
        }
    }

    @Test
    fun aHeroSentToAnIconSpeaksWhenHeGetsThere() {
        val (world, replies) = scene()
        val cap = idx(HeroStageMath.ID_CAPTAIN_AMERICA)
        world.stand(cap, dp(40f))
        world.sendTo(cap, dp(320f), AnimType.SPECIAL)
        replies.expect(HeroStageMath.ID_CAPTAIN_AMERICA, "Sampai!", PixelFxId.SHIELD)
        assertTrue(world.with(replies, 9_000) { world.speaker == cap })
        assertTrue("sudah di dekat ikonnya: ${world.bodies[cap].x}", world.bodies[cap].x > dp(230f))
        assertEquals(listOf(cap to PixelFxId.SHIELD), effects)
    }

    @Test
    fun aPressedButtonThrowsUpTheHeroStandingOnIt() {
        val (world, replies) = scene()
        world.mode = DesktopMode.AUTO
        val hawk = idx(HeroStageMath.ID_HAWKEYE)
        val far = idx(HeroStageMath.ID_BLACK_WIDOW)
        world.stand(far, dp(60f))
        val b = world.bodies[hawk]
        world.stand(hawk, dp(317f))
        b.ledge = "add"
        b.y = add.top
        replies.knock("add", dp(317f), dp(54f))
        assertEquals(BodyPhase.HOP, b.phase)
        var top = b.y
        assertTrue(world.with(replies, 2_000) { top = minOf(top, b.y); b.phase == BodyPhase.STAND })
        assertTrue("terpental ${(add.top - top) / u} px", (add.top - top) / u in 6f..16f)
        assertEquals("mendarat lagi di tombolnya", "add", b.ledge)
        assertEquals("yang jauh tidak ikut", BodyPhase.STAND, world.bodies[far].phase)
    }

    @Test
    fun theyChatNowAndThenButNotAtNight() {
        val (world, replies) = scene()
        val heard = mutableSetOf<String>()
        world.with(replies, 400_000) { if (world.speaker >= 0) heard += world.saying; false }
        val chats = HeroReplies.CHATS.values.flatten().toSet()
        assertTrue("beberapa obrolan dalam enam menit: $heard", heard.count { it in chats } in 3..12)

        val (night, quiet) = scene()
        night.quiet = true
        val said = night.with(quiet, 120_000) { night.saying in chats }
        assertTrue("malam: tidak mengobrol", !said)
    }

    /** Semua efek di assets benar-benar dipakai: di layar lain, atau di samping hero yang menyebutnya. */
    @Test
    fun everyEffectInTheAssetsIsPlayedSomewhere() {
        val files = File("src/main/assets/hero/fx").list().orEmpty().filter { it.endsWith(".png") }.map { it.removeSuffix(".png") }.toSet()
        val byReply = HeroReplies.LINES.values.flatten().mapNotNull { it.fx }.toSet()
        val onStage = byReply + PixelFxId.SHIELD + PixelFxId.LIGHTNING
        assertEquals("tiap efek panggung punya tempat", onStage, StageFx.PLACES.keys)
        val elsewhere = setOf(PixelFxId.GEM, PixelFxId.CONFETTI, PixelFxId.HOLOGRAM, PixelFxId.CAMPFIRE)
        assertEquals(files, onStage + elsewhere)
        val code = File("src/main/java").walk().filter { it.extension == "kt" && it.name != "PixelFx.kt" }.joinToString("\n") { it.readText() }
        for (name in listOf("GEM", "CONFETTI", "HOLOGRAM", "CAMPFIRE", "SHIELD", "LIGHTNING")) assertTrue("$name diputar", "PixelFxId.$name" in code)
    }
}
