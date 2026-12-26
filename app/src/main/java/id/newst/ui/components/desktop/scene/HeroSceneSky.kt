package id.newst.ui.components.desktop.scene

import id.newst.ui.components.HeroStageMath
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Melukis langit, awan, gunung, tebing, cincin cahaya, dan percikan adegan jurus, satu warna per px sprite. Tidak
 * menyentuh Android, jadi bisa dijalankan di thread mana pun dan diuji langsung.
 *
 * Cara pakai per gambar: [stateAt], lalu [paint] untuk tiap potongan baris (boleh serentak), lalu [finish].
 * Rumusnya sama dengan adegan-hero/langit.py; yang mahal (jarak, logaritma, profil cincin) disiapkan dulu di tabel.
 */
internal class HeroSceneSky(val script: HeroSceneScript, val layout: HeroSceneLayout) {
    val width = layout.width
    val height = layout.height
    private val colors = HeroSceneColors.of(script.heroId)
    private val rnd = Random(script.heroId * 7919)
    val rings = SceneRings(script, layout, rnd)

    private val cx = layout.centerX
    private val cy = layout.centerY
    private val radius = layout.radius
    private val hor = layout.horizon
    private val sunX = width * (0.80f - 0.035f * (script.heroId * 3 % 5))
    private val sunY = hor - 3f

    /** Baris terakhir yang masih bisa memperlihatkan langit. */
    private val skyRows = min(height, hor + 12)

    // ---- tabel yang tidak berubah selama adegan
    private val cloudA = texture(7 + 100 * script.heroId, 6)
    private val cloudB = texture(21 + 100 * script.heroId, 5)
    private val seaTexture = texture(33 + 100 * script.heroId, 5)
    private val cloudLevel = level()
    private val distance = FloatArray(width * skyRows)
    private val skyBase = FloatArray(width * skyRows)
    private val sunGlow = FloatArray(width * skyRows)
    private val sunDisc = ByteArray(width * skyRows)
    private val rSwirl: FloatArray
    private val rGlow: FloatArray
    private val rCool: FloatArray
    private val rHole: FloatArray
    private val rowFree = FloatArray(skyRows) { smooth((hor - it).toFloat(), hor * 0.04f, hor * 0.50f) }
    private val uOf = FloatArray(DEPTHS)
    private val vOf = FloatArray(DEPTHS)
    private val peaks: Array<IntArray>
    private val ledgeTop: IntArray
    private val ledgeStart: Int
    private val rock: FloatArray
    private val rockTop: BooleanArray
    private val stars: IntArray
    private val starPhase: FloatArray

    // ---- isi ulang tiap gambar
    private val core = FloatArray(width * skyRows)
    private val rim = FloatArray(width * skyRows)
    private val openSky = BooleanArray(width * skyRows)

    private val sparks = Array(if (height > width) 200 else 140) {
        floatArrayOf(rnd.nextFloat() * 6.283f, (0.4f + 8.2f * rnd.nextFloat().pow(0.9f)) * radius / 60f, 34f + 44f * rnd.nextFloat(), rnd.nextFloat() * 6.28f)
    }
    private val dust = Array(34) { floatArrayOf(rnd.nextFloat() * width, rnd.nextFloat() * height, 0.8f + 0.9f * rnd.nextFloat(), rnd.nextFloat() * 6.28f) }

