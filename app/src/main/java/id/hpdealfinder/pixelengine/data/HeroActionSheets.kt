package id.hpdealfinder.pixelengine.data

import androidx.compose.ui.geometry.Offset
import id.hpdealfinder.pixelengine.engine.AnimType
import id.hpdealfinder.pixelengine.engine.SpriteAnimation
import id.hpdealfinder.pixelengine.engine.SpriteFrame

/**
 * Serangan, spesial, dan ultimate yang punya sheet sendiri di assets/atlas/aksi/: perisai, sinar, misil, dan petirnya
 * menjangkau jauh keluar sel 80x80 atlas. Frame-nya diambil dari lembar gerakan milik pemilik repo
 * (lihat avengers-13/anim/README.md); tidak ada pose tambahan. Semua hero di sheet ini menghadap kanan.
 *
 * Frame pertama tiap sheet adalah pose berdiri. Frame itu dilewati, karena aplikasi sudah punya pose diamnya sendiri.
 */
object HeroActionSheets {
    private const val COLUMNS = 6
    private const val TICK_MS = 50
    private const val SCENE_FRAMES = 80
    private const val SCENE_TICK_MS = 70

    private val sheets: Map<Int, Map<AnimType, SpriteAnimation>> = mapOf(
        CAPTAIN_AMERICA to listOf(
            // Ancang-ancang, lempar perisai, mengenai sasaran, perisai kembali dan ditangkap.
            sheet(AnimType.ATTACK, "captain_america_attack", 104, 49, 22, 49, "1x2 2x3 3x2 4x3 5x2 6x3 7x2"),
            // Berlutut menahan peluru dengan perisai, lalu mendorong maju.
            sheet(AnimType.SPECIAL, "captain_america_special", 98, 49, 17, 49, "1x2 2x2 3x2 4x2 5x2 6x2 7x2 8x4 9x2 10x2"),
            // Melompat, menghantam lantai, cincin bintang melebar, lalu hormat.
            sheet(
                AnimType.ULTIMATE, "captain_america_ultimate", 102, 92, 50, 85,
                "1x3 2x1 3x2 4x2 5x3 6x2 7x2 8x3 9x3 10x2 11x2 12x2 13x4 14x4 15x2",
            ),
        ),
        THOR to listOf(
            // Kapak diangkat tinggi, dihantamkan, petir menjalar di lantai.
            sheet(AnimType.ATTACK, "thor_attack", 103, 65, 28, 60, "1x2 2x4 3x1 4x3 5x3 6x2 7x2"),
            // Memanggil petir dari langit ke kapaknya.
            sheet(AnimType.SPECIAL, "thor_special", 95, 112, 49, 105, "1x2 2x2 3x2 4x2 5x2 6x2 7x2 8x2 6x1 8x1 7x2 9x2 10x2 11x3"),
            // Melompat, mengisi kapak di udara, menghantam, petir menyambar di sekelilingnya.
            sheet(
                AnimType.ULTIMATE, "thor_ultimate", 138, 112, 51, 105,
                "1x3 2x2 3x1 4x2 5x2 6x3 7x1 8x2 9x2 10x3 11x2 12x2 13x2 14x2 15x2",
            ),
        ),
        IRON_MAN to listOf(
            // Telapak menyala, repulsor ditembakkan; sinarnya berdenyut di antara dua frame.
            sheet(AnimType.ATTACK, "iron_man_attack", 105, 46, 18, 46, "1x2 2x3 3x1 4x2 5x1 4x2 5x2 6x2 7x2"),
            // Unibeam dari dada.
            sheet(AnimType.SPECIAL, "iron_man_special", 109, 47, 29, 46, "1x2 2x2 3x3 4x1 5x2 6x2 7x3 6x1 7x2 8x2 9x2 10x2"),
            // Terbang, meluncurkan misil, menembakkan sinar dari udara, lalu mendarat.
            sheet(
                AnimType.ULTIMATE, "iron_man_ultimate", 129, 73, 42, 69,
                "1x3 2x2 3x2 4x2 5x2 6x2 7x2 8x2 9x2 10x2 11x3 12x2 13x2 14x2 15x4",
            ),
        ),
    ).mapValues { (_, list) -> list.associateBy { it.type } }

    /**
     * Doctor Strange bersila, mata ketiganya terbuka, tangannya menjadi banyak, dan sihir waktunya berputar: 80 frame
     * dengan urutan yang sama seperti di lembar pemilik repo. Frame terakhir (mengangkat satu jari) ditahan sebentar.
     *
     * Frame 66x60 dipotong dari sel 80x80 mulai (6, 12), jadi pusat lingkarannya tepat di pusat sel seperti pose diamnya.
     */
    private val strangeScene = sheet(
        AnimType.ULTIMATE, "doctor_strange_scene", 66, 60, 34, 60,
        (0 until SCENE_FRAMES).joinToString(" ") { if (it == SCENE_FRAMES - 1) "${it}x10" else "${it}x1" },
        tickMs = SCENE_TICK_MS,
    )

    /** Adegan panjang hero [heroId], tampil bergantian dengan ultimate-nya; null bila tidak punya. */
    fun sceneOf(heroId: Int): SpriteAnimation? = if (heroId == DOCTOR_STRANGE) strangeScene else null

    /** Aksi hero [heroId] yang menggantikan baris atlas; kosong untuk hero lain. */
    fun of(heroId: Int): Map<AnimType, SpriteAnimation> = sheets[heroId].orEmpty()

    /** [play] = urutan "frame x lama tahan (tick)"; [footX], [footY] = titik pijak di dalam frame. */
    private fun sheet(
        type: AnimType,
        file: String,
        width: Int,
        height: Int,
        footX: Int,
        footY: Int,
        play: String,
        tickMs: Int = TICK_MS,
    ) =
        SpriteAnimation(
            type = type,
            atlasKey = "aksi/$file",
            frameWidth = width,
            frameHeight = height,
            frames = play.split(' ').map { step ->
                val (frame, ticks) = step.split('x').map(String::toInt)
                SpriteFrame(col = frame % COLUMNS, row = frame / COLUMNS, holdTicks = ticks)
            },
            tickMs = tickMs,
            loop = false,
            pivot = Offset(footX.toFloat() / width, footY.toFloat() / height),
        )
}

// Id di CharacterCatalog.
private const val DOCTOR_STRANGE = 3
private const val CAPTAIN_AMERICA = 8
private const val THOR = 9
private const val IRON_MAN = 11
