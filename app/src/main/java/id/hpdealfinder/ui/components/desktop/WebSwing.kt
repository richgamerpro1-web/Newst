package id.hpdealfinder.ui.components.desktop

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/** Seutas jaring dari tangan ke ujungnya, dalam px layar. [length] 0..1 = bagian yang tampak, dihitung dari ujungnya. */
class WebLine {
    var visible = false
    var handX = 0f
    var handY = 0f
    var tipX = 0f
    var tipY = 0f

    /** Menempel di ujungnya (bukan masih melesat). */
    var stuck = false

    fun set(handX: Float, handY: Float, tipX: Float, tipY: Float, stuck: Boolean) {
        visible = true
        this.handX = handX
        this.handY = handY
        this.tipX = tipX
        this.tipY = tipY
        this.stuck = stuck
    }
}

/**
 * Satu ayunan jaring Spider-Man dari titik pijaknya (0, 0) sampai menapak lagi, sebagai bandul sungguhan: gravitasi yang
 * sama dengan hero lain, tali yang tidak bisa mulur, dan tarikan tangannya yang memendekkan tali di awal (dari situlah
 * tenaganya untuk naik di sisi seberang). Setelah jaring dilepas ia melayang bebas mengikuti kecepatannya sendiri.
 *
 * Satuan px sprite; x searah ayunan, y ke bawah seperti layar. Satu [step] = satu tick 1/30 detik.
 */
internal class WebSwing private constructor(
    private val moves: HeroMoves,
    private val floorY: Float,
    height: Float,
    lean: Float,
    private val releaseAngle: Float,
) {
    enum class Stage { SHOOT, SWING, FLIGHT }

    var stage = Stage.SHOOT
        private set
    var x = 0f
        private set
    var y = 0f
        private set
    var move = Move.SHOOT
        private set
    var frame = 0
        private set

    /** Letak tangan yang memegang jaring, dan titik tempat jaringnya menempel. */
    var handX = 0f
        private set
    var handY = 0f
        private set
    val anchorX: Float
    val anchorY = -height

    /** 0..1: sejauh mana jaringnya sudah melesat ke titik tempelnya. */
    var reach = 0f
        private set

    private var vx = 0f
    private var vy = 0f
    private val fullLength: Float
    private val shortLength = height - LOW_HANDLE
    private var length: Float
    private var pullMs = 0f
    private var flight = 0f
    private var airtime = 1f

    init {
        val shoot = moves[Move.SHOOT]
        grab(shoot, 0)
        val lastX = shoot.handX(shoot.size - 1).toFloat()
        val lastY = shoot.handY(shoot.size - 1).toFloat()
        anchorX = lastX + tan(lean) * (height + lastY)
        fullLength = hypot(anchorX - lastX, anchorY - lastY)
        length = fullLength
    }

    private fun grab(clip: MoveClip, at: Int) {
        handX = x + clip.handX(at)
        handY = y + clip.handY(at)
    }

    /** true selama masih di udara atau menembak; false = telapaknya sudah sampai di ketinggian lantai. */
    fun step(): Boolean {
        when (stage) {
            Stage.SHOOT -> {
                val clip = moves[Move.SHOOT]
                if (frame + 1 < clip.size) {
                    frame++
                    grab(clip, frame)
                    reach = ((frame - clip.cue).toFloat() / (clip.size - 1 - clip.cue)).coerceIn(0f, 1f)
                } else {
                    stage = Stage.SWING
                    vx = JUMP_X
                    vy = JUMP_Y
                    swing()
                }
            }
            Stage.SWING -> swing()
            Stage.FLIGHT -> fly()
        }
        return stage != Stage.FLIGHT || y < floorY
    }

    private fun swing() {
        repeat(SUBSTEPS) {
            pullMs += DT * 1000f
            vy += DesktopHeroWorld.GRAVITY * DT
            val u = min(1f, pullMs / PULL_MS)
            val wanted = fullLength + (shortLength - fullLength) * u * u * (3f - 2f * u)
            handX += vx * DT
            handY += vy * DT
            val dx = handX - anchorX
            val dy = handY - anchorY
            val far = hypot(dx, dy)
            if (far > wanted) {
                // Tali menegang: tangan kembali ke lingkarannya, kecepatan menjauh hilang (atau berubah jadi tarikan).
                val nx = dx / far
                val ny = dy / far
                handX = anchorX + nx * wanted
                handY = anchorY + ny * wanted
                val away = vx * nx + vy * ny
                val pull = (wanted - length) / DT
                if (away > pull) {
                    vx += (pull - away) * nx
                    vy += (pull - away) * ny
                }
            }
            length = wanted
        }
        val angle = atan2(handX - anchorX, handY - anchorY)
        val clip = moves[Move.SWING]
        move = Move.SWING
        frame = poseAt(angle, clip.size)
        x = handX - clip.handX(frame)
        y = handY - clip.handY(frame)
        val forward = vx * cos(angle) - vy * sin(angle)
        if (pullMs > PULL_MS * 0.7f && angle > 0f && (angle >= releaseAngle || forward < 20f)) letGo()
    }

    /** Jaring dilepas: sisa perjalanannya lintasan lempar biasa. Cukup lama di udara = sekalian salto. */
    private fun letGo() {
        stage = Stage.FLIGHT
        flight = 0f
        val g = DesktopHeroWorld.GRAVITY
        airtime = max(DT, (-vy + sqrt(vy * vy + 2f * g * max(0f, floorY - y))) / g)
    }

    private fun fly() {
        repeat(SUBSTEPS) {
            vy += DesktopHeroWorld.GRAVITY * DT
            x += vx * DT
            y += vy * DT
        }
        flight += SUBSTEPS * DT
        if (airtime >= FLIP_SECONDS) {
            move = Move.FLIP
            frame = (min(1f, flight / airtime) * (moves[Move.FLIP].size - 1)).roundToInt()
        } else {
            move = Move.FALL
            frame = ((flight * 15f).toInt()) % moves[Move.FALL].size
        }
    }

    /** Menjalankan ayunan ini sampai selesai; hasilnya jarak mendarat, atau null bila tidak layak. */
    private fun rehearse(room: Float): Float? {
        var lowest = Float.NEGATIVE_INFINITY
        var t = 0
        while (step()) {
            if (++t > MAX_TICKS || x > room + 24f) return null
            if (stage == Stage.SWING && pullMs > PULL_MS) lowest = max(lowest, y)
        }
        if (lowest > floorY - 3f || x > room || airtime < 0.2f) return null
        return x
    }

    companion object {
        /** Sudut jaring (radian) tempat pose ayunnya paling condong. */
        private val FULL_LEAN = rad(42f)
        private const val SUBSTEPS = 4
        private const val DT = 1f / 30f / SUBSTEPS
        private const val MAX_TICKS = 110

        /** Jarak tangan dari lantai di titik terendah ayunan. */
        private const val LOW_HANDLE = 56f

        /** Lama tangannya menarik tali, dan tolakan kakinya saat berangkat. */
        private const val PULL_MS = 450f
        private const val JUMP_X = 70f
        private const val JUMP_Y = -230f
        private const val FLIP_SECONDS = 0.34f
        const val MIN_DISTANCE = 100f

        private fun rad(degrees: Float) = degrees * PI.toFloat() / 180f

        fun poseAt(angle: Float, frames: Int): Int =
            (((angle / FULL_LEAN).coerceIn(-1f, 1f) + 1f) / 2f * (frames - 1)).roundToInt()

        /**
         * Ayunan yang mendarat paling dekat dengan [distance], dicari dengan mencobanya satu per satu. [ceiling] = tinggi
         * ruang di atas titik pijak, [room] = jarak terjauh yang masih ada lantainya, [floorY] = lantai di bawah pijakan.
         */
        fun plan(moves: HeroMoves, distance: Float, room: Float, ceiling: Float, floorY: Float = 0f): WebSwing? {
            var best: (() -> WebSwing)? = null
            var bestMiss = Float.MAX_VALUE
            for (height in HEIGHTS) {
                if (height > ceiling) break
                for (lean in LEANS) for (release in RELEASES) {
                    val make = { WebSwing(moves, floorY, height, rad(lean), rad(release)) }
                    val end = make().rehearse(room) ?: continue
                    val miss = abs(end - distance)
                    if (miss < bestMiss) {
                        bestMiss = miss
                        best = make
                    }
                }
            }
            return best?.invoke()
        }

        private val HEIGHTS = floatArrayOf(150f, 175f, 200f, 230f, 260f, 290f)
        private val LEANS = floatArrayOf(24f, 31f, 38f, 45f)
        private val RELEASES = floatArrayOf(29f, 40f)
    }
}

