package id.newst.ui.components.desktop

import id.newst.pixelengine.engine.AnimType
import id.newst.ui.components.HeroCue
import id.newst.ui.components.HeroStageMath
import id.newst.ui.discover.PixelFxId
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

/**
 * Hero menanggapi tombol dan kejadian di feed: satu hero yang sedang bebas beraksi sambil mengatakan sesuatu. Kalau lama tidak
 * terjadi apa-apa, sesekali ada yang mengobrol sendiri. Gambarnya aksi mereka yang sudah ada; di sini hanya siapa, kapan, dan
 * kalimatnya.
 *
 * Tidak pernah menyela: selama ada permainan atau hero yang berduka semua tanggapan dilewati, dan selama adegan yang diminta
 * pengguna tanggapannya menunggu.
 */
internal class HeroReplies(private val world: DesktopHeroWorld, seed: Int) {
    /** [kind] = aksinya selama berpijak; yang sedang terbang memakai serangan udaranya. [fx] = efek dari [PixelFxId]. */
    class Reply(val heroId: Int, val line: String, val kind: ActKind = ActKind.QUICK, val fx: String? = null)

    /** Kalimat yang menunggu hero [i] mulai beraksi ([onAct]), atau berdiri tenang lagi. */
    private class Turn(val i: Int, val line: String, val fx: String?, val onAct: Boolean, val untilMs: Float)

    /** Efek pixel di samping hero ke-n, saat kalimatnya mulai. */
    var onFx: (i: Int, id: String) -> Unit = { _, _ -> }

    private val rnd = Random(seed)
    private var turn: Turn? = null

    /** Giliran menjawab: yang sesudah penjawab terakhir. */
    private val nextReply = HashMap<HeroCue, Int>()
    private val lastMs = HashMap<HeroCue, Float>()
    private var nextChatMs = FIRST_CHAT_MS
    private val chats = IntArray(world.heroes.size)

    /** Kejadian yang datang saat belum ada yang bisa menjawab: ditanggapi sesudahnya, kalau tidak terlalu lama. */
    private var later: HeroCue? = null
    private var laterUntilMs = 0f

    private val busy: Boolean get() = world.mourning || world.play.game != null

    /** Hero lain selain [i] sedang memainkan adegan panjang yang diminta pengguna. Jurus pendek, dan yang ia mainkan sendiri, tidak menahan jawaban. */
    private fun showing(i: Int = -1): Boolean = world.foreseeing || world.roster.any { j ->
        val b = world.bodies[j]
        j != i && (b.act ?: b.next)?.isShow == true && b.order?.asked == true
    }

    private fun postpone(cue: HeroCue) {
        if (later != cue) laterUntilMs = world.nowMs + ERRAND_MS
        later = cue
    }

    /** Kejadian [cue] di feed. */
    fun cue(cue: HeroCue) {
        if (!world.placed || world.roster.isEmpty() || busy || world.mode == DesktopMode.REST) return
        if (showing()) return postpone(cue)
        val now = world.nowMs
        if (now - (lastMs[cue] ?: -COOLDOWN_MS * 100) < (if (cue == HeroCue.CAME_BACK) BACK_COOLDOWN_MS else COOLDOWN_MS)) return
        val all = LINES.getValue(cue)
        val from = nextReply[cue] ?: 0
        val n = all.indices.map { (from + it) % all.size }.firstOrNull { free(world.heroes.indexOf(all[it].heroId)) }
        val reply = n?.let(all::get)
        val i = reply?.let { world.heroes.indexOf(it.heroId) } ?: world.roster.firstOrNull(::free) ?: return postpone(cue)
        later = null
        lastMs[cue] = now
        if (n != null) nextReply[cue] = n + 1
        val b = world.bodies[i]
        val kind = reply?.kind ?: ActKind.JOY
        // Diminta pengguna: sisa langkah atau napasnya dipercepat, supaya jawabannya terasa sebagai akibat tombolnya.
        world.perform(
            i,
            if (b.aloft || kind == ActKind.QUICK) ActOrder(AnimType.ATTACK, aim = false, short = true, asked = true)
            else ActOrder(AnimType.SPECIAL, aim = false, asked = true, kind = kind)
        )
        turn = Turn(i, reply?.line ?: ANYONE.getValue(cue), reply?.fx, onAct = true, untilMs = now + PATIENCE_MS)
    }