    init {
        val far = hypot(max(cx, width - cx), max(cy, skyRows - cy)).toInt() + 4
        rSwirl = FloatArray(far) { exp(-(it / (radius * 1.55f)).pow(2)) }
        rGlow = FloatArray(far) { exp(-it / (radius * 0.62f)) }
        rCool = FloatArray(far) { exp(-((it - radius) / (radius * 0.55f)).pow(2)) }
        rHole = FloatArray(far) { 1f - smooth(it.toFloat(), radius * 0.9f, radius * 2f) }
        for (y in 0 until skyRows) for (x in 0 until width) {
            val i = y * width + x
            distance[i] = hypot(x - cx, y - cy) + 1e-4f
            val sun = hypot(x - sunX, (y - sunY) * 1.25f)
            sunGlow[i] = exp(-sun / (width * 0.30f))
            skyBase[i] = min(1.2f, (y.toFloat() / hor).pow(1.45f)) * 0.93f + 0.12f * sunGlow[i]
            val disc = hypot(x - sunX, y - sunY)
            sunDisc[i] = if (disc < 12.5f) 1 else if (disc < 14f) 2 else 0
        }
        for (k in 0 until DEPTHS) {
            val d = k * MAX_DEPTH / (DEPTHS - 1)
            uOf[k] = 0.62f / (0.30f + d)
            vOf[k] = 78f * ln(0.10f + d)
        }
        peaks = Array(3) { k ->
            val from = FloatArray(4) { rnd.nextFloat() }
            val y = FloatArray(width) { x ->
                var sum = 0f
                for (f in 0 until 4) sum += RIDGE_SIZE[f] * (1f - abs((x.toFloat() / width * RIDGE_WAVE[f] + from[f]) % 1f * 2f - 1f))
                sum
            }
            val low = y.min()
            val high = y.max()
            IntArray(width) { x -> base(k) - (((y[x] - low) / (high - low)).pow(1.5f) * height * RIDGE_HEIGHT[k] + rnd.nextFloat() * 0.8f).roundToInt() }
        }
        val fx = layout.footX
        val fy = layout.footY
        val notch = FloatArray(width / 5 + 2) { rnd.nextFloat() }
        ledgeTop = IntArray(width) { x -> fy - 7 + (if (notch[x / 5] > 0.8f) 1 else 0) - (if (notch[x / 5] < 0.12f) 1 else 0) }
        ledgeStart = fy - 8
        val grain = texture(91, 6)
        rock = FloatArray(width * (height - ledgeStart))
        rockTop = BooleanArray(rock.size)
        val seams = BooleanArray(rock.size)
        for ((j, x0) in (-30 until width + 60 step 37).withIndex()) for (y in fy - 7 until min(height, fy + 20)) {
            val x = (fx + (x0 - fx) * (1f + (y - fy) * 0.013f) + j % 3).toInt()
            if (x in 0 until width) seams[(y - ledgeStart) * width + x] = true
        }
        for (y in ledgeStart until height) for (x in 0 until width) {
            val i = (y - ledgeStart) * width + x
            val g = grain[(y and 255) * 256 + (x and 255)] / 65535f
            val lip = fy + 17 + (notch[x / 5] * 3f).roundToInt()
            val top = y < lip
            if (y in fy - 3..fy - 3 || y == fy + 5) if (g > 0.36f) seams[i] = true
            var v = if (top) 0.60f + 0.50f * (g - 0.5f) + 0.10f * (y - fy) / 17f
            else 0.40f + 0.95f * (g - 0.5f) - 0.16f * smooth(y.toFloat(), fy + 20f, fy + 90f)
            if (top && seams[i]) v -= 0.22f
            if (y == lip) v = 0.92f
            if (y == ledgeTop[x]) v = 0.66f
            rock[i] = v
            rockTop[i] = top && y >= ledgeTop[x]
        }
        val many = width * hor / 330
        stars = IntArray(many) { rnd.nextInt((hor * 0.85f).toInt()) * width + rnd.nextInt(width) }
        starPhase = FloatArray(many) { rnd.nextFloat() * 6.28f }
    }

    private fun base(k: Int) = hor + 5 + 7 * k

    // ------------------------------------------------------------------ keadaan

    fun stateAt(t: Float, lampX: Float, lamp: Float, out: SkyState) {
        val peak = script.peak.toFloat()
        val after = t - peak
        val rest = script.ticks - peak
        var beat = 0f
        for (hit in script.hits) if (t >= hit.tick && hit.tick != script.peak) beat += exp(-(t - hit.tick) / 5f) * hit.power
        if (out.push.size != rSwirl.size) out.push = FloatArray(rSwirl.size)
        out.push.fill(0f)
        for (hit in script.hits) {
            val age = t - hit.tick
            if (age < 0f || age >= 60f) continue
            val strength = hit.power * 4.5f * exp(-age / 13f)
            val front = 4f + age * 5.2f
            for (r in max(0, (front - 33f).toInt())..min(out.push.size - 1, (front + 33f).toInt())) {
                val d = (r - front) / 13f
                out.push[r] += strength * exp(-d * d)
            }
        }
        val before = if (after < 0f) 1f else 0f
        val joined = smooth(t, script.gather.toFloat(), script.gather + 30f) * before
        val tight = smooth(t, peak - 15f, peak - 1f) * before
        val fade = if (after >= 0f) exp(-after / 13f) else 0f
        rings.fill(t, beat, out)
        out.time = t
        out.swirl = 2.1f * smooth(t, script.gather.toFloat(), peak) * (1f - smooth(t, peak, peak + min(60f, rest - 4f)))
        out.hole = smooth(after, 0f, 12f) * (1f - smooth(after, 26f, rest + 30f))
        out.flash = (if (after >= 0f) 0.80f * exp(-after / 5f) else 0f) + min(0.16f, 0.05f * beat)
        out.glow = 0.45f * joined + 0.75f * tight + 1.1f * fade
        out.cool = 0.75f * joined + 0.5f * fade
        out.glint = if (after < 0f) tight else exp(-after / 4f)
        out.lampX = lampX
        out.lamp = lamp
    }