/** Spider-Man tergantung pada jaring pendek di ujung jari: ikut terayun selama dibawa. Satuan px sprite. */
internal class WebHang(private var pivotX: Float, private var pivotY: Float) {
    var handX = pivotX
        private set
    var handY = pivotY + LENGTH
        private set
    private var vx = 0f
    private var vy = 0f

    val angle: Float get() = atan2(handX - pivotX, handY - pivotY)
    val speed: Float get() = vx
    val tipX: Float get() = pivotX
    val tipY: Float get() = pivotY

    fun moveTo(x: Float, y: Float) {
        pivotX = x
        pivotY = y
    }

    fun step(seconds: Float) {
        val dt = seconds / 2f
        repeat(2) {
            val drag = max(0f, 1f - 1.6f * dt)
            vx *= drag
            vy = vy * drag + DesktopHeroWorld.GRAVITY * dt
            val fromX = handX
            val fromY = handY
            handX += vx * dt
            handY += vy * dt
            val dx = handX - pivotX
            val dy = handY - pivotY
            val far = hypot(dx, dy)
            if (far > LENGTH) {
                handX = pivotX + dx / far * LENGTH
                handY = pivotY + dy / far * LENGTH
                vx = (handX - fromX) / dt
                vy = (handY - fromY) / dt
                val fast = hypot(vx, vy)
                if (fast > MAX_SPEED) {
                    vx *= MAX_SPEED / fast
                    vy *= MAX_SPEED / fast
                }
            }
        }
    }

    companion object {
        const val LENGTH = 30f
        private const val MAX_SPEED = 900f
    }
}
