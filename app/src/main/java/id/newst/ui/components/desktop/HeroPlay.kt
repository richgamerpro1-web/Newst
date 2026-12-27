package id.newst.ui.components.desktop

import id.newst.pixelengine.engine.AnimType
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** Permainan yang bisa dimulai dari kipas aksi. [hint] = ajakan singkat saat dimulai, [seconds] = lamanya. */
enum class HeroGame(val label: String, val hint: String, val seconds: Int) {
    BALL("Bola", "Lempar bolanya, hero akan menendang balik", 40),
    LIGHT("Cahaya", "Geser cahayanya, semua hero mengejar", 30),
    STARS("Bintang", "Ketuk bintangnya sebelum ditangkap hero", 24),
    BALLOON("Balon", "Ketuk balonnya sampai meletus", 30),
    RACE("Balapan", "Ketuk jagoanmu berkali-kali supaya ngebut", 22),
    DANCE("Joget", "Ketuk hero yang jogetnya paling asyik", 13),
    WAVE("Ola", "Ketuk hero mana saja untuk memulai ombak", 18),
    MOON("Bulan", "Lempar hero, gravitasinya ringan", 26),
}

/** Benda kecil yang melayang sebentar lalu hilang. */
enum class Glyph { HEART, NOTE, STAR, SPARK }

/** Satu [Glyph] di udara; dalam px layar. [tint] = pilihan warnanya. */
class Floater {
    var glyph = Glyph.SPARK
    var x = 0f
    var y = 0f
    var vx = 0f
    var vy = 0f
    var ageMs = 0f
    var lifeMs = 0f
    var tint = 0
    val alive: Boolean get() = ageMs < lifeMs
}

/** Balon yang membawa hero [hero] (-1 = lepas dan terbang sendiri). x,y = pusat balonnya. */
class Balloon(var hero: Int, var x: Float, var y: Float, val tint: Int)

/** Bintang jatuh; berayun di sekitar [homeX]. */
class FallingStar(val homeX: Float, var y: Float, val phase: Float, val tint: Int) {
    var x = homeX
    var catcher = -1
}

/**
 * Main bareng: bola, cahaya, bintang jatuh, balon, balapan, joget, ola, dan gravitasi bulan. Selalu dimulai pengguna, selalu
 * selesai sendiri, dan tidak pernah lebih dari satu sekaligus. Hanya mengatur ke mana hero bergerak dan kapan ia beraksi
 * lewat [DesktopHeroWorld]; gambar heronya sendiri tidak disentuh.
 *
 * Seperti dunianya, kelas ini tidak menyentuh Android, jadi seluruh permainannya diuji di JVM (HeroPlayTest).
 */
class HeroPlay internal constructor(private val world: DesktopHeroWorld) {
    private val rnd get() = world.rnd
    private val u get() = world.unit
    private val now get() = world.nowMs
    private val bodies get() = world.bodies
    private val roster get() = world.roster

    var game: HeroGame? = null
        private set
    private var startMs = 0f
    private var endMs = 0f

    /** Banyaknya permainan yang sudah dimulai; berubah = permainan baru. */
    var round = 0
        private set

    /** Sisa waktunya, 1..0. */
    val left: Float get() = if (game == null) 0f else ((endMs - now) / (endMs - startMs)).coerceIn(0f, 1f)

    /** Gravitasi terhadap biasanya. */
    val gravity: Float get() = if (game == HeroGame.MOON) MOON_GRAVITY else 1f

    val floaters = List(MAX_FLOATERS) { Floater() }
    private var nextFloater = 0

    /** Poin tiap hero di permainan ini: tendangan atau bintang yang ditangkap. */
    private val points = IntArray(bodies.size)
    private val cooldownMs = FloatArray(bodies.size)

    /** Berapa kali tiap hero terbang sudah turun untuk menendang bola, dan kapan yang berikutnya boleh turun. */
    private val joins = IntArray(bodies.size)
    private var nextJoinMs = 0f

    /** Sampai kapan hero terbang yang turun masih mengejar bola: sampai ia menendangnya, atau [STAY_MS]. 0 = bukan tamu. */
    private val guestUntilMs = FloatArray(bodies.size)

    /** Sundulan beruntun; sesudah [MAX_HEADERS] bolanya dibiarkan jatuh supaya ada yang menendangnya. */
    private var headers = 0

    /** Ada yang harus digambar di luar heronya. */
    val visible: Boolean get() = game != null || balloons.isNotEmpty() || floaters.any { it.alive }

    // ------------------------------------------------------------------ mulai dan selesai

