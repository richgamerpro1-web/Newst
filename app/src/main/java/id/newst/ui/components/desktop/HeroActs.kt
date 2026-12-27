package id.newst.ui.components.desktop

import id.newst.pixelengine.engine.AnimType
import id.newst.ui.components.HeroStageMath

/** Jenis aksi, semuanya 30 gambar per detik. [key] = namanya di [HeroActData] dan nama filenya. */
enum class ActKind(val key: String) {
    /** Serangan cepat, sekitar 1,5 detik. */
    QUICK("serang"),

    /** Serangan cepat hero terbang tanpa turun ke lantai; mulai dan berakhir di pose melayangnya. */
    AIR("udara"),

    /** Spesial dan pamungkas dari lembar gerakan pemilik repo: Captain America, Thor, dan Iron Man. */
    SPECIAL("spesial"),
    FINALE("pamungkas"),

    /** Jurus andalan. */
    SKILL("jurus"),

    /** Gaya santai saat tidak ada kerjaan: memutar perisai, meregang, menggaruk kepala. */
    STYLE("gaya"),

    /** Thor: pedang disarungkan di punggung, palu datang bersama petir, lalu berganti kapak. */
    ARMS("senjata"),

    /** Adegan: Doctor Strange melihat masa depan (melayang), Iron Man menjentikkan jari. */
    SCENE("adegan"),

    /**
     * Doctor Strange memegang kepala Spider-Man dan melihat isi hatinya ([MindCards]), dan bagian Spider-Man yang dipegang.
     * Selalu berdua dan setiap gambarnya bersamaan ([HeroStageMath.MIND_DUET]).
     */
    MIND("batin"),
    HELD("dipegang"),

    /** Doctor Strange, di lantai: membuka gerbang api dengan tangannya, dan syal yang ia tarik menjadi jubahnya. */
    GATE("gerbang"),
    CLOAK("jubah"),

    /** Shang-Chi, di lantai: pukulan, tendangan, dan lompatannya menggerakkan sepuluh cincin raksasa. */
    RINGS("cincin"),

    /** Iron Man, di lantai: zirah nanonya terserap ke reaktor, lalu mengalir keluar lagi menutup seluruh badannya. */
    SUIT("zirah"),

    /** Adegan sepuluh hero lainnya, satu cerita utuh per hero. Selalu di lantai: yang bisa terbang mendarat dulu. */
    STORY("kisah"),

    /** Main bareng ([HeroPlay]): menendang bola, joget empat ketukan, bersorak dengan dua loncatan, dan kegelian saat diusap. */
    KICK("tendang"),
    DANCE("joget"),
    JOY("sorak"),
    TICKLE("geli"),

    /** Berlutut merunduk dan terisak di hadapan Iron Man yang gugur ([MournData]). */
    MOURN("duka"),

    /** Gerakan khusus Mode Swipe; tidak pernah dimainkan di panggung. */
    SWIPE("geser");

    /** Adegan panjang: hero lain berhenti dan menonton. Hero yang punya lebih dari satu memainkannya bergiliran ([HeroBody.nextShow]). */
    val isShow: Boolean get() = this == SCENE || this == ARMS || this == GATE || this == CLOAK || this == RINGS || this == SUIT || this == STORY || this == MIND

    /** Butuh panggung sendiri di lantai (atau di udara): hero lain menyingkir, dan hanya satu yang tampil sendiri dalam satu waktu. */
    val ownsStage: Boolean get() = this == SKILL || this == FINALE || isShow

    /** Bagian lawan mainnya; null = aksi ini bisa dimainkan sendiri. */
    val partner: ActKind? get() = when (this) {
        MIND -> HELD
        HELD -> MIND
        else -> null
    }
}

/**
 * Kejadian pada gambar ke-[frame]. [quake] = seberapa keras lantai dihantam (1 ringan .. 3 dahsyat, 0 = benturan biasa).
 * [talks] = hero mulai bicara. [x], [y] = yang bicara bukan dia, tetapi yang ada di sana (px sprite dari tengah badannya, menghadap kanan).
 */
class ActMark(val frame: Int, val quake: Int, val talks: Boolean, val x: Int = 0, val y: Int = 0)

/**
 * Satu aksi. [cells] = potongan gambar di sheet (lihat [ActCells]), [hold] = lamanya (tick 1/30 detik).
 * Gambar pertama dan terakhirnya sama persis dengan gambar pertama pose diamnya, dan badannya selalu kembali ke titik
 * berangkat, jadi aksi bisa menyambung dari dan ke gerakan mana pun tanpa loncatan. (Kecuali [ActKind.SWIPE], yang datang
 * dari luar layar dan pergi lagi.)
 *
 * [bodyX], [bodyY] = perpindahan badan di dalam gambar (px sprite, menghadap kanan, y ke bawah) supaya sentuhan mengenai
 * badan yang terlihat. [front], [back], [top], [bottom] = jangkauan gambarnya dari titik pijak.
 */