    /** Hero [heroId] sudah disuruh beraksi oleh yang lain (berlari ke ikon tab, misalnya): begitu ia beraksi, ia mengatakan [line]. */
    fun expect(heroId: Int, line: String, fx: String? = null) {
        val i = world.heroes.indexOf(heroId)
        if (i in world.roster && !busy) turn = Turn(i, line, fx, onAct = true, untilMs = world.nowMs + ERRAND_MS)
    }

    /** Hero [i] dilempar pengguna: ia berkomentar begitu berdiri lagi. */
    fun thrown(i: Int) = touched(i, THROWN, onAct = false)

    /** Hero [i] diusap pengguna: ia tertawa kegelian. */
    fun tickled(i: Int) = touched(i, TICKLED, onAct = true)

    private var touches = 0
    private fun touched(i: Int, lines: List<String>, onAct: Boolean) {
        if (i in world.roster && !busy) turn = Turn(i, lines[touches++ % lines.size], null, onAct, world.nowMs + PATIENCE_MS)
    }

    /** Tombol [ledge] ditekan di [x]: hero yang berdiri di atasnya terpental sedikit. */
    fun knock(ledge: String, x: Float, reach: Float) {
        if (!world.placed || busy || world.mode == DesktopMode.REST) return
        for (i in world.roster) {
            val b = world.bodies[i]
            if (!b.aloft && b.phase == BodyPhase.STAND && b.ledge == ledge && abs(b.x - x) <= reach && world.ready(i) && world.settled(i)) world.bounce(i, KNOCK)
        }
    }

    fun step() {
        if (!world.placed) return
        val t = turn
        if (t != null) {
            val b = world.bodies[t.i]
            val calm = b.phase == BodyPhase.STAND || b.phase == BodyPhase.FLY
            when {
                t.i !in world.roster || world.nowMs > t.untilMs || busy -> turn = null
                t.i == world.held || !calm || showing(t.i) -> Unit
                if (t.onAct) b.act != null else !b.moving -> {
                    turn = null
                    if (!t.onAct) b.waitMs = max(b.waitMs, readMs(t.line) + 200f)
                    world.announce(t.i, t.line, readMs(t.line))
                    t.fx?.let {
                        faceRoomFor(b, it)
                        onFx(t.i, it)
                    }
                    nextChatMs = max(nextChatMs, world.nowMs + CHAT_GAP_MS / 2)
                }
            }
            return
        }
        val waiting = later
        if (waiting != null && (busy || world.nowMs > laterUntilMs)) {
            later = null
        } else if (waiting != null) {
            if (!showing()) cue(waiting)
        } else {
            chat()
        }
    }

    /** Efek yang panjang tidak boleh keluar layar: selama aksinya baru mulai, hero berbalik ke sisi yang lebih lega. */
    private fun faceRoomFor(b: HeroBody, fx: String) {
        val long = (StageFx.PLACES[fx] ?: return).width * world.unit * 0.8f
        val ahead = if (b.facingLeft) b.x else world.width - b.x
        if (b.actFrame <= 1 && ahead < long && ahead < world.width / 2f) b.facingLeft = !b.facingLeft
    }

    /** Sesekali seseorang yang sedang berdiri diam mengobrol. */
    private fun chat() {
        if (world.nowMs < nextChatMs) return
        nextChatMs = world.nowMs + CHAT_GAP_MS * (0.75f + 0.5f * rnd.nextFloat())
        if (busy || showing() || world.quiet || world.mode != DesktopMode.AUTO || world.speaker >= 0) return
        val i = world.roster.filter { free(it) && world.settled(it) && world.bodies[it].phase != BodyPhase.WALK }.randomOrNull(rnd) ?: return
        val lines = CHATS.getValue(world.heroes[i])
        val line = lines[chats[i]++ % lines.size]
        val b = world.bodies[i]
        b.waitMs = max(b.waitMs, readMs(line) + 200f)
        world.announce(i, line, readMs(line))
    }

    private fun free(i: Int): Boolean = i in world.roster && world.ready(i) && !world.inDuet(i) && !world.bodies[i].hasGoal

