package id.hpdealfinder.ui.components.desktop

/**
 * Waktu tiap jurus, gaya santai, dan adegan di assets/atlas/aksi: gambar yang diputar dan lamanya (1/30 detik), perpindahan badan
 * (px sprite, y ke bawah), dan kejadiannya. Letak potongan gambarnya ada di berkas .txt di samping sheet-nya.
 * Dibuat oleh avengers-13/anim/gerak/paket_aksi.py; jangan diubah dengan tangan.
 *
 * Format: jenis|gambar|tahan|badan x|badan y|saat ("a-b" = berurutan, "v*n" = n kali). front, back, top, dan bottom =
 * jangkauan gambarnya dari titik pijak (px sprite; front dan back hanya menghitung piksel yang tegas).
 */
internal object HeroActData {
    private val acts: Map<Int, List<HeroAct>> = mapOf(
        1 to listOf(
            // war_machine_jurus: 114 gambar
            HeroAct(
                heroId = 1, sheet = "aksi/war_machine_jurus", width = 1016, height = 820, front = 138, back = 55, top = -92, bottom = 11,
                "jurus|0-113 0|1*7 2 3 1*105 5|0*115|0*115|44:K 50:K 56:K 89:G2",
            ),
            // war_machine_gaya: 63 gambar
            HeroAct(
                heroId = 1, sheet = "aksi/war_machine_gaya", width = 600, height = 261, front = 87, back = 11, top = -65, bottom = 0,
                "gaya|0-54 33 55-62 0|1*12 2 1 1 2 1*18 2 1*24 2 3 3 1 1 4|0*65|0*65|",
            ),
        ),
        2 to listOf(
            // falcon_jurus: 127 gambar
            HeroAct(
                heroId = 2, sheet = "aksi/falcon_jurus", width = 1808, height = 469, front = 133, back = 63, top = -77, bottom = 17,
                "jurus|0-126 0|1*128|0*128|0*37 -5 -9 -13 -16 -18 -19 -20 -20 -19 -18 -16 -13 -9 -5 0*77|20:K 51:G2 81:K 86:K " +
                    "91:K",
            ),
            // falcon_gaya: 130 gambar
            HeroAct(
                heroId = 2, sheet = "aksi/falcon_gaya", width = 960, height = 384, front = 46, back = 41, top = -63, bottom = 0,
                "gaya|0-129 0|1*102 2 1*28|0*131|0*131|",
            ),
        ),
        3 to listOf(
            // doctor_strange_jurus: 120 gambar
            HeroAct(
                heroId = 3, sheet = "aksi/doctor_strange_jurus", width = 1744, height = 327, front = 124, back = 34, top = -67, bottom = 1,
                "jurus|0-119 0|1*120 2|0*121|0*121|35:G1 73:G2",
            ),
            // doctor_strange_gaya: 116 gambar
            HeroAct(
                heroId = 3, sheet = "aksi/doctor_strange_gaya", width = 768, height = 321, front = 23, back = 33, top = -58, bottom = 0,
                "gaya|0-115 0|2 1*116|0*117|0*117|",
            ),
            // doctor_strange_adegan: 235 gambar
            HeroAct(
                heroId = 3, sheet = "aksi/doctor_strange_adegan", width = 1152, height = 1724, front = 83, back = 85, top = -85, bottom = 18,
                "adegan|0-234 0|1*236|0*236|0*236|172:B",
            ),
        ),
        4 to listOf(
            // spider_man_jurus: 125 gambar
            HeroAct(
                heroId = 4, sheet = "aksi/spider_man_jurus", width = 448, height = 718, front = 104, back = 14, top = -88, bottom = 9,
                "jurus|0-124 0|1*126|0*10 8 15 20 24 27 29 30*7 31*5 32*6 33 35 36 37 38 40 41 42 43 45 46 47 48 50 51 52 53 55 " +
                    "56 57 58 60 61 62 63 64 65 65 66*6 67*4 68*4 69*4 70*19 66 63 59 55 52 48 44 41 37 33 29 26 22 18 15 11 7 4 " +
                    "0*9|0*38 -3 -4 -5 -4 -3 -2 -5 -5 -4 -3 0 -4 -7 -8 -9 -8 -7 -4 -2 0*5 -5 -10 -15 -18 -22 -25 -27 -29 -30 -31*3 " +
                    "-30 -29 -27 -25 -22 -18 -15 -10 -5 0*16 -6 -11 -15 -19 -22 -25 -27 -29 -30*3 -29 -27 -25 -22 -19 -15 -11 -6 " +
                    "0*8|45:K 66:K 83:G1",
            ),
            // spider_man_gaya: 127 gambar
            HeroAct(
                heroId = 4, sheet = "aksi/spider_man_gaya", width = 368, height = 375, front = 17, back = 15, top = -50, bottom = 0,
                "gaya|0-29 10 30-126 0|1*19 2 1*11 2 2 1*96|0*129|0*129|",
            ),
        ),
        5 to listOf(
            // vision_jurus: 132 gambar
            HeroAct(
                heroId = 5, sheet = "aksi/vision_jurus", width = 1168, height = 694, front = 133, back = 42, top = -93, bottom = 16,
                "jurus|0-131 0|1*132 2|0*133|0*11 -1 -2 -3 -4 -6 -7 -9 -10 -11 -12 -13*3 -12*9 -13*4 -14*9 -13*4 -12*8 -13*4 " +
                    "-14*9 -13*4 -12 -13 -13 -14 -16 -18 -20 -23 -25 -27 -29 -30*3 -28 -25 -21 -16 -9 0*39|41:K 94:G3",
            ),
            // vision_gaya: 135 gambar
            HeroAct(
                heroId = 5, sheet = "aksi/vision_gaya", width = 256, height = 830, front = 16, back = 22, top = -50, bottom = 6,
                "gaya|0-72 71 70 73 74 72 75-134 0|1*138 2|0*139|0*139|",
            ),
        ),
        6 to listOf(
            // hawkeye_jurus: 105 gambar
            HeroAct(
                heroId = 6, sheet = "aksi/hawkeye_jurus", width = 752, height = 519, front = 136, back = 16, top = -66, bottom = 1,
                "jurus|0-104 0|1*106|0*106|0*106|30:K 51:K 77:K 82:G1",
            ),
            // hawkeye_gaya: 76 gambar
            HeroAct(
                heroId = 6, sheet = "aksi/hawkeye_gaya", width = 368, height = 315, front = 17, back = 16, top = -64, bottom = 0,
                "gaya|0-75 1 0|1*78|0*78|0*78|",
            ),
        ),
        7 to listOf(
            // scarlet_witch_jurus: 83 gambar
            HeroAct(
                heroId = 7, sheet = "aksi/scarlet_witch_jurus", width = 1168, height = 410, front = 126, back = 28, top = -70, bottom = 10,
                "jurus|0-82 0|1*84|0*49 -2 -3 -4*6 -3*4 -2*3 -1*4 0*16|0*14 -1 -2 -3 -4 -6 -7 -8 -9 -10*3 -9*5 -10 -10 -11*3 " +
                    "-12*5 -11 -11 -10 -10 -9*4 -10*5 -9*8 -8 -8 -7 -7 -6 -5 -3 -2 0*15|49:K 56:G2",
            ),
            // scarlet_witch_gaya: 77 gambar
            HeroAct(
                heroId = 7, sheet = "aksi/scarlet_witch_gaya", width = 576, height = 404, front = 21, back = 24, top = -58, bottom = 0,
                "gaya|0-76 0|1*78|0*78|0*78|",
            ),
        ),
        8 to listOf(
            // captain_america_jurus: 60 gambar
            HeroAct(
                heroId = 8, sheet = "aksi/captain_america_jurus", width = 640, height = 311, front = 91, back = 20, top = -60, bottom = 11,
                "jurus|0-59 0|1*7 2 1*53|0*10 1 7 16 21 27 32 37 39 40*23 39 38 34 30 27 23 19 15 11 8 4 0*9|0*12 -2 -3*3 -2 " +
                    "0*26 -5 -10 -13 -14 -15 -14 -13 -10 -5 0*9|17:K 35:G2",
            ),
            // captain_america_gaya: 57 gambar
            HeroAct(
                heroId = 8, sheet = "aksi/captain_america_gaya", width = 256, height = 488, front = 23, back = 16, top = -74, bottom = 0,
                "gaya|0-56 55 0|1*7 2 1*48 3 1 5|0*59|0*59|",
            ),
        ),
        9 to listOf(
            // thor_gaya: 59 gambar
            HeroAct(
                heroId = 9, sheet = "aksi/thor_gaya", width = 1472, height = 99, front = 28, back = 24, top = -50, bottom = 0,
                "gaya|0-58 0|1*60|0*60|0*60|",
            ),
            // thor_senjata: 221 gambar
            HeroAct(
                heroId = 9, sheet = "aksi/thor_senjata", width = 1120, height = 1138, front = 122, back = 41, top = -148, bottom = 17,
                "senjata|0-220 0|1*222|0*222|0*102 -4 -8 -11 -13 -15 -16 -17 -17 -16 -15 -13 -11 -8 -4 0*106|50:G1 116:G3 153:K " +
                    "175:G2",
            ),
        ),
        10 to listOf(
            // hulk_jurus: 76 gambar
            HeroAct(
                heroId = 10, sheet = "aksi/hulk_jurus", width = 752, height = 650, front = 91, back = 46, top = -94, bottom = 18,
                "jurus|0-75 0|1*76 2|0*77|0*35 -5 -10 -14 -17 -20 -21 -22 -22 -21 -20 -17 -14 -10 -5 0*28|16:G1 49:G3",
            ),
            // hulk_gaya: 59 gambar
            HeroAct(
                heroId = 10, sheet = "aksi/hulk_gaya", width = 696, height = 329, front = 28, back = 31, top = -81, bottom = 0,
                "gaya|0-17 10-17 10-15 18-58 0|1*74|0*74|0*74|43:G1",
            ),
        ),
        11 to listOf(
            // iron_man_jurus: 112 gambar
            HeroAct(
                heroId = 11, sheet = "aksi/iron_man_jurus", width = 504, height = 564, front = 54, back = 43, top = -93, bottom = 16,
                "jurus|0-111 0|3 3 1*90 4 1*20|0*113|0*42 -5 -10 -14 -18 -21 -24 -27 -29 -30 -32 -33 -34*11 -32 -27 -20 -11 " +
                    "0*45|68:G3",
            ),
            // iron_man_gaya: 51 gambar
            HeroAct(
                heroId = 11, sheet = "aksi/iron_man_gaya", width = 760, height = 86, front = 26, back = 10, top = -44, bottom = 0,
                "gaya|0-48 46 49 50 0|2 1 2 1*49 2|0*53|0*53|",
            ),
            // iron_man_adegan: 226 gambar
            HeroAct(
                heroId = 11, sheet = "aksi/iron_man_adegan", width = 1120, height = 836, front = 76, back = 37, top = -100, bottom = 1,
                "adegan|0-225 0|1 2 2 1 1 2 1*221|0*227|0*227|59:B 103:G3 130:G1 185:K",
            ),
        ),
        12 to listOf(
            // black_widow_jurus: 73 gambar
            HeroAct(
                heroId = 12, sheet = "aksi/black_widow_jurus", width = 560, height = 411, front = 84, back = 19, top = -62, bottom = 14,
                "jurus|0-72 0|1*74|0*10 12 21 27 29 30 31 31 32 32 33 34 35 36 36 37 37 38*33 34 30 27 23 19 15 11 8 4 0*6|0*59 " +
                    "-7 -12 -16 -18 -19 -18 -16 -12 -7 0*6|17:K 35:K 48:G1",
            ),
            // black_widow_gaya: 64 gambar
            HeroAct(
                heroId = 12, sheet = "aksi/black_widow_gaya", width = 544, height = 181, front = 17, back = 20, top = -46, bottom = 0,
                "gaya|0-63 0|1*62 2 1 1|0*65|0*65|",
            ),
        ),
        13 to listOf(
            // black_panther_jurus: 73 gambar
            HeroAct(
                heroId = 13, sheet = "aksi/black_panther_jurus", width = 704, height = 441, front = 86, back = 22, top = -86, bottom = 18,
                "jurus|0-72 0|1*74|0*12 4 8 11 15 19 23 26 30 34 34 35 35 36 37 37 38*3 39 39 40 40 41*27 36 32 27 23 18 14 9 5 " +
                    "0*5|0*12 -4 -8 -10 -11 -11 -10 -8 -4 0*41 -7 -12 -15 -17 -17 -15 -12 -7 0*5|21:K 51:G2",
            ),
            // black_panther_gaya: 70 gambar
            HeroAct(
                heroId = 13, sheet = "aksi/black_panther_gaya", width = 296, height = 293, front = 26, back = 21, top = -44, bottom = 0,
                "gaya|0-69 0|1*46 2 1*24|0*71|0*71|",
            ),
        ),
    )

    fun of(heroId: Int): Map<ActKind, HeroAct> = acts[heroId].orEmpty().associateBy { it.kind }
}