class HeroAct(
    val heroId: Int,
    /** Letak file di assets/atlas, tanpa akhiran. */
    val sheet: String,
    val width: Int,
    val height: Int,
    val front: Int,
    val back: Int,
    val top: Int,
    val bottom: Int,
    script: String,
    /** Gambar yang diulang selama hero bertahan di pose itu; null = aksinya selalu diputar sekali jalan. */
    val loop: IntRange? = null,
) {
    val kind: ActKind
    val cells: IntArray
    val hold: IntArray
    val bodyX: IntArray
    val bodyY: IntArray
    val marks: List<ActMark>

    init {
        val part = script.split('|')
        kind = ActKind.entries.first { it.key == part[0] }
        cells = MoveScript.runs(part[1])
        hold = MoveScript.repeats(part[2])
        bodyX = MoveScript.repeats(part[3])
        bodyY = MoveScript.repeats(part[4])
        marks = part[5].split(' ').filter { it.isNotEmpty() }.map { word ->
            val what = word.substringAfter(':')
            val from = if (what[0] == 'B') what.drop(1).split(',').filter { it.isNotEmpty() }.map { it.toInt() } else emptyList()
            ActMark(
                frame = word.substringBefore(':').toInt(),
                quake = if (what[0] == 'G') what.drop(1).toInt() else 0,
                talks = what[0] == 'B',
                x = from.getOrElse(0) { 0 },
                y = from.getOrElse(1) { 0 },
            )
        }
        require(cells.size == hold.size && cells.size == bodyX.size && cells.size == bodyY.size) { sheet }
    }

    val size: Int get() = cells.size
    val ticks: Int = hold.sum()

    /** Memori gambarnya setelah dimuat. */
    val bytes: Int get() = width * height * 4

    /** Aksi yang membuat hero lain berhenti dan menonton. */
    val isShow: Boolean get() = kind.isShow
}

/** Letak potongan gambar di satu sheet aksi: x, y, lebar, tinggi, lalu pojok kiri atasnya terhadap titik pijak. */
class ActCells private constructor(private val n: IntArray) {
    constructor(text: String) : this(text.split(' ', '\n').filter { it.isNotBlank() }.map { it.trim().toInt() }.toIntArray())

    init {
        require(n.size % FIELDS == 0) { "berkas potongan rusak: ${n.size} angka" }
    }

    val size: Int get() = n.size / FIELDS
    fun x(cell: Int): Int = n[cell * FIELDS]
    fun y(cell: Int): Int = n[cell * FIELDS + 1]
    fun width(cell: Int): Int = n[cell * FIELDS + 2]
    fun height(cell: Int): Int = n[cell * FIELDS + 3]
    fun left(cell: Int): Int = n[cell * FIELDS + 4]
    fun top(cell: Int): Int = n[cell * FIELDS + 5]

    companion object {
        private const val FIELDS = 6

        /** Sheet gerak dilihat dengan cara yang sama: semua potongannya sebesar selnya. */
        fun grid(moves: HeroMoves): ActCells {
            val cell = IntArray(moves.cells * FIELDS)
            for (k in 0 until moves.cells) {
                cell[k * FIELDS] = k % moves.columns * moves.frameWidth
                cell[k * FIELDS + 1] = k / moves.columns * moves.frameHeight
                cell[k * FIELDS + 2] = moves.frameWidth
                cell[k * FIELDS + 3] = moves.frameHeight
                cell[k * FIELDS + 4] = -moves.footX
                cell[k * FIELDS + 5] = -moves.footY
            }
            return ActCells(cell)
        }
    }
}

/** Siap tidaknya gambar satu aksi. */
enum class ActState { READY, LOADING, MISSING }

/** Tempat dunia hero menanyakan gambar aksi. Bertanya sekaligus memintanya dimuat; pemuatnya [HeroActSheets]. */
fun interface ActLibrary {
    fun request(act: HeroAct): ActState
}

/** Perintah beraksi, langsung dijalankan atau menunggu hero selesai melangkah, mendarat, atau beraksi. */
data class ActOrder(
    val type: AnimType,
    /** Boleh berbalik supaya aksi yang menjangkau jauh tidak keluar layar. */
    val aim: Boolean = true,
    /** Serangan cepatnya saja, bukan jurus atau adegan: untuk saat banyak hero beraksi serentak. Yang terbang tidak perlu turun. */
    val short: Boolean = false,
    /** Diminta pengguna lewat sentuhan: disegerakan, dan HP ikut bergetar saat kena. */
    val asked: Boolean = false,
    /** Aksi yang diminta; null = pilih yang cocok dengan [type]. */
    val kind: ActKind? = null,
)
