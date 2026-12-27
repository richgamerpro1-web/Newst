package id.newst.ui.components.desktop

import id.newst.pixelengine.engine.AnimType
import kotlin.math.max

/**
 * Yang sedang dilakukan badan hero. [DESCEND] dan [ASCEND] = hero terbang turun ke lantai dan lepas landas,
 * [SWING] = Spider-Man berayun dengan jaringnya, [FLOAT] = tergantung pada balon ([HeroPlay]).
 */
enum class BodyPhase { STAND, WALK, HOP, FLY, HELD, AIR, DESCEND, ASCEND, SWING, FLOAT }

/**
 * Tubuh satu hero. x,y = titik pijak, atau pusat badan selama hero terbang [aloft]; dalam px layar.
 * [flySpeed] = kecepatan terbang (px sprite per detik). Kecepatan berjalan ada di gambarnya sendiri ([MoveClip.shift]).
 */
class HeroBody(
    val flyer: Boolean,
    val moves: HeroMoves,
    val flySpeed: Float,
    val acts: Map<ActKind, HeroAct> = emptyMap(),
) {
    var x = 0f
    var y = 0f
    var vx = 0f
    var vy = 0f
    var phase = if (flyer) BodyPhase.FLY else BodyPhase.STAND
    var ledge = ""
    var facingLeft = false
    var running = false

    /** Tempat berhentinya langkah, loncatan, atau ayunan yang sedang berlangsung. */
    var targetX = 0f

    /** Sedang melayang dengan tenaganya sendiri (atau dibawa jari). Selain itu hero terbang berpijak seperti yang lain. */
    val aloft: Boolean get() = flyer && (phase == BodyPhase.FLY || phase == BodyPhase.HELD)

    /** Jarak yang sudah ditempuh (px sprite). */
    var walked = 0f

    /** Banyaknya telapak yang sudah mendarat selama berjalan. */
    var steps = 0
    var waitMs = 0f

    // ------------------------------------------------------------------ gambar

    var move = if (flyer) Move.HOVER else Move.STAND
        private set
    var clip: MoveClip = moves[move]
        private set
    var frame = 0
        private set
    private var ticks = 0

    /** Sel sheet yang digambar sekarang. */
    val cell: Int get() = clip.cells[frame]

    /** Mulai memutar [next]. [pause] = tick tambahan selama gambar pertamanya. */
    fun play(next: Move, at: Int = 0, pause: Int = 0) {
        move = next
        clip = moves[next]
        frame = at.coerceIn(0, clip.size - 1)
        ticks = -pause
    }

    /** Gambar dipilih oleh gerakannya (loncatan, sudut jaring), bukan oleh waktu. */
    fun show(next: Move, at: Int) {
        if (move != next) play(next, at) else frame = at.coerceIn(0, clip.size - 1)
    }

    /** Satu tick (1/30 detik). true = rangkaian yang tidak berulang baru saja habis. */
    fun advance(): Boolean {
        if (++ticks < clip.hold[frame]) return false
        ticks = 0
        if (frame + 1 < clip.size) {
            frame++
            return false
        }
        if (!move.loops) return true
        frame = 0
        return false
    }

    /** Langsung ke gambar berikutnya tanpa menunggu lama tampilnya. */
    fun skip() {
        ticks = 0
        frame = (frame + 1) % clip.size
    }

    // ------------------------------------------------------------------ aksi

    /** Aksi yang sedang diputar. Badannya tetap berpijak di (x, y): loncatan dan terjangannya ada di dalam gambarnya. */
    var act: HeroAct? = null
        private set
    var actFrame = 0
        private set
    private var actTicks = 0

    /** Banyaknya tick sejak aksinya mulai. */
    var actAge = 0
        private set

    /** Aksi berikutnya: menunggu gambarnya dimuat dan napas hero kembali ke gambar pertama. */
    var next: HeroAct? = null
        private set
    var nextTicks = 0

    /** Perintah yang sedang dijalankan. */
    var order: ActOrder? = null
        private set

    /** Letak badan yang terlihat terhadap (x, y) selama aksi (px sprite, menurut arah hadapnya). */
    val actX: Int get() = act?.let { if (facingLeft) -it.bodyX[actFrame] else it.bodyX[actFrame] } ?: 0
    val actY: Int get() = act?.let { it.bodyY[actFrame] } ?: 0

    fun prepare(upcoming: HeroAct, from: ActOrder) {
        act = null
        next = upcoming
        nextTicks = 0
        order = from
    }

    fun begin() {
        act = next
        next = null
        actFrame = 0
        actTicks = 0
        actAge = 0
    }

    /** Satu tick aksi. [loop] = bagian yang diulang terus. true = gambarnya baru berganti, atau aksinya habis ([act] kembali null). */
    fun stepAct(loop: IntRange? = null): Boolean {
        val now = act ?: return true
        actAge++
        if (++actTicks < now.hold[actFrame]) return false
        actTicks = 0
        if (loop != null && actFrame == loop.last) actFrame = loop.first
        else if (actFrame + 1 < now.size) actFrame++
        else act = null
        return true
    }

    /** Sisa bagian yang diulang dilewati: tick berikutnya sudah gambar sesudahnya. Posenya sama, jadi tidak ada loncatan. */
    fun leaveLoop() {
        val now = act ?: return
        val loop = now.loop ?: return
        if (actFrame !in loop) return
        actFrame = loop.last
        actTicks = now.hold[actFrame]
    }

    /** Aksi dibatalkan: diangkat, jatuh, atau pijakannya hilang. */
    fun stopAct() {
        act = null
        next = null
        order = null
    }

    /** Waktu sampai gelombang hantaman tiba (ms; negatif = tidak ada), dan setinggi apa ia terpental (px sprite). */
    var bumpMs = -1f
    var bump = 0f

    // ------------------------------------------------------------------ berjalan

    /** Setengah putaran jalan yang masih harus ditempuh setelah telapak berikutnya mendarat. */
    var halves = 0

    /** Berhenti secepatnya karena ada aksi yang menunggu. */
    var rush = false

    /** Balapan: gambar jalan per tick, boleh pecahan (0 = biasa); pecahannya ditabung di [paceLeft]. */
    var pace = 0f
    var paceLeft = 0f

    /**
     * Satu tick berjalan: jarak badan maju pada tick ini (px sprite). Badan hanya berpindah bersama gambarnya, jadi
     * telapak yang menapak tetap di tempatnya. Selesai berhenti = [move] kembali ke [Move.STAND].
     */
    fun stride(): Int {
        if (++ticks < clip.hold[frame]) return 0
        ticks = 0
        if (move == Move.WALK) {
            val half = clip.size / 2
            if (frame % half == 0) {
                if (halves <= 0) {
                    play(if (frame == 0) Move.STOP else Move.STOP_FAR)
                    return clip.enter
                }
                halves--
            }
            val d = clip.shift[frame]
            frame = (frame + 1) % clip.size
            if (frame % half == 0) steps++
            return d
        }
        val d = clip.shift[frame]
        when {
            frame + 1 < clip.size -> frame++
            move == Move.START -> {
                play(Move.WALK)
                steps++
            }
            else -> play(Move.STAND)
        }
        return d
    }

    /** Jarak (px sprite) sampai berdiri diam bila setelah telapak berikutnya masih [more] setengah putaran lagi. */
    fun ahead(more: Int): Int {
        val walk = moves[Move.WALK]
        val half = walk.size / 2
        var at = 0
        var d = 0
        when (move) {
            Move.START -> d = clip.travel(frame, clip.size)
            Move.WALK -> {
                at = if (frame % half == 0) frame else if (frame < half) half else walk.size
                d = walk.travel(frame, at)
                at %= walk.size
            }
            Move.STOP, Move.STOP_FAR -> return clip.travel(frame, clip.size)
            else -> d = moves[Move.START].travel
        }
        repeat(max(0, more)) {
            d += walk.travel(at, at + half)
            at = (at + half) % walk.size
        }
        return d + moves[if (at == 0) Move.STOP else Move.STOP_FAR].travel
    }

    // ------------------------------------------------------------------ meloncat dan jatuh

    /** Tombol yang akan dinaiki setelah sampai di titik ancang-ancang. */
    var hopNext: String? = null
    var hopTo = ""
    var hopT = 0f
    var hopMs = 1f
    var hopArc = 0f
    var hopFromX = 0f
    var hopFromY = 0f

    /** Gambar selama di udara: loncatan biasa atau salto. */
    var hopMove = Move.LEAP

    var bounces = 0
    var tumbleMs = 0f

    /** Turun sendiri dari kartu/tombol: lewati pijakan lain, langsung ke lantai. */
    var floorOnly = false

    // ------------------------------------------------------------------ perintah

    /** Tujuan dari sutradara (ikon tab, barisan, lawan duet); [goalAct] dimainkan begitu sampai. */
    var hasGoal = false
    var goalX = 0f
    var goalAct: AnimType? = null

    /** Hero terbang yang sedang berpijak menempuh tujuannya dengan berjalan, bukan lepas landas. */
    var onFoot = false

    /** Selisih dari tujuan yang masih dianggap sampai (px sprite); sisanya ditutup dengan satu loncatan kecil. */
    var goalSlack = 0f

    /** Perintah yang menunggu sampai langkah, loncatan, pendaratan, atau aksinya selesai. */
    var queued: ActOrder? = null

    /** Pamungkas berikutnya memakai adegannya (hero yang punya), lalu bergantian dengan pamungkas biasa. */
    var sceneNext = true

    /** Adegan panjang terakhir yang dimainkan; yang berikutnya ([nextShow]) adalah giliran sesudahnya. */
    var lastShow: ActKind? = null

    /** Giliran adegan panjangnya, menurut urutan [ActKind], di antara yang sekarang [possible]; null = hero ini tidak punya. */
    fun nextShow(possible: (ActKind) -> Boolean): ActKind? {
        val shows = acts.keys.filter { it.isShow }.sorted()
        val from = shows.indexOf(lastShow) + 1
        return shows.indices.map { shows[(from + it) % shows.size] }.firstOrNull(possible)
    }

    /** Sama untuk spesial: jurusnya bergantian dengan spesial dari lembar gerakannya. */
    var skillNext = true

    /** Tap cepat bergantian: serangan cepat, lalu spesial atau gerak badannya. */
    var quickTurn = false

    /** Sudah menampilkan sesuatu sejak turun terakhir (hero terbang). */
    var performed = false

    // ------------------------------------------------------------------ terbang

    /** Rute terbang yang sedang ditempuh. */
    val routeX = FloatArray(MAX_ROUTE)
    val routeY = FloatArray(MAX_ROUTE)
    var routeLen = 0
    var routeAt = 0

    /** Baru dilempar: melayang bebas dulu sebelum terbang pulang. */
    var glideMs = 0f

    /** Lintasan menuju titik turun; null bila tidak sedang mau mendarat. [hurry] = turunnya dipercepat. */
    var approach: Approach? = null
    var hurry = false

    /** Sudah berapa kali turun ke lantai, dan apakah sudah berjalan sejak turun terakhir. */
    var landings = 0
    var strolled = false

    /** 0..1: seberapa besar ayunan naik-turunnya saat melayang. Hilang pelan-pelan sebelum turun. */
    var buoy = 1f

    // ------------------------------------------------------------------ jaring

    val webbed: Boolean get() = Move.SWING in moves
    internal var swing: WebSwing? = null
    internal var hanging: WebHang? = null

    /** Ayunan berikutnya setelah mendarat (ultimate Spider-Man: menyeberang lalu kembali). */
    var swingAgain = false

    /** Jaring yang tampak: hanya selama ditembakkan dan selama ia berayun. */
    val web = WebLine()

    /** Sisa gambar jaring yang sudah dilepas. */
    var webLeft = 0

    // ------------------------------------------------------------------

    val routing: Boolean get() = routeAt < routeLen
    val moving: Boolean
        get() = phase == BodyPhase.WALK || (phase == BodyPhase.FLY && (routing || approach != null))

    fun clearGoal() {
        hasGoal = false
        goalAct = null
        onFoot = false
    }

    fun clearRoute() {
        routeLen = 0
        routeAt = 0
        approach = null
    }

    fun addPoint(px: Float, py: Float) {
        if (routeLen >= MAX_ROUTE) return
        routeX[routeLen] = px
        routeY[routeLen] = py
        routeLen++
    }

    fun halt() {
        stopAct()
        vx = 0f
        vy = 0f
        running = false
        rush = false
        pace = 0f
        hopNext = null
        tumbleMs = 0f
        queued = null
        swing = null
        swingAgain = false
        hanging = null
        web.visible = false
        clearGoal()
        clearRoute()
    }

    companion object {
        const val MAX_ROUTE = 6
    }
}

