package id.hpdealfinder.ui.components.desktop

import id.hpdealfinder.pixelengine.engine.AnimType
import id.hpdealfinder.pixelengine.engine.CharacterAnimState
import id.hpdealfinder.ui.components.HeroStageMath
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sign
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

enum class BodyPhase { STAND, WALK, HOP, FLY, HELD, AIR }

/**
 * Cara melangkah satu hero, dalam px sprite: [speed] per detik, [cycle] = jarak satu putaran sheet jalan (dua langkah),
 * [lift] = tinggi badan terangkat di tengah langkah; hero berat lebih rendah.
 */
data class Gait(val speed: Float, val cycle: Float, val lift: Float = 3f)

/** Tubuh satu hero. x,y = titik pijak (hero berdiri) atau pusat badan (hero terbang), dalam px layar. */
class HeroBody(val flyer: Boolean, val gait: Gait) {
    var x = 0f
    var y = 0f
    var vx = 0f
    var vy = 0f
    var phase = if (flyer) BodyPhase.FLY else BodyPhase.STAND
    var ledge = ""
    var facingLeft = false
    var running = false
    var targetX = 0f

    /** Jarak yang sudah ditempuh (px sprite). */
    var walked = 0f

    /**
     * Langkah yang sedang diambil. [x] bergerak rata, sedangkan gambarnya ([footX]) diam di [stepFrom] selama telapak
     * menapak dan baru pindah ke [stepTo] saat kakinya terangkat. Telapak di sheet tidak pernah maju-mundur, jadi
     * hanya dengan cara ini kaki tidak meluncur di lantai.
     */
    private var drawX = 0f
    var lift = 0f
    var stepFrom = 0f
    var stepTo = 0f
    var stepLen = 0f
    var stepAt = 0f
    var stepAim = 0f

    /** Banyaknya langkah yang sudah mendarat; genap dan ganjil = kaki yang berbeda. */
    var steps = 0

    /** Selisih gambar dari [x] (px layar); sisanya dihaluskan bila langkahnya terpotong. */
    var slip = 0f

    /** Titik pijak tempat gambarnya berdiri. */
    val footX: Float get() = if (phase == BodyPhase.WALK && stepLen > 0f) drawX else x + slip

    fun drawAt(px: Float) {
        drawX = px
        slip = px - x
    }
    var waitMs = 0f

    /** Tombol yang akan dinaiki setelah sampai di titik ancang-ancang. */
    var hopNext: String? = null
    var hopTo = ""
    var hopT = 0f
    var hopMs = 1f
    var hopFromX = 0f
    var hopFromY = 0f

    var bounces = 0
    var tumbleMs = 0f

    /** Turun sendiri dari kartu/tombol: lewati pijakan lain, langsung ke lantai. */
    var floorOnly = false

    /** Sisa waktu pose mendarat. */
    var landMs = 0f

    /** Tujuan dari sutradara (ikon tab, barisan, lawan duet); [goalAct] dimainkan begitu sampai. */
    var hasGoal = false
    var goalX = 0f
    var goalAct: AnimType? = null

    /** Rute terbang yang sedang ditempuh. */
    val routeX = FloatArray(MAX_ROUTE)
    val routeY = FloatArray(MAX_ROUTE)
    var routeLen = 0
    var routeAt = 0

    /** Ultimate berikutnya memakai adegan panjangnya (hero yang punya), lalu bergantian dengan ultimate biasa. */
    var sceneNext = true

    /** Baru dilempar: melayang bebas dulu sebelum terbang pulang. */
    var glideMs = 0f

    val routing: Boolean get() = routeAt < routeLen
    val moving: Boolean get() = phase == BodyPhase.WALK || (phase == BodyPhase.FLY && routing)

    fun clearGoal() {
        hasGoal = false
        goalAct = null
    }

    fun clearRoute() {
        routeLen = 0
        routeAt = 0
    }

    fun addPoint(px: Float, py: Float) {
        if (routeLen >= MAX_ROUTE) return
        routeX[routeLen] = px
        routeY[routeLen] = py
        routeLen++
    }

