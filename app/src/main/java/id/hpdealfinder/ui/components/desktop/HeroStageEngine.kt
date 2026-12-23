package id.hpdealfinder.ui.components.desktop

import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import id.hpdealfinder.pixelengine.data.AtlasLayout
import id.hpdealfinder.pixelengine.data.CharacterCatalog
import id.hpdealfinder.pixelengine.engine.AnimType
import id.hpdealfinder.pixelengine.engine.CharacterAnimState
import id.hpdealfinder.pixelengine.engine.SpriteAnimation
import id.hpdealfinder.pixelworlds.content.vfx.Effects
import id.hpdealfinder.pixelworlds.core.vfx.ParticlePool
import id.hpdealfinder.pixelworlds.core.vfx.ParticleSystem
import id.hpdealfinder.ui.components.HeroSpot
import id.hpdealfinder.ui.components.HeroStageController
import id.hpdealfinder.ui.components.HeroStageMath
import id.hpdealfinder.ui.components.HeroStageTouchHandler
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Potongan gambar satu hero pada satu tick dan letaknya di layar. */
internal class HeroPose {
    /** Strip atau sheet aksi yang dipakai; keduanya null = atlas hero. */
    var strip: HeroStrip? = null
    var sheet: SpriteAnimation? = null
    var col = 0
    var row = 0

    /** Pojok kiri atas sel 80x80 di layar (px). */
    var x = 0
    var y = 0
    var flip = false

    /** Putaran 90 derajat (0..3) di sekitar pusat badan. */
    var turn = 0

    /** Digambar di kanvas langit (di luar jalur bawah). */
    var inSky = false

    /** Ukuran frame dan letaknya terhadap sel 80x80 (px sprite). Titik pijak sheet aksi jatuh tepat di titik pijak sel. */
    val width: Int get() = strip?.frameWidth ?: sheet?.frameWidth ?: AtlasLayout.CELL
    val height: Int get() = strip?.frameHeight ?: sheet?.frameHeight ?: AtlasLayout.CELL
    val dx: Int get() = strip?.dx ?: sheet?.let { AtlasLayout.CELL / 2 - it.pivotX } ?: 0
    val dy: Int get() = strip?.dy ?: sheet?.let { HeroStageEngine.FOOT_Y - it.pivotY } ?: 0

    fun signature(): Int {
        var h = strip?.res ?: sheet?.atlasKey.hashCode()
        h = h * 31 + col
        h = h * 31 + row
        h = h * 31 + x
        h = h * 31 + y
        h = h * 31 + turn * 2 + (if (flip) 1 else 0)
        return h
    }
}

/** Balon ucapan hero. [x], [y] = pusat badannya di panggung (px layar). */
internal data class HeroSpeech(val x: Int, val y: Int)

/**
 * Isi panggung di luar Compose: dunia hero, percikan efek, dan pose yang digambar. Compose hanya diberi tahu lewat
 * [laneTick] dan [skyTick], dan hanya bila ada piksel yang berubah, jadi tidak ada rekomposisi selama hero bergerak.
 *
 * Jalur bawah ([band]) dan langit digambar di dua kanvas terpisah: selama semua hero ada di jalur bawah, bagian layar
 * lainnya tidak digambar ulang.
 */