    /** Memulai [next]; yang sedang berjalan diakhiri dulu. false = belum ada hero di panggung. */
    fun start(next: HeroGame): Boolean {
        if (!world.placed || roster.isEmpty()) return false
        stop()
        world.clearStage()
        game = next
        round++
        startMs = now
        endMs = now + next.seconds * 1000f
        points.fill(0)
        cooldownMs.fill(0f)
        guestUntilMs.fill(0f)
        val kinds = when (next) {
            HeroGame.BALL -> listOf(ActKind.KICK)
            HeroGame.DANCE -> listOf(ActKind.DANCE, ActKind.JOY)
            else -> listOf(ActKind.JOY)
        }
        // Gambarnya mulai dimuat sekarang, supaya siap saat pertama kali dibutuhkan.
        for (i in roster) for (kind in kinds) bodies[i].acts[kind]?.let(world.library::request)
        when (next) {
            HeroGame.BALL -> {
                ballX = (world.restLeft + world.restRight) / 2f
                ballY = world.skyTop + 20f * u
                ballVx = (rnd.nextFloat() - 0.5f) * 160f * u
                ballVy = 0f
                ballSpin = 0f
                headers = 0
                nextJoinMs = now + JOIN_MS / 2
            }
            HeroGame.LIGHT -> {
                lightX = world.width / 2f
                lightY = world.floor.top - 60f * u
                lightHomeMs = now
            }
            HeroGame.STARS -> nextStarMs = now + 300f
            HeroGame.BALLOON -> for (i in roster) cooldownMs[i] = now + 200f + 2_200f * rnd.nextFloat()
            HeroGame.RACE -> lineUp()
            HeroGame.WAVE -> {
                wave(world.restLeft, now + 500f)
                callDown(2) { bodies[it].x }
            }
            HeroGame.DANCE, HeroGame.MOON -> Unit
        }
        return true
    }

    /** Berhenti sekarang juga: mainannya hilang dan hero kembali ke kesibukannya sendiri. */
    fun stop() {
        val was = game ?: return
        game = null
        grabbed = false
        when (was) {
            HeroGame.BALL -> burst(ballX, ballY, 10)
            HeroGame.LIGHT -> burst(lightX, lightY, 6)
            HeroGame.STARS -> {
                for (s in stars) burst(s.x, s.y, 2)
                stars.clear()
            }
            HeroGame.BALLOON -> for (b in balloons.toList()) pop(b)
            HeroGame.RACE -> {
                for (i in racers) bodies[i].pace = 0f
                racers = emptyList()
            }
            HeroGame.WAVE -> waveAt.fill(NEVER)
            HeroGame.DANCE, HeroGame.MOON -> Unit
        }
        for (i in roster) if (bodies[i].hasGoal) bodies[i].clearGoal()
    }

    /** Waktunya habis: yang poinnya terbanyak merayakannya. */
    private fun finish() {
        val was = game
        val best = roster.filter { it != world.held }.maxByOrNull { points[it] }
        stop()
        if (best == null || points[best] == 0) return
        world.cheer(best)
        joy(best)
        world.announce(best, if (was == HeroGame.BALL) "${points[best]} tendangan!" else "${points[best]} bintang!")
    }

    /** true = hero ini sedang diatur permainannya, jadi tidak memutuskan sendiri. */
    fun controls(i: Int): Boolean = when (game) {
        null -> false
        HeroGame.LIGHT, HeroGame.DANCE, HeroGame.WAVE -> true
        // Yang turun dari langit mengejar bolanya dulu, baru boleh lepas landas lagi.
        HeroGame.BALL -> !bodies[i].flyer || now < guestUntilMs[i]
        else -> !bodies[i].flyer
    }

    /** Aksi hero [i] sudah siap tetapi menunggu ketukan (joget) atau giliran ombaknya (ola). */
    fun holds(i: Int): Boolean = when (bodies[i].next?.kind) {
        ActKind.DANCE -> game == HeroGame.DANCE && world.frameNo % BEAT != 0
        ActKind.JOY -> game == HeroGame.WAVE && waveAt[i] != NEVER && now < waveAt[i]
        else -> false
    }

    // ------------------------------------------------------------------ satu langkah waktu

    internal fun step(dtMs: Float) {
        for (f in floaters) if (f.alive) {
            f.ageMs += dtMs
            f.x += f.vx * dtMs / 1000f
            f.y += f.vy * dtMs / 1000f
        }
        stepBalloons(dtMs)
        when (game) {
            HeroGame.BALL -> stepBall(dtMs / 1000f)
            HeroGame.LIGHT -> stepLight(dtMs / 1000f)
            HeroGame.STARS -> stepStars(dtMs / 1000f)
            HeroGame.BALLOON -> inflate()
            HeroGame.RACE -> stepRace()
            HeroGame.DANCE -> stepDance()
            HeroGame.WAVE -> stepWave()
            HeroGame.MOON -> stepMoon()
            null -> return
        }
        if (now >= endMs && game != null) finish()
    }

    /** Bebas disuruh bermain: berdiri tenang atau sedang berjalan, tidak beraksi. */
    private fun free(i: Int): Boolean = world.ready(i) && i != world.speaker

