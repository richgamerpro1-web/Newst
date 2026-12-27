package id.newst.ui.components.desktop

/**
 * Waktu tiap serangan, jurus, gaya santai, dan adegan di assets/atlas/aksi: gambar yang diputar dan lamanya (1/30 detik), perpindahan badan
 * (px sprite, y ke bawah), dan kejadiannya. Letak potongan gambarnya ada di berkas .txt di samping sheet-nya.
 * Dibuat oleh hero-13/anim/gerak/paket_aksi.py; jangan diubah dengan tangan.
 *
 * Format: jenis|gambar|tahan|badan x|badan y|saat ("a-b" = berurutan, "v*n" = n kali). front, back, top, dan bottom =
 * jangkauan gambarnya dari titik pijak (px sprite; front dan back hanya menghitung piksel yang tegas).
 */
internal object HeroActData {
    private val acts: Map<Int, List<HeroAct>> = mapOf(
        1 to listOf(
            // war_machine_serang: 39 gambar
            HeroAct(
                heroId = 1, sheet = "aksi/war_machine_serang", width = 848, height = 148, front = 136, back = 13, top = -54, bottom = 0,
                "serang|0-38 0|1*40|0*40|0*40|12:K 17:K 23:K",
            ),
            // war_machine_udara: 32 gambar
            HeroAct(
                heroId = 1, sheet = "aksi/war_machine_udara", width = 1848, height = 83, front = 114, back = 24, top = -58, bottom = -14,
                "udara|0-31 0|1*33|0*7 -2 -1 -1 -2 -1 -1 -2 -1 -1 -2 -1 -1 -2 -1 -1 -2 -1 -1 0*8|0*33|7:K 13:K 19:K",
            ),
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
            // war_machine_kisah: 214 gambar
            HeroAct(
                heroId = 1, sheet = "aksi/war_machine_kisah", width = 1856, height = 1552, front = 101, back = 90, top = -146, bottom = 9,
                "kisah|0-213 0|1*214 2|0*215|0*215|32:B 73:K 82:K 92:K 103:K 126:K 148:G1 169:G2",
            ),
            // war_machine_tendang: 33 gambar
            HeroAct(
                heroId = 1, sheet = "aksi/war_machine_tendang", width = 872, height = 48, front = 22, back = 18, top = -48, bottom = 0,
                "tendang|0-32 0|1*31 2 1 2|0*34|0*34|12:K",
            ),
            // war_machine_joget: 45 gambar
            HeroAct(
                heroId = 1, sheet = "aksi/war_machine_joget", width = 1392, height = 48, front = 23, back = 19, top = -48, bottom = 0,
                "joget|0-31 5-25 32-44 0|1*5 2 1*5 2 1*13 2 1*6 2 1*5 2 1*13 2 1*14|0*67|0*67|",
            ),
            // war_machine_sorak: 47 gambar
            HeroAct(
                heroId = 1, sheet = "aksi/war_machine_sorak", width = 280, height = 251, front = 21, back = 18, top = -65, bottom = 0,
                "sorak|0-46 0|1*48|0*48|0*8 -4 -8 -10 -12 -13 -13 -12 -10 -8 -4 0*6 -6 -10 -13 -16 -17 -17 -16 -13 -10 -6 0*14|",
            ),
            // war_machine_geli: 25 gambar
            HeroAct(
                heroId = 1, sheet = "aksi/war_machine_geli", width = 560, height = 48, front = 13, back = 12, top = -48, bottom = 0,
                "geli|0-17 8-17 8-15 18-24 0|1*44|0*44|0*44|",
            ),
        ),
        2 to listOf(
            // falcon_serang: 41 gambar
            HeroAct(
                heroId = 2, sheet = "aksi/falcon_serang", width = 1216, height = 190, front = 103, back = 39, top = -69, bottom = 9,
                "serang|0-40 0|1*42|0*42|0*8 -4 -7 -9 -11*3 -9 -7 -4 0*25|16:K",
            ),
            // falcon_udara: 36 gambar
            HeroAct(
                heroId = 2, sheet = "aksi/falcon_udara", width = 744, height = 333, front = 117, back = 38, top = -61, bottom = 0,
                "udara|0-35 0|1*37|0*37|0*10 -1 -1 -2*9 -1 -1 0*14|15:K 19:K 23:K",
            ),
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
            // falcon_kisah: 210 gambar
            HeroAct(
                heroId = 2, sheet = "aksi/falcon_kisah", width = 1640, height = 1051, front = 127, back = 58, top = -143, bottom = 11,
                "kisah|0-209 0|1*210 2|0*15 2 5 7 10 12 14 17 19 22 24 29 35 39 43 46 49 50 50 49 48 46 44 41 38 34 31 28 24 20 " +
                    "17 14 10 7 4 2 0 -1 -2 -2 -1 2 5 9 13 19 24 29 34 39 44 49 54 59 63 66 70 73 77 80 82 85 86 88 89 90 91 91 92*4 " +
                    "91 91 90 90 89 88 85 81 77 72 67 61 55 48 42 35 29 23 18 13 9 5 2 1 0*101|0*15 -4 -7 -9 -11 -13 -14 -15 -16*3 " +
                    "-17 -18 -21 -25 -29 -33 -38 -43 -48 -52 -56 -59 -62 -64 -66 -67 -68*3 -67 -66 -64 -62 -59 -56 -52 -48 -43 -38 " +
                    "-33 -29 -25 -21 -18 -17 -16*4 -17*4 -18 -19 -21 -23 -24 -25 -31 -37 -41 -46 -49 -52 -55 -56 -58 -59 -60*4 -59 " +
                    "-58 -57 -56*10 -55*11 -56 -56 -57 -58 -58 -59*4 -58 -57 -57 -56*4 -57 -58 -60 -61*3 -60 -58 -56 -53 -49 -45 -39 " +
                    "-32 -25 -16 -7 -6 -3 -1 0*63|67:K 73:K 98:K 116:B 146:G1",
            ),
            // falcon_tendang: 35 gambar
            HeroAct(
                heroId = 2, sheet = "aksi/falcon_tendang", width = 1624, height = 59, front = 21, back = 28, top = -59, bottom = 0,
                "tendang|0-34 0|1*36|0*36|0*36|12:K",
            ),
            // falcon_joget: 71 gambar
            HeroAct(
                heroId = 2, sheet = "aksi/falcon_joget", width = 1656, height = 116, front = 22, back = 28, top = -59, bottom = 0,
                "joget|0-70 0|1*12 2 1*59|0*72|0*72|",
            ),
            // falcon_sorak: 47 gambar
            HeroAct(
                heroId = 2, sheet = "aksi/falcon_sorak", width = 376, height = 355, front = 21, back = 28, top = -74, bottom = 0,
                "sorak|0-46 0|1*48|0*48|0*8 -4 -8 -10 -12 -13 -13 -12 -10 -8 -4 0*6 -6 -10 -13 -16 -17 -17 -16 -13 -10 -6 0*14|",
            ),
            // falcon_geli: 43 gambar
            HeroAct(
                heroId = 2, sheet = "aksi/falcon_geli", width = 1984, height = 59, front = 19, back = 28, top = -59, bottom = 0,
                "geli|0-42 0|1*44|0*44|0*44|",
            ),
        ),
        3 to listOf(
            // doctor_strange_serang: 41 gambar
            HeroAct(
                heroId = 3, sheet = "aksi/doctor_strange_serang", width = 576, height = 273, front = 79, back = 33, top = -65, bottom = 0,
                "serang|0-40 0|1*42|0*42|0*42|18:K",
            ),
            // doctor_strange_udara: 36 gambar
            HeroAct(
                heroId = 3, sheet = "aksi/doctor_strange_udara", width = 1184, height = 195, front = 98, back = 35, top = -70, bottom = 7,
                "udara|0-35 0|1*37|0*9 -1*3 -2*3 1 2*8 1*3 0*10|0*37|18:K",
            ),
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
            // doctor_strange_adegan: 355 gambar
            HeroAct(
                heroId = 3, sheet = "aksi/doctor_strange_adegan", width = 1960, height = 1507, front = 83, back = 85, top = -85, bottom = 18,
                "adegan|0-354 0|1*356|0*356|0*356|292:B",
            ),
            // doctor_strange_batin: 353 gambar
            HeroAct(
                heroId = 3, sheet = "aksi/doctor_strange_batin", width = 1648, height = 885, front = 49, back = 32, top = -69, bottom = 10,
                "batin|0-182 115-182 115-182 115-182 115-352 0|2 1*620 3 1*3 4|0*626|0*626|505:B",
            ),
            // doctor_strange_gerbang: 186 gambar
            HeroAct(
                heroId = 3, sheet = "aksi/doctor_strange_gerbang", width = 1496, height = 1231, front = 121, back = 46, top = -88, bottom = 2,
                "gerbang|0-185 0|1*186 2|0*187|0*187|62:G1",
            ),
            // doctor_strange_jubah: 194 gambar
            HeroAct(
                heroId = 3, sheet = "aksi/doctor_strange_jubah", width = 488, height = 872, front = 26, back = 50, top = -74, bottom = 0,
                "jubah|0-193 0|1*194 2|0 0 -1*3 -2*3 -3 -3 -4 -4 -5 -6 -6 -7 -7 -8 -9 -9 -10 -11 -12 -13 -14 -15 -16 -16 -17 -18 " +
                    "-19 -19 -20 -21 -22 -23 -24 -25 -26 -26 -27 -27 -28 -29 -29 -30 -30 -31 -32 -32 -33*3 -34 -34 -35*3 -36*26 " +
                    "-35*3 -34*3 -33 -33 -32 -32 -31 -30 -30 -29 -29 -28 -27 -27 -26 -25 -24 -23 -22 -21 -20 -20 -19 -18 -17 -17 -16 " +
                    "-15 -14 -13 -12 -11 -10 -10 -9 -9 -8 -7 -7 -6 -6 -5 -4 -4 -3*3 -2 -2 -1*3 0*55|0*195|",
            ),
            // doctor_strange_tendang: 35 gambar
            HeroAct(
                heroId = 3, sheet = "aksi/doctor_strange_tendang", width = 1144, height = 52, front = 21, back = 17, top = -52, bottom = 0,
                "tendang|0-34 0|1*36|0*36|0*36|12:K",
            ),
            // doctor_strange_joget: 72 gambar
            HeroAct(
                heroId = 3, sheet = "aksi/doctor_strange_joget", width = 1192, height = 103, front = 22, back = 19, top = -53, bottom = 0,
                "joget|0-71 0|1*73|0*73|0*73|",
            ),
            // doctor_strange_sorak: 47 gambar
            HeroAct(
                heroId = 3, sheet = "aksi/doctor_strange_sorak", width = 272, height = 314, front = 23, back = 22, top = -70, bottom = 0,
                "sorak|0-46 0|1*48|0*48|0*8 -4 -8 -10 -12 -13 -13 -12 -10 -8 -4 0*6 -6 -10 -13 -16 -17 -17 -16 -13 -10 -6 0*14|",
            ),
            // doctor_strange_geli: 43 gambar
            HeroAct(
                heroId = 3, sheet = "aksi/doctor_strange_geli", width = 680, height = 100, front = 16, back = 18, top = -51, bottom = 0,
                "geli|0-42 0|1*44|0*44|0*44|",
            ),
        ),
        4 to listOf(
            // spider_man_serang: 43 gambar
            HeroAct(
                heroId = 4, sheet = "aksi/spider_man_serang", width = 592, height = 180, front = 80, back = 14, top = -53, bottom = 0,
                "serang|0-42 0|1*44|0*7 9 15 19 22 24*3 25*3 26 28 29*11 25 21 17 12 8 4 0*8|0*8 -2 -3 -3 -2 0*18 -5 -8 -10 -10 " +
                    "-8 -5 0*8|12:K 20:K",
            ),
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
            // spider_man_dipegang: 251 gambar
            HeroAct(
                heroId = 4, sheet = "aksi/spider_man_dipegang", width = 488, height = 437, front = 15, back = 14, top = -44, bottom = 0,
                "dipegang|0-98 80 99-108 42-98 80 99-108 42-98 80 99-108 42-98 80 99-108 42-98 80 99-108 42-98 80 99-108 42-46 " +
                    "109-174 158 175 158 176-182 165 167 183-204 187 205 206 191 207-218 201 202 219 220 187 205-207 221-250 0|2 1*6 " +
                    "3 1*5 2 1*446 2 1*6 5 3 1*15 2 1*19 2 1*7 2 1*19 2 1*7 2 1*9 2 1*56 2 1 5|0*610|0*610|",
            ),
            // spider_man_kisah: 218 gambar
            HeroAct(
                heroId = 4, sheet = "aksi/spider_man_kisah", width = 760, height = 1918, front = 130, back = 53, top = -146, bottom = 13,
                "kisah|0-217 0|2 1*210 3 1 2 1 2 1 1 3|0*219|0*219|20:G3 49:B 133:K 162:G2",
            ),
            // spider_man_tendang: 32 gambar
            HeroAct(
                heroId = 4, sheet = "aksi/spider_man_tendang", width = 416, height = 86, front = 23, back = 18, top = -44, bottom = 0,
                "tendang|0-31 0|1*30 2 1 3|0*33|0*33|12:K",
            ),
            // spider_man_joget: 46 gambar
            HeroAct(
                heroId = 4, sheet = "aksi/spider_man_joget", width = 1336, height = 44, front = 20, back = 18, top = -44, bottom = 0,
                "joget|0-32 5-26 33-45 0|1*12 2 1*13 2 1*13 2 1*13 2 1*14|0*69|0*69|",
            ),
            // spider_man_sorak: 47 gambar
            HeroAct(
                heroId = 4, sheet = "aksi/spider_man_sorak", width = 336, height = 178, front = 19, back = 18, top = -61, bottom = 0,
                "sorak|0-46 0|1*48|0*48|0*8 -4 -8 -10 -12 -13 -13 -12 -10 -8 -4 0*6 -6 -10 -13 -16 -17 -17 -16 -13 -10 -6 0*14|",
            ),
            // spider_man_geli: 25 gambar
            HeroAct(
                heroId = 4, sheet = "aksi/spider_man_geli", width = 496, height = 42, front = 12, back = 10, top = -42, bottom = 0,
                "geli|0-17 8-17 8-15 18-24 0|1*44|0*44|0*44|",
            ),
        ),
        5 to listOf(
            // vision_serang: 41 gambar
            HeroAct(
                heroId = 5, sheet = "aksi/vision_serang", width = 592, height = 307, front = 100, back = 32, top = -65, bottom = 0,
                "serang|0-40 0|1*42|0*42|0*42|14:K",
            ),
            // vision_udara: 36 gambar
            HeroAct(
                heroId = 5, sheet = "aksi/vision_udara", width = 384, height = 585, front = 100, back = 23, top = -74, bottom = 18,
                "udara|0-35 0|1*37|0*12 -1 -2*14 -1 -1 0*8|0*37|13:K",
            ),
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
            // vision_kisah: 225 gambar
            HeroAct(
                heroId = 5, sheet = "aksi/vision_kisah", width = 1168, height = 1706, front = 97, back = 88, top = -146, bottom = 7,
                "kisah|0-224 0|1*226|0*226|0*12 -1 -1 -2 -3 -4 -6 -7 -8 -10 -11 -13 -14 -15 -16*14 -17*4 -18*15 -17*5 -16*10 " +
                    "-17*5 -18*5 -19*9 -18*6 -17*15 -18*4 -19*13 -16 -14 -13 -12*3 -11*8 -12*4 -13*3 -14*3 -15*13 -14*4 -13*4 -12*11 " +
                    "-13*5 -14*4 -13 -12 -11 -10 -9 -8 -7 -5 -4 -3 -2 -2 -1 0*18|62:K 74:K 84:K 132:K 172:B",
            ),
            // vision_tendang: 35 gambar
            HeroAct(
                heroId = 5, sheet = "aksi/vision_tendang", width = 272, height = 190, front = 21, back = 19, top = -49, bottom = 0,
                "tendang|0-34 0|1*36|0*36|0*36|12:K",
            ),
            // vision_joget: 72 gambar
            HeroAct(
                heroId = 5, sheet = "aksi/vision_joget", width = 1232, height = 97, front = 24, back = 20, top = -50, bottom = 0,
                "joget|0-71 0|1*73|0*73|0*73|",
            ),
            // vision_sorak: 47 gambar
            HeroAct(
                heroId = 5, sheet = "aksi/vision_sorak", width = 320, height = 249, front = 22, back = 26, top = -67, bottom = 0,
                "sorak|0-46 0|1*48|0*48|0*8 -4 -8 -10 -12 -13 -13 -12 -10 -8 -4 0*6 -6 -10 -13 -16 -17 -17 -16 -13 -10 -6 0*14|",
            ),
            // vision_geli: 43 gambar
            HeroAct(
                heroId = 5, sheet = "aksi/vision_geli", width = 400, height = 139, front = 13, back = 18, top = -48, bottom = 0,
                "geli|0-42 0|1*44|0*44|0*44|",
            ),
        ),
        6 to listOf(
            // hawkeye_serang: 43 gambar
            HeroAct(
                heroId = 6, sheet = "aksi/hawkeye_serang", width = 600, height = 170, front = 136, back = 16, top = -49, bottom = 0,
                "serang|0-42 0|1*42 3 1|0*44|0*44|24:K",
            ),
            // hawkeye_jurus: 104 gambar
            HeroAct(
                heroId = 6, sheet = "aksi/hawkeye_jurus", width = 744, height = 519, front = 136, back = 16, top = -66, bottom = 1,
                "jurus|0-103 0|1*104 2|0*105|0*105|30:K 51:K 77:K 82:G1",
            ),
            // hawkeye_gaya: 76 gambar
            HeroAct(
                heroId = 6, sheet = "aksi/hawkeye_gaya", width = 368, height = 315, front = 17, back = 16, top = -64, bottom = 0,
                "gaya|0-75 1 0|1*78|0*78|0*78|",
            ),
            // hawkeye_kisah: 206 gambar
            HeroAct(
                heroId = 6, sheet = "aksi/hawkeye_kisah", width = 1840, height = 1239, front = 89, back = 84, top = -145, bottom = 5,
                "kisah|0-205 204 0|3 2 1*203 4 1 3|0*208|0*208|35:K 57:K 83:K 154:G1 175:K 183:B",
            ),
            // hawkeye_tendang: 35 gambar
            HeroAct(
                heroId = 6, sheet = "aksi/hawkeye_tendang", width = 1216, height = 42, front = 26, back = 17, top = -42, bottom = 0,
                "tendang|0-34 0|1*36|0*36|0*36|12:K",
            ),
            // hawkeye_joget: 60 gambar
            HeroAct(
                heroId = 6, sheet = "aksi/hawkeye_joget", width = 496, height = 166, front = 17, back = 16, top = -43, bottom = 0,
                "joget|0-39 15 40-59 0|1*5 3 1*4 2 1*6 3 1*4 2 1*6 3 1*12 3 1*4 2 1*14|0*62|0*62|",
            ),
            // hawkeye_sorak: 47 gambar
            HeroAct(
                heroId = 6, sheet = "aksi/hawkeye_sorak", width = 272, height = 254, front = 17, back = 17, top = -60, bottom = 0,
                "sorak|0-46 0|1*48|0*48|0*8 -4 -8 -10 -12 -13 -13 -12 -10 -8 -4 0*6 -6 -10 -13 -16 -17 -17 -16 -13 -10 -6 0*14|",
            ),
            // hawkeye_geli: 25 gambar
            HeroAct(
                heroId = 6, sheet = "aksi/hawkeye_geli", width = 832, height = 41, front = 17, back = 16, top = -41, bottom = 0,
                "geli|0-17 8-17 8-15 18-24 0|1*44|0*44|0*44|",
            ),
        ),
        7 to listOf(
            // scarlet_witch_serang: 43 gambar
            HeroAct(
                heroId = 7, sheet = "aksi/scarlet_witch_serang", width = 1944, height = 117, front = 106, back = 24, top = -58, bottom = 1,
                "serang|0-42 0|1*44|0*44|0*44|16:K",
            ),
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
            // scarlet_witch_kisah: 225 gambar
            HeroAct(
                heroId = 7, sheet = "aksi/scarlet_witch_kisah", width = 1024, height = 1475, front = 59, back = 59, top = -119, bottom = 11,
                "kisah|0-224 0|1*226|0*226|0*20 -1 -1 -2 -3 -4 -5 -7 -8 -9 -10 -11 -12 -13 -14*4 -13*5 -12*17 -13*6 -14*7 -13*5 " +
                    "-12*5 -11*13 -12*3 -13 -13 -14 -14 -15 -15 -16*10 -15*3 -14*3 -13*3 -12*4 -11*13 -12*3 -15 -17 -18*8 -17*3 " +
                    "-16*3 -15*3 -14*4 -13*13 -14*6 -13 -13 -12 -11 -11 -10 -9 -8 -6 -5 -4 -2 0*29|14:G1 62:B 108:K 142:G2",
            ),
            // scarlet_witch_tendang: 35 gambar
            HeroAct(
                heroId = 7, sheet = "aksi/scarlet_witch_tendang", width = 1824, height = 58, front = 23, back = 24, top = -58, bottom = 0,
                "tendang|0-34 0|1*36|0*36|0*36|12:K",
            ),
            // scarlet_witch_joget: 72 gambar
            HeroAct(
                heroId = 7, sheet = "aksi/scarlet_witch_joget", width = 312, height = 691, front = 21, back = 24, top = -58, bottom = 0,
                "joget|0-71 0|1*73|0*73|0*73|",
            ),
            // scarlet_witch_sorak: 47 gambar
            HeroAct(
                heroId = 7, sheet = "aksi/scarlet_witch_sorak", width = 312, height = 473, front = 21, back = 24, top = -75, bottom = 0,
                "sorak|0-46 0|1*48|0*48|0*8 -4 -8 -10 -12 -13 -13 -12 -10 -8 -4 0*6 -6 -10 -13 -16 -17 -17 -16 -13 -10 -6 0*14|",
            ),
            // scarlet_witch_geli: 43 gambar
            HeroAct(
                heroId = 7, sheet = "aksi/scarlet_witch_geli", width = 1144, height = 116, front = 21, back = 24, top = -58, bottom = 0,
                "geli|0-42 0|1*44|0*44|0*44|",
            ),
        ),
        8 to listOf(
            // captain_america_serang: 46 gambar
            HeroAct(
                heroId = 8, sheet = "aksi/captain_america_serang", width = 1152, height = 141, front = 119, back = 18, top = -52, bottom = 0,
                "serang|0-45 0|1*45 2 5|0*32 -1 -2 -3*5 -2 -2 -1 -1 0*4|0*47|20:K 31:K",
            ),
            // captain_america_spesial: 11 gambar
            HeroAct(
                heroId = 8, sheet = "aksi/captain_america_spesial", width = 592, height = 47, front = 84, back = 14, top = -47, bottom = 0,
                "spesial|0-10 0|1 3*7 6 3 3 1|0 1 2 0 -1 -1 2 11*3 5 0|0 5 6*5 3*3 2 0|8:K",
            ),
            // captain_america_jurus: 60 gambar
            HeroAct(
                heroId = 8, sheet = "aksi/captain_america_jurus", width = 640, height = 311, front = 91, back = 20, top = -60, bottom = 11,
                "jurus|0-59 0|1*7 2 1*53|0*10 1 7 16 21 27 32 37 39 40*23 39 38 34 30 27 23 19 15 11 8 4 0*9|0*12 -2 -3*3 -2 " +
                    "0*26 -5 -10 -13 -14 -15 -14 -13 -10 -5 0*9|17:K 35:G2",
            ),
            // captain_america_pamungkas: 16 gambar
            HeroAct(
                heroId = 8, sheet = "aksi/captain_america_pamungkas", width = 408, height = 126, front = 55, back = 47, top = -85, bottom = 7,
                "pamungkas|0-15 0|1 5 1 3 3 5 3 3 4 5 3*3 6 6 3 1|0 1 1 -1*3 4 5*4 2 0*5|0 4 -1 -26 -31 -30 7*5 3 1 0*4|6:G2",
            ),
            // captain_america_gaya: 57 gambar
            HeroAct(
                heroId = 8, sheet = "aksi/captain_america_gaya", width = 256, height = 488, front = 23, back = 16, top = -74, bottom = 0,
                "gaya|0-56 55 0|1*7 2 1*48 3 1 5|0*59|0*59|",
            ),
            // captain_america_kisah: 231 gambar
            HeroAct(
                heroId = 8, sheet = "aksi/captain_america_kisah", width = 1624, height = 1650, front = 129, back = 89, top = -146, bottom = 12,
                "kisah|0-230 0|1*218 2 1*8 3 1*3 2|0*15 -1 -2 -3*5 -4*3 -5 -5 -6 -7 -7 -8 -9 -9 -10 -11 -11 -12 -13 -13 -14 -15 " +
                    "-15 -16*3 -17*4 -18 -19 -19 -20*31 -19 -19 -18 -17 -17 -16*21 -15*21 -14*21 -13 -12 -12 -11 -10 -10 -9 -8*19 -9 " +
                    "-10 -11*12 -10*4 -9*3 -8 -8 -7 -7 -6 -6 -5*3 -4 -4 -3 -3 -2*3 -1*4 0*14|0*232|15:K 50:G1 60:B 104:G1 130:K " +
                    "137:K 160:G3 168:K 176:K",
            ),
            // captain_america_tendang: 33 gambar
            HeroAct(
                heroId = 8, sheet = "aksi/captain_america_tendang", width = 1072, height = 47, front = 24, back = 20, top = -47, bottom = 0,
                "tendang|0-32 0|1*31 2 1 2|0*34|0*34|12:K",
            ),
            // captain_america_joget: 69 gambar
            HeroAct(
                heroId = 8, sheet = "aksi/captain_america_joget", width = 784, height = 139, front = 27, back = 21, top = -48, bottom = 0,
                "joget|0-68 0|1*20 2 1*35 3 1*13|0*70|0*70|",
            ),
            // captain_america_sorak: 46 gambar
            HeroAct(
                heroId = 8, sheet = "aksi/captain_america_sorak", width = 352, height = 241, front = 26, back = 20, top = -67, bottom = 0,
                "sorak|0-45 0|1*45 2 1|0*47|0*8 -4 -8 -10 -12 -13 -13 -12 -10 -8 -4 0*6 -6 -10 -13 -16 -17 -17 -16 -13 -10 -6 " +
                    "0*13|",
            ),
            // captain_america_geli: 25 gambar
            HeroAct(
                heroId = 8, sheet = "aksi/captain_america_geli", width = 328, height = 90, front = 19, back = 13, top = -46, bottom = 0,
                "geli|0-17 8-17 8-15 18-24 0|1*44|0*44|0*44|",
            ),
        ),
        9 to listOf(
            // thor_serang: 51 gambar
            HeroAct(
                heroId = 9, sheet = "aksi/thor_serang", width = 320, height = 782, front = 108, back = 37, top = -97, bottom = 12,
                "serang|0-50 0|1*52|0*52|0*52|12:K 20:G2",
            ),
            // thor_spesial: 12 gambar
            HeroAct(
                heroId = 9, sheet = "aksi/thor_spesial", width = 336, height = 167, front = 46, back = 49, top = -105, bottom = 7,
                "spesial|0-8 6 8 7 9-11 0|1 3*8 2 1 3*3 5 1|0 0 -1*12 0 0|0*3 1*9 2 3 3 0|4:K 13:G1",
            ),
            // thor_pamungkas: 16 gambar
            HeroAct(
                heroId = 9, sheet = "aksi/thor_pamungkas", width = 280, height = 326, front = 87, back = 51, top = -105, bottom = 7,
                "pamungkas|0-15 0|1 5 3 1 3 3 5 1 3 3 5 3*5 1|0 1 1 -1 -2*3 -1 8 9*5 6 3 0|0 4 0 -24 -32 -33 -35 -28 10*5 9 7 3 " +
                    "0|8:G3",
            ),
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
            // thor_tendang: 35 gambar
            HeroAct(
                heroId = 9, sheet = "aksi/thor_tendang", width = 864, height = 99, front = 28, back = 24, top = -50, bottom = 0,
                "tendang|0-34 0|1*36|0*36|0*36|12:K",
            ),
            // thor_joget: 72 gambar
            HeroAct(
                heroId = 9, sheet = "aksi/thor_joget", width = 728, height = 249, front = 28, back = 27, top = -52, bottom = 0,
                "joget|0-71 0|1*73|0*73|0*73|",
            ),
            // thor_sorak: 47 gambar
            HeroAct(
                heroId = 9, sheet = "aksi/thor_sorak", width = 312, height = 433, front = 28, back = 26, top = -76, bottom = 0,
                "sorak|0-46 0|1*48|0*48|0*8 -4 -8 -10 -12 -13 -13 -12 -10 -8 -4 0*6 -6 -10 -13 -16 -17 -17 -16 -13 -10 -6 0*14|",
            ),
            // thor_geli: 43 gambar
            HeroAct(
                heroId = 9, sheet = "aksi/thor_geli", width = 1072, height = 99, front = 28, back = 24, top = -50, bottom = 0,
                "geli|0-42 0|1*44|0*44|0*44|",
            ),
        ),
        10 to listOf(
            // hulk_serang: 41 gambar
            HeroAct(
                heroId = 10, sheet = "aksi/hulk_serang", width = 1552, height = 135, front = 117, back = 28, top = -68, bottom = 10,
                "serang|0-40 0|1*42|0*42|0*42|15:G1",
            ),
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
            // hulk_kisah: 219 gambar
            HeroAct(
                heroId = 10, sheet = "aksi/hulk_kisah", width = 1424, height = 1189, front = 107, back = 84, top = -146, bottom = 15,
                "kisah|0-218 0|1*216 2 1 1 4|0*220|0*112 -15 -30 -45 -59 -73 -87 -100 -112 -125 -137 -149 -152*14 -150 -126 -103 " +
                    "-80 -58 -37 -17 0*76|22:G1 48:K 62:B 82:G1 88:G1 94:G2 100:G2 112:G1 144:G3",
            ),
            // hulk_tendang: 33 gambar
            HeroAct(
                heroId = 10, sheet = "aksi/hulk_tendang", width = 768, height = 113, front = 31, back = 28, top = -58, bottom = 0,
                "tendang|0-32 0|1*31 2 1 2|0*34|0*34|12:K",
            ),
            // hulk_joget: 48 gambar
            HeroAct(
                heroId = 10, sheet = "aksi/hulk_joget", width = 1192, height = 115, front = 29, back = 30, top = -59, bottom = 0,
                "joget|0-33 5-26 34-47 0|1*12 2 1*28 2 1*29|0*71|0*71|",
            ),
            // hulk_sorak: 47 gambar
            HeroAct(
                heroId = 10, sheet = "aksi/hulk_sorak", width = 264, height = 516, front = 29, back = 30, top = -76, bottom = 0,
                "sorak|0-46 0|1*48|0*48|0*8 -4 -8 -10 -12 -13 -13 -12 -10 -8 -4 0*6 -6 -10 -13 -16 -17 -17 -16 -13 -10 -6 0*14|",
            ),
            // hulk_geli: 25 gambar
            HeroAct(
                heroId = 10, sheet = "aksi/hulk_geli", width = 496, height = 112, front = 24, back = 24, top = -57, bottom = 0,
                "geli|0-17 8-17 8-15 18-24 0|1*44|0*44|0*44|",
            ),
        ),
        11 to listOf(
            // iron_man_serang: 52 gambar
            HeroAct(
                heroId = 11, sheet = "aksi/iron_man_serang", width = 320, height = 643, front = 131, back = 21, top = -62, bottom = 1,
                "serang|0-51 0|1*52 2|0*15 -1 -2 -2 -3 -3 -4*3 -5*15 -4 -4 -3 -3 -2 -2 -1 -1 0*7|0*53|16:K",
            ),
            // iron_man_spesial: 11 gambar
            HeroAct(
                heroId = 11, sheet = "aksi/iron_man_spesial", width = 696, height = 45, front = 82, back = 27, top = -45, bottom = 1,
                "spesial|0-7 6-10 0|1 3 3 5 1 3 3 5 1 3*4 1|0 -1 -2 -2 -7 -7 -8*4 -9 -7 -2 0|0 2 5 5 3*7 2 1 0|5:K",
            ),
            // iron_man_jurus: 112 gambar
            HeroAct(
                heroId = 11, sheet = "aksi/iron_man_jurus", width = 504, height = 564, front = 54, back = 43, top = -93, bottom = 16,
                "jurus|0-111 0|3 3 1*90 4 1*20|0*113|0*42 -5 -10 -14 -18 -21 -24 -27 -29 -30 -32 -33 -34*11 -32 -27 -20 -11 " +
                    "0*45|68:G3",
            ),
            // iron_man_pamungkas: 37 gambar
            HeroAct(
                heroId = 11, sheet = "aksi/iron_man_pamungkas", width = 424, height = 239, front = 89, back = 40, top = -69, bottom = 4,
                "pamungkas|0-36 0|1 5 3*9 4 3*3 6 2 4 1*19 2|0 1 1 0*6 -1*5 1 4 0*22|0 4 -9 -21 -19 -20 -22 -22 -21 -22 -23 -21 " +
                    "-20 -22 -9 9 0*22|7:K 11:K 15:G1",
            ),
            // iron_man_gaya: 51 gambar
            HeroAct(
                heroId = 11, sheet = "aksi/iron_man_gaya", width = 760, height = 86, front = 26, back = 10, top = -44, bottom = 0,
                "gaya|0-48 46 49 50 0|2 1 2 1*49 2|0*53|0*53|",
            ),
            // iron_man_adegan: 351 gambar
            HeroAct(
                heroId = 11, sheet = "aksi/iron_man_adegan", width = 1584, height = 1918, front = 91, back = 90, top = -109, bottom = 4,
                "adegan|0-145 134-145 134-139 146-350 2 1 0|1*67 2 1 2 1 2 1 2 1 2 1*55 2*36 1*10 2*5 1 1 2 1 1 2*4 1 1 2*3 " +
                    "1*175 2|0*372|0*372|132:B0,-59 166:B 196:G3 259:K 321:K",
            ),
            // iron_man_zirah: 266 gambar
            HeroAct(
                heroId = 11, sheet = "aksi/iron_man_zirah", width = 960, height = 421, front = 24, back = 38, top = -59, bottom = 9,
                "zirah|0-263 9 8 264 7 6 265 5 4 3 2 1 0|1 1 2 1*12 2 4 2 1 2 1 2 1 2 1 2 1 2 1*247 2|0*276|0*217 -1 -3 -5 -7 -9 " +
                    "-12 -14 -16 -19 -20 -21 -21 -22*9 -21 -21 -20 -19 -16 -13 -10 -7 -4 0*29|87:K 94:K 142:K 247:G1",
            ),
            // iron_man_tendang: 33 gambar
            HeroAct(
                heroId = 11, sheet = "aksi/iron_man_tendang", width = 832, height = 44, front = 21, back = 18, top = -44, bottom = 0,
                "tendang|0-32 0|1*31 2 1 2|0*34|0*34|12:K",
            ),
            // iron_man_joget: 69 gambar
            HeroAct(
                heroId = 11, sheet = "aksi/iron_man_joget", width = 600, height = 129, front = 22, back = 19, top = -45, bottom = 0,
                "joget|0-68 0|1*12 2 1*28 2 1*13 2 1*14|0*70|0*70|",
            ),
            // iron_man_sorak: 47 gambar
            HeroAct(
                heroId = 11, sheet = "aksi/iron_man_sorak", width = 344, height = 182, front = 20, back = 18, top = -62, bottom = 0,
                "sorak|0-46 0|1*48|0*48|0*8 -4 -8 -10 -12 -13 -13 -12 -10 -8 -4 0*6 -6 -10 -13 -16 -17 -17 -16 -13 -10 -6 0*14|",
            ),
            // iron_man_geli: 25 gambar
            HeroAct(
                heroId = 11, sheet = "aksi/iron_man_geli", width = 480, height = 43, front = 12, back = 10, top = -43, bottom = 0,
                "geli|0-17 8-17 8-15 18-24 0|1*44|0*44|0*44|",
            ),
        ),
        12 to listOf(
            // black_widow_serang: 43 gambar
            HeroAct(
                heroId = 12, sheet = "aksi/black_widow_serang", width = 416, height = 274, front = 69, back = 19, top = -57, bottom = 2,
                "serang|0-42 0|1*44|0*7 8 14 19 23 25 26*3 27 27 28 29 30 31*10 27 22 18 13 9 4 0*8|0*30 -5 -9 -11 -11 -9 -5 " +
                    "0*8|13:K 20:K",
            ),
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
            // black_widow_kisah: 218 gambar
            HeroAct(
                heroId = 12, sheet = "aksi/black_widow_kisah", width = 1776, height = 1054, front = 99, back = 105, top = -78, bottom = 3,
                "kisah|0-217 0|1*214 3 1*3 2|0*22 1 1 2 2 3*3 4 4 5*3 6 6 7 7 8*10 11 13 14 15 16*3 17 18 19 21 22 23 24*12 25 " +
                    "26 26 27 28 29 29 30 31 32 32 33 34 35 35 36 37 38 38 39 40 41 41 42 42 43*8 45 47*12 45 43 42 41*44 39 37 35 " +
                    "32 30 28 26 24 22 19 17 15 13 11 9 6 4 2 0*35|0*22 -6 -11 -15 -19 -22 -24 -26 -27*3 -26 -24 -22 -19 -15 -11 -6 " +
                    "0*34 -2 -4 -6 -7 -9 -10 -11 -12 -12 -13*5 -12 -12 -11 -10 -9 -7 -6 -4 -2 0*70 -6 -11 -16 -20 -23 -26 -28 -29 " +
                    "-30 -30 -29 -28 -26 -23 -20 -16 -11 -6 0*35|108:K 118:K 141:K 190:B",
            ),
            // black_widow_tendang: 33 gambar
            HeroAct(
                heroId = 12, sheet = "aksi/black_widow_tendang", width = 576, height = 90, front = 22, back = 23, top = -46, bottom = 0,
                "tendang|0-32 0|1*31 2 1 2|0*34|0*34|12:K",
            ),
            // black_widow_joget: 71 gambar
            HeroAct(
                heroId = 12, sheet = "aksi/black_widow_joget", width = 800, height = 137, front = 26, back = 22, top = -47, bottom = 0,
                "joget|0-70 0|1*42 2 1*29|0*72|0*72|",
            ),
            // black_widow_sorak: 47 gambar
            HeroAct(
                heroId = 12, sheet = "aksi/black_widow_sorak", width = 272, height = 277, front = 24, back = 25, top = -64, bottom = 0,
                "sorak|0-46 0|1*48|0*48|0*8 -4 -8 -10 -12 -13 -13 -12 -10 -8 -4 0*6 -6 -10 -13 -16 -17 -17 -16 -13 -10 -6 0*14|",
            ),
            // black_widow_geli: 25 gambar
            HeroAct(
                heroId = 12, sheet = "aksi/black_widow_geli", width = 672, height = 45, front = 17, back = 18, top = -45, bottom = 0,
                "geli|0-17 8-17 8-15 18-24 0|1*44|0*44|0*44|",
            ),
        ),
        13 to listOf(
            // black_panther_serang: 41 gambar
            HeroAct(
                heroId = 13, sheet = "aksi/black_panther_serang", width = 392, height = 262, front = 72, back = 22, top = -53, bottom = 0,
                "serang|0-40 0|1*42|0*8 4 8 12 16 20 24 28 28 29 30 31 32*7 27 23 18 14 9 5 0*10|0*8 -5 -8 -10 -10 -8 -5 0*12 -5 " +
                    "-9 -11 -11 -9 -5 0*10|14:K 20:K",
            ),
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
            // black_panther_kisah: 227 gambar
            HeroAct(
                heroId = 13, sheet = "aksi/black_panther_kisah", width = 1736, height = 997, front = 125, back = 87, top = -103, bottom = 14,
                "kisah|0-226 0|1*228|0*15 -1*7 -2*8 -3*7 -4*51 -2 1 3 6 8 11 13 15 18 20 23 25 28 30 32 34 35 37 39 41 42 44 46 " +
                    "46 47 49 50 51 53 54*68 48 42 36 30 24 18 12 6 0*35|0*88 -3 -6 -8 -10 -11 -12 -13 -14*3 -13 -12 -11 -6 -12 -17 " +
                    "-20 -23 -25 -26 -27*5 -25 -23 -19 -14 -8 0*67 -7 -12 -16 -18 -18 -16 -12 -7 0*35|44:K 58:B 101:K 110:K 118:G1 " +
                    "145:G1 180:K",
            ),
            // black_panther_tendang: 33 gambar
            HeroAct(
                heroId = 13, sheet = "aksi/black_panther_tendang", width = 512, height = 80, front = 25, back = 18, top = -41, bottom = 0,
                "tendang|0-32 0|1*31 2 1 2|0*34|0*34|12:K",
            ),
            // black_panther_joget: 69 gambar
            HeroAct(
                heroId = 13, sheet = "aksi/black_panther_joget", width = 680, height = 121, front = 23, back = 16, top = -42, bottom = 0,
                "joget|0-68 0|1*12 2 1*28 2 1*13 2 1*14|0*70|0*70|",
            ),
            // black_panther_sorak: 47 gambar
            HeroAct(
                heroId = 13, sheet = "aksi/black_panther_sorak", width = 256, height = 248, front = 21, back = 19, top = -59, bottom = 0,
                "sorak|0-46 0|1*48|0*48|0*8 -4 -8 -10 -12 -13 -13 -12 -10 -8 -4 0*6 -6 -10 -13 -16 -17 -17 -16 -13 -10 -6 0*14|",
            ),
            // black_panther_geli: 25 gambar
            HeroAct(
                heroId = 13, sheet = "aksi/black_panther_geli", width = 648, height = 40, front = 14, back = 15, top = -40, bottom = 0,
                "geli|0-17 8-17 8-15 18-24 0|1*44|0*44|0*44|",
            ),
        ),
        14 to listOf(
            // shang_chi_serang: 45 gambar
            HeroAct(
                heroId = 14, sheet = "aksi/shang_chi_serang", width = 1920, height = 120, front = 106, back = 26, top = -61, bottom = 1,
                "serang|0-44 0|1*46|0*10 2 3*16 2 3 2 3 2 2 1 1 0*11|0*46|15:K",
            ),
            // shang_chi_jurus: 123 gambar
            HeroAct(
                heroId = 14, sheet = "aksi/shang_chi_jurus", width = 1728, height = 508, front = 136, back = 38, top = -64, bottom = 12,
                "jurus|0-122 0|1*124|0*48 1*3 2*42 -1 0*3 1*3 2*6 1*3 0*15|0*124|17:K 56:K 61:K 66:K 71:K 76:K 93:K 96:G2",
            ),
            // shang_chi_pamungkas: 129 gambar
            HeroAct(
                heroId = 14, sheet = "aksi/shang_chi_pamungkas", width = 992, height = 1136, front = 136, back = 41, top = -109, bottom = 18,
                "pamungkas|0-128 0|1*130|0*79 1 2 2 3*15 2 2 1 0*30|0*28 -3 -6 -9 -11 -14 -16 -17 -19 -20 -21 -22 -23 -23 -24*7 " +
                    "-23*5 -22*7 -23*3 -24 -24 -25*6 -26*3 -27*4 -26 -26 -25 -23 -21 -19 -16 -13 -9 -5 0*42|29:G1 79:K 88:G1 101:G3",
            ),
            // shang_chi_gaya: 95 gambar
            HeroAct(
                heroId = 14, sheet = "aksi/shang_chi_gaya", width = 1128, height = 324, front = 41, back = 22, top = -90, bottom = 0,
                "gaya|0-94 0|1*96|0*96|0*96|",
            ),
            // shang_chi_cincin: 305 gambar
            HeroAct(
                heroId = 14, sheet = "aksi/shang_chi_cincin", width = 1896, height = 1644, front = 73, back = 74, top = -112, bottom = 14,
                "cincin|0-304 0|1*306|0*11 -1*10 1 2 3*3 4 5 5 6*3 5 5 1 -1 -3*5 -2 -2 -1 1 2*4 1*4 0*20 -1*3 -2 -2 -3*5 -2 -2 " +
                    "-1 -1 0 0 1 1 2 2 3*6 2*3 1*3 0*6 1*3 2*3 3*15 2 2 1 0 -1 -2 -2 -3*3 -2 -2 -1 0 1 1 2 2 3 3 2*3 1*3 0*49 -1*5 " +
                    "-2*4 -1*3 0 0 1*3 2*4 1*5 0*73|0*170 -5 -10 -13 -17 -19 -21 -23 -24 -25*7 -23 -20 -15 -8 0*117|23:K 52:K 189:G3 " +
                    "256:K",
            ),
            // shang_chi_tendang: 35 gambar
            HeroAct(
                heroId = 14, sheet = "aksi/shang_chi_tendang", width = 376, height = 291, front = 26, back = 25, top = -59, bottom = 0,
                "tendang|0-34 0|1*36|0*36|0*36|12:K",
            ),
            // shang_chi_joget: 72 gambar
            HeroAct(
                heroId = 14, sheet = "aksi/shang_chi_joget", width = 1288, height = 175, front = 30, back = 29, top = -59, bottom = 0,
                "joget|0-71 0|1*73|0*73|0*73|",
            ),
            // shang_chi_sorak: 47 gambar
            HeroAct(
                heroId = 14, sheet = "aksi/shang_chi_sorak", width = 432, height = 359, front = 29, back = 27, top = -75, bottom = 0,
                "sorak|0-46 0|1*48|0*48|0*8 -4 -8 -10 -12 -13 -13 -12 -10 -8 -4 0*6 -6 -10 -13 -16 -17 -17 -16 -13 -10 -6 0*14|",
            ),
            // shang_chi_geli: 43 gambar
            HeroAct(
                heroId = 14, sheet = "aksi/shang_chi_geli", width = 584, height = 233, front = 21, back = 20, top = -59, bottom = 0,
                "geli|0-42 0|1*44|0*44|0*44|",
            ),
        ),
    )

    fun of(heroId: Int): Map<ActKind, HeroAct> = acts[heroId].orEmpty().associateBy { it.kind }
}