    // ------------------------------------------------------------------ lukisan

    /** Melukis baris [from] sampai sebelum [until]. Potongan baris yang berbeda boleh dilukis serentak. */
    fun paint(s: SkyState, out: IntArray, from: Int, until: Int) {
        val skyUntil = min(until, skyRows)
        if (from < skyUntil) {
            core.fill(0f, from * width, skyUntil * width)
            rim.fill(0f, from * width, skyUntil * width)
            for (k in 0 until s.ringCount) paintRing(s.rings, k * SkyState.RING, from, skyUntil)
        }
        val drift = s.time * DRIFT
        for (y in from until until) {
            val row = y * width
            val bayer = (y and 3) * 4
            for (x in 0 until width) {
                val i = row + x
                val b = BAYER[bayer + (x and 3)]
                out[i] = when {
                    y >= ledgeStart && y >= ledgeTop[x] -> ledge(s, x, y, b)
                    else -> below(s, x, y, b, drift).let { if (it != 0) it else if (y < skyRows) sky(s, x, y, i, b, drift) else colors.mountains[2] }
                }
            }
        }
    }

    private fun sky(s: SkyState, x: Int, y: Int, i: Int, b: Float, drift: Float): Int {
        val r = distance[i]
        val ri = r.toInt()
        val free = rowFree[y]
        // Awan diputar pusaran lalu didorong gelombang hantaman; dekat cakrawala tidak ikut terpuntir.
        val turn = s.swirl * free * rSwirl[ri]
        val k = 1f - s.push[ri] * free / r
        var dx = (x - cx) * k
        var dy = (y - cy) * k
        if (turn > 0.002f) {
            val c = cos(turn)
            val q = sin(turn)
            val nx = dx * c - dy * q
            dy = dx * q + dy * c
            dx = nx
        }
        val depth = ((hor - cy - dy) / hor).coerceIn(0f, MAX_DEPTH)
        val z = (depth * ((DEPTHS - 1) / MAX_DEPTH) + 0.5f).toInt()
        val u = (cx + dx - width * 0.5f) * uOf[z]
        val v = vOf[z]
        val d = 0.62f * sample(cloudA, u + drift, v) + 0.38f * sample(cloudB, u * 1.9f - drift, v * 1.9f + 40f) + cloudLevel
        val hole = s.hole * rHole[ri]
        val dense = d - hole * 0.55f
        val edge = rim[i]
        var color: Int
        if (dense + (b - 0.5f) * 0.05f > 0.47f) {
            val e = 0.62f * sample(cloudA, u + drift + 1.2f, v - 3.4f) + 0.38f * sample(cloudB, u * 1.9f - drift + 2f, v * 1.9f + 34f) + cloudLevel
            val low = 1f - min(1f, depth)
            val sun = sunGlow[i]
            // Bagian bawah awan disinari matahari rendah, sisi dekat cincin disinari cincin.
            val light = 0.20f + 2.6f * (d - e) + 0.50f * low * low + 0.30f * sun - 0.55f * (dense - 0.47f) +
                0.45f * min(1f, edge) + 0.55f * s.glow * rGlow[ri] + 0.45f * s.flash
            val cold = (1.5f * edge + 0.8f * s.cool * rCool[ri] - 0.25f * sun).coerceIn(0f, 1f) + (b - 0.5f) * 0.5f > 0.5f
            color = pick(if (cold) colors.lit else colors.cloud, light, b)
            openSky[i] = false
        } else {
            val disc = sunDisc[i].toInt()
            color = if (disc != 0) colors.sun[disc - 1] else pick(colors.sky, skyBase[i] + 0.10f * s.flash - 0.16f * hole, b)
            openSky[i] = disc == 0 && edge < 0.05f
        }
        val g = (min(edge, 1.2f) * 5f + b * 0.95f).toInt()
        if (g > 0) (min(g, 4) - 1).let { color = over(color, colors.edge[it], EDGE_ALPHA[it]) }
        val c = (min(core[i], 1.3f) * 5f + b * 0.9f).toInt()
        if (c > 0) (min(c, 5) - 1).let { color = over(color, colors.ring[it], CORE_ALPHA[it]) }
        if (s.glint > 0.02f) color = glint(s, x, y, r, b, color)
        return color
    }