    private fun grounded(i: Int): Boolean =
        !bodies[i].aloft && bodies[i].phase == BodyPhase.STAND && bodies[i].move == Move.STAND && bodies[i].ledge == world.floor.id

    /** Berlari ke [x], kecuali sudah menuju ke sekitar sana. */
    private fun send(i: Int, x: Float, slack: Float = 10f) {
        val b = bodies[i]
        if (b.hasGoal && abs(b.goalX - x) < slack * u) return
        if (!b.hasGoal && abs(b.x - x) < slack * u && b.ledge == world.floor.id && !b.moving) return
        world.goTo(i, x, null, slack)
        b.onFoot = b.flyer
    }

    private fun joy(i: Int) = world.perform(i, ActOrder(AnimType.SPECIAL, short = true, kind = ActKind.JOY))

    /** Menonton: menghadap ke [x], dan yang masih di atas tombol atau kartu turun dulu. */
    private fun watch(i: Int, x: Float) {
        val b = bodies[i]
        if (b.phase != BodyPhase.STAND || b.hasGoal) return
        if (b.ledge != world.floor.id) send(i, world.freeFloorX(i)) else if (abs(x - b.x) > 6f * u) b.facingLeft = x < b.x
    }

    // ------------------------------------------------------------------ bola

    var ballX = 0f
        private set
    var ballY = 0f
        private set
    private var ballVx = 0f
    private var ballVy = 0f

    /** Putaran bolanya (radian). */
    var ballSpin = 0f
        private set

    private fun stepBall(dt: Float) {
        if (!grabbed) {
            var rest = dt
            while (rest > 0f) {
                val h = min(rest, 0.016f)
                rest -= h
                rollBall(h)
            }
            for (i in roster) if (i != world.held) touchBall(i)
        }
        val low = world.floor.top - ballY < 46f * u
        // Dari langit bergantian ada yang turun ke dekat bola dan ikut menendang.
        if (low && !grabbed && now >= nextJoinMs) {
            nextJoinMs = now + JOIN_MS
            callDown(1) { ballX }
        }
        // Sudah menendang, atau terlalu lama tidak kebagian: kembali ke langit, supaya yang lain dapat giliran turun.
        for (i in roster) if (guestUntilMs[i] > 0f && now >= guestUntilMs[i] && grounded(i) && free(i)) {
            guestUntilMs[i] = 0f
            bodies[i].clearGoal()
            world.takeOff(i)
        }
        // Dua yang mengejar; yang lain menonton dan siap menyundul.
        val near = roster.filter { !bodies[it].aloft && it != world.held && free(it) && controls(it) }.sortedBy { abs(bodies[it].x - ballX) }
        val (guests, team) = near.partition { bodies[it].flyer }
        // Yang turun dari langit didahulukan; seorang lagi berjaga di belakangnya kalau bolanya lewat.
        // Satu bola hanya ditendang satu hero dalam satu waktu: kalau tidak, mereka saling menutupi.
        val chasers = (guests.take(1) + team).take(2)
        for (i in near) {
            val n = chasers.indexOf(i)
            val b = bodies[i]
            val far = ballX - b.x
            if (n >= 0 && low && grounded(i) && !kicking() && abs(far) in (4f * u)..(KICK_REACH * u) && abs(ballVx) < 90f * u && !grabbed) {
                b.facingLeft = far < 0f
                b.clearGoal()
                world.perform(i, ActOrder(AnimType.ATTACK, aim = false, short = true, kind = ActKind.KICK))
            } else if (n >= 0) {
                val side = if (ballX + ballVx * 0.35f >= b.x) -1f else 1f
                send(i, ballX + ballVx * 0.35f + side * (16f + 22f * n) * u)
            } else {
                watch(i, ballX)
            }
        }
    }

    /** Mengajak [count] hero terbang yang paling jarang ikut: yang di udara turun ke dekat titik yang diminta, yang sudah berpijak langsung bermain. */
    private fun callDown(count: Int, at: (i: Int) -> Float) {
        var left = count
        for (i in roster.filter { bodies[it].flyer && free(it) }.sortedWith(compareBy({ joins[it] }, { abs(bodies[it].x - at(it)) }))) {
            if (left == 0) return
            if (bodies[i].aloft && !world.joinOnFoot(i, at(i))) continue
            joins[i]++
            guestUntilMs[i] = now + STAY_MS
            left--
        }
    }

    private fun kicking(): Boolean = roster.any { (bodies[it].act ?: bodies[it].next)?.kind == ActKind.KICK }

