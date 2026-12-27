package id.newst.ui.components.desktop

import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import id.newst.pixelengine.engine.AnimType
import id.newst.pixelworlds.content.vfx.Effects
import id.newst.pixelworlds.core.vfx.ParticlePool
import id.newst.pixelworlds.core.vfx.ParticleSystem
import id.newst.ui.components.HeroSpot
import id.newst.ui.components.HeroStageController
import id.newst.ui.components.HeroStageMath
import id.newst.ui.components.HeroStageTouchHandler
import kotlin.math.abs
import kotlin.math.roundToInt

/** Potongan gambar satu hero pada satu tick dan letaknya di layar: dari sheet geraknya, atau dari sheet aksinya ([act]). */
internal class HeroPose {
    var moves: HeroMoves? = null
    var act: HeroAct? = null

    /** Tick sejak adegan [ActKind.MIND] mulai, untuk kartu-kartunya ([MindCards]); 0 di luar adegan itu. */
    var age = 0

    /** Nomor sel di sheet geraknya, atau nomor potongannya di [ActCells]. */
    var cell = 0

    /** Titik pijak gambarnya di layar (px): garis lantai tepat di bawah telapak. */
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

    /** Batas atas dan bawah gambarnya terhadap [y] (px sprite). Untuk [act] = batas seluruh aksinya. */
    val top: Int get() = act?.top ?: moves?.let { -it.footY } ?: 0
    val bottom: Int get() = act?.bottom ?: moves?.let { it.frameHeight - it.footY } ?: 0