/**
 * Lintasan halus dari tempat dan kecepatan sekarang ke titik diam tepat di atas tempat mendarat, selama [ticks] tick.
 * [footX] = tempat telapaknya nanti menapak.
 */
class Approach(
    private val fromX: Float,
    private val fromY: Float,
    vx: Float,
    vy: Float,
    private val toX: Float,
    private val toY: Float,
    val footX: Float,
    private val ticks: Int,
    private val buoy: Float,
) {
    private val seconds = ticks * Move.FRAME_MS / 1000f
    private val pushX = vx * seconds
    private val pushY = vy * seconds
    private var at = 0

    /** Kurva Hermite: berangkat dengan kecepatan yang ada, sampai dengan kecepatan nol. true = sudah sampai. */
    fun step(b: HeroBody): Boolean {
        at++
        val t = (at.toFloat() / ticks).coerceAtMost(1f)
        val t2 = t * t
        val t3 = t2 * t
        val end = 3f * t2 - 2f * t3
        val push = t3 - 2f * t2 + t
        val nextX = fromX + (toX - fromX) * end + pushX * push
        val nextY = fromY + (toY - fromY) * end + pushY * push
        val perSecond = 1000f / Move.FRAME_MS
        b.vx = (nextX - b.x) * perSecond
        b.vy = (nextY - b.y) * perSecond
        b.x = nextX
        b.y = nextY
        b.buoy = buoy * (1f - end)
        return at >= ticks
    }
}