    private fun rollBall(h: Float) {
        val before = ballY
        ballVy += BALL_GRAVITY * u * h
        ballX += ballVx * h
        ballY += ballVy * h
        ballSpin += ballVx * h / (BALL_R * u)
        val r = BALL_R * u
        if (ballX < r) {
            ballX = r
            ballVx = abs(ballVx) * 0.8f
        }
        if (ballX > world.width - r) {
            ballX = world.width - r
            ballVx = -abs(ballVx) * 0.8f
        }
        if (ballY < world.skyTop + r && ballVy < 0f) {
            ballY = world.skyTop + r
            ballVy = abs(ballVy) * 0.6f
        }
        if (ballVy <= 0f) return
        for (l in world.ledges) {
            if (l.kind == LedgeKind.CARD) continue
            val on = if (l.kind == LedgeKind.FLOOR) ballX.coerceIn(l.left, l.right) else ballX
            if (on !in l.left..l.right) continue
            val top = l.topAt(on) - r
            // Tombol hanya memantulkan dari atas; lantai menahan dari mana pun.
            if (ballY < top || (l.kind == LedgeKind.BUTTON && before > top + 2f * u)) continue
            ballY = top
            ballVy = if (ballVy > 60f * u) -ballVy * 0.68f else 0f
            ballVx *= if (ballVy == 0f) 0.985f else 0.94f
            // Dari tombol yang bulat bolanya menggelinding turun, tidak diam di sana.
            if (l.kind == LedgeKind.BUTTON) ballVx += (if (ballX >= l.center) 1f else -1f) * 24f * u
        }
    }

    /** Badan hero memantulkan bola: yang di lantai menyundul, yang terbang menepisnya. */
    private fun touchBall(i: Int) {
        val b = bodies[i]
        if (now < cooldownMs[i]) return
        if (b.aloft) {
            val dx = ballX - b.x
            val dy = ballY - b.y
            val d = hypot(dx, dy)
            if (d > 24f * u) return
            cooldownMs[i] = now + 700f
            val k = 230f * u / max(d, u)
            ballVx = dx * k
            ballVy = dy * k - 60f * u
            sparkle(ballX, ballY)
            if (free(i) && ActKind.AIR in b.acts) world.perform(i, ActOrder(AnimType.ATTACK, short = true, kind = ActKind.AIR))
            return
        }
        if (headers >= MAX_HEADERS) return
        val head = b.y + (b.actY - DesktopHeroWorld.BODY_H) * u
        if (ballVy <= 0f || abs(ballX - b.x - b.actX * u) > 17f * u || ballY + BALL_R * u !in (head - 6f * u)..(head + 12f * u)) return
        cooldownMs[i] = now + 420f
        headers++
        ballVy = -(280f + 110f * rnd.nextFloat()) * u
        ballVx += (rnd.nextFloat() - 0.5f) * 190f * u
        points[i]++
        sparkle(ballX, ballY)
        if (grounded(i) && !world.busy(i)) world.bounce(i, 6f)
    }

    /** Kaki hero [i] mengenai titik tendangnya (gambar yang ditandai di aksinya). */
    internal fun kicked(i: Int) {
        if (game != HeroGame.BALL || grabbed) return
        val b = bodies[i]
        val side = if (b.facingLeft) -1f else 1f
        val ahead = (ballX - b.x) * side / u
        if (ahead !in -8f..(KICK_REACH + 12f) || world.floor.top - ballY > 54f * u) return
        cooldownMs[i] = now + 500f
        guestUntilMs[i] = min(guestUntilMs[i], now)
        headers = 0
        ballVx = side * (110f + 170f * rnd.nextFloat()) * u
        ballVy = -(300f + 150f * rnd.nextFloat()) * u
        points[i]++
        sparkle(ballX, ballY)
    }

    // ------------------------------------------------------------------ cahaya

    var lightX = 0f
        private set
    var lightY = 0f
        private set
    private var lightHomeMs = 0f
    private var handX = 0f
    private var handY = 0f

