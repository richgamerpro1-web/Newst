package id.hpdealfinder.ui.components.desktop

import id.hpdealfinder.pixelengine.engine.AnimType
import id.hpdealfinder.pixelengine.engine.CharacterAnimState
import id.hpdealfinder.ui.components.HeroStageMath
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
    val states: List<CharacterAnimState>,
    private val heroOfDay: Int = 0,
    seed: Int = 20261222,
    private val onAct: (hero: Int, type: AnimType) -> Unit = { _, _ -> },
    private val onLand: (hero: Int) -> Unit = {},
) {
    private val rnd = Random(seed)
    val bodies: List<HeroBody> = states.map { st ->
        val moves = HeroMoveData.of(st.def.id)
        HeroBody(flyer = Move.HOVER in moves, moves = moves, flySpeed = flySpeedOf(st.def.id))
    }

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
    private var skyTop = 0f

    /** Bagian lantai yang tidak berada di depan tombol: hero hanya beristirahat di sini. */
    private var restLeft = 0f
    private var restRight = 0f

    var mode = DesktopMode.AUTO

    /** Malam atau hemat baterai: hero lebih sering istirahat, tanpa ultimate, duet, dan keliling layar otomatis. */
    var quiet = false

    /** Hero yang tampil (indeks). Hero lain tidak digambar, tidak bergerak, dan tidak bisa disentuh. */
    var roster: List<Int> = states.indices.toList()
        private set
    var held = -1
        private set
    var nowMs = 0f
        private set

    private var nextUltimateMs = 7_000f
    private var nextLapMs = 5_000f
    private var nextLandingMs = FIRST_LANDING_MS

    /** Waktu yang belum menjadi satu gambar penuh. */
    private var frameMs = 0f
    private var nextSceneMs = FIRST_SCENE_MS
    private var nextDuetMs = HeroStageMath.FIRST_DUET_MS.toFloat()
    private var duetCount = 0
    private var duet: HeroStageMath.Duet? = null
    private var duetPartnerAtMs = 0f
    private var duetDeadlineMs = 0f
    private var assembleUntilMs = 0f

    /** Hero yang sedang melihat masa depan karena feed di-refresh; -1 bila tidak ada. */
    private var seer = -1

    /** Hero yang sedang mengatakan hasilnya (balon ucapan tampil di atasnya); -1 bila tidak ada. */
    var speaker = -1
        private set
    private var speechEndsMs = 0f

    /** Hero tamu: tidak dipilih di toolbar, tampil hanya selama adegan refresh. */
    private var guest = -1

    // ------------------------------------------------------------------ dunia

    val floor: Ledge get() = ledges.first { it.kind == LedgeKind.FLOOR }

    /** Jalur udara hero terbang, di atas kepala hero yang berjalan. */
    val laneBottom: Float get() = floor.top - LANE_LOW * unit
    val laneTop: Float get() = max(skyTop + 30f * unit, floor.top - LANE_HIGH * unit).coerceAtMost(laneBottom)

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
            this.ledges = ledges
            findRestZone()
        }
        if (!placed || turned) place()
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
        val chosen = rosterOf(count, states.map { it.def.id })
        if (guest in chosen || chosen.isEmpty()) guest = -1
        val next = if (guest >= 0) (chosen + guest).sorted() else chosen
        if (next == roster) return
        if (held >= 0 && held !in next) held = -1
        val added = next - roster.toSet()
        roster = next
        duet = null
        if (!placed) return
        for (i in added) {
            val b = bodies[i]
            b.halt()
            b.x = restLeft + (restRight - restLeft) * rnd.nextFloat()
            b.y = floor.top - 230f * unit
            states[i].resetToIdle()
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
        val walkers = roster.filter { !bodies[it].flyer }
        val flyers = roster.filter { bodies[it].flyer }
        held = -1
        duet = null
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

    private fun busy(i: Int): Boolean = states[i].current.type != AnimType.IDLE

    // ------------------------------------------------------------------ satu langkah waktu

    fun tick(dtMs: Float) {
        if (!placed) return
        val total = dtMs.coerceIn(0f, 100f)
        nowMs += total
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
            for (i in roster) stepFrame(i)
        }
        direct()
        speak()
        for (i in roster) think(i)
    }

    /** Bagian yang bergerak menurut waktu: menempel di pijakan, meloncat, jatuh, dan tergantung di jari. */
    private fun stepGrounded(i: Int, dtMs: Float) {
        val b = bodies[i]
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
            BodyPhase.DESCEND, BodyPhase.ASCEND -> b.y = floor.topAt(b.x)
            BodyPhase.HELD -> b.hanging?.let { hang(b, it, dtMs / 1000f) }
            BodyPhase.FLY, BodyPhase.SWING -> Unit
        }
    }

    /** Bagian yang bergerak menurut gambar, 30 per detik: melangkah, menapak, turun, lepas landas, berayun. */
    private fun stepFrame(i: Int) {
        val b = bodies[i]
        if (busy(i)) return // sheet aksi punya waktunya sendiri
        when (b.phase) {
            BodyPhase.STAND -> if (b.advance()) settle(i)
            BodyPhase.WALK -> {
                var frames = if (b.rush) RUSH_FRAMES else if (b.running) RUN_FRAMES else 1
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
            BodyPhase.DESCEND -> if (b.advance()) touchDown(i)
            BodyPhase.ASCEND -> if (b.advance()) intoTheSky(i)
            BodyPhase.SWING -> swingStep(i)
            BodyPhase.HELD -> if (b.flyer) b.advance()
            BodyPhase.FLY -> {
                b.advance()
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
        if (busy(i)) states[i].resetToIdle()
        if (l.kind == LedgeKind.CARD || (inside && shift > 0f)) fall(b) else startHop(i, l.id, crouch = false)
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

    /** Langkah terakhir selesai dan badannya sudah tenang. */
    private fun arrive(i: Int) {
        val b = bodies[i]
        val hop = b.hopNext
        b.phase = BodyPhase.STAND
        b.running = false
        b.rush = false
        b.hopNext = null
        b.waitMs = restMs()
        if (b.queued != null) settle(i) else if (hop != null && !b.hasGoal) startHop(i, hop)
    }

    /** Berdiri tenang: gambar pendaratan selesai, lalu kerjakan yang tertunda. */
    private fun settle(i: Int) {
        val b = bodies[i]
        b.play(Move.STAND)
        val act = b.queued
        when {
            act != null -> act(i, act, b.queuedAim)
            b.swingAgain -> {
                b.swingAgain = false
                swingTo(i, if (b.x < (restLeft + restRight) / 2f) restRight else restLeft)
            }
        }
    }

    /** Menuju tujuan sutradara: turun dulu ke lantai bila sedang di tombol atau kartu. */
    private fun pursue(i: Int) {
        val b = bodies[i]
        if (b.flyer) {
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
        if (act != null) act(i, act)
    }

    // ------------------------------------------------------------------ meloncat dan jatuh

    /** Meloncat ke pijakan [to]: jongkok dulu, melayang, lalu menapak. [at] = titik mendaratnya bila harus tepat. */
    private fun startHop(
        i: Int,
        to: String,
        at: Float? = null,
        crouch: Boolean = true,
        flip: Boolean = false,
    ) {
        val b = bodies[i]
        val l = ledge(to) ?: return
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
        b.hopArc = if (flip) FLIP_ARC else HOP_ARC
        b.hopMove = if (flip) Move.FLIP else Move.LEAP
        b.vx = 0f
        b.running = false
        b.hopNext = null
        b.phase = BodyPhase.HOP
        if (crouch) b.play(Move.CROUCH) else leap(i)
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
        b.vy += GRAVITY * unit * dt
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
        // Baru dilempar: bangkit dulu, lalu membalas.
        if (thrown && !b.hasGoal) queue(b, AnimType.ATTACK)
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
            }
            val turn = min(1f, dt * 4f)
            b.vx += (wantX - b.vx) * turn
            b.vy += (wantY - b.vy) * turn
        }
        b.x += b.vx * dt
        b.y += b.vy * dt
        b.walked += hypot(b.vx, b.vy) * dt / unit
        bounceOffEdges(b, 0.6f)
        val lowest = max(laneBottom, height - 40f * unit)
        if (b.y > lowest) {
            b.y = lowest
            b.vy = -abs(b.vy) * 0.4f
        }
        if (b.y < 20f * unit) {
            b.y = 20f * unit
            b.vy = abs(b.vy) * 0.4f
        }
        if (abs(b.vx) > 6f * unit) b.facingLeft = b.vx < 0f
    }

    private fun landRoute(i: Int) {
        val b = bodies[i]
        val act = b.goalAct
        b.running = false
        b.clearRoute()
        b.clearGoal()
        b.waitMs = restMs()
        if (act != null) act(i, act)
    }

    private fun flyTo(i: Int, x: Float, y: Float, run: Boolean = false) {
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

    /** Menuju titik tepat di atas [footX] dengan lintasan yang melambat sampai diam, lalu [Move.DESCEND] mengambil alih. */
    private fun approach(i: Int, footX: Float) {
        val b = bodies[i]
        val f = floor
        b.halt()
        val left = if (abs(footX - b.x) > 10f * unit) footX < b.x else b.facingLeft
        b.facingLeft = left
        val x = footX + (if (left) -b.moves.hoverX else b.moves.hoverX) * unit
        val y = f.topAt(footX) - b.moves.hoverY * unit
        val seconds = max(1f, hypot(x - b.x, y - b.y) / (b.flySpeed * 1.5f * unit))
        // Tiba tepat saat gambar melayangnya kembali ke awal: gambar pertama turun menyambung tanpa loncatan.
        val round = b.moves[Move.HOVER].size
        val rest = (round - b.frame) % round
        val rounds = ceil((seconds * 1000f / Move.FRAME_MS - rest) / round).toInt().coerceAtLeast(0)
        b.approach = Approach(b.x, b.y, b.vx, b.vy, x, y, footX, max(1, rest + rounds * round), b.buoy)
        b.targetX = footX
    }

    /** Sudah tepat di atas tempatnya: mulai rangkaian turun. Sejak ini x,y = titik pijaknya. */
    private fun descend(i: Int) {
        val b = bodies[i]
        val foot = b.approach?.footX ?: b.x
        b.halt()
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
        b.waitMs = 700f + 900f * rnd.nextFloat()
        settle(i)
    }

    /** Hero terbang yang sedang berpijak naik lagi; yang masih melangkah berhenti dulu. */
    private fun takeOff(i: Int) {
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
        val act = b.queued
        when {
            act != null -> act(i, act, b.queuedAim)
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
        if (b.waitMs > 0f || busy(i) || b.hasGoal || b.moving) return
        if (b.phase != BodyPhase.STAND && b.phase != BodyPhase.FLY) return
        if (b.phase == BodyPhase.STAND && b.move != Move.STAND) return // masih menapak atau bangkit
        if (b.glideMs > 0f || assembleUntilMs > 0f || inDuet(i) || b.queued != null) return
        val here = if (b.aloft) null else ledge(b.ledge) ?: return
        if (here?.kind == LedgeKind.CARD) {
            jumpDown(b)
            return
        }
        if (mode == DesktopMode.REST) {
            b.waitMs = 3_000f + 4_000f * rnd.nextFloat()
            if (rnd.nextFloat() < 0.4f) b.facingLeft = !b.facingLeft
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
        } else if (mode == DesktopMode.AUTO && !quiet && nowMs >= nextSceneMs && states[i].def.scene != null) {
            bodies[i].sceneNext = true
            act(i, AnimType.ULTIMATE)
        } else if (nowMs >= nextLandingMs && r < 0.7f && landed() < MAX_LANDED && isTurnToLand(i)) {
            nextLandingMs = nowMs + LANDING_GAP_MS * (0.7f + 0.6f * rnd.nextFloat())
            approach(i, freeFloorX(i))
        } else if (r < 0.76f || mode == DesktopMode.WALK) {
            flyTo(i, freeSkyX(i), laneTop + (laneBottom - laneTop) * rnd.nextFloat())
        } else {
            act(i, if (r < 0.89f) AnimType.ATTACK else AnimType.SPECIAL)
        }
    }

    /** Bergantian: yang sudah turun lebih sering daripada yang lain menunggu gilirannya. */
    private fun isTurnToLand(i: Int): Boolean {
        val fewest = roster.minOf { if (bodies[it].flyer) bodies[it].landings else Int.MAX_VALUE }
        return bodies[i].landings <= fewest + 1
    }

    /** Hero terbang yang sedang berpijak: selalu jalan-jalan dulu, lalu kapan saja terbang lagi. */
    private fun thinkLanded(i: Int, r: Float) {
        val b = bodies[i]
        when {
            !b.strolled -> {
                b.strolled = true
                stroll(i)
            }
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
            b.webbed && r < 0.60f && swingTo(i, freeFloorX(i)) -> Unit
            r < 0.72f || mode == DesktopMode.WALK -> startHop(i, floor.id)
            r < 0.94f -> act(i, if (r < 0.84f) AnimType.ATTACK else AnimType.SPECIAL)
            else -> {
                b.facingLeft = !b.facingLeft
                b.waitMs = restMs()
            }
        }
    }

    private fun thinkOnFloor(i: Int, r: Float) {
        val b = bodies[i]
        val button = if (r in 0.60f..0.76f) freeButton(i, floor) else null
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
            b.webbed && r < 0.34f && swingTo(i, freeFloorX(i)) -> Unit
            r < 0.76f || mode == DesktopMode.WALK -> stroll(i, run = r < 0.12f)
            r < 0.95f -> act(i, if (r < 0.87f) AnimType.ATTACK else AnimType.SPECIAL)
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

    private fun freeFloorX(i: Int): Float = roomiest(i, restLeft, restRight) {
        it.approach != null || (!it.aloft && (it.ledge == floor.id || it.phase == BodyPhase.SWING))
    }

    private fun freeSkyX(i: Int): Float = roomiest(i, skyLeft, skyRight) { it.aloft && it.approach == null }

    /**
     * Tujuan yang paling lapang dari beberapa calon acak. Ruang kosong selebar satu hero diutamakan, baru jarak tempuh,
     * supaya hero menyebar dan tetap benar-benar berpindah.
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
            val score = min(room, comfort) * 3f + min(abs(x - b.x), 110f * unit) * 0.4f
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
                roster.none { j ->
                    val o = bodies[j]
                    j != i && (o.ledge == l.id || o.hopNext == l.id || (o.phase == BodyPhase.HOP && o.hopTo == l.id))
                }
        }
        return if (free.isEmpty()) null else free[rnd.nextInt(free.size)]
    }

    /**
     * Mainkan satu aksi di tempat hero berada sekarang. MOVEMENT = benar-benar bergerak: hero terbang keliling layar,
     * Spider-Man berayun, yang lain meloncat di tempat. Hero yang sedang melangkah menghentikan langkahnya dulu
     * (dipercepat), yang di udara menunggu menapak, dan hero terbang yang sedang berpijak lepas landas dulu.
     * [aim] = boleh berbalik supaya aksi yang menjangkau jauh tidak keluar layar.
     */
    fun act(i: Int, type: AnimType, aim: Boolean = true) {
        if (i !in roster || i == held) return
        val b = bodies[i]
        when (b.phase) {
            BodyPhase.WALK -> {
                b.clearGoal()
                b.hopNext = null
                b.halves = 0
                b.rush = true
                queue(b, type, aim)
                return
            }
            BodyPhase.HOP, BodyPhase.AIR, BodyPhase.SWING, BodyPhase.DESCEND, BodyPhase.ASCEND -> {
                b.clearGoal()
                queue(b, type, aim)
                return
            }
            BodyPhase.STAND -> if (b.flyer) {
                b.clearGoal()
                queue(b, type, aim)
                takeOff(i)
                return
            }
            else -> Unit
        }
        b.halt()
        b.waitMs = restMs()
        if (type == AnimType.MOVEMENT && b.aloft) {
            lap(i)
            return
        }
        b.play(if (b.aloft) Move.HOVER else Move.STAND)
        if (b.webbed) {
            webAct(i, type)
            onAct(i, type)
            return
        }
        if (type == AnimType.MOVEMENT) {
            startHop(i, b.ledge)
            return
        }
        if (type == AnimType.ULTIMATE && b.sceneNext && states[i].playScene()) {
            b.sceneNext = false
            nextSceneMs = nowMs + SCENE_GAP_MS
        } else {
            states[i].play(type, force = true)
            if (type == AnimType.ULTIMATE) b.sceneNext = true
        }
        if (aim) faceOpenSide(i)
        onAct(i, type)
    }

    private fun queue(b: HeroBody, type: AnimType, aim: Boolean = true) {
        b.queued = type
        b.queuedAim = aim
    }

    /** Semua aksi Spider-Man memakai badannya sendiri: salto, berayun, atau menyeberang lalu kembali. */
    private fun webAct(i: Int, type: AnimType) {
        val b = bodies[i]
        val far = if (b.x < (restLeft + restRight) / 2f) restRight else restLeft
        val swung = type != AnimType.SPECIAL && swingTo(i, if (type == AnimType.ATTACK) (b.x + far) / 2f else far)
        if (!swung) startHop(i, b.ledge, at = b.x, flip = true) else b.swingAgain = type == AnimType.ULTIMATE
    }

    /** Aksi dengan sheet sendiri menjangkau jauh ke depan: hero dekat tepi layar menghadap ke sisi yang lapang. */
    private fun faceOpenSide(i: Int) {
        val anim = states[i].current
        if (anim.atlasKey == states[i].def.idle.atlasKey) return
        val b = bodies[i]
        val ahead = if (b.facingLeft) b.x else width - b.x
        if (ahead < (anim.frameWidth - anim.pivotX) * unit && ahead < width / 2f) b.facingLeft = !b.facingLeft
    }

    // ------------------------------------------------------------------ sutradara: ultimate, duet, kumpul

    private fun inDuet(i: Int): Boolean = duet?.let { i == it.leadId - 1 || i == it.partnerId - 1 } ?: false

    /** Bebas diperintah: tampil, tidak dipegang, tidak sedang beraksi, dan tidak di udara. */
    private fun ready(i: Int): Boolean {
        val phase = bodies[i].phase
        return i in roster && i != held && i != seer && !busy(i) && bodies[i].glideMs <= 0f &&
            (phase == BodyPhase.STAND || phase == BodyPhase.WALK || phase == BodyPhase.FLY)
    }

    private fun settled(i: Int): Boolean {
        val b = bodies[i]
        return i == held || (!b.hasGoal && !b.moving && (b.phase == BodyPhase.STAND || b.phase == BodyPhase.FLY))
    }

    private fun direct() {
        if (assembleUntilMs > 0f) {
            if (nowMs >= assembleUntilMs || roster.all { settled(it) }) {
                assembleUntilMs = 0f
                roster.forEachIndexed { n, i ->
                    act(i, if (i == heroOfDay) AnimType.ULTIMATE else if (n % 2 == 0) AnimType.SPECIAL else AnimType.ATTACK)
                }
            }
            return
        }
        if (duet != null) {
            directDuet()
            return
        }
        if (quiet || mode != DesktopMode.AUTO) return
        if (nowMs >= nextDuetMs) {
            // Pasangannya masih beraksi atau di udara: tunggu sebentar, baru lewati duet ini.
            if (startDuet(HeroStageMath.duetAt(duetCount)) || nowMs >= nextDuetMs + DUET_PATIENCE_MS) {
                nextDuetMs = nowMs + HeroStageMath.duetGapMs(duetCount)
                duetCount++
            }
        } else if (nowMs >= nextUltimateMs && ready(heroOfDay)) {
            nextUltimateMs = nowMs + ULTIMATE_GAP_MS
            act(heroOfDay, AnimType.ULTIMATE)
        }
    }

    /** Dua hero berlari saling mendekat, berhadapan, baru beraksi berurutan. false = salah satunya belum siap. */
    private fun startDuet(d: HeroStageMath.Duet): Boolean {
        val lead = d.leadId - 1
        val partner = d.partnerId - 1
        if (lead !in roster || partner !in roster) return true // tidak dipilih di toolbar: langsung ke duet berikutnya
        if (!ready(lead) || !ready(partner)) return false
        val a = bodies[lead]
        val b = bodies[partner]
        duet = d
        duetPartnerAtMs = -1f
        duetDeadlineMs = nowMs + 5_000f
        val gap = d.gap * unit
        val low = restLeft + gap
        val mid = ((a.x + b.x) / 2f).coerceIn(low, max(low, restRight - gap))
        val side = if (a.x <= b.x) -1f else 1f
        goTo(lead, mid + side * gap, null, DUET_SLACK)
        goTo(partner, mid - side * gap, null, DUET_SLACK)
        return true
    }

    private fun directDuet() {
        val d = duet ?: return
        val lead = d.leadId - 1
        val partner = d.partnerId - 1
        if (lead !in roster || partner !in roster || lead == held || partner == held) {
            duet = null
            return
        }
        val a = bodies[lead]
        val b = bodies[partner]
        if (duetPartnerAtMs < 0f) {
            if (nowMs <= duetDeadlineMs && !(settled(lead) && settled(partner))) return
            a.facingLeft = b.x < a.x
            b.facingLeft = a.x < b.x
            act(lead, d.leadAnim, aim = false)
            duetPartnerAtMs = nowMs + d.delayMs
        } else if (nowMs >= duetPartnerAtMs) {
            act(partner, d.partnerAnim, aim = false)
            duet = null
        }
    }

    private fun goTo(i: Int, x: Float, act: AnimType?, slack: Float = GOAL_SLACK) {
        val b = bodies[i]
        states[i].resetToIdle()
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
        duet = null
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
        if (who == held || bodies[who].phase == BodyPhase.AIR || bodies[who].glideMs > 0f) return
        if (inDuet(who)) duet = null
        if (mode == DesktopMode.REST) act(who, type) else goTo(who, x, type)
    }

    /**
     * Feed di-refresh: hero yang punya adegan panjang (Doctor Strange) memainkannya di tempat, lalu mengatakan apa yang
     * dilihatnya ([speaker]). Kalau tidak dipilih di toolbar, ia datang sebagai tamu dan pergi lagi setelah selesai.
     */
    fun foresee() {
        val i = states.indexOfFirst { it.def.scene != null }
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
        if (states[i].current !== states[i].def.scene) {
            b.sceneNext = true
            act(i, AnimType.ULTIMATE)
        }
        seer = i
        speaker = -1
        speechEndsMs = 0f
    }

    /** Bicara begitu sihir waktunya mereda, sampai sebentar setelah adegannya selesai. Diganggu = berhenti bicara. */
    private fun speak() {
        val i = seer
        if (i >= 0) {
            val inScene = states[i].current === states[i].def.scene
            when {
                i !in roster || i == held -> hush()
                bodies[i].queued == AnimType.ULTIMATE -> Unit // masih lepas landas atau menyelesaikan langkahnya
                bodies[i].moving || (busy(i) && !inScene) -> hush()
                inScene -> {
                    bodies[i].waitMs = SPEECH_MS + 400f // tetap di tempat sampai selesai bicara
                    if (states[i].frameIndex >= SPEECH_FRAME) {
                        speaker = i
                        speechEndsMs = nowMs + SPEECH_MS
                    }
                }
                nowMs >= speechEndsMs -> hush()
            }
        }
        if (guest >= 0 && seer < 0 && guest != held && !busy(guest)) {
            onAct(guest, AnimType.SPECIAL)
            roster = roster - guest
            guest = -1
        }
    }

    private fun hush() {
        seer = -1
        speaker = -1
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

    // ------------------------------------------------------------------ sentuhan

    /** Hero paling depan yang badannya menutupi titik (px, py); -1 bila tidak ada. */
    fun heroAt(px: Float, py: Float): Int {
        if (!placed) return -1
        for (i in drawOrder().asReversed()) {
            val b = bodies[i]
            val half = BODY_W / 2f * unit
            val top = if (b.aloft) b.y - 24f * unit else b.y - BODY_H * unit
            val bottom = if (b.aloft) b.y + 24f * unit else b.y
            if (px in (b.x - half)..(b.x + half) && py in top..bottom) return i
        }
        return -1
    }

    /** Terbang di belakang, lalu yang di tombol/kartu, yang di lantai, yang sedang melihat masa depan, dan yang dipegang. */
    fun drawOrder(): List<Int> = roster.sortedBy { i ->
        val b = bodies[i]
        when {
            i == held -> 4
            i == seer -> 3
            b.aloft -> 0
            b.ledge != floor.id -> 1
            else -> 2
        }
    }

    fun pickUp(i: Int): Boolean {
        if (held >= 0 || i !in roster) return false
        val b = bodies[i]
        if (inDuet(i)) duet = null
        val wasAloft = b.aloft
        b.halt()
        b.floorOnly = false
        b.glideMs = 0f
        b.phase = BodyPhase.HELD
        held = i
        states[i].resetToIdle()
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
        val b = bodies.getOrNull(held) ?: return
        held = -1
        b.hanging = null
        b.web.visible = false
        val cap = MAX_THROW * unit
        if (b.flyer) {
            b.vx = vx.coerceIn(-cap, cap)
            b.vy = vy.coerceIn(-cap, cap)
            b.glideMs = GLIDE_MS
            b.phase = BodyPhase.FLY
        } else {
            fall(b, vx.coerceIn(-cap, cap), vy.coerceIn(-cap, cap))
        }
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

        /** Selisih tinggi terbesar yang bisa diloncati sekali jalan. */
        const val MAX_CLIMB = 84f
        const val TAKEOFF = 38f
        const val LANE_LOW = 84f
        const val LANE_HIGH = 150f
        const val SWOOP = 150f
        const val GLIDE_MS = 650f
        const val WEB_FADE_FRAMES = 5

        /** Hero terbang bergantian turun ke lantai: kapan yang pertama, jedanya, dan paling banyak berapa sekaligus. */
        const val FIRST_LANDING_MS = 3_500f
        const val LANDING_GAP_MS = 6_500f
        const val MAX_LANDED = 2
        const val ULTIMATE_GAP_MS = 12_000f

        /** Selama ini duet menunggu pasangannya selesai beraksi. */
        const val DUET_PATIENCE_MS = 4_000f
        const val LAP_GAP_MS = 26_000f

        /** Adegan panjang tampil sendiri: pertama kali tidak lama setelah aplikasi dibuka, lalu sesekali. */
        const val FIRST_SCENE_MS = 9_000f
        const val SCENE_GAP_MS = 45_000f

        /** Frame adegan saat sihir waktunya mereda dan hero mulai bicara, dan lama balonnya tampil setelah adegan. */
        const val SPEECH_FRAME = 58
        const val SPEECH_MS = 2_800f
        private val LANES = floatArrayOf(0.15f, 0.9f, 0.4f, 1f, 0f)

        private fun flySpeedOf(id: Int): Float = when (id) {
            HeroStageMath.ID_FALCON -> 60f
            HeroStageMath.ID_WAR_MACHINE -> 54f
            HeroStageMath.ID_DOCTOR_STRANGE -> 34f
            else -> 38f
        }

        /** Jumlah hero yang bisa dipilih di toolbar, dari ramai ke sembunyi. */
        val CROWDS = listOf(13, 6, 3, 0)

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