    /** Kilau empat sudut di pusat cincin. */
    private fun glint(s: SkyState, x: Int, y: Int, r: Float, b: Float, under: Int): Int {
        val reach = s.glint * radius * 0.9f
        val ax = abs(x - cx)
        val ay = abs(y - cy)
        if (min(ax, ay) > 5f && r > 6f + reach * 0.3f || max(ax, ay) > reach + 8f) return under
        val soft = 2f + reach * 0.10f
        val v = max(exp(-ay / 1.1f) * max(0f, 1f - ax / reach), exp(-ax / 1.1f) * max(0f, 1f - ay / reach)) + exp(-(r / soft) * (r / soft))
        val n = (min(1f, v) * 4f + b * 0.9f).toInt()
        return if (n > 0) colors.ring[min(n, 4)] else under
    }

    /** Gunung dan lautan awan, dari yang terdepan; 0 = langitnya terlihat. */
    private fun below(s: SkyState, x: Int, y: Int, b: Float, drift: Float): Int {
        for (k in 2 downTo 0) {
            val base = base(k)
            if (y > base - 8) {
                val far = ((y - base + 6f) / (height - hor)).coerceIn(0f, 1f)
                val u = (x - width * 0.5f) / (0.35f + 2.2f * far) * 0.9f + drift
                val v = 60f * SEA_LOG[(far * 255f).toInt()] + 70f * k
                val d = sample(seaTexture, u, v)
                if (y > base - 8 + 10f * d && d + 3.2f * far > 0.42f) {
                    val warm = max(0f, 1f - abs(x - sunX) / (width * 0.8f))
                    val glow = max(0f, 1f - abs(x - cx) / (radius * 2.2f))
                    val light = 0.30f + 2f * (d - sample(seaTexture, u, v - 5f)) + 0.34f * warm * warm * (1f - far) - 0.5f * far +
                        0.22f * s.flash + 0.16f * s.glow * glow * glow
                    return pick(colors.sea, light, b)
                }
            }
            val top = peaks[k][x]
            if (y >= top && y <= base + 8) {
                return if (y == top && b < 0.45f && abs(x - sunX) < width * 0.45f) colors.mountainEdge else colors.mountains[k]
            }
        }
        return 0
    }

    /** Tebing, dengan cahaya cincin api dan ledakan di lantainya. */
    private fun ledge(s: SkyState, x: Int, y: Int, b: Float): Int {
        val i = (y - ledgeStart) * width + x
        val v = rock[i] + 0.10f * s.flash
        if (!rockTop[i]) return pick(colors.rock, v, b)
        var lamp = pool(x - layout.footX - s.lampX, y - layout.footY - 3f, 34f) * s.lamp
        if (script.heroId == HeroStageMath.ID_SHANG_CHI) lamp += 0.30f * pool((x - layout.footX).toFloat(), y - layout.footY - 3f, 26f)
        val color = pick(colors.rock, v + 0.30f * lamp, b)
        val n = (min(lamp, 1.2f) * 4f * (0.6f + 0.8f * rock[i]) + b * 0.9f).toInt()
        return if (n > 0) (min(n, 4) - 1).let { over(color, colors.lamp[it], LAMP_ALPHA[it]) } else color
    }

    private fun pool(dx: Float, dy: Float, wide: Float): Float {
        val a = dx / wide
        val c = dy / (wide * 0.30f)
        val q = a * a + c * c
        return if (q > 6f) 0f else exp(-q)
    }