    private fun stepLight(dt: Float) {
        val wantX: Float
        val wantY: Float
        if (grabbed) {
            // Sedikit di atas jari, supaya cahayanya tetap terlihat.
            wantX = handX
            wantY = handY - 26f * u
        } else {
            val t = (now - lightHomeMs) / 1000f
            wantX = world.width * (0.5f + 0.38f * sin(t * 0.9f) * cos(t * 0.31f))
            wantY = world.floor.top - (56f + 34f * sin(t * 1.7f)) * u
        }
        val k = min(1f, dt * if (grabbed) 14f else 3.2f)
        lightX += (wantX.coerceIn(8f * u, world.width - 8f * u) - lightX) * k
        lightY += (wantY.coerceIn(world.skyTop + 8f * u, world.floor.top - 6f * u) - lightY) * k

        val chasers = roster.filter { it != world.held }
        for ((n, i) in chasers.withIndex()) {
            val b = bodies[i]
            // Berpencar di sekitarnya, tidak bertumpuk di satu titik.
            val spread = (if (n % 2 == 0) 1f else -1f) * (n + 1) / 2 * 15f * u
            if (b.aloft) {
                if (!free(i) || now < cooldownMs[i]) continue
                cooldownMs[i] = now + 320f
                val y = (lightY - (18f + 8f * (n % 3)) * u).coerceIn(world.skyTop + 30f * u, max(world.skyTop + 30f * u, world.laneBottom))
                if (hypot(lightX + spread - b.x, y - b.y) > 26f * u) world.flyTo(i, lightX + spread, y, run = true)
                continue
            }
            if (!free(i)) continue
            val at = lightX + spread * 0.7f
            val up = (b.y - lightY) / u - 40f
            if (!b.flyer && abs(lightX - b.x) < 30f * u && grounded(i) && up in 0f..70f && now >= cooldownMs[i]) {
                // Melompat menangkapnya, setinggi cahayanya.
                cooldownMs[i] = now + 900f + 900f * rnd.nextFloat()
                b.clearGoal()
                b.facingLeft = lightX < b.x
                world.bounce(i, (up + 8f).coerceIn(12f, 62f))
            } else {
                send(i, at, slack = 14f)
                if (!b.hasGoal) watch(i, lightX)
            }
        }
        if (!grabbed && now >= caughtMs) for (i in chasers) {
            val b = bodies[i]
            if (b.phase != BodyPhase.HOP || abs(lightX - b.x) > 14f * u || lightY !in (b.y - 56f * u)..(b.y - 20f * u)) continue
            // Kena! Cahayanya lolos ke sisi lain.
            caughtMs = now + 1_600f
            burst(lightX, lightY, 6)
            lightHomeMs -= 1_700f
            lightX = if (lightX < world.width / 2f) world.width * 0.85f else world.width * 0.15f
            break
        }
    }

    private var caughtMs = 0f

    // ------------------------------------------------------------------ bintang jatuh

    val stars = ArrayList<FallingStar>()
    private var nextStarMs = 0f

    private fun stepStars(dt: Float) {
        if (now >= nextStarMs && stars.size < MAX_STARS && endMs - now > 3_500f) {
            nextStarMs = now + 480f + 520f * rnd.nextFloat()
            val x = world.restLeft + (world.restRight - world.restLeft) * rnd.nextFloat()
            stars += FallingStar(x, world.skyTop + 6f * u, rnd.nextFloat() * 6f, stars.size + round)
        }
        val taken = stars.mapNotNull { s -> s.catcher.takeIf { it >= 0 } }.toHashSet()
        val gone = ArrayList<FallingStar>()
        for (s in stars) {
            s.y += STAR_SPEED * u * dt
            s.x = s.homeX + sin(now / 620f + s.phase) * 14f * u
            if (s.catcher >= 0 && (s.catcher !in roster || s.catcher == world.held)) s.catcher = -1
            if (s.catcher < 0) {
                val i = roster.filter { !bodies[it].flyer && it !in taken && free(it) }.minByOrNull { abs(bodies[it].x - s.homeX) }
                if (i != null) {
                    s.catcher = i
                    taken += i
                }
            }
            if (s.catcher >= 0 && !world.busy(s.catcher)) send(s.catcher, s.homeX, slack = 8f)
            val by = roster.firstOrNull { i ->
                val b = bodies[i]
                !b.aloft && i != world.held && abs(s.x - b.x) < 19f * u && s.y in (b.y - 56f * u)..b.y
            }
            if (by != null) {
                points[by]++
                burst(s.x, s.y, 4)
                gone += s
                if (grounded(by) && !world.busy(by)) world.bounce(by, 10f)
            } else if (s.y >= world.floor.top - 4f * u) {
                sparkle(s.x, s.y)
                gone += s
            }
        }
        stars.removeAll(gone.toSet())
        for (i in roster) if (!bodies[i].flyer && i !in taken && free(i)) watch(i, stars.firstOrNull()?.x ?: bodies[i].x)
    }

    // ------------------------------------------------------------------ balon

    val balloons = ArrayList<Balloon>()

    /** Hero yang berdiri tenang mendapat balon dan terangkat pelan-pelan. */
    private fun inflate() {
        if (endMs - now < 3_000f) return
        for (i in roster) {
            val b = bodies[i]
            if (b.flyer) continue
            if (balloons.count { it.hero >= 0 } >= MAX_BALLOONS || now < cooldownMs[i] || !free(i) || !grounded(i)) {
                if (free(i)) watch(i, world.width / 2f)
                continue
            }
            cooldownMs[i] = Float.MAX_VALUE
            world.lift(i)
            balloons += Balloon(i, b.x, b.y - BALLOON_UP * u, i)
        }
    }

