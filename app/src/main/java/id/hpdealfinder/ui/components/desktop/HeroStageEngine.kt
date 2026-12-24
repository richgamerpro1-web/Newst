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
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Potongan gambar satu hero pada satu tick dan letaknya di layar. */
internal class HeroPose {
    /** Sheet gerak, aksi panjang, atau sheet aksi singkat yang dipakai; ketiganya null = atlas hero. */
    var moves: HeroMoves? = null
    var act: HeroAct? = null
    var sheet: SpriteAnimation? = null

    /** Sel yang digambar. Untuk [act], [col] = nomor potongannya di [ActCells]. */
    var col = 0
    var row = 0

    /** Geseran gambar aksi supaya sejajar dengan pose diamnya (px sprite). */
    var nudge = 0

    /** Pojok kiri atas sel 80x80 di layar (px). */
    var x = 0
    var y = 0
    var flip = false

    /** Putaran 90 derajat (0..3) di sekitar pusat badan. */
    var turn = 0

    /** Digambar di kanvas langit (di luar jalur bawah). */
    var inSky = false

    /** Jaring Spider-Man: dari tangan ke ujungnya, dalam px sprite terhadap ([x], [y]). */
    var web = false
    var webStuck = false
    var handX = 0
    var handY = 0
    var tipX = 0
    var tipY = 0

    /** Ukuran frame dan letaknya terhadap sel 80x80 (px sprite). Titik pijak semua sheet jatuh tepat di titik pijak sel. */
    val width: Int get() = moves?.frameWidth ?: sheet?.frameWidth ?: AtlasLayout.CELL
    val height: Int get() = moves?.frameHeight ?: sheet?.frameHeight ?: AtlasLayout.CELL
    val dx: Int
        get() = nudge + (moves?.let { AtlasLayout.CELL / 2 - it.footX } ?: sheet?.let { AtlasLayout.CELL / 2 - it.pivotX } ?: 0)
    val dy: Int
        get() = moves?.let { HeroStageEngine.FOOT_Y - it.footY } ?: sheet?.let { HeroStageEngine.FOOT_Y - it.pivotY } ?: 0

    /** Batas atas dan bawah gambarnya terhadap [y] (px sprite). Untuk [act] = batas seluruh aksinya. */
    val top: Int get() = act?.let { HeroStageEngine.FOOT_Y + it.top } ?: min(0, dy)
    val bottom: Int get() = act?.let { HeroStageEngine.FOOT_Y + it.bottom } ?: max(AtlasLayout.CELL, dy + height)

    fun signature(): Int {
        var h = act?.sheet?.hashCode() ?: moves?.heroId ?: sheet?.atlasKey.hashCode()
        h = h * 31 + col
        h = h * 31 + row
        h = h * 31 + x
        h = h * 31 + y
        h = h * 31 + turn * 2 + (if (flip) 1 else 0)
        if (web) h = ((h * 31 + tipX) * 31 + tipY) * 31 + handY
        return h
    }
}