    fun halt() {
        vx = 0f
        vy = 0f
        running = false
        hopNext = null
        tumbleMs = 0f
        clearGoal()
        clearRoute()
    }

    companion object {
        const val MAX_ROUTE = 6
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
        HeroBody(flyer = st.def.idle.pivot.y < 0.7f, gait = gaitOf(st.def.id))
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
                flyTo(i, freeSkyX(i), laneTop + (laneBottom - laneTop) * rnd.nextFloat())
            } else {
                b.floorOnly = true
                b.phase = BodyPhase.AIR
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
            b.slip = 0f
            b.y = floor.topAt(b.x)
            b.facingLeft = n % 2 == 1
            b.waitMs = 200f + n * 160f
        }
        flyers.forEachIndexed { n, i ->
            val b = bodies[i]
            b.halt()
            b.phase = BodyPhase.FLY
            b.x = skyLeft + (skyRight - skyLeft) * (n + 0.5f) / flyers.size
            b.y = laneTop + (laneBottom - laneTop) * LANES[n % LANES.size]
            b.facingLeft = n % 2 == 0
            b.waitMs = 300f + n * 260f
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
            for (i in roster) if (bodies[i].flyer) stepFlyer(i, dt) else stepWalker(i, dt)
        }
        direct()
        speak()
        for (i in roster) think(i)
    }

    private fun stepWalker(i: Int, dtMs: Float) {
        val b = bodies[i]
        if (b.landMs > 0f) b.landMs -= dtMs
        when (b.phase) {
            BodyPhase.STAND, BodyPhase.WALK -> {
                val l = ledge(b.ledge)
                if (l == null) {
                    fall(b)
                } else if (holdsOn(i, l)) {
                    if (b.phase == BodyPhase.WALK) {
                        walkStep(i, l, dtMs / 1000f)
                    } else if (!busy(i)) {
                        b.waitMs -= dtMs
                        if (b.hasGoal) pursue(i)
                    }
                }
            }
            BodyPhase.HOP -> hopStep(i, dtMs)
            BodyPhase.AIR -> dropStep(i, dtMs / 1000f)
            BodyPhase.HELD, BodyPhase.FLY -> Unit
        }
        if (b.phase != BodyPhase.WALK) endStep(b, dtMs / 1000f)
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
        if (l.kind == LedgeKind.CARD || (inside && shift > 0f)) fall(b) else startHop(i, l.id)
        return false
    }

    private fun walkStep(i: Int, l: Ledge, dt: Float) {
        val b = bodies[i]
        val aim = clampOn(l, b.targetX)
        val gap = aim - b.x
        if (b.stepLen <= 0f || abs(aim - b.stepAim) > unit || (gap < 0f) != b.facingLeft) startStep(b, aim)
        val top = b.gait.speed * (if (b.running) RUN else 1f) * unit
        b.vx += (top * sign(gap) - b.vx) * min(1f, dt * 10f)
        val move = b.vx * dt
        if (abs(gap) <= max(abs(move), 0.4f * unit)) {
            val at = b.footX
            b.x += gap
            b.y = l.topAt(b.x)
            b.walked += abs(gap) / unit
            b.drawAt(at)
            arrive(i)
            return
        }
        b.facingLeft = gap < 0f
        b.x += move
        b.y = l.topAt(b.x)
        b.walked += abs(move) / unit
        b.stepAt += (if (b.facingLeft) -move else move) / unit
        if (b.stepAt >= b.stepLen) {
            b.steps++
            b.drawAt(b.stepTo)
            startStep(b, aim)
        }
        val f = airborne(b)
        b.drawAt(b.stepFrom + (b.stepTo - b.stepFrom) * f)
        b.lift = 4f * f * (1f - f) * b.gait.lift * (if (b.running) RUN_LIFT else 1f) * min(1f, b.stepLen * 2f / b.gait.cycle)
    }

    /** Langkah baru dari tempat gambarnya sekarang. Sisa jarak dibagi rata, jadi langkah terakhir mendarat tepat di tujuan. */
    private fun startStep(b: HeroBody, aim: Float) {
        val from = b.footX
        val left = abs(aim - b.x) / unit
        val ideal = b.gait.cycle / 2f * (if (b.running) RUN_STRIDE else 1f)
        b.facingLeft = aim < b.x
        b.stepLen = left / max(1, (left / ideal).roundToInt())
        b.stepAt = 0f
        b.stepAim = aim
        b.stepFrom = from
        b.stepTo = b.x + (if (b.facingLeft) -b.stepLen else b.stepLen) * unit
        b.drawAt(from)
    }

    /** Berhenti melangkah: gambar kembali ke titik pijaknya; sisa langkah yang terpotong dihaluskan sebentar. */
    private fun endStep(b: HeroBody, dt: Float) {
        b.stepLen = 0f
        b.stepAt = 0f
        b.lift = 0f
        b.slip = if (b.phase == BodyPhase.STAND && abs(b.slip) >= 0.5f) b.slip * max(0f, 1f - dt * 14f) else 0f
    }

    /** 0 selama telapak menapak, lalu 0..1 selama kakinya terangkat. */
    private fun airborne(b: HeroBody): Float {
        if (b.stepLen <= 0f) return 0f
        val plant = if (b.running) RUN_PLANT else PLANT
        return (((b.stepAt / b.stepLen).coerceIn(0f, 1f) - plant) / (1f - plant)).coerceAtLeast(0f)
    }

    private fun arrive(i: Int) {
        val b = bodies[i]
        val hop = b.hopNext
        val reached = b.hasGoal
        val act = b.goalAct
        b.phase = BodyPhase.STAND
        b.halt()
        b.waitMs = restMs()
        if (reached) {
            if (act != null) act(i, act)
        } else if (hop != null) {
            startHop(i, hop)
        }
    }

    /** Menuju tujuan sutradara: turun dulu ke lantai bila sedang di tombol atau kartu. */
    private fun pursue(i: Int) {
        val b = bodies[i]
        when (ledge(b.ledge)?.kind) {
            LedgeKind.FLOOR -> {
                b.targetX = b.goalX
                b.running = true
                b.phase = BodyPhase.WALK
            }
            LedgeKind.BUTTON -> startHop(i, floor.id)
            LedgeKind.CARD -> jumpDown(b)
            null -> fall(b)
        }
    }

    private fun startHop(i: Int, to: String) {
        val b = bodies[i]
        val l = ledge(to) ?: return
        val from = ledge(b.ledge)
        b.hopFromX = b.x
        b.hopFromY = b.y
        b.hopTo = to
        b.targetX = when {
            l.kind != LedgeKind.FLOOR -> l.center
            from != null && from.kind == LedgeKind.BUTTON ->
                clampOn(l, b.x + (if (b.x > l.center) -1f else 1f) * TAKEOFF * unit)
            else -> clampOn(l, b.x)
        }
        if (abs(b.targetX - b.x) > unit) b.facingLeft = b.targetX < b.x
        b.hopT = 0f
        b.hopMs = 420f + abs(l.top - b.y) / unit * 2.2f
        b.vx = 0f
        b.hopNext = null
        b.phase = BodyPhase.HOP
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
        val arc = (max(0f, b.hopFromY - endY) * 0.25f + HOP_ARC * unit) * 4f * t * (1f - t)
        b.x = b.hopFromX + (endX - b.hopFromX) * t
        b.y = b.hopFromY + (endY - b.hopFromY) * t - arc
        if (t < 1f) return
        b.ledge = to.id
        b.phase = BodyPhase.STAND
        b.waitMs = if (to.kind == LedgeKind.BUTTON) 2_200f + 3_000f * rnd.nextFloat() else 350f
        onLand(i)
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
        val goal = b.hasGoal
        b.vx = 0f
        b.vy = 0f
        b.ledge = l.id
        b.phase = BodyPhase.STAND
        b.floorOnly = false
        b.waitMs = if (l.kind == LedgeKind.FLOOR) 400f else 2_600f + 3_000f * rnd.nextFloat()
        b.landMs = LAND_POSE_MS
        if (abs(spot - b.x) <= 4f * unit) b.x = spot else startHop(i, l.id)
        onLand(i)
        if (thrown && !goal && b.phase == BodyPhase.STAND) act(i, AnimType.ATTACK)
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
        val edge = (if (b.flyer) FLY_EDGE else MARGIN) * unit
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
        b.hopNext = null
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
        if (b.phase == BodyPhase.HELD) return
        val dt = dtMs / 1000f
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
                    val speed = b.gait.speed * (if (b.running) RUN else 1f) * unit * brake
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

    // ------------------------------------------------------------------ keputusan sendiri

    private fun restMs(): Float =
        (if (quiet) 2_600f else 420f) + rnd.nextFloat() * (if (quiet) 4_000f else 1_500f)

    private fun think(i: Int) {
        val b = bodies[i]
        if (b.waitMs > 0f || busy(i) || b.hasGoal || b.moving) return
        if (b.phase != BodyPhase.STAND && b.phase != BodyPhase.FLY) return
        if (b.glideMs > 0f || assembleUntilMs > 0f || inDuet(i)) return
        val here = if (b.flyer) null else ledge(b.ledge) ?: return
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
            b.flyer -> thinkFlyer(i, r)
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
        } else if (r < 0.76f || mode == DesktopMode.WALK) {
            flyTo(i, freeSkyX(i), laneTop + (laneBottom - laneTop) * rnd.nextFloat())
        } else {
            act(i, if (r < 0.89f) AnimType.ATTACK else AnimType.SPECIAL)
        }
    }

    private fun thinkOnButton(i: Int, here: Ledge, r: Float) {
        val b = bodies[i]
        val next = if (r < 0.30f) freeButton(i, here) else null
        when {
            next != null -> startHop(i, next.id)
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
                val side = if (b.x <= button.center) -1f else 1f
                walkTo(b, button.center + side * TAKEOFF * unit)
                b.hopNext = button.id
            }
            r < 0.76f || mode == DesktopMode.WALK -> walkTo(b, freeFloorX(i), run = r < 0.12f)
            r < 0.95f -> act(i, if (r < 0.87f) AnimType.ATTACK else AnimType.SPECIAL)
            else -> {
                b.facingLeft = !b.facingLeft
                b.waitMs = restMs()
            }
        }
    }

    private fun walkTo(b: HeroBody, x: Float, run: Boolean = false) {
        b.targetX = x
        b.running = run
        b.hopNext = null
        b.phase = BodyPhase.WALK
    }

    private fun freeFloorX(i: Int): Float = roomiest(i, restLeft, restRight) { !it.flyer && it.ledge == floor.id }

    private fun freeSkyX(i: Int): Float = roomiest(i, skyLeft, skyRight) { it.flyer }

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
                    o.phase == BodyPhase.WALK -> o.targetX
                    o.routing -> o.routeX[o.routeLen - 1]
                    else -> o.x
                }
                room = min(room, abs(x - at))
            }
            val comfort = (if (b.flyer) 56f else 34f) * unit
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
     * Mainkan satu aksi atlas di tempat hero berada sekarang. MOVEMENT = benar-benar bergerak:
     * hero terbang keliling layar, hero berdiri meloncat di tempat.
     * [aim] = boleh berbalik supaya aksi yang menjangkau jauh tidak keluar layar.
     */
    fun act(i: Int, type: AnimType, aim: Boolean = true) {
        if (i !in roster || i == held) return
        val b = bodies[i]
        if (b.phase == BodyPhase.HOP || b.phase == BodyPhase.AIR) return
        b.halt()
        if (!b.flyer) b.phase = BodyPhase.STAND
        b.landMs = 0f
        b.waitMs = restMs()
        if (type == AnimType.MOVEMENT) {
            if (b.flyer) lap(i) else startHop(i, b.ledge)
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
            nextDuetMs = nowMs + HeroStageMath.duetGapMs(duetCount)
            startDuet(HeroStageMath.duetAt(duetCount++))
        } else if (nowMs >= nextUltimateMs && ready(heroOfDay)) {
            nextUltimateMs = nowMs + ULTIMATE_GAP_MS
            act(heroOfDay, AnimType.ULTIMATE)
        }
    }

    /** Dua hero berlari saling mendekat, berhadapan, baru beraksi berurutan. */
    private fun startDuet(d: HeroStageMath.Duet) {
        val lead = d.leadId - 1
        val partner = d.partnerId - 1
        if (!ready(lead) || !ready(partner)) return
        val a = bodies[lead]
        val b = bodies[partner]
        duet = d
        duetPartnerAtMs = -1f
        duetDeadlineMs = nowMs + 5_000f
        val gap = d.gap * unit
        val low = restLeft + gap
        val mid = ((a.x + b.x) / 2f).coerceIn(low, max(low, restRight - gap))
        val side = if (a.x <= b.x) -1f else 1f
        goTo(lead, mid + side * gap, null)
        goTo(partner, mid - side * gap, null)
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

    private fun goTo(i: Int, x: Float, act: AnimType?) {
        val b = bodies[i]
        states[i].resetToIdle()
        if (b.flyer) {
            flyTo(i, x, laneBottom, run = true)
        } else {
            b.goalX = x
            b.hopNext = null
            if (b.phase == BodyPhase.WALK) {
                b.targetX = x
                b.running = true
            }
        }
        b.goalAct = act
        b.hasGoal = true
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
            b.x = freeSkyX(i)
            b.y = (laneTop + laneBottom) / 2f
        }
        if (inDuet(i)) duet = null
        b.glideMs = 0f
        if (states[i].current !== states[i].def.scene) {
            b.sceneNext = true
            act(i, AnimType.ULTIMATE)
        }
        // Tetap di tempat sampai selesai bicara.
        b.waitMs = SPEECH_MS + 400f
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
                i !in roster || i == held || bodies[i].routing || (busy(i) && !inScene) -> hush()
                inScene -> if (states[i].frameIndex >= SPEECH_FRAME) {
                    speaker = i
                    speechEndsMs = nowMs + SPEECH_MS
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
            if (!b.flyer || !ready(i) || inDuet(i) || b.hasGoal || (b.routing && b.running)) continue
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
            val top = if (b.flyer) b.y - 24f * unit else b.y - BODY_H * unit
            val bottom = if (b.flyer) b.y + 24f * unit else b.y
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
            b.flyer -> 0
            b.ledge != floor.id -> 1
            else -> 2
        }
    }

    fun pickUp(i: Int): Boolean {
        if (held >= 0 || i !in roster) return false
        val b = bodies[i]
        if (inDuet(i)) duet = null
        b.halt()
        b.floorOnly = false
        b.glideMs = 0f
        b.landMs = 0f
        b.phase = BodyPhase.HELD
        held = i
        states[i].resetToIdle()
        return true
    }

    /** (x, y) = titik pijak yang diinginkan untuk hero berdiri, atau pusat badan untuk hero terbang. */
    fun dragTo(x: Float, y: Float) {
        val b = bodies.getOrNull(held) ?: return
        val edge = MARGIN * unit
        if (abs(x - b.x) > unit) b.facingLeft = x < b.x
        b.x = x.coerceIn(edge, max(edge, width - edge))
        b.y = y.coerceIn(BODY_H * unit, max(BODY_H * unit, height - 4f * unit))
    }

    /** Dilepas dengan kecepatan jari (px per detik). */
    fun release(vx: Float, vy: Float) {
        val b = bodies.getOrNull(held) ?: return
        held = -1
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

    /** Frame sheet jalan untuk langkah sekarang: menapak, mendorong, terangkat, turun; kaki kiri dan kanan bergantian. */
    fun walkFrame(i: Int, frames: Int): Int {
        val b = bodies[i]
        val f = airborne(b)
        val pose = when {
            f > 0.72f -> 3
            f > 0f -> 2
            b.stepAt > b.stepLen * PUSH -> 1
            else -> 0
        }
        return (if (frames >= 8) STRIP_POSES else ROW_POSES)[b.steps % 2 * 4 + pose]
    }

    /** Naik-turun halus hero terbang (px layar). */
    fun bob(i: Int): Float {
        if (!bodies[i].flyer || i == held) return 0f
        return sin((nowMs / 1000f * 0.55f + i * 0.31f) * 2f * PI.toFloat()) * 3f * unit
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

        /** Lari: langkah lebih panjang, lebih tinggi, dan menapak lebih singkat. */
        const val RUN_STRIDE = 1.6f
        const val RUN_LIFT = 1.5f
        const val RUN_PLANT = 0.24f

        /** Bagian langkah saat telapak menapak, dan saat tumit mulai mendorong. */
        const val PLANT = 0.4f
        const val PUSH = 0.16f

        /** Urutan frame dua langkah: strip jalan 8 frame, dan baris MOVEMENT atlas (frame 1 dan 4 = menapak). */
        private val STRIP_POSES = intArrayOf(0, 1, 2, 3, 4, 5, 6, 7)
        private val ROW_POSES = intArrayOf(1, 1, 2, 3, 4, 4, 5, 0)
        const val GRAVITY = 1_150f
        const val MAX_THROW = 900f
        const val TUMBLE_SPEED = 300f
        const val MIN_BOUNCE = 170f
        const val BOUNCE_KEEP = 0.36f
        const val MAX_BOUNCES = 2
        const val HOP_ARC = 16f

        /** Selisih tinggi terbesar yang bisa diloncati sekali jalan. */
        const val MAX_CLIMB = 84f
        const val TAKEOFF = 38f
        const val LANE_LOW = 84f
        const val LANE_HIGH = 150f
        const val SWOOP = 150f
        const val GLIDE_MS = 650f
        const val LAND_POSE_MS = 900f
        const val ULTIMATE_GAP_MS = 12_000f
        const val LAP_GAP_MS = 26_000f

        /** Adegan panjang tampil sendiri: pertama kali tidak lama setelah aplikasi dibuka, lalu sesekali. */
        const val FIRST_SCENE_MS = 9_000f
        const val SCENE_GAP_MS = 45_000f

        /** Frame adegan saat sihir waktunya mereda dan hero mulai bicara, dan lama balonnya tampil setelah adegan. */
        const val SPEECH_FRAME = 58
        const val SPEECH_MS = 2_800f
        private val LANES = floatArrayOf(0.15f, 0.9f, 0.4f, 1f, 0f)

        private fun gaitOf(id: Int): Gait = when (id) {
            HeroStageMath.ID_HULK -> Gait(speed = 24f, cycle = 30f, lift = 2f)
            HeroStageMath.ID_THOR -> Gait(speed = 22f, cycle = 24f, lift = 2f)
            HeroStageMath.ID_BLACK_PANTHER -> Gait(speed = 34f, cycle = 27f, lift = 2f)
            HeroStageMath.ID_HAWKEYE -> Gait(speed = 28f, cycle = 25f)
            HeroStageMath.ID_BLACK_WIDOW -> Gait(speed = 30f, cycle = 24f)
            HeroStageMath.ID_SPIDER_MAN -> Gait(speed = 56f, cycle = 30f)
            HeroStageMath.ID_FALCON -> Gait(speed = 60f, cycle = 30f)
            HeroStageMath.ID_WAR_MACHINE -> Gait(speed = 54f, cycle = 30f)
            HeroStageMath.ID_DOCTOR_STRANGE -> Gait(speed = 34f, cycle = 30f)
            HeroStageMath.ID_VISION -> Gait(speed = 38f, cycle = 30f)
            else -> Gait(speed = 26f, cycle = 24f)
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