    private fun stepBalloons(dtMs: Float) {
        if (balloons.isEmpty()) return
        val dt = dtMs / 1000f
        val iterator = balloons.iterator()
        while (iterator.hasNext()) {
            val o = iterator.next()
            val i = o.hero
            if (i >= 0 && (i !in roster || bodies[i].phase != BodyPhase.FLOAT)) {
                // Heronya diangkat, terlempar, atau disembunyikan: balonnya lepas.
                o.hero = -1
                cooldownMs[i] = now + 4_000f
            }
            if (o.hero < 0) {
                o.y -= 95f * u * dt
                o.x += sin(now / 300f + o.tint) * 14f * u * dt
                if (o.y < -24f * u) iterator.remove()
                continue
            }
            val b = bodies[i]
            val roof = min(world.skyTop + (92f + 26f * (i % 4)) * u, world.floor.top - 40f * u)
            b.y += (roof - b.y).coerceIn(-34f * u * dt, 34f * u * dt)
            b.x = (b.x + cos(now / 900f + i * 1.7f) * 16f * u * dt).coerceIn(16f * u, world.width - 16f * u)
            // Balonnya sedikit mendahului ayunan badannya.
            o.x = b.x + sin(now / 700f + i * 1.7f) * 4f * u
            o.y = b.y - BALLOON_UP * u
        }
    }

    private fun pop(o: Balloon) {
        balloons.remove(o)
        burst(o.x, o.y, 8)
        val i = o.hero
        if (i < 0) return
        cooldownMs[i] = now + 3_200f + 2_000f * rnd.nextFloat()
        world.drop(i)
    }

    // ------------------------------------------------------------------ balapan

    var racers: List<Int> = emptyList()
        private set
    private var goMs = 0f
    private var readyMs = 0f
    private val boostMs = FloatArray(bodies.size)
    private var winner = -1

    /** Garis finisnya (px layar). */
    val finishX: Float get() = world.restRight - 12f * u

    /** Hitungan sebelum mulai: 3, 2, 1, lalu 0 (mulai!) sebentar; -1 = tidak ada. */
    val countdown: Int
        get() = when {
            game != HeroGame.RACE || readyMs <= 0f -> -1
            now < goMs -> 1 + ((goMs - now) / 700f).toInt().coerceAtMost(2)
            now < goMs + 700f -> 0
            else -> -1
        }

    private fun lineUp() {
        racers = roster.filter { !bodies[it].flyer && it != world.held }.shuffled(rnd).take(MAX_RACERS)
        winner = -1
        goMs = 0f
        readyMs = 0f
        boostMs.fill(0f)
        if (racers.size < 2) {
            // Tidak ada lawan: selesai sebelum mulai.
            endMs = now
            return
        }
        racers.forEachIndexed { n, i -> world.goTo(i, startX(n), null, 3f) }
    }

    private fun startX(n: Int): Float = world.restLeft + n * 13f * u

    private fun stepRace() {
        racers = racers.filter { it in roster && it != world.held && (goMs <= 0f || bodies[it].phase != BodyPhase.AIR) }
        if (racers.isEmpty()) {
            endMs = now
            return
        }
        for (i in roster) if (!bodies[i].flyer && i !in racers && free(i)) {
            // Penonton menepi dari lintasan bila bisa, lalu menoleh ke pelarinya.
            watch(i, bodies[racers.first()].x)
        }
        if (readyMs <= 0f) {
            if (racers.any { !world.settled(it) || !grounded(it) } && now - startMs < 5_500f) return
            for (i in racers) bodies[i].facingLeft = false
            readyMs = now
            goMs = now + 2_100f
            return
        }
        if (now < goMs) return
        for ((n, i) in racers.withIndex()) {
            val b = bodies[i]
            if (b.phase == BodyPhase.WALK) {
                // Yang mulai lebih belakang sedikit lebih cepat; ketukan pengguna yang menentukan.
                b.pace = if (now < boostMs[i]) 3.4f else 1.75f + 0.09f * ((i * 7 + round * 3) % 5)
            } else if (free(i) && b.x < finishX - 20f * u && i != winner && !b.hasGoal) {
                b.waitMs = 0f
                world.runTo(i, finishX + (14f + (racers.size - 1 - n) * 4f) * u)
            }
            if (winner < 0 && b.x >= finishX) {
                winner = i
                burst(finishX, b.y - 60f * u, 10)
                endMs = min(endMs, now + 3_600f)
            }
        }
        if (winner in roster && winner != world.held && world.ready(winner) && grounded(winner) && now >= cooldownMs[winner]) {
            cooldownMs[winner] = Float.MAX_VALUE
            world.announce(winner, "Juara!")
            world.cheer(winner)
            joy(winner)
        }
    }

    // ------------------------------------------------------------------ joget dan ola

