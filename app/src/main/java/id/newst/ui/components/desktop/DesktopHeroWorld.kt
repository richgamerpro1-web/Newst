package id.newst.ui.components.desktop

import id.newst.pixelengine.engine.AnimType
import id.newst.ui.components.HeroStageMath
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** Jenis pijakan: lantai (bar bawah atau pemutar musik di atasnya), tombol bulat, dan kartu feed. */
enum class LedgeKind { FLOOR, BUTTON, CARD }

/** Sisi atas satu elemen UI asli, dalam px layar. [radius] = lengkung ujungnya (bar dan tombol berbentuk pil). */
data class Ledge(
    val id: String,
    val kind: LedgeKind,
    val left: Float,
    val right: Float,
    val top: Float,
    val radius: Float = 0f,
) {
    val center: Float get() = (left + right) / 2f

    /** Tinggi permukaan di [x]: ujung pil melengkung turun, jadi hero ikut turun di tepinya. */
    fun topAt(x: Float): Float {
        val r = min(radius, (right - left) / 2f)
        if (r <= 0f) return top
        val over = max(left + r - x, x - (right - r)).coerceIn(0f, r)
        return top + r - sqrt(r * r - over * over)
    }
}

/** Pilihan pengguna di toolbar hero. */
enum class DesktopMode(val label: String) {
    AUTO("Otomatis"),
    WALK("Jalan terus"),
    REST("Santai");

    fun next(): DesktopMode = entries[(ordinal + 1) % entries.size]

    companion object {
        fun from(name: String?): DesktopMode = entries.firstOrNull { it.name == name } ?: AUTO
    }
}

/**
 * Dunia "desktop pet" hero di atas UI asli: hero benar-benar berpindah tempat di sepanjang bar bawah, naik ke tombol,
 * terbang keliling layar, bisa diangkat, dilempar, dan mendarat di ikon atau kartu di bawahnya.
 * Tidak menyentuh Android maupun gambar, jadi seluruh perilakunya diuji di JVM (DesktopHeroWorldTest).
 *
 * [unit] = px layar per px sprite. Kecepatan dan jarak ditulis dalam px sprite supaya sama di semua ukuran layar.
 */