    private fun paintRing(ring: FloatArray, at: Int, from: Int, until: Int) {
        val x0 = ring[at]
        val y0 = ring[at + 1]
        val a = ring[at + 2]
        val b = ring[at + 3]
        val co = cos(ring[at + 4])
        val si = sin(ring[at + 4])
        val head = ring[at + 5]
        val tail = ring[at + 6]
        val thick = ring[at + 7]
        val light = ring[at + 8]
        val reach = PROFILE_REACH * thick
        // Batas kotak elips yang diputar.
        val halfX = sqrt(a * a * co * co + b * b * si * si) + reach
        val halfY = sqrt(a * a * si * si + b * b * co * co) + reach
        for (y in max(from, (y0 - halfY).toInt())..min(until - 1, (y0 + halfY).toInt() + 1)) {
            val dy = y + 0.5f - y0
            for (x in max(0, (x0 - halfX).toInt())..min(width - 1, (x0 + halfX).toInt() + 1)) {
                val dx = x + 0.5f - x0
                val px = (dx * co + dy * si) / a
                val py = (-dx * si + dy * co) / b
                val q2 = px * px + py * py + 1e-12f
                val slope2 = (px / a) * (px / a) + (py / b) * (py / b) + 1e-12f
                // |q - 1| * q / slope > reach, tanpa akar: disaring dulu sebelum hitungan mahalnya.
                val gap = q2 - 1f
                if (gap * gap > 4.4f * reach * reach * slope2 * max(1f, q2)) continue
                val q = sqrt(q2)
                val d = (q - 1f) * q / sqrt(slope2) / thick
                if (abs(d) >= PROFILE_REACH) continue
                var turn = (head - atan2(py, px)) * 0.15915494f
                turn -= floor(turn)
                val t = light * if (tail < 1f) max(0f, 1f - turn / tail).let { it * sqrt(sqrt(it)) } else 1f - 0.72f * turn
                if (t <= 0.004f) continue
                val p = ((d + PROFILE_REACH) * PROFILE_STEP).toInt()
                val i = y * width + x
                core[i] += t * CORE_PROFILE[p]
                rim[i] += t * RIM_PROFILE[p]
            }
        }
    }

    /** Bintang, debu, dan percikan: digambar sesudah semua baris selesai. */
    fun finish(s: SkyState, out: IntArray) {
        val t = s.time
        for (k in stars.indices) {
            val i = stars[k]
            val y = i / width
            val x = i % width
            if (!openSky[i] || y >= peaks[0][x] || y >= peaks[1][x]) continue
            out[i] = over(out[i], STAR, ((0.45f + 0.55f * sin(starPhase[k] + t * 0.057f)) * 256f).toInt().coerceIn(0, 256))
        }
        for (p in dust) {
            val y = ((p[1] - p[2] * t) % height + height) % height
            val x = ((p[0] + 5f * sin(p[3] + t * 0.05f)) % width + width) % width
            dot(out, x, y, 0.30f + 0.28f * sin(p[3] + t * 0.12f), false)
        }
        // Percikan dari badan hero menyalakan tiap cincin.
        val handX = layout.footX.toFloat()
        val handY = layout.footY - 32f
        for (i in 0 until RINGS) for (j in 0 until 9) {
            val u = (t - rings.opens[i] + 16f - j * 0.55f) / 16f
            if (u <= 0f || u >= 1f) continue
            val e = u * u * (3f - 2f * u)
            val side = if (i % 2 == 0) 22f else -22f
            dot(out, handX + (rings.x[i] - handX) * e + side * sin(3.1416f * u), handY + (rings.y[i] - handY) * e, 1f - j * 0.11f, j < 2)
        }
        // Hamburan ledakan: terhambat udara, lalu jatuh.
        val u = t - script.peak
        if (u < 0f || u > 80f) return
        val d = 15f * (1f - exp(-u / 15f))
        for (p in sparks) {
            if (u >= p[2]) continue
            val q = 1f - u / p[2]
            if (q <= 0.3f && sin(p[3] + u * 0.9f) <= -0.2f) continue
            dot(out, cx + cos(p[0]) * p[1] * d, cy + sin(p[0]) * p[1] * d * 0.9f + 0.0275f * radius / 78f * u * u, q * 1.05f, q > 0.62f)
        }
    }

    private fun dot(out: IntArray, x: Float, y: Float, heat: Float, big: Boolean) {
        val color = colors.embers[(heat.coerceIn(0f, 1f) * 5f).toInt()]
        val x0 = floor(x).toInt()
        val y0 = floor(y).toInt()
        val size = if (big) 1 else 0
        for (j in 0..size) for (i in 0..size) {
            if (x0 + i in 0 until width && y0 + j in 0 until height) out[(y0 + j) * width + x0 + i] = color
        }
    }

    private fun pick(ramp: IntArray, v: Float, b: Float): Int =
        ramp[min(ramp.size - 1, (v.coerceIn(0f, 1f) * (ramp.size - 1) + b).toInt())]