    private fun stepDance() {
        for (i in roster) {
            if (i == world.held || !world.ready(i)) continue
            if (endMs - now > 2_600f) world.perform(i, ActOrder(AnimType.SPECIAL, aim = false, short = true, kind = ActKind.DANCE))
        }
        if (world.frameNo % BEAT != 0 || world.frameNo == noteFrame) return
        noteFrame = world.frameNo
        val dancer = roster.filter { bodies[it].act?.kind == ActKind.DANCE }.randomOrNull(rnd) ?: return
        val b = bodies[dancer]
        float(Glyph.NOTE, b.x + (rnd.nextFloat() - 0.5f) * 30f * u, b.y - 56f * u, 0f, -34f * u, 1_100f, noteFrame / BEAT)
    }

    private var noteFrame = -1
    private val waveAt = FloatArray(bodies.size) { NEVER }

    /** Ombak dari [x]: tiap hero meloncat begitu ombaknya sampai di tempatnya. */
    private fun wave(x: Float, at: Float) {
        for (i in roster) {
            waveAt[i] = at + abs(bodies[i].x - x) / (WAVE_SPEED * u) * 1000f
            if (!bodies[i].aloft && free(i)) joy(i)
        }
        nextWaveMs = at + 4_200f
    }

    private var nextWaveMs = 0f

    private fun stepWave() {
        for (i in roster) {
            val b = bodies[i]
            if (waveAt[i] == NEVER || now < waveAt[i]) {
                if (!b.aloft && free(i)) watch(i, world.width / 2f)
                continue
            }
            if (b.aloft && free(i)) {
                waveAt[i] = NEVER
                world.boost(i, -210f * u)
            } else if (b.next == null || now > waveAt[i] + 1_500f) {
                waveAt[i] = NEVER
            }
        }
        // Tidak ada yang mengetuk: ombak berikutnya datang dari sisi yang berlawanan.
        if (now >= nextWaveMs && endMs - now > 4_000f) {
            fromRight = !fromRight
            wave(if (fromRight) world.restRight else world.restLeft, now + 200f)
        }
    }

    private var fromRight = false

    // ------------------------------------------------------------------ bulan

    /** Pusat bulannya (px layar). */
    val moonX: Float get() = world.width * 0.78f
    val moonY: Float get() = world.skyTop + 46f * u + 3f * u * sin(now / 1_100f)

    private fun stepMoon() {
        for (i in roster) {
            if (bodies[i].flyer || !free(i) || now < cooldownMs[i]) continue
            if (!grounded(i)) {
                watch(i, moonX)
                continue
            }
            cooldownMs[i] = now + 500f + 2_600f * rnd.nextFloat()
            moonHop(i, 26f + 44f * rnd.nextFloat())
        }
    }

    private fun moonHop(i: Int, height: Float) {
        val x = bodies[i].x + (rnd.nextFloat() - 0.5f) * 150f * u
        world.bounce(i, height, x.coerceIn(world.restLeft, world.restRight))
    }

    // ------------------------------------------------------------------ sentuhan

    /** Mainannya sedang dipegang jari. */
    var grabbed = false
        private set
    private var grabMoved = 0f

    /**
     * Jari menyentuh (x, y). true = kena mainan (bola, cahaya, bintang, balon, atau bulan), jadi feed tidak ikut tergulir.
     * Sentuhan di luar mainan tidak pernah diambil.
     */
    fun grab(x: Float, y: Float): Boolean {
        val reach = GRAB * u
        balloons.lastOrNull { hypot(it.x - x, it.y - y) < reach }?.let {
            pop(it)
            return true
        }
        when (game) {
            HeroGame.BALL -> if (hypot(ballX - x, ballY - y) < reach) {
                grabbed = true
                grabMoved = 0f
                ballVx = 0f
                ballVy = 0f
                return true
            }
            HeroGame.LIGHT -> if (hypot(lightX - x, lightY - y) < reach * 1.3f) {
                grabbed = true
                handX = x
                handY = y
                return true
            }
            HeroGame.STARS -> stars.filter { hypot(it.x - x, it.y - y) < reach }.minByOrNull { hypot(it.x - x, it.y - y) }?.let {
                burst(it.x, it.y, 8)
                stars.remove(it)
                return true
            }
            HeroGame.MOON -> if (hypot(moonX - x, moonY - y) < reach) {
                burst(moonX, moonY, 6)
                for (i in roster) if (!bodies[i].flyer && free(i) && grounded(i)) moonHop(i, 60f + 30f * rnd.nextFloat())
                return true
            }
            else -> Unit
        }
        return false
    }

    fun drag(x: Float, y: Float) {
        if (!grabbed) return
        if (game == HeroGame.BALL) {
            val r = BALL_R * u
            val toX = x.coerceIn(r, max(r, world.width - r))
            val toY = y.coerceIn(world.skyTop + r, max(world.skyTop + r, world.floor.top - r))
            grabMoved += abs(toX - ballX) + abs(toY - ballY)
            ballX = toX
            ballY = toY
        } else {
            handX = x
            handY = y
        }
    }