class DesktopHeroWorld(
    /** Id semua hero; badan hero ke-i ada di [bodies] ke-i. */
    val heroes: List<Int>,
    private val heroOfDay: Int = 0,
    seed: Int = 20261222,
    private val onAct: (hero: Int, type: AnimType) -> Unit = { _, _ -> },
    private val onLand: (hero: Int) -> Unit = {},
    /** Hantaman di titik x (px layar); kekuatannya 0 (benturan biasa) sampai 4 (mengguncang satu layar). */
    private val onThump: (hero: Int, x: Float, power: Int) -> Unit = { _, _, _ -> },
    /** Hero mulai berdoa untuk Iron Man; [asked] = adegannya diminta pengguna, bukan tampil sendiri. */
    private val onPray: (hero: Int, asked: Boolean) -> Unit = { _, _ -> },
) {
    internal val rnd = Random(seed)
    val bodies: List<HeroBody> = heroes.map { id ->
        val moves = HeroMoveData.of(id)
        HeroBody(flyer = Move.HOVER in moves, moves = moves, flySpeed = flySpeedOf(id), acts = HeroActData.of(id) + MournData.actOf(id))
    }

    /** Main bareng yang dimulai dari kipas aksi. */
    val play = HeroPlay(this)

    /** Gambar aksi; tanpa pemuat (di tes) semuanya dianggap sudah siap. */
    var library: ActLibrary = ActLibrary { ActState.READY }

    var width = 0f
        private set
    var height = 0f
        private set
    var unit = 1f
        private set
    var ledges: List<Ledge> = emptyList()
        private set
    var placed = false
        private set

    /** Batas atas yang boleh dilewati hero terbang (tepi bawah header). */
    internal var skyTop = 0f
        private set

    /** Bagian lantai yang tidak berada di depan tombol: hero hanya beristirahat di sini. */
    internal var restLeft = 0f
        private set
    internal var restRight = 0f
        private set

    var mode = DesktopMode.AUTO

    /** Malam atau hemat baterai: hero lebih sering istirahat, tanpa ultimate, duet, dan keliling layar otomatis. */
    var quiet = false

    /** Pemutar musik sedang tampil. */
    var music = false

    /** Hero yang tampil (indeks). Hero lain tidak digambar, tidak bergerak, dan tidak bisa disentuh. */
    var roster: List<Int> = heroes.indices.toList()
        private set
    var held = -1
        private set
    var nowMs = 0f
        private set

    private var nextUltimateMs = 7_000f
    private var nextLapMs = 5_000f
    private var nextLandingMs = FIRST_LANDING_MS

    /** Banyaknya gambar sejak dunia ini dibuat. */
    internal var frameNo = 0
        private set

    /** Waktu yang belum menjadi satu gambar penuh. */
    private var frameMs = 0f
    private var nextSceneMs = FIRST_SCENE_MS
    private var showTurn = 0

    /** Lama layar tidak disentuh: makin lama, hero makin sering bergaya santai. */
    private var idleMs = 0f
    private var nextDuetMs = HeroStageMath.FIRST_DUET_MS.toFloat()
    private var duetCount = 0
    internal var duet: HeroStageMath.Duet? = null
        private set
    /** Keduanya sudah di tempatnya dan aksinya disiapkan. */
    private var duetOn = false

    /** Gambar ke berapa ([frameNo]) duetnya mulai; -1 selama salah satunya belum siap. */
    private var duetFrame = -1
    private var duetDeadlineMs = 0f

    /** Selisih mulai pasangannya bila yang pertama benar-benar berpindah tempat (tidak punya gambar aksi untuk diikuti). */
    private var duetPartnerAtMs = 0f
    private var duetAsked = false

    /** Hero yang dijatuhkan di atas hero lain, dan hero itu: keduanya beraksi bersama begitu sudah siap. */
    private var tag: Pair<Int, Int>? = null
    private var tagDeadlineMs = 0f
    private var assembleUntilMs = 0f

    /** Hero yang sedang melihat masa depan karena feed di-refresh; -1 bila tidak ada. */
    private var seer = -1

    /** Hero yang sedang bicara (balon ucapan tampil di atasnya) dan kalimatnya; -1 bila tidak ada. */
    var speaker = -1
        private set
    var saying = ""
        private set

    /** Balonnya keluar dari sini, bukan dari badannya sendiri (px sprite dari tengah badannya, menghadap kanan): armada Iron Man bicara dari atasnya. */
    var sayingX = 0
        private set
    var sayingY = 0
        private set
    private var speechEndsMs = 0f

    /** Hero-hero yang berduka untuk Iron Man; null bila tidak ada. */
    private var vigil: Vigil? = null

    /** Semua hero sedang berkumpul di hadapan Iron Man, termasuk yang biasanya terbang. */
    val mourning: Boolean get() = vigil != null

    /** Gambar ke berapa ([frameNo]) Iron Man mulai tersusun lagi; yang berduka bangkit bergiliran sejak itu. */
    private var riseFrame = 0

    /** Hero tamu: tidak dipilih di toolbar, tampil hanya selama adegan refresh. */
    private var guest = -1

    // ------------------------------------------------------------------ dunia

    val floor: Ledge get() = ledges.first { it.kind == LedgeKind.FLOOR }

    /** Jalur udara hero terbang, di atas kepala hero yang berjalan. */
    val laneBottom: Float get() = floor.top - LANE_LOW * unit
    val laneTop: Float get() = max(skyTop + 30f * unit, floor.top - LANE_HIGH * unit).coerceAtMost(laneBottom)

    /** Serendah-rendahnya hero terbang sebelum keluar dari layar. */
    private val lowestFlight: Float get() = max(laneBottom, height - 40f * unit)

    fun ledge(id: String): Ledge? = ledges.firstOrNull { it.id == id }

    /** Perlu posisi kartu feed? Hanya saat ada hero yang dipegang, jatuh, atau berdiri di kartu. */
    val needsCards: Boolean
        get() = roster.any { i ->
            val b = bodies[i]
            b.phase == BodyPhase.HELD || b.phase == BodyPhase.AIR || ledge(b.ledge)?.kind == LedgeKind.CARD
        }

    /** Dipanggil tiap tick: posisi elemen UI bisa berubah kapan saja (rotasi, keyboard, pemutar musik muncul). */
    fun updateWorld(width: Float, height: Float, unit: Float, skyTop: Float, ledges: List<Ledge>) {
        if (width <= 0f || height <= 0f || ledges.none { it.kind == LedgeKind.FLOOR }) return
        val turned = placed && abs(width - this.width) > 1f
        this.width = width
        this.height = height
        this.unit = unit
        this.skyTop = skyTop
        if (this.ledges !== ledges || turned) {
            val before = this.ledges.firstOrNull { it.kind == LedgeKind.FLOOR }?.top
            this.ledges = ledges
            findRestZone()
            if (before != null && !turned && abs(before - floor.top) > unit) floorMoved()
        }
        if (!placed || turned) place()
    }

    /** Lantai naik atau turun (pemutar musik, keyboard): yang sedang menuju ke sana dari udara menghitung ulang lintasannya. */
    private fun floorMoved() {
        for (i in roster) {
            val b = bodies[i]
            val going = b.approach ?: continue
            val waiting = b.queued
            b.y = min(b.y, lowestFlight)
            approach(i, clampOn(floor, going.footX), hurry = b.hurry)
            b.queued = waiting
        }
    }

    private fun findRestZone() {
        val f = floor
        val gap = BODY_W / 2f * unit
        var left = f.left + MARGIN * unit
        var right = f.right - MARGIN * unit
        for (b in ledges) {
            val inFront = b.kind == LedgeKind.BUTTON && f.top - b.top in 0f..(BODY_H * 1.7f * unit) &&
                b.right > f.left && b.left < f.right
            if (!inFront) continue
            if (b.center < f.center) left = max(left, b.right + gap) else right = min(right, b.left - gap)
        }
        if (right - left < BODY_W * unit) {
            left = f.left + MARGIN * unit
            right = max(left, f.right - MARGIN * unit)
        }
        restLeft = left
        restRight = right
    }

    /** Hero yang tampil: 0 (sembunyi), 3, 6, atau semua. Hero yang baru dipanggil turun dari atas. */
    fun setRoster(count: Int) {
        val chosen = rosterOf(count, heroes)
        if (guest in chosen || chosen.isEmpty()) guest = -1
        val next = if (guest >= 0) (chosen + guest).sorted() else chosen
        if (next == roster) return
        if (held >= 0 && held !in next) held = -1
        val added = next - roster.toSet()
        roster = next
        duet = null
        tag = null
        if (next.isEmpty()) play.stop()
        vigil = null
        if (!placed) return
        for (i in added) {
            val b = bodies[i]
            b.halt()
            b.x = restLeft + (restRight - restLeft) * rnd.nextFloat()
            b.y = floor.top - 230f * unit
            if (b.flyer) {
                b.phase = BodyPhase.FLY
                b.play(Move.HOVER)
                flyTo(i, freeSkyX(i), laneTop + (laneBottom - laneTop) * rnd.nextFloat())
            } else {
                b.floorOnly = true
                b.phase = BodyPhase.AIR
                b.play(Move.LEAP)
            }
        }
    }

    private fun place() {
        play.stop()
        val walkers = roster.filter { !bodies[it].flyer }
        val flyers = roster.filter { bodies[it].flyer }
        held = -1
        duet = null
        tag = null
        vigil = null
        assembleUntilMs = 0f
        walkers.forEachIndexed { n, i ->
            val b = bodies[i]
            b.halt()
            b.phase = BodyPhase.STAND
            b.ledge = floor.id
            b.x = slotX(n, walkers.size)
            b.y = floor.topAt(b.x)
            b.facingLeft = n % 2 == 1
            b.waitMs = 200f + n * 160f
            // Yang punya pose mendarat (Iron Man) mulai berlutut dulu, baru bangkit dan ikut berjalan.
            if (Move.RISE in b.moves) b.play(Move.RISE, pause = 24) else b.play(Move.STAND, at = n * 5 % b.moves[Move.STAND].size)
        }
        flyers.forEachIndexed { n, i ->
            val b = bodies[i]
            b.halt()
            b.phase = BodyPhase.FLY
            b.x = skyLeft + (skyRight - skyLeft) * (n + 0.5f) / flyers.size
            b.y = laneTop + (laneBottom - laneTop) * LANES[n % LANES.size]
            b.facingLeft = n % 2 == 0
            b.waitMs = 300f + n * 260f
            b.buoy = 1f
            b.play(Move.HOVER, at = n * 11 % b.moves[Move.HOVER].size)
        }
        placed = true
    }

    private fun slotX(n: Int, count: Int): Float =
        if (count <= 1) (restLeft + restRight) / 2f else restLeft + (restRight - restLeft) * n / (count - 1)

    // Hero terbang tidak menetap di depan kolom tombol kanan.
    private val skyLeft: Float get() = 34f * unit
    private val skyRight: Float get() = max(skyLeft, width - 96f * unit)

    private fun clampOn(l: Ledge, x: Float): Float {
        if (l.kind == LedgeKind.BUTTON) return x.coerceIn(l.center - 8f * unit, l.center + 8f * unit)
        val m = MARGIN * unit
        return if (l.right - l.left <= m * 2) l.center else x.coerceIn(l.left + m, l.right - m)
    }

    /** Sedang beraksi, atau aksinya tinggal menunggu gambarnya. */
    internal fun busy(i: Int): Boolean = bodies[i].act != null || bodies[i].next != null

    // ------------------------------------------------------------------ satu langkah waktu

    fun tick(dtMs: Float) {
        if (!placed) return
        val total = dtMs.coerceIn(0f, 100f)
        nowMs += total
        idleMs += total
        var left = total
        while (left > 0f) {
            val dt = min(16f, left)
            left -= dt
            for (i in roster) if (bodies[i].aloft) stepFlyer(i, dt) else stepGrounded(i, dt)
        }
        // Sedikit kelonggaran: clock yang datang 1-2 ms lebih awal tidak boleh melewatkan satu gambar.
        frameMs += total
        while (frameMs >= Move.FRAME_MS - FRAME_SLACK_MS) {
            frameMs -= Move.FRAME_MS
            frameNo++
            for (i in roster) stepFrame(i)
        }
        play.step(total)
        direct()
        speak()
        for (i in roster) think(i)
    }

    /** Bagian yang bergerak menurut waktu: menempel di pijakan, meloncat, jatuh, dan tergantung di jari. */
    private fun stepGrounded(i: Int, dtMs: Float) {
        val b = bodies[i]
        if (b.bumpMs >= 0f) {
            b.bumpMs -= dtMs
            if (b.bumpMs < 0f && standsOnFloor(i)) {
                startHop(i, b.ledge, at = b.x, crouch = false, bump = b.bump)
                return
            }
        }
        when (b.phase) {
            BodyPhase.STAND, BodyPhase.WALK -> {
                val l = ledge(b.ledge)
                if (l == null) {
                    fall(b)
                } else if (holdsOn(i, l) && b.phase == BodyPhase.STAND && !busy(i)) {
                    b.waitMs -= dtMs
                    if (b.hasGoal && b.move == Move.STAND) pursue(i)
                }
            }
            BodyPhase.HOP -> if (b.move == Move.CROUCH) ledge(b.ledge)?.let { b.y = it.topAt(b.x) } else hopStep(i, dtMs)
            BodyPhase.AIR -> dropStep(i, dtMs / 1000f)
            BodyPhase.DESCEND, BodyPhase.ASCEND -> {
                // Lantai yang berpindah (pemutar musik muncul) disusul sambil melayang, bukan sekali lompat.
                val step = FLOAT_SPEED * unit * dtMs / 1000f
                b.y += (floor.topAt(b.x) - b.y).coerceIn(-step, step)
            }
            BodyPhase.HELD -> b.hanging?.let { hang(b, it, dtMs / 1000f) }
            BodyPhase.FLY, BodyPhase.SWING, BodyPhase.FLOAT -> Unit
        }
    }

    /** Bagian yang bergerak menurut gambar, 30 per detik: melangkah, menapak, turun, lepas landas, berayun. */
    private fun stepFrame(i: Int) {
        val b = bodies[i]
        if (b.act != null) {
            playAct(i)
            return
        }
        if (b.next != null && cueUp(i)) return
        when (b.phase) {
            BodyPhase.STAND -> {
                // Diminta pengguna selagi masih menapak atau bangkit: sisanya dipercepat.
                var ticks = if (b.move != Move.STAND && b.order?.asked == true) ACT_RUSH else 1
                while (ticks-- > 0) if (b.advance()) {
                    settle(i)
                    break
                }
            }
            BodyPhase.WALK -> {
                var frames = if (b.rush) RUSH_FRAMES else if (b.pace > 0f) paced(b) else if (b.running) RUN_FRAMES else 1
                while (frames-- > 0 && b.phase == BodyPhase.WALK) {
                    shove(b, b.stride())
                    if (b.move == Move.STAND) arrive(i)
                }
            }
            BodyPhase.HOP -> if (b.move == Move.CROUCH && b.advance()) leap(i)
            BodyPhase.AIR -> {
                val clip = b.moves[Move.LEAP]
                val fall = (0.5f + b.vy / (900f * unit)).coerceIn(0.1f, 1f)
                b.show(Move.LEAP, (fall * (clip.size - 1)).roundToInt())
            }
            BodyPhase.DESCEND -> {
                val hurried = b.hurry && b.frame % 2 == 0 && b.advance()
                // Lantainya sempat berpindah jauh (keyboard, layar diputar): menapak setelah benar-benar sampai.
                if ((hurried || b.advance()) && abs(floor.topAt(b.x) - b.y) < unit) touchDown(i)
            }
            BodyPhase.ASCEND -> if (b.advance()) intoTheSky(i)
            BodyPhase.SWING -> swingStep(i)
            BodyPhase.HELD -> if (b.flyer) b.advance()
            BodyPhase.FLOAT -> Unit
            BodyPhase.FLY -> {
                // Dipercepat dua kali; dari gambar ganjil satu dulu, supaya tetap tiba di gambar pertamanya.
                val twice = b.hurry && b.approach != null && b.frame % 2 == 0
                b.advance()
                if (twice) b.advance()
                if (b.approach?.step(b) == true) descend(i)
            }
        }
    }

    /** Ikut naik-turun bersama pijakannya. Pijakan yang berpindah jauh membuat hero meloncat menyusul atau jatuh. */
    private fun holdsOn(i: Int, l: Ledge): Boolean {
        val b = bodies[i]
        val inside = b.x in l.left..l.right
        val shift = l.topAt(b.x) - b.y
        val slack = (if (l.kind == LedgeKind.CARD) 1.5f else 6f) * unit
        if (inside && abs(shift) <= slack) {
            b.y += shift
            return true
        }
        b.stopAct()
        when {
            // Hero terbang tidak meloncat: kehilangan pijakan berarti melayang lagi.
            b.flyer -> {
                b.phase = BodyPhase.STAND
                takeOff(i)
            }
            l.kind == LedgeKind.CARD || (inside && shift > 0f) -> fall(b)
            else -> startHop(i, l.id, crouch = false)
        }
        return false
    }

    // ------------------------------------------------------------------ berjalan

    /** Badan maju bersama gambarnya. */
    private fun shove(b: HeroBody, px: Int) {
        if (px == 0) return
        b.x += (if (b.facingLeft) -px else px) * unit
        b.walked += abs(px)
        ledge(b.ledge)?.let { b.y = it.topAt(b.x) }
    }

    /**
     * Berjalan ke [x]. Banyaknya langkah dihitung dulu dari jarak tiap gambarnya, jadi hero berhenti dengan langkah
     * penuh sedekat mungkin dengan [x], di antara [low] dan [high]. false = lebih dekat bila tetap di tempat.
     */
    private fun walkTo(i: Int, x: Float, low: Float, high: Float, run: Boolean = false): Boolean {
        val b = bodies[i]
        val left = x < b.x
        val halves = halvesTo(b, x, left, low, high)
        if (halves < 0) return false
        b.facingLeft = left
        b.running = run
        b.rush = false
        b.halves = halves
        b.targetX = stopAt(b, halves, left)
        b.phase = BodyPhase.WALK
        b.play(Move.START)
        shove(b, b.clip.enter)
        return true
    }

    private fun stopAt(b: HeroBody, halves: Int, left: Boolean): Float = b.x + (if (left) -unit else unit) * b.ahead(halves)

    /**
     * Banyaknya setengah putaran yang berakhir paling dekat dengan [x]; -1 = tidak ada yang lebih baik daripada diam.
     * Jaraknya tidak selalu bertambah: berhenti dari kaki kiri dan dari kaki kanan tidak sama panjang, jadi semua dicoba.
     */
    private fun halvesTo(b: HeroBody, x: Float, left: Boolean, low: Float, high: Float): Int {
        var best = -1
        var bestMiss = if (b.phase == BodyPhase.WALK) Float.MAX_VALUE else abs(x - b.x)
        for (n in 0..MAX_HALVES) {
            val end = stopAt(b, n, left)
            if (abs(end - b.x) > abs(x - b.x) + 40f * unit) break
            if (if (left) end < low else end > high) continue
            val miss = abs(end - x)
            if (miss < bestMiss) {
                best = n
                bestMiss = miss
            }
        }
        return best
    }

    /** Sudah melangkah lalu tujuannya berubah: perpanjang atau perpendek langkahnya; kalau berlawanan arah, berhenti dulu. */
    private fun redirect(b: HeroBody, x: Float, run: Boolean) {
        val f = floor
        val halves = if ((x < b.x) == b.facingLeft) halvesTo(b, x, b.facingLeft, f.left + MARGIN * unit, f.right - MARGIN * unit) else -1
        b.halves = max(0, halves)
        b.targetX = stopAt(b, b.halves, b.facingLeft)
        b.running = run
    }

    private fun paced(b: HeroBody): Int {
        b.paceLeft += b.pace
        val frames = b.paceLeft.toInt()
        b.paceLeft -= frames
        return frames
    }

    /** Langkah terakhir selesai dan badannya sudah tenang. */
    private fun arrive(i: Int) {
        val b = bodies[i]
        b.pace = 0f
        val hop = b.hopNext
        b.phase = BodyPhase.STAND
        b.running = false
        b.rush = false
        b.hopNext = null
        b.waitMs = if (star() >= 0) 60f else restMs() // ada yang sedang tampil: langsung menoleh ke sana
        if (b.queued != null) settle(i) else if (hop != null && !b.hasGoal) startHop(i, hop)
    }

    /** Berdiri tenang: gambar pendaratan selesai, lalu kerjakan yang tertunda. */
    private fun settle(i: Int) {
        val b = bodies[i]
        b.play(Move.STAND)
        val waiting = b.queued
        when {
            waiting != null -> {
                b.queued = null
                perform(i, waiting)
            }
            b.swingAgain -> {
                b.swingAgain = false
                swingTo(i, if (b.x < (restLeft + restRight) / 2f) restRight else restLeft)
            }
        }
    }

    /** Menuju tujuan sutradara: turun dulu ke lantai bila sedang di tombol atau kartu. */
    private fun pursue(i: Int) {
        val b = bodies[i]
        if (b.flyer && !b.onFoot) {
            takeOff(i)
            return
        }
        when (ledge(b.ledge)?.kind) {
            LedgeKind.FLOOR -> {
                val f = floor
                val goal = clampOn(f, b.goalX)
                val miss = abs(goal - b.x)
                when {
                    miss <= b.goalSlack * unit -> reach(i)
                    b.webbed && miss > WebSwing.MIN_DISTANCE * unit && pursueBySwing(i, goal) -> Unit
                    walkTo(i, goal, f.left + MARGIN * unit, f.right - MARGIN * unit, run = true) -> Unit
                    b.flyer -> reach(i)
                    // Sisanya lebih pendek dari satu langkah: satu loncatan kecil, bukan meluncur.
                    else -> startHop(i, f.id, at = goal)
                }
            }
            LedgeKind.BUTTON -> startHop(i, floor.id)
            LedgeKind.CARD -> jumpDown(b)
            null -> fall(b)
        }
    }

    /** Tujuan jauh: Spider-Man berayun, dan tujuannya tetap diingat sampai ia mendarat di dekatnya. */
    private fun pursueBySwing(i: Int, goal: Float): Boolean {
        val b = bodies[i]
        val act = b.goalAct
        val x = b.goalX
        if (!swingTo(i, goal, floor.left + MARGIN * unit, floor.right - MARGIN * unit)) return false
        b.goalX = x
        b.goalAct = act
        b.hasGoal = true
        return true
    }

    private fun reach(i: Int) {
        val b = bodies[i]
        val act = b.goalAct
        b.clearGoal()
        b.waitMs = restMs()
        if (act != null) perform(i, ActOrder(act))
    }

    // ------------------------------------------------------------------ meloncat dan jatuh

    /**
     * Meloncat ke pijakan [to]: jongkok dulu, melayang, lalu menapak. [at] = titik mendaratnya bila harus tepat.
     * [bump] = bukan meloncat tetapi terpental setinggi itu (px sprite), secepat jatuhnya benda sungguhan.
     */
    private fun startHop(
        i: Int,
        to: String,
        at: Float? = null,
        crouch: Boolean = true,
        flip: Boolean = false,
        bump: Float = 0f,
    ) {
        val b = bodies[i]
        val l = ledge(to) ?: return
        b.stopAct()
        val from = ledge(b.ledge)
        b.hopTo = to
        b.targetX = at ?: when {
            l.kind != LedgeKind.FLOOR -> l.center
            from != null && from.kind == LedgeKind.BUTTON ->
                clampOn(l, b.x + (if (b.x > l.center) -1f else 1f) * TAKEOFF * unit)
            else -> clampOn(l, b.x)
        }
        // Loncatan kecil untuk merapikan jarak tidak mengubah arah hadap.
        if (abs(b.targetX - b.x) > 12f * unit) b.facingLeft = b.targetX < b.x
        b.hopArc = if (bump > 0f) bump else if (flip) FLIP_ARC else HOP_ARC
        b.hopMove = if (flip) Move.FLIP else Move.LEAP
        b.vx = 0f
        b.running = false
        b.hopNext = null
        b.phase = BodyPhase.HOP
        if (crouch) b.play(Move.CROUCH) else leap(i)
        if (bump > 0f) b.hopMs = HeroPlay.hopMs(bump, play.gravity)
    }

    /** Telapak lepas dari pijakan. */
    private fun leap(i: Int) {
        val b = bodies[i]
        val l = ledge(b.hopTo)
        b.hopFromX = b.x
        b.hopFromY = b.y
        b.hopT = 0f
        b.hopMs = (if (b.hopMove == Move.FLIP) 700f else 420f) + abs((l?.top ?: b.y) - b.y) / unit * 2.2f
        b.play(b.hopMove)
    }

    private fun hopStep(i: Int, dtMs: Float) {
        val b = bodies[i]
        val to = ledge(b.hopTo)
        if (to == null) {
            fall(b)
            return
        }
        b.hopT = min(1f, b.hopT + dtMs / b.hopMs)
        val t = b.hopT
        val endX = clampOn(to, b.targetX)
        val endY = to.topAt(endX)
        val arc = (max(0f, b.hopFromY - endY) * 0.25f + b.hopArc * unit) * 4f * t * (1f - t)
        b.x = b.hopFromX + (endX - b.hopFromX) * t
        b.y = b.hopFromY + (endY - b.hopFromY) * t - arc
        b.show(b.hopMove, (t * (b.clip.size - 1)).roundToInt())
        if (t < 1f) return
        b.ledge = to.id
        b.phase = BodyPhase.STAND
        b.waitMs = if (to.kind == LedgeKind.BUTTON) 2_200f + 3_000f * rnd.nextFloat() else 700f
        plant(b, hard = endY - b.hopFromY > HARD_DROP * unit)
        onLand(i)
    }

    /** Gambar menapak; jatuh dari tinggi memakai pose mendarat berlutut bila hero punya. */
    private fun plant(b: HeroBody, hard: Boolean) {
        b.play(if (hard && Move.RISE in b.moves) Move.RISE else if (b.hopMove == Move.FLIP) Move.TOUCHDOWN else Move.LAND)
        b.hopMove = Move.LEAP
    }

    /** Gravitasi, pantulan di tepi layar, dan mendarat di pijakan pertama yang dilewati. */
    private fun dropStep(i: Int, dt: Float) {
        val b = bodies[i]
        val before = b.y
        b.vy += GRAVITY * play.gravity * unit * dt
        b.x += b.vx * dt
        b.y += b.vy * dt
        b.tumbleMs = if (hypot(b.vx, b.vy) > TUMBLE_SPEED * unit && !b.floorOnly) b.tumbleMs + dt * 1000f else 0f
        bounceOffEdges(b, 0.5f)
        if (b.vy <= 0f) return
        val l = landingFor(b, before) ?: return
        val spot = clampOn(l, b.x)
        b.y = l.topAt(spot)
        b.tumbleMs = 0f
        if (b.vy > MIN_BOUNCE * unit && b.bounces < MAX_BOUNCES) {
            b.vy = -b.vy * BOUNCE_KEEP
            // Di tombol kecil, pantulan membawa hero ke tengah tombol.
            b.vx = if (l.kind == LedgeKind.BUTTON) (spot - b.x) * 4f else b.vx * 0.65f
            b.bounces++
            return
        }
        val thrown = !b.floorOnly
        val hard = b.bounces > 0 || b.vy > 260f * unit
        b.vx = 0f
        b.vy = 0f
        b.ledge = l.id
        b.phase = BodyPhase.STAND
        b.floorOnly = false
        b.waitMs = if (l.kind == LedgeKind.FLOOR) 700f else 2_600f + 3_000f * rnd.nextFloat()
        onLand(i)
        if (abs(spot - b.x) > 4f * unit) {
            startHop(i, l.id, crouch = false)
            return
        }
        b.x = spot
        plant(b, hard)
        // Baru dilempar: bangkit dulu, lalu membalas. Di atas tombol atau kartu ia cukup bergaya, tidak langsung turun lagi.
        if (thrown && !b.hasGoal && tag?.first != i) {
            b.queued = if (l.kind == LedgeKind.FLOOR) ActOrder(AnimType.ATTACK, asked = true)
            else ActOrder(AnimType.SPECIAL, asked = true, kind = ActKind.STYLE)
        }
    }

    private fun landingFor(b: HeroBody, before: Float): Ledge? {
        var best: Ledge? = null
        var bestTop = Float.MAX_VALUE
        for (l in ledges) {
            val top = l.topAt(clampOn(l, b.x))
            if (l.kind == LedgeKind.FLOOR) {
                if (b.y < top) continue
            } else {
                val reach = if (l.kind == LedgeKind.BUTTON) 8f * unit else 0f
                if (b.floorOnly || b.x < l.left - reach || b.x > l.right + reach) continue
                if (before > top + 1f || b.y < top) continue
            }
            if (top < bestTop) {
                best = l
                bestTop = top
            }
        }
        return best
    }

    private fun bounceOffEdges(b: HeroBody, keep: Float) {
        val edge = (if (b.aloft) FLY_EDGE else MARGIN) * unit
        if (b.x < edge) {
            b.x = edge
            b.vx = abs(b.vx) * keep
        }
        if (b.x > width - edge) {
            b.x = width - edge
            b.vx = -abs(b.vx) * keep
        }
    }

    private fun fall(b: HeroBody, vx: Float = 0f, vy: Float = 0f) {
        b.stopAct()
        b.vx = vx
        b.vy = vy
        b.bounces = 0
        b.tumbleMs = 0f
        b.running = false
        b.rush = false
        b.hopNext = null
        b.hopMove = Move.LEAP
        b.phase = BodyPhase.AIR
    }

    /** Lompat turun dari kartu, langsung ke lantai. */
    private fun jumpDown(b: HeroBody) {
        fall(b, (rnd.nextFloat() - 0.5f) * 60f * unit, -130f * unit)
        b.floorOnly = true
    }

    // ------------------------------------------------------------------ terbang

    private fun stepFlyer(i: Int, dtMs: Float) {
        val b = bodies[i]
        if (b.phase == BodyPhase.HELD || b.approach != null) return
        val dt = dtMs / 1000f
        b.buoy = min(1f, b.buoy + dt * 1.2f)
        if (b.glideMs > 0f) {
            b.glideMs -= dtMs
            val drag = max(0f, 1f - 1.4f * dt)
            b.vx *= drag
            b.vy *= drag
            if (b.glideMs <= 0f) flyTo(i, freeSkyX(i), laneTop + (laneBottom - laneTop) * rnd.nextFloat())
        } else {
            var wantX = 0f
            var wantY = 0f
            if (b.routing && !busy(i)) {
                val dx = b.routeX[b.routeAt] - b.x
                val dy = b.routeY[b.routeAt] - b.y
                val dist = hypot(dx, dy)
                val last = b.routeAt == b.routeLen - 1
                if (dist < (if (last) 3f else 16f) * unit) {
                    b.routeAt++
                    if (last) landRoute(i)
                } else {
                    val brake = if (last) min(1f, dist / (34f * unit)).coerceAtLeast(0.12f) else 1f
                    val speed = b.flySpeed * (if (b.running) RUN else 1f) * unit * brake
                    wantX = dx / dist * speed
                    wantY = dy / dist * speed
                }
            } else if (!busy(i)) {
                b.waitMs -= dtMs
            } else {
                b.act?.let { act ->
                    wantX = inViewX(b, act) - b.x
                    wantY = inViewY(b, act) - b.y
                }
            }
            val turn = min(1f, dt * 4f)
            b.vx += (wantX - b.vx) * turn
            b.vy += (wantY - b.vy) * turn
        }
        b.x += b.vx * dt
        b.y += b.vy * dt
        b.walked += hypot(b.vx, b.vy) * dt / unit
        bounceOffEdges(b, 0.6f)
        if (b.y > lowestFlight) {
            b.y = lowestFlight
            b.vy = -abs(b.vy) * 0.4f
        }
        if (b.y < 20f * unit) {
            b.y = 20f * unit
            b.vy = abs(b.vy) * 0.4f
        }
        if (abs(b.vx) > 6f * unit && !busy(i)) b.facingLeft = b.vx < 0f
    }

    /**
     * Adegan masa depan dan adegan jentikan lebar sekali. Tempat terdekat yang membuat gambarnya tidak terpotong tepi layar:
     * Iron Man berjalan ke sana lebih dulu, yang melayang hanyut pelan ke sana selama adegannya dan tetap di atas kepala
     * hero yang berjalan ([inViewY]).
     */
    private fun inViewX(b: HeroBody, act: HeroAct): Float {
        val left = (if (b.facingLeft) act.front else act.back) * unit
        val right = width - (if (b.facingLeft) act.back else act.front) * unit
        return if (left > right) width / 2f else b.x.coerceIn(left, right)
    }

    private fun inViewY(b: HeroBody, act: HeroAct): Float =
        max(min(b.y, floor.top - (BODY_H + act.bottom + HOVER_FOOT) * unit), skyTop - (act.top + HOVER_FOOT) * unit)

    private fun landRoute(i: Int) {
        val b = bodies[i]
        val act = b.goalAct
        b.running = false
        b.clearRoute()
        b.clearGoal()
        b.waitMs = restMs()
        if (act != null) perform(i, ActOrder(act))
    }

    internal fun flyTo(i: Int, x: Float, y: Float, run: Boolean = false) {
        val b = bodies[i]
        b.clearRoute()
        b.addPoint(x.coerceIn(FLY_EDGE * unit, max(FLY_EDGE * unit, width - FLY_EDGE * unit)), y)
        b.running = run
    }

    /** Satu putaran keliling layar: naik di satu sisi, melintas di bawah header, turun di sisi lain. */
    private fun lap(i: Int) {
        val b = bodies[i]
        val near = FLY_EDGE * unit
        val far = width - near
        val first = if (b.x < width / 2f) near else far
        val second = if (first == near) far else near
        val top = min(skyTop + 40f * unit, laneTop)
        b.clearRoute()
        b.addPoint(first, laneTop)
        b.addPoint(first, top)
        b.addPoint(second, top)
        b.addPoint(second, laneTop)
        b.addPoint(freeSkyX(i), laneTop + (laneBottom - laneTop) * rnd.nextFloat())
        b.running = true
    }

    // ------------------------------------------------------------------ turun ke lantai dan lepas landas

    /**
     * Menuju titik tepat di atas [footX] dengan lintasan yang melambat sampai diam, lalu [Move.DESCEND] mengambil alih.
     * [hurry] = dipanggil pengguna: meluncur turun lebih cepat.
     */
    private fun approach(i: Int, footX: Float, hurry: Boolean = false) {
        val b = bodies[i]
        val f = floor
        val vx = b.vx
        val vy = b.vy
        b.halt()
        val left = if (abs(footX - b.x) > 10f * unit) footX < b.x else b.facingLeft
        b.facingLeft = left
        val x = footX + (if (left) -b.moves.hoverX else b.moves.hoverX) * unit
        val y = f.topAt(footX) - b.moves.hoverY * unit
        val pace = if (hurry) 2 else 1
        val seconds = max(1f / pace, hypot(x - b.x, y - b.y) / (max(b.flySpeed, if (hurry) 60f else 0f) * 1.5f * pace * unit))
        // Tiba tepat saat gambar melayangnya kembali ke awal: gambar pertama turun menyambung tanpa loncatan.
        val round = b.moves[Move.HOVER].size
        val rest = (round - b.frame) % round
        val rounds = ceil((seconds * pace * 1000f / Move.FRAME_MS - rest) / round).toInt().coerceAtLeast(0)
        b.approach = Approach(b.x, b.y, vx, vy, x, y, footX, max(1, (rest + rounds * round + pace - 1) / pace), b.buoy)
        b.targetX = footX
        b.hurry = hurry
        b.glideMs = 0f
    }

    /** Hero terbang diminta beraksi di lantai: turun ke [footX] (atau dekat sini), dan mulai begitu ia menapak. */
    private fun comeDown(i: Int, order: ActOrder, footX: Float = nearestSpot(i)) {
        val b = bodies[i]
        val going = b.approach
        if (going == null) approach(i, footX, hurry = true) else if (!b.hurry) approach(i, going.footX, hurry = true)
        b.queued = order
    }

    /** Hero terbang [i] turun ikut bermain di sekitar [x]; sesudahnya ia lepas landas lagi atas kemauannya sendiri. false = sedang tidak bisa. */
    internal fun joinOnFoot(i: Int, x: Float): Boolean {
        val b = bodies[i]
        if (!b.aloft || !ready(i) || b.approach != null || landed() >= MAX_LANDED) return false
        b.clearGoal()
        approach(i, clampOn(floor, x), hurry = true)
        return true
    }

    /** Tempat terdekat di lantai yang tidak menimpa hero lain dan tidak di tengah aksi panjang hero lain. */
    private fun nearestSpot(i: Int): Float {
        val here = bodies[i].x.coerceIn(restLeft, restRight)
        var best = here
        var bestCost = Float.MAX_VALUE
        for (n in -8..8) {
            val x = (here + n * 14f * unit).coerceIn(restLeft, restRight)
            var room = BODY_W * unit
            for (j in roster) {
                val o = bodies[j]
                if (j != i && (!o.aloft || o.approach != null)) room = min(room, abs((if (o.moving) o.targetX else o.x) - x))
            }
            val cost = abs(x - here) + (BODY_W * unit - room) * 3f +
                if (onStage(i, x)) width else if (passesStage(i, x)) 60f * unit else 0f
            if (cost < bestCost) {
                best = x
                bestCost = cost
            }
        }
        return best
    }

    /** Sudah tepat di atas tempatnya: mulai rangkaian turun. Sejak ini x,y = titik pijaknya. */
    private fun descend(i: Int) {
        val b = bodies[i]
        val foot = b.approach?.footX ?: b.x
        val waiting = b.queued
        b.halt()
        b.queued = waiting
        b.x = foot
        b.y = floor.topAt(foot)
        b.ledge = floor.id
        b.phase = BodyPhase.DESCEND
        b.play(Move.DESCEND)
    }

    private fun touchDown(i: Int) {
        val b = bodies[i]
        b.phase = BodyPhase.STAND
        b.landings++
        b.strolled = false
        b.performed = false
        b.hurry = false
        b.waitMs = 700f + 900f * rnd.nextFloat()
        settle(i)
    }

    /** Hero terbang yang sedang berpijak naik lagi; yang masih melangkah berhenti dulu. */
    internal fun takeOff(i: Int) {
        val b = bodies[i]
        if (b.phase != BodyPhase.STAND) return
        b.phase = BodyPhase.ASCEND
        b.play(Move.ASCEND)
    }

    private fun intoTheSky(i: Int) {
        val b = bodies[i]
        b.x += (if (b.facingLeft) -b.moves.hoverX else b.moves.hoverX) * unit
        b.y -= b.moves.hoverY * unit
        b.vx = 0f
        b.vy = 0f
        b.buoy = 0f
        b.ledge = ""
        b.phase = BodyPhase.FLY
        b.play(Move.HOVER)
        val waiting = b.queued
        when {
            waiting != null -> {
                b.queued = null
                perform(i, waiting)
            }
            b.hasGoal -> flyTo(i, b.goalX, laneBottom, run = true)
            else -> flyTo(i, freeSkyX(i), laneTop + (laneBottom - laneTop) * rnd.nextFloat())
        }
    }

    /** Banyaknya hero terbang yang sedang (atau akan) berpijak. */
    private fun landed(): Int = roster.count { val b = bodies[it]; b.flyer && (!b.aloft || b.approach != null) }

    // ------------------------------------------------------------------ jaring Spider-Man

    /**
     * Menembakkan jaring lalu berayun ke sekitar [x], mendarat di antara [low] dan [high]. false = tidak ada ruang
     * untuk berayun.
     */
    private fun swingTo(i: Int, x: Float, low: Float = restLeft, high: Float = restRight): Boolean {
        val b = bodies[i]
        if (!b.webbed || b.phase != BodyPhase.STAND) return false
        val f = floor
        val left = x < b.x
        val room = (if (left) b.x - low else high - b.x) / unit
        if (room < WebSwing.MIN_DISTANCE) return false
        val swing = WebSwing.plan(
            moves = b.moves,
            distance = abs(x - b.x) / unit,
            room = room,
            ceiling = (b.y - skyTop) / unit - 6f,
            floorY = (f.top - b.y) / unit,
        ) ?: return false
        b.halt()
        b.facingLeft = left
        b.targetX = x
        b.swing = swing
        b.hopFromX = b.x
        b.hopFromY = b.y
        b.webLeft = 0
        b.phase = BodyPhase.SWING
        b.play(Move.SHOOT)
        return true
    }

    /** Ayunannya membawa ia jauh: ke sisi yang lebih lapang, di tempat paling kosong dari beberapa pilihan. */
    private fun swingGoal(i: Int): Float {
        val b = bodies[i]
        val end = if (restRight - b.x > b.x - restLeft) restRight else restLeft
        var best = end
        var widest = -1f
        repeat(5) {
            val x = b.x + (end - b.x) * (0.55f + 0.45f * rnd.nextFloat())
            val near = roster.minOf { j -> if (j == i) Float.MAX_VALUE else abs(bodies[j].x - x) }
            if (near > widest) {
                best = x
                widest = near
            }
        }
        return best
    }

    private fun swingStep(i: Int) {
        val b = bodies[i]
        val s = b.swing ?: return fall(b)
        val dir = if (b.facingLeft) -unit else unit
        val flying = s.step()
        b.x = b.hopFromX + dir * s.x
        b.y = b.hopFromY + unit * s.y
        b.show(s.move, s.frame)
        when (s.stage) {
            WebSwing.Stage.SHOOT -> if (s.reach > 0f) {
                val handX = b.hopFromX + dir * s.handX
                val handY = b.hopFromY + unit * s.handY
                val tipX = b.hopFromX + dir * s.anchorX
                val tipY = b.hopFromY + unit * s.anchorY
                b.web.set(handX, handY, handX + (tipX - handX) * s.reach, handY + (tipY - handY) * s.reach, stuck = s.reach >= 1f)
            }
            WebSwing.Stage.SWING -> {
                b.web.set(
                    b.hopFromX + dir * s.handX, b.hopFromY + unit * s.handY,
                    b.hopFromX + dir * s.anchorX, b.hopFromY + unit * s.anchorY, stuck = true,
                )
                b.webLeft = WEB_FADE_FRAMES
            }
            WebSwing.Stage.FLIGHT -> dropWeb(b)
        }
        if (flying && (s.stage != WebSwing.Stage.FLIGHT || b.y < floor.topAt(b.x))) return
        b.swing = null
        b.web.visible = false
        b.walked += abs(b.x - b.hopFromX) / unit
        b.ledge = floor.id
        b.x = clampOn(floor, b.x)
        if (abs(floor.topAt(b.x) - b.y) > MISSED_FLOOR * unit) {
            // Lantainya berpindah selagi ia berayun: satu loncatan lagi untuk menyusulnya.
            startHop(i, floor.id, at = b.x, crouch = false)
            return
        }
        b.y = floor.topAt(b.x)
        b.phase = BodyPhase.STAND
        b.waitMs = 900f + 1_200f * rnd.nextFloat()
        b.play(Move.TOUCHDOWN)
        onLand(i)
    }

    /** Jaring yang dilepas tertarik kembali ke titik tempelnya dalam beberapa gambar, lalu hilang. */
    private fun dropWeb(b: HeroBody) {
        val w = b.web
        if (!w.visible) return
        if (--b.webLeft <= 0) {
            w.visible = false
            return
        }
        val keep = b.webLeft.toFloat() / (b.webLeft + 1)
        w.set(w.tipX + (w.handX - w.tipX) * keep, w.tipY + (w.handY - w.tipY) * keep, w.tipX, w.tipY, stuck = true)
    }

    /** Dibawa jari: tergantung dan terayun pada jaring pendek. */
    private fun hang(b: HeroBody, rope: WebHang, dt: Float) {
        rope.step(dt)
        val clip = b.moves[Move.SWING]
        if (abs(rope.speed) > 60f) b.facingLeft = rope.speed < 0f
        val side = if (b.facingLeft) -1f else 1f
        val frame = WebSwing.poseAt(rope.angle * side, clip.size)
        b.show(Move.SWING, frame)
        b.x = (rope.handX - side * clip.handX(frame)) * unit
        b.y = (rope.handY - clip.handY(frame)) * unit
        b.web.set(rope.handX * unit, rope.handY * unit, rope.tipX * unit, rope.tipY * unit, stuck = true)
    }

    // ------------------------------------------------------------------ keputusan sendiri

    private fun restMs(): Float =
        (if (quiet) 3_000f else 420f) + rnd.nextFloat() * (if (quiet) 4_600f else 1_500f)

    private fun think(i: Int) {
        val b = bodies[i]
        if (mourn(i)) return
        // Berdiri di tengah aksi panjang hero lain: tidak menunggu istirahatnya selesai untuk menyingkir.
        if (b.waitMs > REACTION_MS && i != seer && i != speaker && !busy(i) && onStage(i, b.x)) b.waitMs = REACTION_MS * rnd.nextFloat()
        if (b.waitMs > 0f || busy(i) || b.hasGoal || b.moving || play.controls(i)) return
        if (b.phase != BodyPhase.STAND && b.phase != BodyPhase.FLY) return
        if (b.phase == BodyPhase.STAND && b.move != Move.STAND) return // masih menapak atau bangkit
        if (b.glideMs > 0f || assembleUntilMs > 0f || inDuet(i) || b.queued != null) return
        val here = if (b.aloft) null else ledge(b.ledge) ?: return
        if (here?.kind == LedgeKind.CARD) {
            jumpDown(b)
            return
        }
        if (onStage(i, b.x) && stepAside(i)) return
        val star = star()
        if (star >= 0 && mode != DesktopMode.WALK && abs(bodies[star].x - b.x) < AUDIENCE * unit &&
            (b.aloft == bodies[star].aloft || rnd.nextFloat() < 0.4f)
        ) {
            // Ada adegan di dekatnya: berhenti sebentar dan menonton. Yang tampil jauh di atas hanya dilirik sesekali.
            if (!b.aloft) b.facingLeft = bodies[star].x < b.x
            b.waitMs = 600f
            return
        }
        if (mode == DesktopMode.REST) {
            when {
                b.flyer && !b.aloft -> takeOff(i)
                !b.aloft && rnd.nextFloat() < (if (quiet) 0.2f else 0.45f) && relax(i) -> Unit
                rnd.nextFloat() < 0.4f -> b.facingLeft = !b.facingLeft
            }
            b.waitMs = 3_000f + 4_000f * rnd.nextFloat()
            return
        }
        val r = rnd.nextFloat()
        when {
            b.aloft -> thinkFlyer(i, r)
            b.flyer -> thinkLanded(i, r)
            here?.kind == LedgeKind.BUTTON -> thinkOnButton(i, here, r)
            else -> thinkOnFloor(i, r)
        }
    }

    private fun thinkFlyer(i: Int, r: Float) {
        if (mode == DesktopMode.AUTO && !quiet && nowMs >= nextLapMs && roster.none { bodies[it].flyer && bodies[it].running }) {
            nextLapMs = nowMs + LAP_GAP_MS * (0.8f + 0.5f * rnd.nextFloat())
            lap(i)
        } else if (nowMs >= nextLandingMs && r < 0.7f && landed() < MAX_LANDED && isTurnToLand(i)) {
            nextLandingMs = nowMs + LANDING_GAP_MS * (0.7f + 0.6f * rnd.nextFloat())
            approach(i, freeFloorX(i))
        } else {
            flyTo(i, freeSkyX(i), laneTop + (laneBottom - laneTop) * rnd.nextFloat())
        }
    }

    /** Memainkan gaya santainya. false = sudah cukup banyak yang bergaya. */
    private fun relax(i: Int): Boolean {
        val styles = roster.count { (bodies[it].act ?: bodies[it].next)?.kind.let { k -> k == ActKind.STYLE || k == ActKind.DANCE } }
        if (bodies[i].acts[ActKind.STYLE] == null || styles >= MAX_STYLES) return false
        // Ada musik: kadang ikut joget, bukan sekadar bergaya.
        val dances = music && !quiet && ActKind.DANCE in bodies[i].acts && rnd.nextFloat() < 0.5f
        perform(i, ActOrder(AnimType.SPECIAL, kind = if (dances) ActKind.DANCE else ActKind.STYLE))
        return true
    }

    /** Beraksi atas kemauan sendiri, bergiliran supaya panggungnya tidak penuh. false = nanti saja. */
    private fun showOff(i: Int): Boolean {
        if (mode != DesktopMode.AUTO || quiet || !stageFree()) return false
        perform(i, ActOrder(if (rnd.nextFloat() < 0.5f) AnimType.ATTACK else AnimType.SPECIAL))
        return true
    }

    /** Tidak ada jurus atau adegan yang sedang dimainkan (serangan cepat dan gaya santai tidak dihitung). */
    private fun stageFree(): Boolean = roster.none { performing(it) != null }

    /** Aksi besar yang sedang (atau segera) dimainkan hero [i]; null bila tidak ada. */
    private fun performing(i: Int): HeroAct? = (bodies[i].act ?: bodies[i].next)?.takeIf { it.kind.ownsStage }

    /** Bergantian: yang sudah turun lebih sering daripada yang lain menunggu gilirannya. */
    private fun isTurnToLand(i: Int): Boolean {
        val fewest = roster.minOf { if (bodies[it].flyer) bodies[it].landings else Int.MAX_VALUE }
        return bodies[i].landings <= fewest + 1
    }

    /** Hero terbang yang sedang berpijak: jalan-jalan dulu, biasanya memamerkan sesuatu, lalu kapan saja terbang lagi. */
    private fun thinkLanded(i: Int, r: Float) {
        val b = bodies[i]
        when {
            !b.strolled -> {
                b.strolled = true
                stroll(i)
            }
            mode == DesktopMode.AUTO && !b.performed && (r < 0.40f && showOff(i) || r < 0.75f && relax(i)) -> Unit
            r < 0.52f -> stroll(i)
            r < (if (quiet) 0.70f else 0.88f) -> takeOff(i)
            else -> {
                b.facingLeft = !b.facingLeft
                b.waitMs = restMs()
            }
        }
    }

    private fun thinkOnButton(i: Int, here: Ledge, r: Float) {
        val b = bodies[i]
        val next = if (r < 0.30f) freeButton(i, here) else null
        when {
            next != null -> startHop(i, next.id)
            b.webbed && r < 0.60f && swingTo(i, swingGoal(i)) -> Unit
            r < 0.72f || mode == DesktopMode.WALK -> startHop(i, floor.id)
            r < 0.94f && relax(i) -> Unit
            else -> {
                b.facingLeft = !b.facingLeft
                b.waitMs = restMs()
            }
        }
    }

    private fun thinkOnFloor(i: Int, r: Float) {
        val b = bodies[i]
        val button = if (r in 0.56f..0.70f) freeButton(i, floor) else null
        // Malam atau hemat baterai: lebih banyak diam. Ditinggal menganggur atau ada musik: lebih sering bergaya daripada berjalan.
        val walks = if (quiet) 0.30f else if (music || idleMs > IDLE_MS) 0.56f else 0.70f
        val poses = if (quiet) 0.50f else 0.84f
        when {
            button != null -> {
                // Jalan dulu ke titik ancang-ancang di samping tombol, baru meloncat naik.
                val f = floor
                val side = if (b.x <= button.center) -1f else 1f
                val start = button.center + side * TAKEOFF * unit
                if (walkTo(i, start, f.left + MARGIN * unit, f.right - MARGIN * unit)) {
                    b.hopNext = button.id
                } else {
                    startHop(i, button.id)
                }
            }
            b.webbed && r < 0.34f && swingTo(i, swingGoal(i)) -> Unit
            r < walks || mode == DesktopMode.WALK -> stroll(i, run = r < 0.12f)
            r < poses && relax(i) -> Unit
            r in 0.84f..0.96f && showOff(i) -> Unit
            r < 0.92f && !quiet -> stroll(i)
            else -> {
                b.facingLeft = !b.facingLeft
                b.waitMs = restMs()
            }
        }
    }

    /** Jalan ke tempat yang lapang, berhenti di luar jangkauan tombol. */
    private fun stroll(i: Int, run: Boolean = false) {
        if (!walkTo(i, freeFloorX(i), restLeft, restRight, run)) bodies[i].waitMs = if (quiet) restMs() else 300f + 500f * rnd.nextFloat()
    }

    internal fun freeFloorX(i: Int): Float = roomiest(i, restLeft, restRight) {
        it.approach != null || (!it.aloft && (it.ledge == floor.id || it.phase == BodyPhase.SWING))
    }

    private fun freeSkyX(i: Int): Float = roomiest(i, skyLeft, skyRight) { it.aloft && it.approach == null }

    /**
     * Tujuan yang paling lapang dari beberapa calon acak. Ruang kosong selebar satu hero diutamakan, baru jarak tempuh,
     * supaya hero menyebar dan tetap benar-benar berpindah. Tempat hero lain sedang beraksi panjang dihindari, dan
     * tidak dilewati.
     */
    private inline fun roomiest(i: Int, left: Float, right: Float, sameLane: (HeroBody) -> Boolean): Float {
        val b = bodies[i]
        val span = right - left
        var best = b.x.coerceIn(left, right)
        var bestScore = -1f
        repeat(12) {
            val x = left + span * rnd.nextFloat()
            var room = span
            for (j in roster) {
                val o = bodies[j]
                if (j == i || !sameLane(o)) continue
                val at = when {
                    o.approach != null || o.phase == BodyPhase.WALK || o.phase == BodyPhase.SWING -> o.targetX
                    o.routing -> o.routeX[o.routeLen - 1]
                    else -> o.x
                }
                room = min(room, abs(x - at))
            }
            val comfort = (if (b.aloft) 56f else 34f) * unit
            val score = min(room, comfort) * 3f + min(abs(x - b.x), 110f * unit) * 0.4f -
                if (onStage(i, x)) width * 2f else if (passesStage(i, x)) width else 0f
            if (score > bestScore) {
                bestScore = score
                best = x
            }
        }
        return best
    }

    /** Tombol kosong yang terjangkau sekali loncat dari [from]. */
    private fun freeButton(i: Int, from: Ledge): Ledge? {
        val free = ledges.filter { l ->
            l.kind == LedgeKind.BUTTON && l.id != from.id && from.top - l.top in 0f..(MAX_CLIMB * unit) &&
                (from.kind == LedgeKind.FLOOR || abs(l.center - from.center) < MAX_LEAP * unit) &&
                roster.none { j ->
                    val o = bodies[j]
                    j != i && (o.ledge == l.id || o.hopNext == l.id || (o.phase == BodyPhase.HOP && o.hopTo == l.id))
                }
        }
        return if (free.isEmpty()) null else free[rnd.nextInt(free.size)]
    }

    /** Mainkan [type] dengan cara terbaik yang dimiliki hero ini. */
    fun act(i: Int, type: AnimType, aim: Boolean = true) = perform(i, ActOrder(type, aim = aim))

    /**
     * Menjalankan [order]. Hero pindah dulu ke tempat yang cocok untuk aksinya: hero terbang turun ke lantai untuk
     * jurusnya, Doctor Strange melayang untuk adegannya, dan yang di atas tombol turun dulu. Hero yang sedang
     * melangkah menghentikan langkahnya dulu (dipercepat), yang di udara menunggu menapak, dan yang sedang beraksi
     * menyelesaikan aksinya dulu (dipercepat), jadi badannya tidak pernah meloncat dari tengah gerakan.
     *
     * MOVEMENT = benar-benar bergerak: hero terbang keliling layar, Spider-Man berayun, yang lain meloncat di tempat.
     */
    fun perform(i: Int, order: ActOrder) {
        if (i !in roster || i == held) return
        // Yang diminta pengguna didahulukan; gaya yang ia pilih sendiri sebelum Iron Man hilang tidak membatalkan dukanya.
        if (order.asked) vigil?.spots?.remove(i)
        val b = bodies[i]
        if (b.act != null) {
            b.clearGoal()
            b.queued = order
            return
        }
        when (b.phase) {
            BodyPhase.WALK -> {
                b.clearGoal()
                b.hopNext = null
                b.halves = 0
                b.rush = true
                b.queued = order
                return
            }
            BodyPhase.HOP, BodyPhase.AIR, BodyPhase.SWING, BodyPhase.DESCEND, BodyPhase.ASCEND, BodyPhase.FLOAT -> {
                b.clearGoal()
                b.queued = order
                return
            }
            else -> Unit
        }
        val act = pick(i, order)
        if (act?.kind == ActKind.MIND && !(duetOn && duet?.touching == true)) {
            // Spider-Man dijemput dulu. Kalau ia baru saja sibuk, adegan berikutnya yang tampil.
            if (canMeet(i)) startDuet(HeroStageMath.MIND_DUET, order.asked) else nextShow(i)?.let { perform(i, order.copy(kind = it)) }
            return
        }
        val inTheAir = b.flyer && (act == null || act.kind == ActKind.SCENE || act.kind == ActKind.AIR)
        if (inTheAir != b.aloft) {
            b.clearGoal()
            if (b.aloft) {
                comeDown(i, order)
            } else {
                b.stopAct()
                b.queued = order
                takeOff(i)
            }
            return
        }
        if (act?.kind?.ownsStage == true && !b.aloft && b.ledge != floor.id) {
            b.clearGoal()
            if (ledge(b.ledge)?.kind == LedgeKind.CARD) jumpDown(b) else startHop(i, floor.id)
            b.queued = order
            return
        }
        // Armada Iron Man selebar separuh layar, dan cerita hero lain tidak kalah lebar: dari tepi ia berjalan dulu ke tempat yang memuat semuanya.
        if ((act?.kind == ActKind.SCENE || act?.kind == ActKind.STORY) && !b.aloft && mode != DesktopMode.REST) {
            val x = inViewX(b, act)
            if (abs(x - b.x) > GOAL_SLACK * unit && walkIntoView(i, act, x)) {
                b.clearGoal()
                b.queued = order
                return
            }
        }
        val vx = b.vx
        val vy = b.vy
        b.halt()
        if (b.aloft) {
            // Yang sedang terbang melambat dulu, tidak berhenti mendadak.
            b.vx = vx
            b.vy = vy
        }
        b.waitMs = restMs()
        if (act == null) {
            move(i, order.type)
            return
        }
        b.prepare(act, order)
        library.request(act)
        if (act.kind.ownsStage) makeRoom(i)
    }

    /** Berjalan ke [x]. Kalau layarnya lega, sedikit lebih ke dalam: ia berhenti dengan langkah penuh, jadi tidak selalu tepat di [x]. */
    private fun walkIntoView(i: Int, act: HeroAct, x: Float): Boolean {
        val edge = (max(act.front, act.back) + STEP_SLACK) * unit // ia bisa berbalik arah untuk berjalan ke sana
        val goal = if (width > 2f * edge) x.coerceIn(edge, width - edge) else x
        return walkTo(i, goal, floor.left + MARGIN * unit, floor.right - MARGIN * unit, run = true)
    }

    /** Aksi tanpa gambar sendiri: hero terbang keliling layar, Spider-Man berayun, yang lain meloncat di tempat. */
    private fun move(i: Int, type: AnimType) {
        val b = bodies[i]
        if (type == AnimType.ULTIMATE) b.sceneNext = true
        if (b.aloft) {
            lap(i)
            return
        }
        b.play(Move.STAND)
        if (!b.webbed) {
            startHop(i, b.ledge)
            return
        }
        webAct(i, type)
        onAct(i, type)
    }

    /** Gambar yang cocok untuk [order]; null = benar-benar berpindah tempat ([move]). */
    private fun pick(i: Int, order: ActOrder): HeroAct? {
        val b = bodies[i]
        val type = order.type
        if (type == AnimType.MOVEMENT) return null
        val show = b.acts[ActKind.SCENE] ?: b.acts[ActKind.ARMS]
        val next = nextShow(i)?.let(b.acts::get)
        val skill = b.acts[ActKind.SKILL]
        return when {
            order.kind == ActKind.SCENE || order.kind == ActKind.ARMS -> show
            order.kind != null -> b.acts[order.kind]
            order.short -> quick(b, type)
            type == AnimType.ULTIMATE && b.sceneNext && next != null -> next
            b.webbed && type != AnimType.SPECIAL -> null // berayun ke seberang
            type == AnimType.ULTIMATE -> b.acts[ActKind.FINALE] ?: skill
            type == AnimType.ATTACK -> quick(b, type)
            // Hero yang punya spesial di lembar gerakannya bergantian dengan jurusnya.
            else -> skill.takeIf { b.skillNext } ?: b.acts[ActKind.SPECIAL] ?: skill
        }
    }

    /** Adegan panjang berikutnya. Yang berdua hanya bila lawan mainnya sedang bebas. */
    private fun nextShow(i: Int): ActKind? = bodies[i].nextShow { it.partner == null || canMeet(i) }

    private fun canMeet(i: Int): Boolean =
        duet == null && play.game == null && assembleUntilMs <= 0f && vigil == null && ready(i) && ready(heroes.indexOf(HeroStageMath.MIND_DUET.partner.heroId))

    /** Serangan cepat; yang sedang terbang melakukannya di udara. */
    private fun quick(b: HeroBody, type: AnimType): HeroAct? = when {
        b.aloft -> b.acts[ActKind.AIR]
        type == AnimType.SPECIAL -> b.acts[ActKind.SPECIAL]
        type == AnimType.ULTIMATE -> b.acts[ActKind.FINALE]
        else -> null
    } ?: b.acts[ActKind.QUICK]

    /**
     * Hero ditap. [HeroStageMath.TapMove.QUICK] = serangan cepat, bergantian dengan spesialnya (yang punya di lembar
     * gerakannya) atau dengan gerak badannya: meloncat, berayun, atau terbang keliling layar.
     */
    fun tapped(i: Int, move: HeroStageMath.TapMove) {
        if (i !in roster || i == held || play.tapped(i)) return
        val b = bodies[i]
        // Sudah dipanggil turun untuk beraksi: tap cepat berikutnya tidak menyuruhnya terbang lagi.
        if (move == HeroStageMath.TapMove.QUICK && b.approach != null && b.queued?.asked == true) return
        perform(
            i,
            when (move) {
                HeroStageMath.TapMove.SKILL ->
                    ActOrder(AnimType.SPECIAL, asked = true, kind = skillOf(b))
                HeroStageMath.TapMove.QUICK -> {
                    b.quickTurn = !b.quickTurn
                    when {
                        b.quickTurn -> ActOrder(AnimType.ATTACK, short = true, asked = true)
                        ActKind.SPECIAL in b.acts -> ActOrder(AnimType.SPECIAL, short = true, asked = true)
                        b.webbed -> ActOrder(AnimType.ATTACK, asked = true)
                        else -> ActOrder(AnimType.MOVEMENT, asked = true)
                    }
                }
                HeroStageMath.TapMove.STYLE -> ActOrder(AnimType.SPECIAL, asked = true, kind = ActKind.STYLE)
                HeroStageMath.TapMove.FINALE -> ActOrder(AnimType.ULTIMATE, asked = true)
            },
        )
    }

    /** Jari menyentuh layar di mana saja. */
    fun touched() {
        idleMs = 0f
    }

    /** Jari turun di atas hero ini: gambar jurus dan serangan cepatnya mulai dimuat sebelum tapnya selesai. */
    fun getReady(i: Int) {
        val b = bodies.getOrNull(i) ?: return
        (b.acts[ActKind.SKILL] ?: b.acts[ActKind.ARMS])?.let(library::request)
        quick(b, AnimType.ATTACK)?.let(library::request)
    }

    // ------------------------------------------------------------------ memutar aksi

    /**
     * Aksi yang menunggu dimulai begitu gambarnya dimuat dan napas hero kembali ke gambar pertama, jadi badannya
     * menyambung tanpa loncatan. Yang diminta pengguna dan yang serentak tidak menunggu: sisa napasnya dilewati dengan cepat.
     * true = tick ini sudah terpakai.
     */
    private fun cueUp(i: Int): Boolean {
        val b = bodies[i]
        val act = b.next ?: return false
        if (act.kind.partner != null && !(duetOn && duet?.touching == true && withPartner(i, act))) {
            quit(i) // lawan mainnya pergi sebelum mulai
            return false
        }
        if (b.move != (if (b.aloft) Move.HOVER else Move.STAND)) return false // masih menapak atau bangkit
        val state = library.request(act)
        if (state == ActState.LOADING && ++b.nextTicks <= ACT_PATIENCE) return false
        if (state != ActState.READY) {
            // Gambarnya tidak bisa dimuat: ia tetap bergerak dengan sheet geraknya.
            val order = b.order
            b.stopAct()
            if (order != null && order.kind != ActKind.STYLE) perform(i, ActOrder(AnimType.MOVEMENT, asked = order.asked))
            return true
        }
        val rush = b.order?.let { it.asked || it.short } == true
        var left = if (rush) BREATH_SKIP else 0
        while (b.frame != 0 && left-- > 0) b.skip()
        if (b.frame != 0) return rush
        if (!waitsForPartner(i) && !play.holds(i)) begin(i)
        return true
    }

    /** Tinggal mulai: gambarnya sudah dimuat dan napasnya di gambar pertama. Yang masih melayang atau melangkah ([HeroBody.queued]) belum siap. */
    private fun cued(b: HeroBody): Boolean =
        b.queued == null && b.next?.let { b.frame == 0 && library.request(it) == ActState.READY } ?: true

    /** Dalam duet keduanya menunggu sampai sama-sama siap, lalu mulai dengan selisih tepat [HeroStageMath.Duet.delay] tick. */
    private fun waitsForPartner(i: Int): Boolean {
        val d = duet ?: return false
        if (!duetOn || nowMs > duetDeadlineMs || !inDuet(i)) return false
        if (duetFrame < 0) {
            val ready = cued(bodies[heroes.indexOf(d.lead.heroId)]) && cued(bodies[heroes.indexOf(d.partner.heroId)])
            if (!ready) return true
            duetFrame = frameNo + 1
        }
        return frameNo < duetFrame + if (heroes[i] == d.partner.heroId) d.delay else 0
    }

    private fun begin(i: Int) {
        val b = bodies[i]
        val act = b.next ?: return
        val order = b.order ?: return
        if (order.aim && (!b.aloft || act.kind == ActKind.AIR)) {
            val ahead = (if (b.facingLeft) b.x else width - b.x) / unit
            if (ahead < act.front && ahead < width / unit / 2f) b.facingLeft = !b.facingLeft
            // Adegan jubahnya diawali berjalan menjauh ke belakang: jangan sampai keluar layar.
            else if (act.kind == ActKind.CLOAK && width / unit - ahead < act.back) b.facingLeft = !b.facingLeft
        }
        if (act.isShow) {
            b.sceneNext = false
            b.lastShow = act.kind
            nextSceneMs = nowMs + SCENE_GAP_MS
        } else if (order.type == AnimType.ULTIMATE) {
            b.sceneNext = true
        }
        if (act.kind == ActKind.SKILL) b.skillNext = false
        if (act.kind == ActKind.SPECIAL) b.skillNext = true
        b.begin()
        if (act.kind != ActKind.STYLE) onAct(i, order.type)
        // Selama bermain bersama, yang lain tidak dipanggil berduka.
        if (act.kind == ActKind.SCENE && heroes[i] == HeroStageMath.ID_IRON_MAN && play.game == null) callMourners(i, order.asked)
    }

    /** Lawan main hero [i] dalam adegan berdua. */
    private fun mate(i: Int): HeroBody = HeroStageMath.MIND_DUET.let { bodies[heroes.indexOf(if (heroes[i] == it.lead.heroId) it.partner.heroId else it.lead.heroId)] }

    /** Lawan mainnya masih memainkan (atau menunggu) bagian pasangan [act]. */
    private fun withPartner(i: Int, act: HeroAct): Boolean = mate(i).let { it.act ?: it.next }?.kind == act.kind.partner

    /** Berhenti di tengah jalan: kembali berdiri, lalu mengerjakan yang tertunda. */
    private fun quit(i: Int) {
        val b = bodies[i]
        b.stopAct()
        b.waitMs = restMs()
        settle(i)
    }

    /** Satu tick aksi. Bila ada yang menunggu, atau gayanya menghalangi yang sedang tampil, sisanya dipercepat, bukan dipotong. */
    private fun playAct(i: Int) {
        val b = bodies[i]
        val now = b.act ?: return
        val mate = if (now.kind.partner != null) mate(i) else null
        if (mate != null && !withPartner(i, now)) {
            // Selesai bersama, atau salah satunya diangkat pengguna: tangannya tidak boleh memegang udara.
            if (now.kind == ActKind.HELD) finish(i) else quit(i)
            return
        }
        val hurry = b.queued != null || b.hasGoal || (now.kind == ActKind.STYLE && onStage(i, b.x)) || mate != null && (mate.queued != null || mate.hasGoal)
        // Yang dipegang mengikuti yang memegang, gambar demi gambar.
        var ticks = if (now.kind == ActKind.HELD && mate != null) mate.actAge - b.actAge else if (hurry) ACT_RUSH else 1
        while (ticks-- > 0) {
            val loop = if (hurry) null else holdOn(i)
            if (loop == null && b.act?.kind == ActKind.MOURN && (hurry || frameNo >= riseFrame + i * 5 % RISE_SPREAD)) b.leaveLoop()
            if (!b.stepAct(loop)) continue
            val act = b.act
            if (act == null) {
                finish(i)
                return
            }
            for (mark in act.marks) if (mark.frame == b.actFrame) when {
                mark.talks -> talk(i, mark)
                act.kind == ActKind.KICK -> play.kicked(i)
                else -> thump(i, mark.quake)
            }
        }
    }

    private fun finish(i: Int) {
        val b = bodies[i]
        val done = b.order
        val waiting = b.queued
        b.stopAct()
        b.performed = true
        b.play(if (b.aloft) Move.HOVER else Move.STAND)
        if (done != null && done.asked && done.type == AnimType.ULTIMATE) {
            // Kejutan: setelah tinju Hulk mengguncang layar, semua hero ikut menyerang.
            if (heroes[i] == HeroStageMath.ID_HULK) rally(i) else cheer(i)
        }
        if (waiting != null) {
            b.queued = null
            perform(i, waiting)
        } else if (done?.kind == ActKind.MOURN && b.flyer && landed() > MAX_LANDED) {
            takeOff(i) // selesai berduka, yang terbang kembali ke langit
        }
    }

    /**
     * Benturan. Lantai yang dihantam bergelombang, dan hero yang berpijak di dekatnya terpental saat gelombangnya lewat.
     * Pamungkas yang diminta pengguna setingkat lebih keras: tinju Hulk mengguncang satu layar.
     */
    private fun thump(i: Int, strength: Int) {
        val b = bodies[i]
        // Di atas tombol atau di udara tidak ada lantai yang bergelombang.
        val quake = if (b.ledge == floor.id) strength else 0
        val power = if (quake > 0 && isFinale(i)) quake + 1 else quake
        val x = b.x + (b.actX + (if (b.facingLeft) -STRIKE else STRIKE)) * unit
        onThump(i, x, power)
        if (power <= 0) return
        val reach = QUAKE_REACH[power] * unit
        for (j in roster) {
            val o = bodies[j]
            val far = abs(o.x - x)
            if (j == i || far > reach || !standsOnFloor(j)) continue
            o.bump = power * 4.5f * (1f - 0.65f * far / reach)
            o.bumpMs = far / (QUAKE_SPEED * unit) * 1000f
        }
    }

    /** Bisa terpental: kedua kakinya di lantai dan tidak sedang beraksi. Hero terbang meredamnya sendiri. */
    private fun standsOnFloor(i: Int): Boolean {
        val b = bodies[i]
        return !b.flyer && i != held && !busy(i) && b.ledge == floor.id && (b.phase == BodyPhase.STAND || b.phase == BodyPhase.WALK)
    }

    /** Pamungkas yang diminta pengguna selesai: yang lain bersorak, meloncat-loncat kecil menghadap jagoannya. */
    internal fun cheer(i: Int) {
        for (j in roster) {
            val o = bodies[j]
            if (j == i || o.phase != BodyPhase.STAND || !standsOnFloor(j)) continue
            o.facingLeft = bodies[i].x < o.x
            o.waitMs = max(o.waitMs, 900f)
            o.bump = 6f + 5f * rnd.nextFloat()
            o.bumpMs = 420f * rnd.nextFloat()
        }
    }

    /** Semua hero yang bebas ikut menyerang serentak. */
    private fun rally(i: Int) {
        for (j in roster) if (j != i && ready(j) && bodies[j].phase != BodyPhase.WALK) perform(j, ActOrder(AnimType.ATTACK, short = true))
    }

    /** Hero yang sedang (atau segera) memainkan adegan atau jurus yang diminta pengguna; -1 bila tidak ada. */
    private fun star(): Int = roster.firstOrNull { i ->
        val b = bodies[i]
        val act = performing(i)
        act != null && (act.isShow || b.order?.asked == true)
    } ?: -1

    /** Hero lain yang jurus atau adegannya (sedang atau segera dimainkan) berlangsung di sekitar [x]; -1 bila tidak ada. */
    private fun performerAt(i: Int, x: Float): Int = roster.firstOrNull { j ->
        j != i && performing(j) != null && (!bodies[j].aloft || bodies[i].aloft) && abs(stageX(j) - x) < stageHalf(j)
    } ?: -1

    private fun onStage(i: Int, x: Float): Boolean = performerAt(i, x) >= 0

    /** Dari tempatnya sekarang, hero [i] harus lewat di depan hero lain yang sedang beraksi panjang untuk sampai ke [x]. */
    private fun passesStage(i: Int, x: Float): Boolean = roster.any { j ->
        j != i && performing(j) != null && (!bodies[j].aloft || bodies[i].aloft) && enters(j, bodies[i].x, x)
    }

    private fun enters(star: Int, from: Float, to: Float): Boolean =
        abs(to - stageX(star)) < stageHalf(star) || (from - stageX(star)) * (to - stageX(star)) < 0f

    private fun stageHalf(i: Int): Float = when {
        bodies[i].aloft -> SKY_STAGE
        performing(i)?.kind == ActKind.STORY -> STORY_STAGE
        else -> FLOOR_STAGE
    } * unit

    private fun stageX(i: Int): Float {
        val b = bodies[i]
        val act = b.act ?: b.next
        return if (act != null && b.aloft) inViewX(b, act) else b.x
    }

    /**
     * Memberi tempat bagi yang sedang beraksi: berlari kecil atau meloncat ke samping, dan yang di udara terbang menjauh.
     * false = tidak ada tempat lain.
     */
    private fun stepAside(i: Int): Boolean {
        val b = bodies[i]
        val star = performerAt(i, b.x)
        if (star < 0) return false
        if (b.aloft) {
            flyTo(i, skyBeside(star, b.x), b.y, run = true)
            return true
        }
        val x = nearestSpot(i)
        if (b.ledge != floor.id || onStage(i, x)) return false
        when {
            walkTo(i, x, restLeft, restRight, run = true) -> Unit
            b.flyer -> takeOff(i)
            else -> startHop(i, floor.id, at = x)
        }
        return true
    }

    /** Titik di udara tepat di luar panggung [star], di sisi [from] bila masih muat di layar. */
    private fun skyBeside(star: Int, from: Float): Float {
        val left = stageX(star) - stageHalf(star) - 24f * unit * rnd.nextFloat()
        val right = stageX(star) + stageHalf(star) + 24f * unit * rnd.nextFloat()
        val roomLeft = left >= FLY_EDGE * unit
        val roomRight = right <= width - FLY_EDGE * unit
        return if (roomLeft && (from < stageX(star) || !roomRight)) left else if (roomRight || from >= stageX(star)) right else left
    }

    /** [i] segera beraksi panjang: yang sedang menuju ke sana, atau hendak lewat di depannya, berhenti di luar panggungnya. */
    private fun makeRoom(i: Int) {
        val at = stageX(i)
        val half = stageHalf(i)
        for (j in roster) {
            val o = bodies[j]
            if (j == i || j == held || j == seer || j == speaker || busy(j) || inDuet(j)) continue
            if (o.hasGoal || o.queued != null || o.hopNext != null || (bodies[i].aloft && !o.aloft)) continue
            if (o.phase == BodyPhase.WALK && enters(i, o.x, o.targetX)) {
                val edge = if (o.x < at) at - half - 6f * unit else at + half + 6f * unit
                redirect(o, if (abs(o.x - at) < half) nearestSpot(j) else edge, run = true)
            } else if (o.phase == BodyPhase.FLY && o.routing && enters(i, o.x, o.routeX[o.routeLen - 1])) {
                flyTo(j, skyBeside(i, o.x), o.y)
            }
        }
    }

    /** Aksi yang diminta pengguna sebagai pamungkas (lima tap cepat). */
    private fun isFinale(i: Int): Boolean =
        bodies[i].act != null && bodies[i].order?.let { it.asked && it.type == AnimType.ULTIMATE } == true

    /** Semua aksi Spider-Man memakai badannya sendiri: salto, berayun, atau menyeberang lalu kembali. */
    private fun webAct(i: Int, type: AnimType) {
        val b = bodies[i]
        val far = if (b.x < (restLeft + restRight) / 2f) restRight else restLeft
        val swung = type != AnimType.SPECIAL && swingTo(i, if (type == AnimType.ATTACK) (b.x + far) / 2f else far)
        if (!swung) startHop(i, b.ledge, at = b.x, flip = true) else b.swingAgain = type == AnimType.ULTIMATE
    }

    // ------------------------------------------------------------------ berduka untuk Iron Man

    /** [star] = Iron Man, [spots] = tempat berlutut tiap hero yang ikut, [asked] = adegannya diminta pengguna. */
    private class Vigil(val star: Int, val asked: Boolean, val spots: MutableMap<Int, Float>) {
        /** Iron Man sudah hancur jadi partikel: ruang di sekitarnya aman didatangi. */
        var gone = false

        /** Semuanya sudah berdoa: Iron Man boleh kembali. */
        var over = false

        /** Paling lambat doanya dimulai, lalu kapan giliran doa berikutnya. */
        var nextMs = 0f
        var praying = false
        val prayed = HashSet<Int>()

        /** Yang sedang mendapat giliran, dan sisa kalimatnya untuk balon berikutnya. */
        var turn = -1
        var rest = emptyList<String>()
        val turnMs = (PRAYERS_MS / spots.size.coerceAtLeast(1)).coerceIn(MIN_PRAYER_MS, MAX_PRAYER_MS)
    }

    /**
     * Adegan pengorbanan dimulai: tiap hero mendapat tempat di kiri atau kanan Iron Man, sebanyak ruang di sisi itu, dan
     * tidak perlu saling melewati, kecuali Spider-Man yang selalu paling dekat dengannya. Mode Santai: mereka menyingkir dan menonton seperti biasa, lalu berlutut di tempatnya.
     */
    private fun callMourners(i: Int, asked: Boolean) {
        val at = bodies[i].x
        val others = roster.filter { it != i && it != held && it != seer && it != guest && ActKind.MOURN in bodies[it].acts }.sortedBy { bodies[it].x }
        if (others.isEmpty()) return
        val gap = VIGIL_GAP * unit
        val roomLeft = max(0f, at - gap - restLeft)
        val roomRight = max(0f, restRight - at - gap)
        val room = max(1f, roomLeft + roomRight)
        val left = (others.size * roomLeft / room).roundToInt()
        val spots = HashMap<Int, Float>()
        /**
         * Berjajar menjauh dari Iron Man mulai dari yang terdekat; yang badannya lebar mendapat jarak lebih besar. Bila sempit
         * mereka merapat, tetapi tidak ke Spider-Man.
         */
        fun line(side: List<Int>, sign: Float, room: Float) {
            var end = 0f
            val far = side.mapIndexed { n, j -> if (n > 0) end += (breadth(heroes[side[n - 1]]) + breadth(heroes[j])) / 2f * unit; end }
            val free = if (side.size > 1 && heroes[side[0]] == HeroStageMath.ID_SPIDER_MAN) min(far[1], room) else 0f
            val fit = if (end > room) (room - free) / (end - free) else 1f
            side.forEachIndexed { n, j ->
                val away = if (n == 0) 0f else free + (far[n] - free) * fit
                spots[j] = (at + sign * (gap + away)).coerceIn(restLeft, restRight)
            }
        }
        fun spiderManFirst(side: List<Int>) = side.sortedBy { heroes[it] != HeroStageMath.ID_SPIDER_MAN }
        line(spiderManFirst(others.take(left).asReversed()), -1f, roomLeft)
        line(spiderManFirst(others.drop(left)), 1f, roomRight)
        for (j in spots.keys) {
            bodies[j].acts[ActKind.MOURN]?.let(library::request)
            bodies[j].waitMs = min(bodies[j].waitMs, 700f * rnd.nextFloat())
        }
        vigil = Vigil(i, asked, spots)
    }

    /** Lebar tempat berlututnya (px sprite), termasuk lingkaran api dan jubah. */
    private fun breadth(heroId: Int): Float = when (heroId) {
        HeroStageMath.ID_HULK, HeroStageMath.ID_SHANG_CHI -> 36f
        HeroStageMath.ID_THOR, HeroStageMath.ID_DOCTOR_STRANGE, HeroStageMath.ID_SCARLET_WITCH -> 30f
        else -> 25f
    }

    /** Bagian aksi yang harus terus diulang sekarang: partikel Iron Man melayang sampai semua selesai berdoa, dan yang berduka tetap berlutut. */
    private fun holdOn(i: Int): IntRange? {
        val v = vigil ?: return null
        return when {
            i == v.star -> if (v.gone && !v.over) GONE else null
            i in v.spots -> bodies[i].act?.loop
            else -> null
        }
    }

    /** Sedang berlutut dan terisak. */
    fun weeping(i: Int): Boolean {
        val b = bodies[i]
        val act = b.act ?: return false
        return act.kind == ActKind.MOURN && act.loop?.contains(b.actFrame) == true
    }

    /** Langkah berikutnya hero yang berduka: turun ke lantai, berjalan ke tempatnya, menghadap Iron Man, lalu berlutut. false = tidak ikut. */
    private fun mourn(i: Int): Boolean {
        val v = vigil ?: return false
        val spot = v.spots[i] ?: return false
        val b = bodies[i]
        if (!v.gone && mode == DesktopMode.REST) return false
        if (i == held || busy(i) || b.moving || b.hasGoal || b.queued != null || b.glideMs > 0f) return true
        if (b.phase != BodyPhase.STAND && b.phase != BodyPhase.FLY || b.phase == BodyPhase.STAND && b.move != Move.STAND) return true
        val at = bodies[v.star].x
        val goal = if (v.gone) spot else besideFleet(spot, at)
        if (goal !in restLeft..restRight && goal != spot) return false
        val far = abs(goal - b.x)
        // Selama berdiri, matanya selalu ke Iron Man.
        if (!b.aloft) b.facingLeft = if (b.x == at) i % 2 == 0 else at < b.x
        b.waitMs = min(b.waitMs, VIGIL_PAUSE_MS)
        if (b.waitMs > 0f) return true
        if (b.aloft) {
            approach(i, goal, hurry = true)
            return true
        }
        when (ledge(b.ledge)?.kind) {
            LedgeKind.FLOOR -> Unit
            LedgeKind.CARD -> { jumpDown(b); return true }
            LedgeKind.BUTTON -> { startHop(i, floor.id); return true }
            null -> return true
        }
        if (far > VIGIL_SLACK * unit && walkTo(i, goal, restLeft, restRight, run = far > HURRY_FROM * unit)) return true
        b.facingLeft = if (b.x == at) i % 2 == 0 else at < b.x
        if (v.gone && !v.over) perform(i, ActOrder(AnimType.SPECIAL, aim = false, short = true, kind = ActKind.MOURN)) else b.waitMs = 300f
        return true
    }

    /** Sebelum Iron Man hilang mereka menunggu di luar armadanya, dengan urutan yang sama seperti tempat berlututnya nanti ([spot]). */
    private fun besideFleet(spot: Float, at: Float): Float {
        val side = if (spot < at) -1f else 1f
        val room = (if (spot < at) at - restLeft else restRight - at) / unit
        val from = min(FLEET_STAGE, room - VIGIL_GAP / 2f)
        if (from <= VIGIL_GAP) return spot
        val far = ((abs(spot - at) / unit - VIGIL_GAP) / (room - VIGIL_GAP)).coerceIn(0f, 1f)
        return at + side * (from + far * (room - from)) * unit
    }

    /** Menunggu semuanya berlutut, lalu mendoakan bergiliran: Spider-Man dulu, kemudian dari yang paling dekat; sesudahnya Iron Man tersusun lagi dan mereka bangkit. */
    private fun directVigil() {
        val v = vigil ?: return
        val star = bodies[v.star]
        if (v.star !in roster || v.star == held || star.act?.kind != ActKind.SCENE || star.queued != null || star.hasGoal) {
            endVigil()
            return
        }
        if (!v.gone) {
            if (star.actFrame < VANISHES_AT) return
            v.gone = true
            v.nextMs = nowMs + GATHER_MS
            for (j in v.spots.keys.toList()) {
                val b = bodies[j]
                b.waitMs = min(b.waitMs, 200f + 600f * rnd.nextFloat())
                if (mode == DesktopMode.REST) v.spots[j] = clampOn(floor, b.x)
            }
            return
        }
        if (v.over) {
            if (star.actFrame >= RETURNS_AT) endVigil()
            return
        }
        val here = v.spots.keys.filter(::weeping)
        if (!v.praying) {
            if (here.size < v.spots.size && nowMs < v.nextMs) return
            v.praying = true
            v.nextMs = nowMs + SILENCE_MS
        }
        if (nowMs < v.nextMs) return
        if (v.rest.isNotEmpty() && v.turn in here) {
            say(v)
            return
        }
        val next = here.filter { it !in v.prayed }.minByOrNull { if (heroes[it] == HeroStageMath.ID_SPIDER_MAN) -1f else abs(bodies[it].x - star.x) }
        if (next == null) {
            v.over = true
            return
        }
        v.prayed += next
        v.turn = next
        v.rest = HeroStageMath.prayersOf(heroes[next])
        say(v)
        onPray(next, v.asked)
    }

    /** Balon berikutnya dari yang sedang mendapat giliran; di antara dua balonnya ada jeda sebentar. */
    private fun say(v: Vigil) {
        val line = v.rest.first()
        val split = HeroStageMath.prayersOf(heroes[v.turn]).size > 1
        v.rest = v.rest.drop(1)
        val long = (if (split) max(v.turnMs, SPLIT_PRAYER_MS) else v.turnMs) + max(0, line.length - SHORT_PRAYER) * LETTER_MS
        v.nextMs = nowMs + long + if (v.rest.isEmpty()) 0f else BREATH_MS
        if (seer >= 0) return
        speak(v.turn, line)
        speechEndsMs = nowMs + long
    }

    private fun endVigil() {
        riseFrame = frameNo
        vigil = null
    }

    // ------------------------------------------------------------------ sutradara: ultimate, duet, kumpul

    internal fun inDuet(i: Int): Boolean = duet?.let { heroes[i] == it.lead.heroId || heroes[i] == it.partner.heroId } ?: false

    /** Bebas diperintah: tampil, tidak dipegang, tidak sedang atau akan beraksi, dan tidak di udara. */
    internal fun ready(i: Int): Boolean {
        val phase = bodies[i].phase
        return i in roster && i != held && i != seer && !busy(i) && bodies[i].queued == null && bodies[i].glideMs <= 0f &&
            (phase == BodyPhase.STAND || phase == BodyPhase.WALK || phase == BodyPhase.FLY)
    }

    internal fun settled(i: Int): Boolean {
        val b = bodies[i]
        return i == held || (!b.hasGoal && !b.moving && (b.phase == BodyPhase.STAND || b.phase == BodyPhase.FLY))
    }

    private fun direct() {
        if (assembleUntilMs > 0f) {
            if (nowMs >= assembleUntilMs || roster.all { settled(it) }) {
                assembleUntilMs = 0f
                saveStory(heroOfDay)
                // Semuanya serentak, jadi memakai serangan cepat; hanya hero hari ini yang menampilkan pamungkasnya.
                roster.forEachIndexed { n, i ->
                    val type = if (i == heroOfDay) AnimType.ULTIMATE else if (n % 2 == 0) AnimType.SPECIAL else AnimType.ATTACK
                    perform(i, ActOrder(type, short = i != heroOfDay))
                }
            }
            return
        }
        if (play.game != null) return
        if (duet != null) {
            directDuet()
            return
        }
        if (vigil != null) {
            directVigil()
            return
        }
        val pair = tag
        if (pair != null) {
            val ids = pair.first to pair.second
            when {
                nowMs > tagDeadlineMs || ids.toList().any { it !in roster || it == held } -> tag = null
                ready(ids.first) && ready(ids.second) -> {
                    tag = null
                    startDuet(HeroStageMath.duetOf(heroes[ids.first], heroes[ids.second]), asked = true)
                }
            }
            return
        }
        if (quiet || mode != DesktopMode.AUTO) return
        if (star() >= 0) {
            // Duet yang tertunda adegan mendapat giliran penuh sesudahnya.
            nextDuetMs = max(nextDuetMs, nowMs)
            return
        }
        if (nowMs >= nextSceneMs && startShow()) return
        if (nowMs >= nextDuetMs) {
            // Pasangannya masih beraksi atau di udara: tunggu sebentar, baru lewati duet ini.
            if (startDuet(HeroStageMath.duetAt(duetCount)) || nowMs >= nextDuetMs + DUET_PATIENCE_MS) {
                nextDuetMs = nowMs + HeroStageMath.duetGapMs(duetCount)
                duetCount++
            }
        } else if (nowMs >= nextUltimateMs && ready(heroOfDay) && stageFree()) {
            nextUltimateMs = nowMs + ULTIMATE_GAP_MS
            // Adegan panjangnya punya jadwal sendiri.
            saveStory(heroOfDay)
            perform(heroOfDay, ActOrder(AnimType.ULTIMATE, short = heroes[heroOfDay] in HeroStageMath.STAR_IDS))
        }
    }

    /** Pamungkas hero [i] berikutnya yang biasa, bukan ceritanya: itu untuk gilirannya sendiri ([startShow]) dan untuk lima ketukan pengguna. */
    private fun saveStory(i: Int) {
        if (ActKind.STORY in bodies[i].acts) bodies[i].sceneNext = false
    }

    /** Adegan panjang bergiliran menurut [HeroStageMath.showAt]; Doctor Strange dan Iron Man memainkan adegan-adegannya sendiri bergantian. */
    private fun startShow(): Boolean {
        val star = HeroStageMath.showAt(showTurn, roster.map(heroes::get), first = heroOfDay)
        if (star == null) {
            nextSceneMs = nowMs + SCENE_GAP_MS
            return false
        }
        val i = heroes.indexOf(star)
        if (!ready(i) || !stageFree()) return false
        // Spider-Man sedang berayun atau beraksi: ditunggu sebentar, baru dilewati dengan adegan lain.
        val kind = nextShow(i)
        val alone = kind != bodies[i].nextShow { true } && heroes.indexOf(HeroStageMath.MIND_DUET.partner.heroId) in roster
        if (alone && nowMs < nextSceneMs + DUET_PATIENCE_MS) return false
        showTurn++
        nextSceneMs = nowMs + SCENE_GAP_MS
        perform(i, ActOrder(AnimType.ULTIMATE, kind = kind))
        return true
    }

    /** Dua hero berlari ke tempatnya masing-masing, baru beraksi bersama. false = salah satunya belum siap. */
    private fun startDuet(d: HeroStageMath.Duet, asked: Boolean = false): Boolean {
        val lead = heroes.indexOf(d.lead.heroId)
        val partner = heroes.indexOf(d.partner.heroId)
        if (lead !in roster || partner !in roster) return true // tidak dipilih di toolbar: langsung ke duet berikutnya
        if (!ready(lead) || !ready(partner)) return false
        val a = bodies[lead]
        val b = bodies[partner]
        duet = d
        duetAsked = asked
        duetOn = false
        duetDeadlineMs = nowMs + if (d.touching) TOUCH_PATIENCE_MS else 5_000f
        val half = (restRight - restLeft) / 2f
        val gap = min(d.gap * unit, half)
        // Yang beradu punggung butuh ruang ke dua arah, jadi tempatnya di sekitar tengah layar.
        val room = if (d.apart) min(half, SKILL_REACH * unit) else gap
        var from = restLeft + room
        var to = restRight - room
        if (d.touching) {
            // Seluruh gambarnya harus muat di layar, juga bila langkahnya berhenti sedikit meleset; dimuat sekarang supaya siap begitu mereka bertemu.
            from = max(from, (d.reach + STEP_SLACK) * unit)
            to = min(to, width - (d.reach + STEP_SLACK) * unit)
            for ((body, part) in listOf(a to d.lead, b to d.partner)) body.acts[part.kind]?.let(library::request)
        }
        val mid = if (d.touching && from > to) width / 2f else ((a.x + b.x) / 2f).coerceIn(from, max(from, to))
        val side = if (a.x <= b.x) -1f else 1f
        meet(lead, mid + side * gap, d.lead.kind)
        meet(partner, mid - side * gap, d.partner.kind)
        return true
    }

    /** Menuju tempat duetnya. Hero terbang turun ke lantai, kecuali bila bagiannya memang terbang. */
    private fun meet(i: Int, x: Float, kind: ActKind?) {
        val b = bodies[i]
        val onFoot = b.flyer && kind != null
        if (onFoot && b.aloft) {
            approach(i, x, hurry = true)
        } else {
            goTo(i, x, null, DUET_SLACK)
            b.onFoot = onFoot
        }
    }

    private fun directDuet() {
        val d = duet ?: return
        val lead = heroes.indexOf(d.lead.heroId)
        val partner = heroes.indexOf(d.partner.heroId)
        if (lead !in roster || partner !in roster || lead == held || partner == held) {
            duet = null
            return
        }
        val a = bodies[lead]
        val b = bodies[partner]
        if (!duetOn) {
            val late = nowMs > duetDeadlineMs
            if (d.touching) {
                if (late) {
                    miss(d)
                    return
                }
                if (!settled(lead) || !settled(partner) || !closeIn(a, b, partner, d)) return
            } else if (!late && !(settled(lead) && settled(partner))) return
            a.facingLeft = (b.x < a.x) != d.apart
            b.facingLeft = !a.facingLeft
            duetOn = true
            duetFrame = -1
            duetDeadlineMs = nowMs + if (d.touching) 2 * DUET_CUE_MS else DUET_CUE_MS
            duetPartnerAtMs = nowMs + d.delay * Move.FRAME_MS
            take(lead, d.lead)
            if (d.partner.kind != null) take(partner, d.partner)
        } else if (d.partner.kind == null) {
            if (nowMs < duetPartnerAtMs) return
            take(partner, d.partner)
            duet = null
        } else if (b.next == null && b.queued == null || nowMs > duetDeadlineMs) {
            if (d.touching && b.act == null) miss(d) else duet = null
        }
    }

    /** Yang saling menyentuh berdiri tepat berhadapan: lawan mainnya merapikan jaraknya dulu. true = sudah tepat. */
    private fun closeIn(a: HeroBody, b: HeroBody, partner: Int, d: HeroStageMath.Duet): Boolean {
        if (a.phase != BodyPhase.STAND || b.phase != BodyPhase.STAND || a.ledge != floor.id || b.ledge != floor.id) return false
        val x = a.x.roundToInt() + (if (a.x <= b.x) 2 else -2) * d.gap * unit
        if (abs(x - b.x) > unit) {
            goTo(partner, x, null, slack = 1f)
            return false
        }
        a.x = a.x.roundToInt().toFloat()
        b.x = x
        return true
    }

    /** Adegan berdua yang tidak jadi: gilirannya dilewati, dan adegan lain boleh segera tampil. */
    private fun miss(d: HeroStageMath.Duet) {
        duet = null
        bodies[heroes.indexOf(d.lead.heroId)].lastShow = d.lead.kind
        nextSceneMs = min(nextSceneMs, nowMs + DUET_PATIENCE_MS)
    }

    /** Memainkan bagiannya dalam duet. Yang berupa gambar menunggu tick yang tepat di [waitsForPartner]. */
    private fun take(i: Int, part: HeroStageMath.Part) {
        val kind = if (part.kind == ActKind.SKILL) skillOf(bodies[i]) else part.kind
        val type = if (kind == null) AnimType.MOVEMENT else if (part.kind == ActKind.SKILL) AnimType.SPECIAL else if (kind.isShow) AnimType.ULTIMATE else AnimType.ATTACK
        perform(i, ActOrder(type, aim = false, short = true, asked = duetAsked, kind = kind))
    }

    /** Jurusnya; yang tidak punya memakai pergantian senjatanya. */
    private fun skillOf(b: HeroBody): ActKind = if (ActKind.SKILL in b.acts) ActKind.SKILL else ActKind.ARMS

    internal fun goTo(i: Int, x: Float, act: AnimType?, slack: Float = GOAL_SLACK) {
        val b = bodies[i]
        vigil?.spots?.remove(i)
        if (b.act == null) b.stopAct() // yang sedang berlangsung diselesaikan dulu (dipercepat)
        b.queued = null
        b.hopNext = null
        b.swingAgain = false
        b.goalX = x
        b.goalAct = act
        b.goalSlack = slack
        b.hasGoal = true
        when {
            b.aloft -> flyTo(i, x, laneBottom, run = true)
            b.phase == BodyPhase.WALK -> redirect(b, x, run = true)
        }
    }

    /** Semua hero berlari membentuk barisan, lalu beraksi bersama. */
    fun assemble() {
        if (!placed) return
        play.stop()
        vigil = null
        duet = null
        tag = null
        val walkers = roster.filter { !bodies[it].flyer && it != held }.sortedBy { bodies[it].x }
        val flyers = roster.filter { bodies[it].flyer && it != held }.sortedBy { bodies[it].x }
        walkers.forEachIndexed { n, i -> goTo(i, slotX(n, walkers.size), null) }
        flyers.forEachIndexed { n, i ->
            goTo(i, skyLeft + (skyRight - skyLeft) * (n + 0.5f) / flyers.size, null)
        }
        assembleUntilMs = nowMs + 4_500f
    }

    /** Hero berlari ke titik [x] (mis. ikon tab yang baru dibuka) lalu memainkan [type]. */
    fun sendTo(i: Int, x: Float, type: AnimType) {
        if (!placed || assembleUntilMs > 0f) return
        val who = if (i in roster) i else roster.filter { ready(it) && !bodies[it].flyer }.minByOrNull { abs(bodies[it].x - x) } ?: return
        if (who == held || bodies[who].phase == BodyPhase.AIR || bodies[who].glideMs > 0f || play.controls(who)) return
        if (inDuet(who)) duet = null
        val b = bodies[who]
        when {
            mode == DesktopMode.REST -> act(who, type)
            // Hero terbang turun tepat di sana dan beraksi begitu menapak.
            b.aloft && b.act == null && b.acts[ActKind.SKILL] != null -> {
                b.clearGoal()
                b.approach = null
                comeDown(who, ActOrder(type), clampOn(floor, x))
            }
            else -> {
                goTo(who, x, type)
                b.onFoot = b.flyer
            }
        }
    }

    /**
     * Feed di-refresh: Doctor Strange melihat masa depan di tempatnya melayang, lalu mengatakan apa yang dilihatnya
     * ([speaker]). Kalau tidak dipilih di toolbar, ia datang sebagai tamu dan pergi lagi setelah selesai.
     */
    fun foresee() {
        val i = heroes.indexOf(HeroStageMath.ID_DOCTOR_STRANGE)
        if (!placed || i < 0 || roster.isEmpty() || i == held || assembleUntilMs > 0f) return
        val b = bodies[i]
        if (i !in roster) {
            guest = i
            roster = (roster + i).sorted()
            b.halt()
            b.phase = BodyPhase.FLY
            b.buoy = 1f
            b.play(Move.HOVER)
            b.x = freeSkyX(i)
            b.y = (laneTop + laneBottom) / 2f
        }
        if (inDuet(i)) duet = null
        b.glideMs = 0f
        hushSpeaker()
        seer = i
        val now = b.act
        if (now?.kind == ActKind.SCENE) {
            // Sudah di tengah adegannya sendiri: laporkan hasilnya bila saat bicaranya sudah lewat.
            if (now.marks.any { it.talks && it.frame <= b.actFrame }) say(i)
        } else if (b.next?.kind != ActKind.SCENE) {
            perform(i, ActOrder(AnimType.ULTIMATE, asked = true, kind = ActKind.SCENE))
        }
    }

    /** Waktunya bicara di tengah adegan. Doctor Strange hanya melaporkan hasilnya bila ditanya: feed di-refresh atau ia ditap. */
    private fun talk(i: Int, mark: ActMark) {
        if (bodies[i].act?.kind == ActKind.MIND) {
            speak(i, HeroStageMath.STRONGEST_LINE)
            speechEndsMs = nowMs + SPEECH_MS
            return
        }
        if (heroes[i] == HeroStageMath.ID_DOCTOR_STRANGE) {
            if (i != seer && bodies[i].order?.asked != true) return
            seer = i
        }
        say(i)
        val lines = bodies[i].act?.marks.orEmpty().filter { it.talks }
        saying = HeroStageMath.lineOf(heroes[i], lines.indexOf(mark))
        sayingX = mark.x
        sayingY = mark.y
        if (mark.y != 0) speechEndsMs = nowMs + FLEET_SPEECH_MS
        bodies[i].act?.takeIf { it.kind == ActKind.STORY }?.let { speechEndsMs = nowMs + storySpeechMs(it, mark) }
    }

    /** Balonnya hilang sebelum kejadian berikutnya di cerita itu, supaya tidak menutupinya; paling cepat setelah kalimatnya sempat dibaca. */
    private fun storySpeechMs(act: HeroAct, mark: ActMark): Float {
        val next = act.marks.filter { it.frame > mark.frame }.minOfOrNull { it.frame } ?: return FLEET_SPEECH_MS
        val ticks = (mark.frame until next).sumOf { act.hold[it] }
        return (ticks * Move.FRAME_MS).coerceIn(STORY_SPEECH_MS, FLEET_SPEECH_MS)
    }

    private fun say(i: Int) {
        speak(i, HeroStageMath.lineOf(heroes[i]))
        speechEndsMs = nowMs + if (i == seer) SPEECH_MS else SHORT_SPEECH_MS
    }

    /** Balonnya berpindah ke hero [i]. */
    private fun speak(i: Int, line: String) {
        speaker = i
        saying = line
        sayingX = 0
        sayingY = 0
    }

    /** Hero [i] mengatakan [text] sebentar. */
    internal fun announce(i: Int, text: String, forMs: Float = SHORT_SPEECH_MS) {
        if (seer >= 0) return
        speak(i, text)
        speechEndsMs = nowMs + forMs
    }

    /** Doctor Strange sedang melihat masa depan, atau sedang melaporkan hasilnya. */
    internal val foreseeing: Boolean get() = seer >= 0

    /** Balon ucapan bertahan sebentar, atau sampai sebentar setelah adegannya selesai. Diganggu = berhenti bicara. */
    private fun speak() {
        val i = seer
        if (i >= 0) {
            val b = bodies[i]
            val inScene = b.act?.kind == ActKind.SCENE
            when {
                i !in roster || i == held -> hush()
                b.queued?.kind == ActKind.SCENE || b.next?.kind == ActKind.SCENE -> Unit // masih lepas landas atau menyelesaikan langkahnya
                b.moving || b.queued != null || (busy(i) && !inScene) -> hush()
                inScene -> {
                    b.waitMs = SPEECH_MS + 400f // tetap di tempat sampai selesai bicara
                    if (speaker == i) speechEndsMs = nowMs + SPEECH_MS
                }
                nowMs >= speechEndsMs -> hush()
            }
        } else if (speaker >= 0) {
            val b = bodies[speaker]
            val calm = b.phase == BodyPhase.STAND || b.phase == BodyPhase.FLY
            if (speaker !in roster || speaker == held || !calm || nowMs >= speechEndsMs) hushSpeaker()
        }
        if (guest >= 0 && seer < 0 && guest != held && !busy(guest)) {
            onAct(guest, AnimType.SPECIAL)
            roster = roster - guest
            guest = -1
        }
    }

    private fun hush() {
        seer = -1
        hushSpeaker()
    }

    private fun hushSpeaker() {
        speaker = -1
        speechEndsMs = 0f
    }

    /** Feed dilempar: hero terbang ikut melesat ke atas lalu kembali; hero di kartu jatuh sendiri. */
    fun swoop() {
        if (!placed || mode == DesktopMode.REST) return
        for (i in roster) {
            val b = bodies[i]
            if (!b.aloft || !ready(i) || inDuet(i) || b.hasGoal || (b.routing && b.running)) continue
            val far = if (b.x < (skyLeft + skyRight) / 2f) skyRight else skyLeft
            b.clearRoute()
            b.addPoint((b.x + far) / 2f, max(skyTop + 30f * unit, laneTop - SWOOP * unit))
            b.addPoint(far, laneTop + (laneBottom - laneTop) * rnd.nextFloat())
            b.running = true
        }
    }

    /** HP digoyang: yang berpijak terlempar ke atas lalu mendarat lagi, yang terbang terombang-ambing. */
    fun shake() {
        if (!placed) return
        touched()
        play.shaken()
        duet = null
        tag = null
        vigil = null
        assembleUntilMs = 0f
        for (i in roster) {
            val b = bodies[i]
            if (i == held || b.phase == BodyPhase.DESCEND || b.phase == BodyPhase.ASCEND || b.phase == BodyPhase.SWING) continue
            val side = rnd.nextFloat() * 2f - 1f
            val waiting = b.act != null || b.next != null
            moveIntoView(b)
            b.halt()
            when {
                b.aloft -> {
                    b.vx = side * 330f * unit
                    b.vy = (rnd.nextFloat() - 0.65f) * 260f * unit
                    b.glideMs = GLIDE_MS
                    if (waiting) b.play(Move.HOVER)
                }
                b.flyer -> {
                    b.phase = BodyPhase.STAND
                    takeOff(i)
                }
                else -> {
                    fall(b, side * 130f * unit, -(230f + 210f * rnd.nextFloat()) * unit)
                    b.floorOnly = true
                }
            }
        }
    }

    // ------------------------------------------------------------------ main bareng

    /** Panggungnya dikosongkan untuk permainan: duet dan barisan yang sedang disusun dibatalkan. */
    internal fun clearStage() {
        touched()
        duet = null
        tag = null
        vigil = null
        assembleUntilMs = 0f
        for (i in roster) bodies[i].let { if (it.hasGoal) it.clearGoal() }
    }

    /** Meloncat di tempat (atau ke [to]) setinggi [height] px sprite, secepat gravitasinya. Hero terbang tidak meloncat. */
    internal fun bounce(i: Int, height: Float, to: Float = bodies[i].x) {
        if (!bodies[i].flyer) startHop(i, bodies[i].ledge, at = to, crouch = false, bump = height)
    }

    /** Berlari ke [x] tanpa berayun, walau jauh. */
    internal fun runTo(i: Int, x: Float) {
        walkTo(i, x, floor.left + MARGIN * unit, floor.right - MARGIN * unit, run = true)
    }

    /** Terangkat balon: kakinya menggantung. */
    internal fun lift(i: Int) {
        val b = bodies[i]
        b.halt()
        b.phase = BodyPhase.FLOAT
        b.play(Move.LEAP, at = (b.moves[Move.LEAP].size * DANGLE).toInt())
    }

    /** Balonnya meletus: jatuh dan mendarat di mana pun di bawahnya. */
    internal fun drop(i: Int) {
        val b = bodies[i]
        if (b.phase != BodyPhase.FLOAT) return
        fall(b)
        b.floorOnly = true
    }

    /** Hero terbang terdorong ke atas atau ke bawah sebentar. */
    internal fun boost(i: Int, vy: Float) {
        val b = bodies[i]
        b.clearRoute()
        b.vy = vy
        b.glideMs = 420f
    }

    /** Diusap: kegelian. Yang sedang terbang menggeliat di udara. false = sedang tidak bisa. */
    fun tickle(i: Int): Boolean {
        if (i !in roster || i == held) return false
        val b = bodies[i]
        touched()
        play.hearts(i, 3)
        if (inDuet(i)) duet = null
        when {
            b.aloft -> if (ready(i)) {
                b.clearRoute()
                b.vx = (if (b.vx > 0f) -90f else 90f) * unit
                b.glideMs = 300f
            }
            (b.act ?: b.next)?.kind == ActKind.TICKLE || b.queued?.kind == ActKind.TICKLE -> Unit
            else -> perform(i, ActOrder(AnimType.SPECIAL, asked = true, kind = ActKind.TICKLE))
        }
        return true
    }

    /** Pengisi daya dicolok: Thor memanggil petir, Iron Man memeriksa dayanya. */
    fun charge() {
        if (!placed || roster.isEmpty()) return
        val thor = heroes.indexOf(HeroStageMath.ID_THOR)
        val iron = heroes.indexOf(HeroStageMath.ID_IRON_MAN)
        perform(thor, ActOrder(AnimType.SPECIAL, short = true, asked = true))
        if (thor in roster) perform(iron, ActOrder(AnimType.SPECIAL, asked = true, kind = ActKind.STYLE))
        else perform(iron, ActOrder(AnimType.SPECIAL, short = true, asked = true))
    }

    /** Di tengah aksi badannya bisa berada beberapa langkah dari titik pijaknya: lanjutkan dari tempat ia terlihat. */
    private fun moveIntoView(b: HeroBody) {
        b.x += b.actX * unit
        b.y += b.actY * unit
    }

    // ------------------------------------------------------------------ sentuhan

    /** Hero paling depan yang badannya menutupi titik (px, py); -1 bila tidak ada. */
    fun heroAt(px: Float, py: Float): Int {
        if (!placed) return -1
        for (i in drawOrder().asReversed()) {
            val b = bodies[i]
            val half = BODY_W / 2f * unit
            val x = b.x + b.actX * unit
            val y = b.y + b.actY * unit
            val top = if (b.aloft) y - 24f * unit else y - BODY_H * unit
            val bottom = if (b.aloft) y + 24f * unit else y
            if (px in (x - half)..(x + half) && py in top..bottom) return i
        }
        return -1
    }

    /** Terbang di belakang, lalu yang di tombol/kartu, yang di lantai, yang beraksi, yang tampil dalam adegan, dan yang dipegang. Spider-Man selalu paling depan. */
    fun drawOrder(): List<Int> = roster.sortedBy { i ->
        val b = bodies[i]
        when {
            heroes[i] == HeroStageMath.ID_SPIDER_MAN -> 6
            i == held -> 5
            i == seer || b.act?.isShow == true -> 4
            b.act != null && b.act?.kind != ActKind.STYLE -> 3
            b.aloft -> 0
            b.ledge != floor.id -> 1
            else -> 2
        }
    }

    fun pickUp(i: Int): Boolean {
        if (held >= 0 || i !in roster) return false
        val b = bodies[i]
        vigil?.spots?.remove(i)
        if (inDuet(i)) duet = null
        if (tag?.let { it.first == i || it.second == i } == true) tag = null
        val wasAloft = b.aloft
        moveIntoView(b)
        b.bumpMs = -1f
        b.halt()
        b.floorOnly = false
        b.glideMs = 0f
        b.phase = BodyPhase.HELD
        held = i
        when {
            b.flyer -> {
                if (!wasAloft) b.y -= b.moves.hoverY * unit
                b.play(Move.HOVER)
            }
            b.webbed -> b.hanging = WebHang(b.x / unit, b.y / unit - WebHang.LENGTH - 39f)
            // Terangkat: kaki menggantung, tangan terbuka.
            else -> b.play(Move.LEAP, at = (b.moves[Move.LEAP].size * DANGLE).toInt())
        }
        return true
    }

    /**
     * (x, y) = titik pijak yang diinginkan untuk hero berdiri, pusat badan untuk hero terbang, atau ujung jaring yang
     * dipegang jari untuk Spider-Man.
     */
    fun dragTo(x: Float, y: Float) {
        val b = bodies.getOrNull(held) ?: return
        val rope = b.hanging
        if (rope != null) {
            val side = 18f * unit
            rope.moveTo(x.coerceIn(side, max(side, width - side)) / unit, y.coerceIn(0f, max(0f, height - 76f * unit)) / unit)
            return
        }
        val edge = MARGIN * unit
        if (abs(x - b.x) > unit) b.facingLeft = x < b.x
        b.x = x.coerceIn(edge, max(edge, width - edge))
        b.y = y.coerceIn(BODY_H * unit, max(BODY_H * unit, height - 4f * unit))
    }

    /** Dilepas dengan kecepatan jari (px per detik). */
    fun release(vx: Float, vy: Float) {
        val i = held
        val b = bodies.getOrNull(i) ?: return
        val other = if (hypot(vx, vy) < TAG_SPEED * unit) heroNear(i) else -1
        held = -1
        b.hanging = null
        b.web.visible = false
        val cap = MAX_THROW * unit
        if (other >= 0) {
            // Dijatuhkan di atas hero lain: keduanya beraksi berdua begitu ia menapak.
            tag = i to other
            tagDeadlineMs = nowMs + TAG_PATIENCE_MS
            duet = null
            bodies[other].waitMs = max(bodies[other].waitMs, 2_500f)
        }
        if (b.flyer && other >= 0) {
            b.phase = BodyPhase.FLY
        } else if (b.flyer) {
            b.vx = vx.coerceIn(-cap, cap)
            b.vy = vy.coerceIn(-cap, cap)
            b.glideMs = GLIDE_MS
            b.phase = BodyPhase.FLY
        } else {
            fall(b, vx.coerceIn(-cap, cap), vy.coerceIn(-cap, cap))
        }
    }

    /** Hero yang badannya tersentuh badan hero [i] yang sedang dipegang; -1 bila tidak ada. */
    private fun heroNear(i: Int): Int {
        fun middle(b: HeroBody) = if (b.flyer && b.phase in HOVERING) b.y else b.y - 24f * unit
        val b = bodies[i]
        return roster.filter { j ->
            val o = bodies[j]
            j != i && abs(o.x - b.x) < BODY_W * 0.9f * unit && abs(middle(o) - middle(b)) < BODY_H * 0.8f * unit
        }.minByOrNull { abs(bodies[it].x - b.x) } ?: -1
    }

    // ------------------------------------------------------------------ tampilan

    /** Naik-turun halus hero terbang (px layar). */
    fun bob(i: Int): Float {
        val b = bodies[i]
        if (!b.aloft || i == held) return 0f
        return sin((nowMs / 1000f * 0.55f + i * 0.31f) * 2f * PI.toFloat()) * 3f * unit * b.buoy
    }

    /** Putaran 90 derajat saat terlempar kencang (0..3). Kelipatan 90 derajat menjaga piksel tetap utuh. */
    fun tumble(i: Int): Int {
        val b = bodies[i]
        if (b.phase != BodyPhase.AIR || b.tumbleMs <= 0f) return 0
        val turns = (b.tumbleMs / 90f).toInt() % 4
        return if (b.vx < 0f) (4 - turns) % 4 else turns
    }

    companion object {
        /** Ukuran badan untuk sentuhan (px sprite). */
        const val BODY_W = 34f
        const val BODY_H = 50f
        const val MARGIN = 14f

        /** Jarak pusat hero terbang dari tepi layar, supaya sayap dan jaringnya tidak terpotong. */
        const val FLY_EDGE = 32f
        const val RUN = 2.3f

        /** Gambar jalan per tick: saat berlari, dan saat mengerem karena ada aksi yang menunggu. */
        const val RUN_FRAMES = 2
        const val RUSH_FRAMES = 4
        const val FRAME_SLACK_MS = 4f
        const val MAX_HALVES = 90
        const val GRAVITY = 1_150f
        const val MAX_THROW = 900f
        const val TUMBLE_SPEED = 300f
        const val MIN_BOUNCE = 170f
        const val BOUNCE_KEEP = 0.36f
        const val MAX_BOUNCES = 2
        const val HOP_ARC = 16f
        const val FLIP_ARC = 46f

        /** Turun lebih dari ini (px sprite) = mendarat berlutut, bila hero punya posenya. */
        const val HARD_DROP = 34f

        /** Bagian loncatan yang dipakai sebagai pose tergantung di jari. */
        const val DANGLE = 0.8f

        /** Selisih dari tujuan yang masih dianggap sampai: ikon tab dan barisan, atau lawan duet yang jaraknya harus pas. */
        const val GOAL_SLACK = 7f
        const val DUET_SLACK = 2.5f

        /** Selisih tinggi terbesar yang bisa diloncati sekali jalan, dan jarak mendatar terjauh dari tombol ke tombol. */
        const val MAX_CLIMB = 84f
        const val MAX_LEAP = 80f
        const val TAKEOFF = 38f
        const val LANE_LOW = 84f
        const val LANE_HIGH = 150f
        const val SWOOP = 150f
        const val GLIDE_MS = 650f
        const val WEB_FADE_FRAMES = 5

        /** Selisih tinggi saat ayunan selesai yang berarti lantainya sudah pindah, bukan sekadar satu gambar terlewat. */
        const val MISSED_FLOOR = 24f

        /** Hero terbang bergantian turun ke lantai: kapan yang pertama, jedanya, dan paling banyak berapa sekaligus. */
        const val FIRST_LANDING_MS = 3_500f
        const val LANDING_GAP_MS = 6_500f
        const val MAX_LANDED = 2
        const val ULTIMATE_GAP_MS = 12_000f

        /** Selama ini duet menunggu pasangannya selesai beraksi, lalu menunggu gambar keduanya siap. */
        const val DUET_PATIENCE_MS = 4_000f

        /** Selisih terjauh antara tujuan dan tempat berhentinya langkah penuh (px sprite). */
        const val STEP_SLACK = 12f
        const val DUET_CUE_MS = 3_000f

        /** Yang harus bertemu tepat boleh lebih lama: Doctor Strange turun dulu dari langit. */
        const val TOUCH_PATIENCE_MS = 9_000f

        /** Jangkauan jurus terjauh (px sprite). */
        const val SKILL_REACH = 142f
        const val LAP_GAP_MS = 26_000f

        /** Adegan panjang tampil sendiri: pertama kali tidak lama setelah aplikasi dibuka, lalu sesekali. */
        const val FIRST_SCENE_MS = 9_000f
        const val SCENE_GAP_MS = 34_000f

        /** Di adegan Iron Man: gambar saat badannya sudah jadi partikel, saat ia mulai tersusun lagi, dan bagian berulang (24 gambar) di antaranya. */
        private val SACRIFICE = HeroActData.of(HeroStageMath.ID_IRON_MAN).getValue(ActKind.SCENE).marks
        val VANISHES_AT = SACRIFICE.first { !it.talks && it.quake == 0 }.frame
        val RETURNS_AT = SACRIFICE.last().frame
        val GONE = RETURNS_AT - 25..RETURNS_AT - 2

        /** Tempat hero yang berduka: jarak yang terdekat dari Iron Man, dan selisih yang dibiarkan (px sprite). */
        const val VIGIL_GAP = 40f
        const val VIGIL_SLACK = 5f

        /** Paling lama sekian yang berduka berdiri diam sebelum bergerak lagi. */
        const val VIGIL_PAUSE_MS = 800f

        /** Lebih jauh dari ini (px sprite) hero yang berduka berlari dulu. */
        const val HURRY_FROM = 60f

        /** Paling lama menunggu semuanya berlutut, hening sebelum doa pertama, lalu lama doanya: semua, dan tiap hero. */
        const val GATHER_MS = 8_000f
        const val SILENCE_MS = 700f
        const val PRAYERS_MS = 10_000f
        const val MIN_PRAYER_MS = 1_200f
        const val MAX_PRAYER_MS = 2_000f

        /** Doa yang lebih panjang dari ini (huruf) mendapat tambahan waktu baca tiap hurufnya. */
        const val SHORT_PRAYER = 26
        const val LETTER_MS = 70f

        /** Doa yang dibagi beberapa balon: lama tiap balonnya paling sedikit, dan jeda di antaranya. */
        const val SPLIT_PRAYER_MS = 1_500f
        const val BREATH_MS = 300f

        /** Mereka bangkit tidak serentak: tersebar selama sekian tick. */
        const val RISE_SPREAD = 14

        /** Lama balon ucapan tampil setelah adegan masa depan, dan untuk satu kalimat pendek di tengah adegan. */
        const val SPEECH_MS = 2_800f
        const val SHORT_SPEECH_MS = 1_700f

        /** Kalimat armadanya dua baris; selesai tepat sebelum Iron Man bicara sendiri. */
        const val FLEET_SPEECH_MS = 2_100f

        /** Kalimat di tengah cerita tampil paling sebentar selama ini. */
        const val STORY_SPEECH_MS = 1_400f

        /** Hero sedekat ini dari yang sedang memainkan adegannya (px sprite) berhenti dan menonton. */
        const val AUDIENCE = 90f

        /** Ruang yang dikosongkan di kiri dan kanan hero yang memainkan jurus atau adegannya, di lantai dan di udara (px sprite). */
        const val FLOOR_STAGE = 42f

        /** Armada zirahnya melayang rendah sampai sejauh ini di kanan kiri Iron Man, sebelum ia menjentikkan jarinya. */
        const val FLEET_STAGE = 84f
        const val SKY_STAGE = 78f

        /** Cerita sepuluh hero penuh sasaran, dron, dan laser di kanan kirinya. */
        const val STORY_STAGE = 78f

        /** Selambat-lambatnya hero mulai menyingkir dari panggung itu. */
        const val REACTION_MS = 300f

        /** Titik pijak gambar adegan melayang, di bawah pusat badannya (px sprite). */
        const val HOVER_FOOT = 32

        /** Tick aksi per gambar layar saat ada perintah lain yang menunggu. */
        const val ACT_RUSH = 3

        /** Gambar napas yang dilewati per tick supaya aksi yang diminta pengguna segera mulai. */
        const val BREATH_SKIP = 5

        /** Batas menunggu gambar aksi dimuat (tick). */
        const val ACT_PATIENCE = 60

        /** Paling banyak sekian hero bergaya santai bersamaan. */
        const val MAX_STYLES = 3

        /** Layar dianggap ditinggal menganggur setelah selama ini tidak disentuh. */
        const val IDLE_MS = 12_000f

        /** Titik hantaman di depan badan, laju gelombangnya, dan jangkauannya menurut kekuatan 1..4 (px sprite). */
        const val STRIKE = 10
        const val QUAKE_SPEED = 420f
        private val QUAKE_REACH = floatArrayOf(0f, 48f, 110f, 210f, 600f)

        /** Kecepatan hero terbang menyusul lantai yang berpindah saat ia turun atau lepas landas. */
        const val FLOAT_SPEED = 420f

        /** Dilepas lebih pelan dari ini di atas hero lain = diajak beraksi berdua, bukan dilempar. */
        const val TAG_SPEED = 420f
        const val TAG_PATIENCE_MS = 7_000f
        private val HOVERING = setOf(BodyPhase.FLY, BodyPhase.HELD)
        private val LANES = floatArrayOf(0.15f, 0.9f, 0.4f, 1f, 0f)

        private fun flySpeedOf(id: Int): Float = when (id) {
            HeroStageMath.ID_FALCON -> 60f
            HeroStageMath.ID_WAR_MACHINE -> 54f
            HeroStageMath.ID_DOCTOR_STRANGE -> 34f
            else -> 38f
        }

        /** Jumlah hero yang bisa dipilih di toolbar, dari ramai ke sembunyi. */
        val CROWDS = listOf(14, 6, 3, 0)

        /** Susunan hero untuk jumlah yang dipilih, sebagai indeks. */
        fun rosterOf(count: Int, ids: List<Int>): List<Int> {
            val pick = when {
                count <= 0 -> emptyList()
                count >= ids.size -> ids
                else -> listOf(
                    HeroStageMath.ID_CAPTAIN_AMERICA, HeroStageMath.ID_IRON_MAN, HeroStageMath.ID_FALCON,
                    HeroStageMath.ID_HULK, HeroStageMath.ID_BLACK_PANTHER, HeroStageMath.ID_SPIDER_MAN,
                ).take(count)
            }
            return ids.indices.filter { ids[it] in pick }
        }
    }
}