    /** Tutupan awan sama banyak untuk semua pola: ambangnya digeser menurut sebaran teksturnya. */
    private fun level(): Float {
        val mix = FloatArray(4096) { 0.62f * cloudA[it * 16] + 0.38f * cloudB[it * 16] }
        mix.sort()
        return 0.47f - mix[(mix.size * 0.56f).toInt()] / 65535f
    }

    companion object {
        const val RINGS = 10

        /** Awan bergeser sekian px tekstur tiap tick. */
        private const val DRIFT = 0.7f
        private const val MAX_DEPTH = 1.6f
        private const val DEPTHS = 4096
        private const val PROFILE_REACH = 9f
        private const val PROFILE_STEP = 32f
        private const val STAR = OPAQUE or 0xFFECD6
        private val EDGE_ALPHA = intArrayOf(108, 141, 174, 205)
        private val CORE_ALPHA = intArrayOf(141, 218, 256, 256, 256)
        private val LAMP_ALPHA = intArrayOf(77, 108, 133, 159)
        private val RIDGE_WAVE = floatArrayOf(1.1f, 2.7f, 6.1f, 14f)
        private val RIDGE_SIZE = floatArrayOf(1f, 0.55f, 0.28f, 0.12f)
        private val RIDGE_HEIGHT = floatArrayOf(0.10f, 0.075f, 0.05f)
        private val BAYER = floatArrayOf(0f, 8f, 2f, 10f, 12f, 4f, 14f, 6f, 3f, 11f, 1f, 9f, 15f, 7f, 13f, 5f).also { for (i in it.indices) it[i] = (it[i] + 0.5f) / 16f }
        private val SEA_LOG = FloatArray(256) { ln(0.08f + it / 255f) }
        private val CORE_PROFILE = FloatArray((2 * PROFILE_REACH * PROFILE_STEP).toInt() + 2) { exp(-(it / PROFILE_STEP - PROFILE_REACH).pow(2)) }
        private val RIM_PROFILE = FloatArray(CORE_PROFILE.size) {
            val x = it / PROFILE_STEP - PROFILE_REACH
            0.62f * exp(-((x - 1.9f) / 1.7f).pow(2)) + 0.20f * exp(-abs(x) / 3.2f)
        }

        /** Tekstur 256 x 256 (0..65535) dibaca di antara titik-titiknya, dalam bilangan bulat. */
        private fun sample(t: IntArray, u: Float, v: Float): Float {
            val iu = (u * 256f).toInt() + (1 shl 28)
            val iv = (v * 256f).toInt() + (1 shl 28)
            val x0 = iu shr 8 and 255
            val x1 = x0 + 1 and 255
            val y0 = (iv shr 8 and 255) shl 8
            val y1 = y0 + 256 and 0xFFFF
            val fx = iu and 255
            val fy = iv and 255
            val top = t[y0 or x0] * (256 - fx) + t[y0 or x1] * fx
            val low = t[y1 or x0] * (256 - fx) + t[y1 or x1] * fx
            return ((top ushr 8) * (256 - fy) + (low ushr 8) * fy) * (1f / 16776960f)
        }

        /** Derau fraktal yang keempat sisinya menyambung. */
        private fun texture(seed: Int, octaves: Int): IntArray {
            val n = 256
            val rnd = Random(seed)
            val sum = FloatArray(n * n)
            var size = 1f
            for (o in 0 until octaves) {
                val s = 4 shl o
                val grid = FloatArray(s * s) { rnd.nextFloat() }
                val step = n / s
                val ease = FloatArray(step) { k -> (k.toFloat() / step).let { it * it * (3f - 2f * it) } }
                for (y in 0 until n) {
                    val g0 = y / step * s
                    val g1 = (y / step + 1) % s * s
                    val fy = ease[y % step]
                    for (x in 0 until n) {
                        val a = x / step
                        val c = (a + 1) % s
                        val fx = ease[x % step]
                        sum[y * n + x] += size * ((grid[g0 + a] * (1f - fx) + grid[g0 + c] * fx) * (1f - fy) + (grid[g1 + a] * (1f - fx) + grid[g1 + c] * fx) * fy)
                    }
                }
                size *= 0.54f
            }
            val low = sum.min()
            val k = 65535f / (sum.max() - low)
            return IntArray(n * n) { ((sum[it] - low) * k).toInt() }
        }
    }
}