    /** Dilepas dengan kecepatan jari (px per detik). Bola yang hanya diketuk melambung. */
    fun release(vx: Float, vy: Float) {
        if (!grabbed) return
        grabbed = false
        headers = 0
        lightHomeMs = now
        if (game != HeroGame.BALL) return
        val cap = MAX_BALL * u
        if (grabMoved < 6f * u) {
            ballVx = (rnd.nextFloat() - 0.5f) * 200f * u
            ballVy = -380f * u
        } else {
            ballVx = vx.coerceIn(-cap, cap)
            ballVy = vy.coerceIn(-cap, cap)
        }
    }

    /** Hero [i] diketuk di tengah permainan. true = ketukannya bagian dari permainan. */
    internal fun tapped(i: Int): Boolean {
        val b = bodies[i]
        if (b.phase == BodyPhase.FLOAT) {
            balloons.firstOrNull { it.hero == i }?.let(::pop)
            return true
        }
        when (game) {
            HeroGame.RACE -> {
                if (i !in racers || goMs <= 0f) return false
                boostMs[i] = min(max(boostMs[i], now) + 420f, now + 1_400f)
                sparkle(b.x - 14f * u, b.y - 8f * u)
                return true
            }
            HeroGame.WAVE -> {
                wave(b.x, now + 120f)
                return true
            }
            HeroGame.DANCE -> {
                if (b.act == null) return false
                hearts(i, 3)
                b.queued = ActOrder(AnimType.SPECIAL, short = true, kind = ActKind.JOY)
                return true
            }
            else -> return false
        }
    }

    /** HP digoyang: bolanya ikut terlempar, dan pelarinya buyar. */
    internal fun shaken() {
        if (game == HeroGame.BALL && !grabbed) {
            ballVx = (rnd.nextFloat() - 0.5f) * 500f * u
            ballVy = -430f * u
        }
        if (game == HeroGame.RACE) stop()
    }

    /** Hero [i] diusap: hati kecil beterbangan. */
    internal fun hearts(i: Int, count: Int) {
        val b = bodies[i]
        val top = if (b.aloft) b.y - 24f * u else b.y - 52f * u
        repeat(count) { n ->
            float(Glyph.HEART, b.x + (rnd.nextFloat() - 0.5f) * 30f * u, top, (rnd.nextFloat() - 0.5f) * 26f * u, -(26f + 14f * n) * u, 900f + 120f * n, n)
        }
    }

    // ------------------------------------------------------------------ percikan

    private fun float(glyph: Glyph, x: Float, y: Float, vx: Float, vy: Float, lifeMs: Float, tint: Int) {
        val f = floaters[nextFloater]
        nextFloater = (nextFloater + 1) % floaters.size
        f.glyph = glyph
        f.x = x
        f.y = y
        f.vx = vx
        f.vy = vy
        f.ageMs = 0f
        f.lifeMs = lifeMs
        f.tint = tint
    }

    /** Percikan ke segala arah, dengan bintang kecil di sela-selanya. */
    private fun burst(x: Float, y: Float, count: Int) {
        val from = rnd.nextFloat() * 6f
        repeat(count) { n ->
            val a = from + 2f * PI.toFloat() * n / count
            val v = (46f + 40f * rnd.nextFloat()) * u
            float(if (n % 3 == 0) Glyph.STAR else Glyph.SPARK, x, y, cos(a) * v, sin(a) * v, 380f + 260f * rnd.nextFloat(), n)
        }
    }

    private fun sparkle(x: Float, y: Float) = burst(x, y, 3)

    /** Berubah bila ada yang perlu digambar ulang. */
    fun signature(): Int {
        if (!visible) return 0
        return now.toInt()
    }

    companion object {
        const val MAX_FLOATERS = 48

        /** Ukuran bola dan jangkauan jari untuk memegang mainan (px sprite, 1 px sprite = 1 dp): bidang sentuhnya 48 dp. */
        const val BALL_R = 7f
        const val GRAB = 24f
        const val BALL_GRAVITY = 640f
        const val MAX_BALL = 760f
        const val KICK_REACH = 30f

        /** Jeda antara dua hero terbang yang turun ikut bermain bola. */
        const val JOIN_MS = 7_000f
        const val STAY_MS = 11_000f
        const val MAX_HEADERS = 3

        const val STAR_SPEED = 84f
        const val MAX_STARS = 8
        const val MAX_BALLOONS = 6
        const val BALLOON_UP = 78f
        const val MAX_RACERS = 5
        const val WAVE_SPEED = 190f
        const val MOON_GRAVITY = 0.16f

        /** Satu ketukan joget (tick), sama dengan KETUK di aksi_main.py. */
        const val BEAT = 15
        private const val NEVER = -1f

        /** Lama terpental setinggi [height] (px sprite) dengan gravitasi [gravity] kali biasanya (ms). */
        fun hopMs(height: Float, gravity: Float): Float = 2_000f * sqrt(2f * height / (DesktopHeroWorld.GRAVITY * gravity))
    }
}