    companion object {
        private const val COOLDOWN_MS = 1_200f
        private const val BACK_COOLDOWN_MS = 25_000f
        private const val PATIENCE_MS = 5_000f

        /** Berlari menyeberangi layar dulu, baru beraksi. */
        private const val ERRAND_MS = 9_000f
        const val FIRST_CHAT_MS = 22_000f
        const val CHAT_GAP_MS = 45_000f

        /** Tinggi pentalan saat tombol di bawah kakinya ditekan (px sprite). */
        const val KNOCK = 11f

        /** Lama balonnya tampil: kira-kira 15 huruf per detik, paling sebentar 1,6 detik. */
        fun readMs(line: String): Float = min(4_200f, max(1_600f, 700f + 62f * line.length))

        val LINES: Map<HeroCue, List<Reply>> = with(HeroStageMath) {
            mapOf(
                HeroCue.UNSAVED to listOf(Reply(ID_CAPTAIN_AMERICA, "Oke, kulepas dari simpanan."), Reply(ID_BLACK_WIDOW, "Jejaknya sudah hilang.", ActKind.STYLE)),
                HeroCue.HIDDEN to listOf(Reply(ID_HULK, "Hulk hancurkan!", fx = PixelFxId.DISINTEGRATE), Reply(ID_THOR, "Enyahlah!", fx = PixelFxId.DISINTEGRATE)),
                HeroCue.SEARCH to listOf(
                    Reply(ID_SCARLET_WITCH, "Kucari sampai ketemu!", fx = PixelFxId.BEAM),
                    Reply(ID_HAWKEYE, "Sasaran terkunci."),
                    Reply(ID_FALCON, "Kupantau dari atas."),
                ),
                HeroCue.FILTER to listOf(Reply(ID_BLACK_WIDOW, "Mau disaring yang mana?", ActKind.STYLE), Reply(ID_DOCTOR_STRANGE, "Pilih kenyataanmu.")),
                HeroCue.SORT to listOf(Reply(ID_BLACK_PANTHER, "Barisannya kurapikan."), Reply(ID_SHANG_CHI, "Urut, rapi, selesai.")),
                HeroCue.CATEGORY to listOf(
                    Reply(ID_SPIDER_MAN, "Pindah? Ikut!", ActKind.JOY),
                    Reply(ID_FALCON, "Ganti haluan!"),
                    Reply(ID_WAR_MACHINE, "Sektor baru, aman."),
                    Reply(ID_HAWKEYE, "Yang ini menarik.", ActKind.STYLE),
                ),
                HeroCue.ADD to listOf(Reply(ID_SPIDER_MAN, "Mau tambah apa?", ActKind.JOY), Reply(ID_IRON_MAN, "Masukkan datanya.")),
                HeroCue.CHAT to listOf(Reply(ID_VISION, "Tanyakan saja."), Reply(ID_IRON_MAN, "Asistenku siap.")),
                HeroCue.PLAY to listOf(
                    Reply(ID_BLACK_PANTHER, "Nah, ini lagunya!", ActKind.DANCE),
                    Reply(ID_SPIDER_MAN, "Goyang dulu!", ActKind.DANCE),
                    Reply(ID_THOR, "Musik yang gagah!", ActKind.DANCE),
                    Reply(ID_HULK, "Hulk joget!", ActKind.DANCE),
                ),
                HeroCue.PAUSE to listOf(Reply(ID_THOR, "Kenapa berhenti?", ActKind.STYLE), Reply(ID_SHANG_CHI, "Yah, lagi asyik.", ActKind.STYLE)),
                HeroCue.NEXT_SONG to listOf(Reply(ID_SCARLET_WITCH, "Aku suka yang ini.", ActKind.DANCE), Reply(ID_BLACK_WIDOW, "Lagu berikutnya!", ActKind.DANCE)),
                HeroCue.SYNC_SAME to listOf(Reply(ID_FALCON, "Belum ada yang baru."), Reply(ID_HAWKEYE, "Masih sama seperti tadi.", ActKind.STYLE)),
                HeroCue.SYNC_FAILED to listOf(
                    Reply(ID_WAR_MACHINE, "Sinyalnya terganggu!"),
                    Reply(ID_IRON_MAN, "Koneksinya putus. Coba lagi.", ActKind.STYLE),
                ),
                HeroCue.FEED_END to listOf(Reply(ID_SPIDER_MAN, "Wah, sudah sampai ujung!", ActKind.JOY), Reply(ID_CAPTAIN_AMERICA, "Semua sudah dibaca. Hebat!", ActKind.JOY)),
                HeroCue.CAME_BACK to listOf(
                    Reply(ID_IRON_MAN, "Sudah selesai membaca?", ActKind.STYLE),
                    Reply(ID_BLACK_PANTHER, "Selamat datang kembali.", ActKind.JOY),
                    Reply(ID_SHANG_CHI, "Artikelnya bagus?", ActKind.STYLE),
                    Reply(ID_HULK, "Hulk tunggu lama!", ActKind.JOY),
                ),
                HeroCue.PLACE to listOf(Reply(ID_FALCON, "Kuperiksa wilayah itu."), Reply(ID_DOCTOR_STRANGE, "Pindah tempat? Gampang.", fx = PixelFxId.PORTAL)),
            )
        }

        /** Kalau hero yang seharusnya menjawab sedang tidak ada atau sibuk, siapa pun yang bebas mengatakan ini. */
        val ANYONE: Map<HeroCue, String> = mapOf(
            HeroCue.UNSAVED to "Sudah dilepas.", HeroCue.HIDDEN to "Beres, hilang!", HeroCue.SEARCH to "Ayo kita cari!", HeroCue.FILTER to "Kita saring dulu.",
            HeroCue.SORT to "Sudah diurutkan.", HeroCue.CATEGORY to "Ayo pindah!", HeroCue.ADD to "Mau tambah apa?", HeroCue.CHAT to "Tanya apa saja.",
            HeroCue.PLAY to "Asyik, musik!", HeroCue.PAUSE to "Yah, berhenti.", HeroCue.NEXT_SONG to "Lagu baru!", HeroCue.SYNC_SAME to "Belum ada yang baru.",
            HeroCue.SYNC_FAILED to "Gagal. Coba lagi, ya.", HeroCue.FEED_END to "Sudah habis!", HeroCue.CAME_BACK to "Halo lagi!", HeroCue.PLACE to "Tempat baru!",
        )

        /** Penjaga tab begitu sampai di ikonnya. */
        fun tabLine(tabName: String): String = when (tabName) {
            "MALL" -> "Kujaga mallnya."
            "PROMO" -> "Diskonnya kuincar."
            "MAKAN" -> "Aku lapar!"
            "GRATISAN" -> "Hulk suka gratis!"
            "AI" -> "Kabar AI terbaru."
            "SAVED" -> "Ini simpananmu."
            else -> "Semua ada di sini."
        }

        val THROWN = listOf("Jangan dilempar, dong!", "Wuuu, lagi!", "Pendaratan sempurna.", "Aduh, pelan-pelan!")
        val TICKLED = listOf("Hihihi, geli!", "Ampun, ampun!", "Hahaha, sudah!")

        /** Obrolan saat tidak ada kejadian apa-apa. */
        val CHATS: Map<Int, List<String>> = with(HeroStageMath) {
            mapOf(
                ID_WAR_MACHINE to listOf("Patroli aman.", "Zirahku perlu dipoles."),
                ID_FALCON to listOf("Anginnya enak.", "Dari atas semua kelihatan."),
                ID_DOCTOR_STRANGE to listOf("Waktu itu berharga.", "Hmm, ada yang akan diskon."),
                ID_SPIDER_MAN to listOf("Ada promo martabak?", "Geser aku ke atas, dong!"),
                ID_VISION to listOf("Semua data tercatat.", "Manusia suka diskon."),
                ID_HAWKEYE to listOf("Mataku tidak pernah meleset.", "Sepi, ya."),
                ID_SCARLET_WITCH to listOf("Kurasakan ada promo\u2026", "Tenang sekali hari ini."),
                ID_CAPTAIN_AMERICA to listOf("Istirahat juga penting.", "Tim, tetap semangat!"),
                ID_THOR to listOf("Di mana makanannya?", "Cuacanya cerah. Sayang sekali."),
                ID_HULK to listOf("Hulk bosan.", "Hulk mau makan."),
                ID_IRON_MAN to listOf("Tekan tombolku, coba.", "Sistem siap."),
                ID_BLACK_WIDOW to listOf("Aku mengawasi harga.", "Jangan terlalu boros."),
                ID_BLACK_PANTHER to listOf("Tenang sebelum diskon.", "Cakarku masih tajam."),
                ID_SHANG_CHI to listOf("Tarik napas dulu.", "Gelangku hangat."),
            )
        }
    }
}