    fun signature(): Int {
        var h = act?.sheet?.hashCode() ?: moves?.heroId ?: 0
        h = h * 31 + cell
        h = h * 31 + age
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
    private val heroes: List<Int> = HeroStageMath.HERO_IDS
    val particles = ParticleSystem(ParticlePool(128))
    val world = DesktopHeroWorld(heroes, heroOfDay, seed, onAct = ::sparkle, onLand = ::dust, onThump = ::shock, onPray = { i, asked -> onPray(heroes[i], asked) })
    val poses: List<HeroPose> = heroes.map { HeroPose() }

    /** Tanggapan hero atas tombol dan kejadian di feed, dan obrolan mereka sendiri. */
    val replies = HeroReplies(world, seed).also { it.onFx = ::showFx }

    /** Efek yang sedang diputar di samping seorang hero; null bila tidak ada. */
    var fx by mutableStateOf<StageFx?>(null)
        private set
    private var fxTurn = 0

    /** Efek [id] di depan hero ke-[i], ke arah ia menghadap. */
    private fun showFx(i: Int, id: String) {
        val b = world.bodies[i]
        val foot = if (b.aloft) b.y + DesktopHeroWorld.HOVER_FOOT * world.unit else b.y
        fx = StageFx(id, b.x.roundToInt(), foot.roundToInt(), b.facingLeft, ++fxTurn)
    }

    fun fxDone(turn: Int) {
        if (fx?.turn == turn) fx = null
    }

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

    /** Hero (id) mulai berdoa untuk Iron Man. */
    var onPray: (heroId: Int, asked: Boolean) -> Unit = { _, _ -> }

    /** Iron Man menjentikkan jarinya. */
    var onSnap: (asked: Boolean) -> Unit = {}
    var menuOpen = false

    /** Ketukan membuka adegan jurus layar penuh; false = semua gerakan dimainkan di panggung. */
    var scenes = false
    var onCloseMenu: () -> Unit = {}

    private var laneHash = 0
    private var skyHash = 0
    private val comboCount = IntArray(heroes.size)
    private val comboAt = LongArray(heroes.size)

    /** Giliran tap tiap hero: jurus, gerakan singkat, gaya santai, dan seterusnya. */
    private val tapTurn = IntArray(heroes.size)
    private val lastStep = IntArray(heroes.size)
    private var ledges: List<Ledge> = emptyList()

    /** Permainan yang sedang berjalan; hanya berubah saat dimulai dan selesai. */
    var game by mutableStateOf<HeroGame?>(null)
        private set

    /** Sisa waktu permainannya dalam langkah kasar (0..[GAME_STEPS]), untuk cincin di tombol toolbar. */
    var gameLeft by mutableIntStateOf(0)
        private set

    /** Permainan yang dipilih selagi panggung masih kosong: dimulai begitu heronya datang. */
    private var waiting: HeroGame? = null

    /** Memulai [next], atau menghentikannya bila sedang berjalan. */
    fun play(next: HeroGame) {
        waiting = null
        if (world.play.game == next) world.play.stop() else if (!world.play.start(next)) waiting = next
        showGame()
    }

    fun stopGame() {
        waiting = null
        world.play.stop()
        showGame()
    }

    private fun showGame() {
        val now = world.play.game
        if (game != now) game = now
        val left = (world.play.left * GAME_STEPS).roundToInt()
        if (gameLeft != left) gameLeft = left
    }

    /** Kapan air mata berikutnya jatuh (waktu dunia, ms). */
    private val nextTear = FloatArray(heroes.size)
    private var tears = 0

    // ------------------------------------------------------------------ tick

    fun tick(dtMs: Float) {
        readWorld()
        if (!world.placed) return
        if (particles.pool.active > 0) particles.tick(dtMs.roundToInt().coerceIn(1, 50))
        waiting?.let { if (world.play.start(it)) waiting = null }
        world.tick(dtMs)
        replies.step()
        showGame()
        speech = world.bodies.getOrNull(world.speaker)?.let { b ->
            val middle = if (b.aloft) b.y else b.y - BODY_MIDDLE * world.unit
            val aside = if (b.facingLeft) -world.sayingX else world.sayingX
            HeroSpeech((b.x + (b.actX + aside) * world.unit).roundToInt(), (middle + world.sayingY * world.unit).roundToInt(), world.saying)
        }
        kickUpDust()
        weep()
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
            p.inSky = i == world.held || p.turn != 0 || p.web || p.y + p.top * u < band.top || p.y + p.bottom * u > band.bottom ||
                heroes[i] == HeroStageMath.ID_SPIDER_MAN && behindTheSky(i, p, u)
            if (p.inSky) sky = sky * 31 + p.signature() else lane = lane * 31 + p.signature()
        }
        particles.pool.forEachActive { p ->
            val h = p.x.roundToInt() * 31 + p.y.roundToInt() + p.ageMs
            if (inBand(p.y * u)) lane = lane * 31 + h else sky = sky * 31 + h
        }
        sky = sky * 31 + world.play.signature()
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

    /** Kanvas langit di atas jalur bawah: Spider-Man ikut ke sana bila ada hero di langit yang bisa menutupinya. */
    private fun behindTheSky(i: Int, p: HeroPose, u: Int): Boolean = order.any { j ->
        val o = poses[j]
        j != i && o.inSky && o.y + o.top * u < p.y + p.bottom * u && o.y + o.bottom * u > p.y + p.top * u
    }

    fun inBand(y: Float): Boolean = y >= band.top && y < band.bottom

    private fun poseHero(i: Int, p: HeroPose, u: Int) {
        val b = world.bodies[i]
        val act = b.act
        p.act = act
        p.age = if (act?.kind == ActKind.MIND) b.actAge else 0
        p.turn = world.tumble(i)
        p.flip = b.facingLeft
        // x,y badan = titik pijaknya, atau pusat badannya selama terbang.
        var footX = 0
        var footY = 0
        if (act != null) {
            p.moves = null
            p.cell = act.cells[b.actFrame]
            if (b.aloft) footY = DesktopHeroWorld.HOVER_FOOT
        } else {
            p.moves = b.moves
            p.cell = b.cell
            if (b.aloft) {
                footX = if (p.flip) b.moves.hoverX else -b.moves.hoverX
                footY = b.moves.hoverY
            }
        }
        p.x = b.x.roundToInt() + footX * u
        p.y = (b.y + world.bob(i)).roundToInt() + footY * u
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
        if (world.bodies[i].act != null) return // gambar aksinya sudah membawa efeknya sendiri
        val suffix = if (type == AnimType.ULTIMATE) "ultimate" else "touch"
        val fx = Effects.byId("vfx_world_${(i + 1).toString().padStart(2, '0')}_$suffix") ?: return
        val b = world.bodies[i]
        val y = if (b.aloft) b.y else b.y - BODY_MIDDLE * world.unit
        particles.spawn(fx, b.x / world.unit, y / world.unit, "LOW", mirror = b.facingLeft)
    }

    private fun dust(i: Int) = puff(i, 5)

    /** Hantaman: debu melesat di sepanjang lantai ke dua arah, dan HP ikut bergetar bila pengguna yang memintanya. */
    private fun shock(i: Int, x: Float, power: Int) {
        val b = world.bodies[i]
        if (b.order?.asked == true) onShock(power)
        if (power == 3 && heroes[i] == HeroStageMath.ID_IRON_MAN && b.act?.kind == ActKind.SCENE) onSnap(b.order?.asked == true)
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

    /** Hero yang berduka menitikkan air mata satu per satu; tetesnya jatuh dari matanya dan hilang di lantai. */
    private fun weep() {
        val u = world.unit
        for (i in world.roster) {
            if (!world.weeping(i) || world.nowMs < nextTear[i]) continue
            nextTear[i] = world.nowMs + 380f + (tears++ * 137) % 420
            val eye = MournData.all[heroes[i]] ?: continue
            val b = world.bodies[i]
            val p = particles.pool.acquire() ?: return
            p.x = b.x / u + if (b.facingLeft) -eye.eyeX else eye.eyeX
            p.y = b.y / u + eye.eyeY
            p.vx = 0f
            p.vy = 0.12f
            p.ax = 0f
            p.ay = 0.035f
            p.size = if (tears % 3 == 0) 1 else 2
            p.color = if (tears % 2 == 0) TEAR else TEAR_LIGHT
            p.lifeMs = TEAR_MS
            p.ageMs = -TEAR_MS // tetap pekat sampai menyentuh lantai
        }
        particles.pool.forEachActive { p ->
            if ((p.color == TEAR || p.color == TEAR_LIGHT) && p.y >= world.floor.topAt(p.x * u) / u - p.size) particles.pool.release(p)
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
        toy = false
        rubFrom = position.x - root.x
        rubSide = 0
        rubTurns = 0
        world.touched()
        if (touched >= 0) world.getReady(touched)
        if (!menuOpen) return false
        if (listOf(HeroSpot.MENU, HeroSpot.TOOLS).any { controller.spots[it]?.contains(position) == true }) return false
        onCloseMenu()
        return true
    }

    /** Mainan (bola, cahaya, balon, ...) langsung terpegang tanpa ditahan dulu; ikon dan tombol tetap menang. */
    override fun grab(position: Offset): Boolean {
        for (rect in controller.spots.values) if (rect.contains(position)) return false
        toy = world.play.grab(position.x - root.x, position.y - root.y)
        if (toy) touched = -1
        return toy
    }

    private var toy = false
    private var rubFrom = 0f
    private var rubSide = 0
    private var rubTurns = 0

    /**
     * Jari menggosok hero ke kiri dan ke kanan tanpa meninggalkan badannya: ia kegelian. Dihitung dari baliknya arah jari,
     * jadi menggulir feed atau menggeser baris melintasi hero tidak pernah dianggap mengusap.
     */
    override fun rub(position: Offset): Boolean {
        val i = touched
        if (i < 0 || i !in world.roster) return false
        val b = world.bodies[i]
        val u = world.unit
        val x = position.x - root.x
        val y = position.y - root.y
        val middle = if (b.aloft) b.y else b.y - BODY_MIDDLE * u
        if (abs(x - b.x) > RUB_WIDE * u || abs(y - middle) > RUB_TALL * u) {
            touched = -1
            return false
        }
        val moved = x - rubFrom
        if (rubSide == 0 || moved * rubSide > 0f) {
            // Masih searah: titik terjauhnya ikut maju.
            if (rubSide != 0 || abs(moved) > RUB_STEP * u) {
                rubSide = if (moved > 0f) 1 else -1
                rubFrom = x
            }
            return false
        }
        if (abs(moved) < RUB_STEP * u) return false
        rubSide = -rubSide
        rubFrom = x
        if (++rubTurns < RUB_TURNS) return false
        rubTurns = 0
        return world.tickle(i).also { if (it) replies.tickled(i) }
    }

    override fun tap(position: Offset): Boolean {
        val i = touched
        if (i < 0) return false
        hit(i)
        return true
    }

    /**
     * Satu ketukan membuka adegan jurus; ketukan berikutnya yang cepat menyusul (juga yang mengenai adegan yang baru
     * membuka) memainkan gerakan di panggung, sampai pamungkas pada ketukan kelima.
     */
    private fun hit(i: Int) {
        val now = SystemClock.uptimeMillis()
        if (now - comboAt[i] > HeroStageMath.TAP_COMBO_WINDOW_MS) comboCount[i] = 0
        comboCount[i]++
        comboAt[i] = now
        // Selama bermain, ketukan ke hero adalah bagian dari permainannya.
        val playing = world.play.game != null || world.bodies[i].phase == BodyPhase.FLOAT
        if (scenes && !playing && !storyPlaying && comboCount[i] == 1 && controller.openScene(heroes[i], middleOf(i)) { hit(i) }) return
        val move = HeroStageMath.tapMove(comboCount[i], tapTurn[i])
        if (move == HeroStageMath.TapMove.FINALE) comboCount[i] = 0 else tapTurn[i]++
        world.tapped(i, move)
    }

    /** Adegan panjang di panggung (juga saat yang lain berduka untuk Iron Man) tidak dipotong adegan jurus. */
    private val storyPlaying: Boolean get() = world.mourning || world.roster.any { i -> world.bodies[i].act?.kind.let { it == ActKind.SCENE || it == ActKind.MIND || it == ActKind.HELD || it == ActKind.GATE || it == ActKind.CLOAK || it == ActKind.RINGS || it == ActKind.SUIT || it == ActKind.STORY } }

    /** Tengah badan hero di layar (koordinat root). */
    private fun middleOf(i: Int): Offset {
        val b = world.bodies[i]
        return root + Offset(b.x, if (b.aloft) b.y else b.y - BODY_MIDDLE * world.unit)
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
        if (toy) {
            world.play.drag(position.x - root.x, position.y - root.y)
            return
        }
        val body = world.bodies.getOrNull(world.held) ?: return
        val at = position - root
        finger = at
        // Spider-Man tergantung di bawah jari pada jaringnya, jadi titik yang dibawa adalah jarinya sendiri.
        world.dragTo(at.x, at.y - (if (body.flyer) 44f else if (body.webbed) 0f else 12f) * world.unit)
    }

    override fun release(velocityPxPerMs: Offset) {
        if (toy) {
            toy = false
            world.play.release(velocityPxPerMs.x * 1000f, velocityPxPerMs.y * 1000f)
            return
        }
        val i = world.held
        val at = finger?.plus(root)
        finger = null
        if (i < 0) return
        if (at != null && heroes[i] == HeroStageMath.ID_BLACK_WIDOW) {
            val card = controller.cards.hit(at)
            if (card != null && controller.spots.values.none { it.contains(at) }) {
                // Black Widow dilepas di atas kartu: pindai, lalu feed membuka detailnya.
                controller.requestScan(card.first, card.second)
                world.release(0f, 0f)
                return
            }
        }
        world.release(velocityPxPerMs.x * 1000f, velocityPxPerMs.y * 1000f)
        if (velocityPxPerMs.getDistance() > THROW_DP_PER_MS * density) replies.thrown(i)
    }

    companion object {
        /** Tengah badan hero yang berdiri, di atas titik pijaknya (px sprite). */
        const val BODY_MIDDLE = 24

        /** Jalur bawah: setinggi jalur terbang di atas lantai, dan sedikit di bawahnya (px sprite). */
        const val BAND_ABOVE = 196
        const val BAND_BELOW = 20

        const val GAME_STEPS = 60

        /** Dilepas secepat ini = dilempar, dan ia berkomentar begitu mendarat. */
        private const val THROW_DP_PER_MS = 0.5f

        /** Mengusap: sekian kali berbalik arah, tiap kali sejauh ini, tanpa keluar dari badannya (px sprite). */
        private const val RUB_TURNS = 2
        private const val RUB_STEP = 7f
        private const val RUB_WIDE = 38f
        private const val RUB_TALL = 40f
        private const val DUST = 0xFFA9AEBD.toInt()
        const val TEAR = 0xFF2F9BFF.toInt()
        const val TEAR_LIGHT = 0xFF7CC8FF.toInt()
        private const val TEAR_MS = 1_500
    }
}