/** Balon ucapan hero. [x], [y] = pusat badannya di panggung (px layar). */
internal data class HeroSpeech(val x: Int, val y: Int, val text: String)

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
    val world = DesktopHeroWorld(states, heroOfDay, seed, onAct = ::sparkle, onLand = ::dust, onThump = ::shock)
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

    /** Benturan dari aksi yang diminta pengguna; kekuatannya 0 (ringan) sampai 4. */
    var onShock: (power: Int) -> Unit = {}
    var menuOpen = false
    var onCloseMenu: () -> Unit = {}

    private var laneHash = 0
    private var skyHash = 0
    private val comboCount = IntArray(states.size)
    private val comboAt = LongArray(states.size)

    /** Giliran tap tiap hero: jurus, gerakan singkat, gaya santai, dan seterusnya. */
    private val tapTurn = IntArray(states.size)
    private val lastStep = IntArray(states.size)
    private var ledges: List<Ledge> = emptyList()

    // ------------------------------------------------------------------ tick

    fun tick(dtMs: Float) {
        readWorld()
        if (!world.placed) return
        if (particles.pool.active > 0) particles.tick(dtMs.roundToInt().coerceIn(1, 50))
        world.tick(dtMs)
        speech = world.bodies.getOrNull(world.speaker)?.let { b ->
            val middle = if (b.aloft) b.y else b.y - AtlasLayout.CELL * 0.3f * world.unit
            HeroSpeech((b.x + b.actX * world.unit).roundToInt(), middle.roundToInt(), world.saying)
        }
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
        world.music = player != null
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
            p.inSky = i == world.held || p.turn != 0 || p.web || p.y + p.top * u < band.top || p.y + p.bottom * u > band.bottom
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
        val anim = st.current
        var ox = 0
        var oy = 0
        // x,y badan = titik pijaknya, atau pusat badannya selama terbang.
        var origin = if (b.aloft) AtlasLayout.CELL / 2 else FOOT_Y
        p.turn = world.tumble(i)
        p.act = b.act
        val act = b.act
        if (act != null) {
            p.moves = null
            p.sheet = null
            p.nudge = 0
            p.flip = b.facingLeft
            p.col = act.cells[b.actFrame]
            p.row = 0
            // Adegan yang dimainkan sambil melayang digambar terhadap titik di bawah pusat badannya.
            if (b.aloft) origin = FOOT_Y - DesktopHeroWorld.HOVER_FOOT
        } else if (anim.type != AnimType.IDLE) {
            val look = DesktopHeroLooks.of(st.def.id)
            val f = anim.frames[st.frameIndex]
            p.moves = null
            p.sheet = anim.takeIf { it.atlasKey != st.def.idle.atlasKey }
            p.flip = b.facingLeft != (p.sheet == null && look.facesLeft)
            p.nudge = if (p.sheet == null && look.facesLeft) -look.actDx else look.actDx
            p.col = f.col
            p.row = f.row
            ox = if (p.flip) -st.travel.x else st.travel.x
            oy = st.travel.y
        } else {
            val m = b.moves
            p.moves = m
            p.sheet = null
            p.nudge = 0
            p.flip = b.facingLeft
            p.col = b.cell % m.columns
            p.row = b.cell / m.columns
            if (b.aloft) {
                origin = FOOT_Y
                ox = if (p.flip) m.hoverX else -m.hoverX
                oy = m.hoverY
            }
        }
        p.x = b.x.roundToInt() - AtlasLayout.CELL / 2 * u + ox * u
        p.y = (b.y + world.bob(i)).roundToInt() - origin * u + oy * u
        p.web = b.web.visible
        if (p.web) {
            val w = b.web
            p.webStuck = w.stuck
            p.handX = ((w.handX - p.x) / u).roundToInt()
            p.handY = ((w.handY - p.y) / u).roundToInt()
            p.tipX = ((w.tipX - p.x) / u).roundToInt()
            p.tipY = ((w.tipY - p.y) / u).roundToInt()
        }
    }

    // ------------------------------------------------------------------ efek

    private fun sparkle(i: Int, type: AnimType) {
        if (world.bodies[i].act != null) return // aksi panjang sudah membawa efeknya sendiri
        val suffix = if (type == AnimType.ULTIMATE) "ultimate" else "touch"
        val fx = Effects.byId("vfx_world_${(i + 1).toString().padStart(2, '0')}_$suffix") ?: return
        val b = world.bodies[i]
        val y = if (b.aloft) b.y else b.y - 24f * world.unit
        particles.spawn(fx, b.x / world.unit, y / world.unit, "LOW", mirror = b.facingLeft)
    }

    private fun dust(i: Int) = puff(i, 5)

    /** Hantaman: debu melesat di sepanjang lantai ke dua arah, dan HP ikut bergetar bila pengguna yang memintanya. */
    private fun shock(i: Int, x: Float, power: Int) {
        val b = world.bodies[i]
        if (b.order?.asked == true) onShock(power)
        if (power <= 0 || b.aloft) return
        repeat(4 + 4 * power) { n ->
            val p = particles.pool.acquire() ?: return
            val side = if (n % 2 == 0) -1f else 1f
            p.x = x / world.unit + side * (6f + n)
            p.y = world.floor.topAt(x) / world.unit - 1f
            p.vx = side * (0.5f + 0.16f * n)
            p.vy = -0.2f - 0.05f * (n % 5)
            p.ax = 0f
            p.ay = 0.02f
            p.size = if (n < 4) 2 else 1
            p.color = DUST
            p.lifeMs = 300 + 30 * n
        }
    }

    /** Debu kecil di telapak kaki setiap langkah saat berlari. */
    private fun kickUpDust() {
        for (i in world.roster) {
            val b = world.bodies[i]
            if (b.aloft) continue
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
        world.touched()
        if (touched >= 0) world.getReady(touched)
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
        val move = HeroStageMath.tapMove(comboCount[i], tapTurn[i])
        if (move == HeroStageMath.TapMove.FINALE) comboCount[i] = 0 else tapTurn[i]++
        world.tapped(i, move)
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
        // Spider-Man tergantung di bawah jari pada jaringnya, jadi titik yang dibawa adalah jarinya sendiri.
        world.dragTo(at.x, at.y - (if (body.flyer) 44f else if (body.webbed) 0f else 12f) * world.unit)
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
        const val BAND_BELOW = 20
        private const val DUST = 0xFFA9AEBD.toInt()
    }
}