internal class HeroStageEngine(
    private val controller: HeroStageController,
    val heroOfDay: Int,
    seed: Int,
) : HeroStageTouchHandler {
    val states: List<CharacterAnimState> = CharacterCatalog.characters.map { CharacterAnimState(it) }
    val particles = ParticleSystem(ParticlePool(128))
    val world = DesktopHeroWorld(states, heroOfDay, seed, onAct = ::sparkle, onLand = ::dust)
    val poses: List<HeroPose> = states.map { HeroPose() }

    var order: List<Int> = emptyList()
        private set
    var laneTick by mutableIntStateOf(0)
        private set
    var skyTick by mutableIntStateOf(0)
        private set
    var band by mutableStateOf(IntRect.Zero)
        private set

    /** Hero yang sedang bicara; null bila tidak ada. Hanya berubah saat balonnya muncul, pindah, atau hilang. */
    var speech by mutableStateOf<HeroSpeech?>(null)
        private set

    /** Posisi panggung di layar dan ukurannya; diisi saat layout. */
    var root = Offset.Zero
    var size = IntSize.Zero
    var density = 1f
    var hasBottomBar = true

    /** Jari yang sedang memegang hero, untuk bidikan Black Widow. */
    var finger: Offset? = null
        private set
    var onPickedUp: () -> Unit = {}
    var menuOpen = false
    var onCloseMenu: () -> Unit = {}

    private var laneHash = 0
    private var skyHash = 0
    private val comboCount = IntArray(states.size)
    private val comboAt = LongArray(states.size)
    private val lastStep = IntArray(states.size)
    private var ledges: List<Ledge> = emptyList()

    // ------------------------------------------------------------------ tick

    fun tick(dtMs: Float) {
        readWorld()
        if (!world.placed) return
        if (particles.pool.active > 0) particles.tick(dtMs.roundToInt().coerceIn(1, 50))
        world.tick(dtMs)
        speech = world.bodies.getOrNull(world.speaker)?.let { HeroSpeech(it.x.roundToInt(), it.y.roundToInt()) }
        kickUpDust()
        controller.scan?.let { if (SystemClock.uptimeMillis() - it.startedAtMs > HeroStageMath.SCAN_PULSE_MS) controller.scan = null }
        pose()
    }

    /** Membaca posisi tombol dan kartu yang sebenarnya, lalu memberitahukannya ke dunia hero. */
    fun readWorld() {
        if (size.width <= 0 || size.height <= 0) return
        val spots = controller.spots
        val found = ArrayList<Ledge>(8)
        val player = spots[HeroSpot.PLAYER]
        val bar = spots[HeroSpot.BAR]
        val floorRect = player ?: bar
        if (floorRect != null) {
            val radius = (if (player != null) 20f else 32f) * density
            found += floorRect.ledge("floor", LedgeKind.FLOOR, radius)
        } else if (!hasBottomBar) {
            // Tablet: tidak ada bar bawah, lantainya tepi bawah layar di kanan rel navigasi.
            val left = (spots[HeroSpot.RAIL]?.right ?: root.x) - root.x
            found += Ledge("floor", LedgeKind.FLOOR, left, size.width.toFloat(), size.height - 6f * density)
        } else {
            return
        }
        spots[HeroSpot.ADD]?.let { found += it.ledge("add", LedgeKind.BUTTON, it.width / 2f) }
        spots[HeroSpot.CHAT]?.let { found += it.ledge("chat", LedgeKind.BUTTON, it.width / 2f) }
        spots[HeroSpot.TOOLS]?.let { found += it.ledge("tools", LedgeKind.BUTTON, it.width / 2f) }
        val skyTop = ((spots[HeroSpot.HEADER]?.bottom ?: root.y) - root.y).coerceAtLeast(0f)
        if (world.needsCards) {
            val floorTop = found.first().top
            val body = DesktopHeroWorld.BODY_H * unitPx()
            controller.cards.forEach { id, rect ->
                val top = rect.top - root.y
                // Hanya kartu yang tepi atasnya terlihat dan menyisakan ruang untuk badan hero.
                if (top > skyTop + body && top < floorTop - body) found += rect.ledge("card:$id", LedgeKind.CARD, 0f)
            }
        }
        // Daftar yang isinya sama dipakai ulang supaya dunia tidak menghitung ulang apa pun.
        if (found != ledges) ledges = found
        world.updateWorld(size.width.toFloat(), size.height.toFloat(), unitPx().toFloat(), skyTop, ledges)
    }

    private fun Rect.ledge(id: String, kind: LedgeKind, radius: Float) =
        Ledge(id, kind, left - root.x, right - root.x, top - root.y, radius)

    /** 1 px sprite = 1 dp, dibulatkan ke px layar supaya piksel sprite tetap persegi dan sama besar. */
    private fun unitPx(): Int = density.roundToInt().coerceAtLeast(1)

    // ------------------------------------------------------------------ pose

    /** Menghitung ulang yang digambar; kanvas hanya diberi tahu bila hasilnya berbeda dari tick sebelumnya. */
    fun pose() {
        val u = world.unit.toInt()
        val floorTop = world.floor.top.roundToInt()
        val nextBand = IntRect(0, floorTop - BAND_ABOVE * u, size.width, floorTop + BAND_BELOW * u)
        if (nextBand != band) band = nextBand
        order = world.drawOrder()
        var lane = 17
        var sky = 17
        for (i in order) {
            val p = poses[i]
            poseHero(i, p, u)
            val above = min(0, p.dy)
            val below = max(AtlasLayout.CELL, p.dy + p.height)
            p.inSky = i == world.held || p.turn != 0 || p.y + above * u < band.top || p.y + below * u > band.bottom
            if (p.inSky) sky = sky * 31 + p.signature() else lane = lane * 31 + p.signature()
        }
        particles.pool.forEachActive { p ->
            val h = p.x.roundToInt() * 31 + p.y.roundToInt() + p.ageMs
            if (inBand(p.y * u)) lane = lane * 31 + h else sky = sky * 31 + h
        }
        if (finger != null || controller.scan != null) sky = sky * 31 + world.nowMs.toInt()
        if (lane != laneHash) {
            laneHash = lane
            laneTick++
        }
        if (sky != skyHash) {
            skyHash = sky
            skyTick++
        }
    }

    fun inBand(y: Float): Boolean = y >= band.top && y < band.bottom

    private fun poseHero(i: Int, p: HeroPose, u: Int) {
        val b = world.bodies[i]
        val st = states[i]
        val look = DesktopHeroLooks.of(st.def.id)
        val anim = st.current
        val walking = b.phase == BodyPhase.WALK || b.phase == BodyPhase.HOP
        var ox = 0
        var oy = 0
        p.flip = b.facingLeft != look.facesLeft
        p.turn = world.tumble(i)
        p.sheet = null
        when {
            anim.type != AnimType.IDLE -> {
                val f = anim.frames[st.frameIndex]
                p.strip = null
                p.sheet = anim.takeIf { it.atlasKey != st.def.idle.atlasKey }
                if (p.sheet != null) p.flip = b.facingLeft
                p.col = f.col
                p.row = f.row
                ox = if (p.flip) -st.travel.x else st.travel.x
                oy = st.travel.y
            }
            walking && !b.flyer -> {
                val walk = look.walk
                p.strip = walk
                p.row = if (walk == null) AtlasLayout.ROW_MOVEMENT else 0
                // Di udara saat meloncat: frame kaki terangkat.
                p.col = when {
                    b.phase == BodyPhase.HOP -> 2
                    walk != null -> world.walkFrame(i, walk.frames)
                    else -> world.walkFrame(i, AtlasLayout.FRAMES_MOVEMENT)
                }
                if (b.phase == BodyPhase.WALK) oy = -walkLift(b, look.walkStyle)
            }
            b.landMs > 0f && look.land != null -> still(p, look.land, i)
            look.idle != null -> still(p, look.idle, i)
            else -> {
                p.strip = null
                p.row = AtlasLayout.ROW_IDLE
                p.col = st.frameIndex
            }
        }
        val foot = if (b.flyer) AtlasLayout.CELL / 2 else FOOT_Y
        val at = if (b.flyer || look.walkStyle == WalkStyle.GLIDE) b.x else b.footX
        p.x = at.roundToInt() - AtlasLayout.CELL / 2 * u + ox * u
        p.y = (b.y + world.bob(i)).roundToInt() - foot * u + oy * u
    }

    private fun still(p: HeroPose, strip: HeroStrip, i: Int) {
        p.strip = strip
        p.row = 0
        p.col = ((world.nowMs + i * 173f) / DesktopHeroLooks.IDLE_FRAME_MS).toInt() % strip.frames
    }

    /** Tinggi badan di atas lantai (px sprite). */
    private fun walkLift(b: HeroBody, style: WalkStyle): Int = when (style) {
        WalkStyle.STEP -> b.lift.roundToInt()
        WalkStyle.GLIDE -> (min(1f, abs(b.vx) / (b.gait.speed * world.unit)) * 4f).roundToInt()
    }

    // ------------------------------------------------------------------ efek

    private fun sparkle(i: Int, type: AnimType) {
        val suffix = if (type == AnimType.ULTIMATE) "ultimate" else "touch"
        val fx = Effects.byId("vfx_world_${(i + 1).toString().padStart(2, '0')}_$suffix") ?: return
        val b = world.bodies[i]
        val y = if (b.flyer) b.y else b.y - 24f * world.unit
        particles.spawn(fx, b.x / world.unit, y / world.unit, "LOW", mirror = b.facingLeft)
    }

    private fun dust(i: Int) = puff(i, 5)

    /** Debu kecil di telapak kaki setiap langkah saat berlari. */
    private fun kickUpDust() {
        for (i in world.roster) {
            val b = world.bodies[i]
            if (b.flyer) continue
            if (b.steps != lastStep[i]) {
                lastStep[i] = b.steps
                if (b.phase == BodyPhase.WALK && b.running) puff(i, 2)
            }
        }
    }

    private fun puff(i: Int, count: Int) {
        val b = world.bodies[i]
        repeat(count) { n ->
            val p = particles.pool.acquire() ?: return
            val side = if (n % 2 == 0) -1f else 1f
            p.x = b.x / world.unit + side * (2f + n)
            p.y = b.y / world.unit - 1f
            p.vx = side * (0.25f + 0.12f * n)
            p.vy = -0.35f - 0.1f * n
            p.ax = 0f
            p.ay = 0.03f
            p.size = if (n < 2) 2 else 1
            p.color = DUST
            p.lifeMs = 260 + 40 * n
        }
    }

    // ------------------------------------------------------------------ sentuhan

    /** Ikon, tombol, dan menu selalu menang atas hero yang kebetulan lewat di depannya. */
    private fun heroUnder(at: Offset): Int {
        for (rect in controller.spots.values) if (rect.contains(at)) return -1
        return world.heroAt(at.x - root.x, at.y - root.y)
    }

    /** Hero di bawah jari saat layar mulai disentuh. Dialah yang kena tap atau terangkat, walau sempat meloncat pergi. */
    private var touched = -1

    override fun press(position: Offset): Boolean {
        touched = heroUnder(position)
        if (!menuOpen) return false
        if (listOf(HeroSpot.MENU, HeroSpot.TOOLS).any { controller.spots[it]?.contains(position) == true }) return false
        onCloseMenu()
        return true
    }

    override fun tap(position: Offset): Boolean {
        val i = touched
        if (i < 0) return false
        val now = SystemClock.uptimeMillis()
        if (now - comboAt[i] > HeroStageMath.TAP_COMBO_WINDOW_MS) comboCount[i] = 0
        comboCount[i]++
        comboAt[i] = now
        val action = HeroStageMath.tapAction(comboCount[i])
        world.act(i, action)
        if (action == AnimType.ULTIMATE) {
            comboCount[i] = 0
            // Kejutan: 5 tap ke Hulk membuat semua hero ikut menyerang.
            if (states[i].def.id == HeroStageMath.ID_HULK) {
                for (j in world.roster) if (j != i) world.act(j, AnimType.ATTACK)
            }
        }
        return true
    }

    override fun pickUp(position: Offset): Boolean {
        val i = touched
        if (i < 0 || !world.pickUp(i)) return false
        onPickedUp()
        drag(position)
        return true
    }

    /** Hero digambar sedikit di atas jari supaya tidak tertutup. */
    override fun drag(position: Offset) {
        val body = world.bodies.getOrNull(world.held) ?: return
        val at = position - root
        finger = at
        world.dragTo(at.x, at.y - (if (body.flyer) 44f else 12f) * world.unit)
    }

    override fun release(velocityPxPerMs: Offset) {
        val i = world.held
        val at = finger?.plus(root)
        finger = null
        if (i < 0) return
        if (at != null && states[i].def.id == HeroStageMath.ID_BLACK_WIDOW) {
            val card = controller.cards.hit(at)
            if (card != null && controller.spots.values.none { it.contains(at) }) {
                // Black Widow dilepas di atas kartu: pindai, lalu feed membuka detailnya.
                controller.requestScan(card.first, card.second)
                world.release(0f, 0f)
                return
            }
        }
        world.release(velocityPxPerMs.x * 1000f, velocityPxPerMs.y * 1000f)
    }

    companion object {
        /** Baris telapak kaki hero berdiri di sel 80x80. */
        const val FOOT_Y = 72

        /** Jalur bawah: setinggi jalur terbang di atas lantai, dan sedikit di bawahnya (px sprite). */
        const val BAND_ABOVE = 196
        const val BAND_BELOW = 16
        private const val DUST = 0xFFA9AEBD.toInt()
    }
}
