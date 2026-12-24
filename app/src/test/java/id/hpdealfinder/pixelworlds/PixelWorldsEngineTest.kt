package id.hpdealfinder.pixelworlds

import androidx.compose.ui.geometry.Offset
import id.hpdealfinder.pixelworlds.content.vfx.Effects
import id.hpdealfinder.pixelworlds.content.worlds.Worlds
import id.hpdealfinder.pixelworlds.core.animation.CharacterController
import id.hpdealfinder.pixelworlds.core.animation.FrameResolver
import id.hpdealfinder.pixelworlds.core.interaction.Gesture
import id.hpdealfinder.pixelworlds.core.interaction.GestureArbiter
import id.hpdealfinder.pixelworlds.core.interaction.InteractionRouter
import id.hpdealfinder.pixelworlds.core.model.AnchorType
import id.hpdealfinder.pixelworlds.core.model.AnimationState
import id.hpdealfinder.pixelworlds.core.model.CharacterDefinition
import id.hpdealfinder.pixelworlds.core.model.IdentityStatus
import id.hpdealfinder.pixelworlds.core.performance.FeedPlaybackCoordinator
import id.hpdealfinder.pixelworlds.core.performance.PerformanceGovernor
import id.hpdealfinder.pixelworlds.core.performance.QualityMode
import id.hpdealfinder.pixelworlds.core.renderer.PixelCanvasRenderer
import id.hpdealfinder.pixelworlds.core.vfx.ParticlePool
import id.hpdealfinder.pixelworlds.core.vfx.ParticleSystem
import id.hpdealfinder.pixelworlds.core.vfx.SeededRandom
import id.hpdealfinder.pixelworlds.core.vfx.kit.ArmoryPaths
import id.hpdealfinder.pixelworlds.core.vfx.kit.CrowdModule
import id.hpdealfinder.pixelworlds.core.vfx.timing.Beat
import id.hpdealfinder.pixelworlds.core.vfx.timing.BeatKind
import id.hpdealfinder.pixelworlds.core.vfx.timing.PxfxTiming
import id.hpdealfinder.pixelworlds.core.world.WorldSceneState
import id.hpdealfinder.pixelworlds.data.character.Characters
import id.hpdealfinder.pixelworlds.data.export.AsepriteSheet
import id.hpdealfinder.pixelworlds.feature.challenge.ChallengeEngine
import id.hpdealfinder.ui.components.HeroStageMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PixelWorldsEngineTest {

    @Test
    fun everyHeroHasItsOwnPicturesForEveryState() {
        assertEquals(HeroStageMath.HERO_IDS.map { "character_%02d".format(it) }, Characters.all.map { it.id })
        for (hero in Characters.all) {
            val name = hero.provisionalName
            assertEquals(IdentityStatus.CONFIRMED, hero.identityStatus)
            assertTrue(name, hero.animations.keys.containsAll(CharacterDefinition.CoreStates))
            val idle = hero.animations.getValue(AnimationState.IDLE).frames.first()
            for ((state, anim) in hero.animations) {
                for (f in anim.frames) {
                    val act = f.sheet.act
                    val cells = if (act != null) act.cells.toSet() else (0 until f.sheet.moves.cells).toSet()
                    assertTrue("$name $state sel ${f.cell}", f.cell in cells)
                }
                assertTrue("$name $state", anim.frameDurationsMs.all { it > 0 } && anim.events.all { it.frameIndex in anim.frames.indices })
                if (!state.isAction) continue
                // Aksi berawal dan berakhir di pose diam: di gambar pertamanya sendiri, atau di gambar pertama turun dari udara.
                val vfx = anim.events.single { it.kind == "HIT" }.payload.getValue("vfx")
                assertNotNull("$name $state $vfx", Effects.byId(vfx))
                assertEquals("$name $state tidak menggeser titik pijaknya", 0, anim.enter + anim.travel.sum())
            }
            assertTrue(name, idle.sheet.act == null)
        }
    }

    /** Jalannya sungguhan: hero sampai di tempat yang disentuh, dan badannya hanya maju bersama langkahnya. */
    @Test
    fun heroesReallyWalkOrFlyToTheTouchedSpot() {
        for (hero in Characters.all) for (goal in listOf(60, 262)) {
            val name = "${hero.provisionalName} ke $goal"
            val scene = WorldSceneState(Worlds.forCharacter(hero.id), CharacterController(hero)) { PerformanceGovernor().profile.value }
            var now = 1_000L
            scene.tick(now, 16)
            scene.moveCharacter(goal)
            val cells = mutableSetOf<Int>()
            var arrived = 0L
            var last = scene.characterX
            while (now < 14_000L && arrived == 0L) {
                now += 16L
                scene.tick(now, 16)
                val shot = scene.controller.snapshot.value
                val step = kotlin.math.abs(scene.characterX - last)
                last = scene.characterX
                if (shot.state != AnimationState.IDLE) cells += shot.frame.cell
                if (hero.anchorType == AnchorType.GROUND && shot.state == AnimationState.IDLE) assertEquals("$name: diam tapi bergeser", 0, step)
                assertTrue("$name: meloncat $step px", step <= 14)
                if (shot.state == AnimationState.IDLE && kotlin.math.abs(scene.characterX - goal) <= 26) arrived = now
            }
            assertTrue("$name berhenti di ${scene.characterX}", arrived > 0L)
            assertEquals("$name menghadap", goal < 160, scene.facingLeft)
            assertTrue("$name memakai ${cells.size} gambar", cells.size >= 12)
        }
    }

    /** Disuruh beraksi saat sedang berjalan: ia berhenti dulu dengan benar, lalu beraksi di tempatnya berdiri. */
    @Test
    fun anActionWhileWalkingWaitsForTheFeet() {
        for (hero in Characters.all) {
            val name = hero.provisionalName
            val scene = WorldSceneState(Worlds.forCharacter(hero.id), CharacterController(hero)) { PerformanceGovernor().profile.value }
            var now = 1_000L
            scene.tick(now, 16)
            scene.moveCharacter(290)
            while (now < 2_100L) { now += 16L; scene.tick(now, 16) }
            assertEquals(name, AnimationState.MOVEMENT, scene.controller.snapshot.value.state)
            scene.requestState(AnimationState.SPECIAL, now)
            val asked = now
            while (scene.controller.snapshot.value.state != AnimationState.SPECIAL && now < asked + 3_000L) { now += 16L; scene.tick(now, 16) }
            assertTrue("$name menjawab dalam ${now - asked} ms", now - asked < 1_600L)
            assertEquals("$name mulai dari gambar pertama", 0, scene.controller.snapshot.value.frameIndex)
        }
    }

    @Test
    fun allWorldsSatisfyParallaxAndInteractionInvariants() {
        assertEquals(Characters.all.size, Worlds.all.size)
        Worlds.all.forEach { world ->
            assertTrue(world.parallaxLayers.size >= 3)
            assertTrue(world.interactiveObjects.any { it.attackable })
            assertTrue(world.interactiveObjects.any { it.hidden })
            assertNotNull(Effects.byId(world.ultimateAftermathVfxId))
        }
    }

    @Test
    fun seededRandomIsDeterministicAndIndependentBetweenSeeds() {
        val a = SeededRandom(1234L)
        val b = SeededRandom(1234L)
        val c = SeededRandom(9876L)
        val seqA = List(16) { a.nextLong() }
        val seqB = List(16) { b.nextLong() }
        val seqC = List(16) { c.nextLong() }
        assertEquals(seqA, seqB)
        assertTrue(seqA != seqC)
    }

    @Test
    fun frameResolverAndCharacterControllerTransitionCleanly() {
        val hero = Characters.byId("character_01")
        val fired = mutableListOf<String>()
        val controller = CharacterController(hero) { _, ev -> fired += ev.kind }
        controller.requestState(AnimationState.ATTACK, 0L)
        val anim = hero.animations.getValue(AnimationState.ATTACK)
        for (ms in 0L..anim.totalDurationMs.toLong() step 40L) {
            controller.tick(ms)
        }
        assertTrue("CHARGE" in fired)
        assertTrue("HIT" in fired)
        val resolved = FrameResolver.resolve(anim, anim.totalDurationMs + 50L)
        assertTrue(resolved.finished)
    }

    @Test
    fun pxfxTimingFreezesAndFlashesOnImpactBeat() {
        val timing = PxfxTiming(listOf(Beat(tSeconds = 0.5f, kind = BeatKind.HIT, power = 1f)))
        val farBefore = timing.sample(0.1f)
        assertEquals(1f, farBefore.timeScale, 0.01f)
        val atHit = timing.sample(0.51f)
        assertTrue(atHit.timeScale < 0.1f)
        assertTrue(atHit.flash > 0.4f)
        val after = timing.sample(1.2f)
        assertEquals(0f, after.flash, 0.01f)
    }

    @Test
    fun crowdModuleBuildsWavesAndCountsKillsCorrectly() {
        val units = CrowdModule.build(
            count = 120,
            formation = CrowdModule.Formation.RING,
            wave = CrowdModule.Wave(0f, 0f, startMs = 100L, speedPxPerSecond = 110f),
            reaction = CrowdModule.Reaction.LAUNCHED,
            seed = 42L
        )
        assertEquals(120, units.size)
        assertEquals(0, CrowdModule.killedAt(units, 50L))
        assertEquals(120, CrowdModule.killedAt(units, 2_000L))
    }

    @Test
    fun armoryPathsHoldAcrossTwoFramesAndBreakUp() {
        val path = ArmoryPaths.Line(ArmoryPaths.Point(10f, 20f), ArmoryPaths.Point(120f, 40f))
        val f0 = ArmoryPaths.stroke(path, 20, frameIndex = 0, seed = 9L, breakup = 0f)
        val f1 = ArmoryPaths.stroke(path, 20, frameIndex = 1, seed = 9L, breakup = 0f)
        assertEquals(f0, f1)
        val broken = ArmoryPaths.stroke(path, 40, frameIndex = 2, seed = 9L, breakup = 0.8f)
        assertTrue(broken.any { !it.visible })
    }

    @Test
    fun interactionRouterAndGestureArbiterRouteTopObjectAndGestures() {
        val world = Worlds.forCharacter("character_01")
        val router = InteractionRouter(world.interactiveObjects)
        val vp = PixelCanvasRenderer.viewportFor(1280f, 720f)
        val obj = world.interactiveObjects.first()
        val screenTap = Offset(
            vp.originX + (obj.x + 4) * vp.scale,
            vp.originY + (obj.y + 4) * vp.scale
        )
        val routed = router.route(Gesture.Tap(screenTap)) { p ->
            PixelCanvasRenderer.toLogical(p, vp)
        }
        assertEquals(obj.id, routed.hitObject?.id)

        val arbiter = GestureArbiter()
        assertTrue(arbiter.classify(Offset.Zero, Offset(1f, 1f), 0L, 60L) is Gesture.Tap)
        assertTrue(arbiter.classify(Offset.Zero, Offset(1f, 1f), 70L, 120L) is Gesture.DoubleTap)
        assertTrue(arbiter.classify(Offset(50f, 50f), Offset(51f, 51f), 0L, 600L) is Gesture.LongPress)
        assertTrue(arbiter.classify(Offset(0f, 0f), Offset(300f, 0f), 0L, 100L) is Gesture.SwipeHorizontal)
    }

    @Test
    fun feedPlaybackCoordinatorAndGovernorEnforceBudgets() {
        val governor = PerformanceGovernor(QualityMode.LOW)
        val coordinator = FeedPlaybackCoordinator(governor)
        assertEquals(FeedPlaybackCoordinator.PlaybackLevel.FULL, coordinator.classify(3, 3, 1..5))
        assertEquals(FeedPlaybackCoordinator.PlaybackLevel.LOW_FPS, coordinator.classify(2, 3, 1..5))
        assertEquals(FeedPlaybackCoordinator.PlaybackLevel.POSTER, coordinator.classify(1, 3, 1..5))
        assertEquals(FeedPlaybackCoordinator.PlaybackLevel.POSTER, coordinator.classify(0, 3, 1..5))

        repeat(120) { governor.reportFrameTime(3L) }
        assertEquals(QualityMode.MEDIUM, governor.profile.value.mode)
    }

    @Test
    fun asepriteSheetParsesMetadataAndWorldSceneResets() {
        val json = """
            {
              "frames": {
                "f0": { "frame": {"x": 0, "y": 0, "w": 32, "h": 32}, "duration": 80 },
                "f1": { "frame": {"x": 32, "y": 0, "w": 32, "h": 32}, "duration": 90 }
              },
              "meta": {
                "image": "spark.png",
                "jeff_fx": { "fps": 12, "loop": true, "frameW": 32, "frameH": 32, "pivot": [16, 28] }
              }
            }
        """.trimIndent()
        val parsed = AsepriteSheet.parse(json)
        assertEquals(2, parsed.frames.size)
        assertEquals(16, parsed.pivot.x)
        assertEquals(28, parsed.pivot.y)

        val hero = Characters.byId("character_01")
        val world = Worlds.forCharacter("character_01")
        val scene = WorldSceneState(world, CharacterController(hero)) { PerformanceGovernor().profile.value }
        scene.moveCharacter(250)
        scene.requestState(AnimationState.ULTIMATE, 100L)
        scene.tick(200L, 100)
        scene.reset()
        assertEquals(160, scene.characterX)
        assertEquals(0, scene.cameraShakeX)
        assertEquals(0, scene.particles.pool.active)
    }

    @Test
    fun challengeEngineScoresAndResets() {
        val engine = ChallengeEngine("repulsor_panels", "Test", targetHits = 3)
        val p = engine.targetLogicalPosition(500L)
        assertTrue(engine.submit(p, 500L))
        assertFalse(engine.submit(Offset(0f, 0f), 500L))
        assertEquals(1, engine.score)
        assertEquals(2, engine.attempts)
        engine.reset()
        assertEquals(0, engine.score)
        assertEquals(0, engine.attempts)
        assertFalse(engine.isComplete)
    }

    @Test
    fun particleSystemRespectsPoolCap() {
        val ps = ParticleSystem(ParticlePool(32))
        val fx = Effects.all.first()
        ps.spawn(fx, 100f, 100f, "HIGH")
        assertTrue(ps.pool.active in 1..32)
        ps.clear()
        assertEquals(0, ps.pool.active)
    }
}
