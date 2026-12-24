package id.newst.ui.components.desktop

/** Satu hero berduka: berlutut, terisak selama [HeroAct.loop], lalu bangkit. ([eyeX], [eyeY]) = matanya selama terisak (px sprite dari titik pijak, menghadap kanan). */
internal class Mourning(val act: HeroAct, val eyeX: Int, val eyeY: Int)

/**
 * Hero berduka di hadapan Iron Man yang gugur. Gambarnya disalin apa adanya dari sheet gerak dan aksi masing-masing.
 * Dibuat oleh hero-13/anim/gerak/duka.py; jangan diubah dengan tangan. Formatnya sama dengan [HeroActData].
 */
internal object MournData {
    val all: Map<Int, Mourning> = listOf(
        // war_machine_duka: 19 gambar
        Mourning(
            HeroAct(
                heroId = 1, sheet = "aksi/war_machine_duka", width = 328, height = 92, front = 21, back = 10, top = -48, bottom = 0,
                "duka|0*2 1-15 15 16 15 16 15 16 15 16 15 16 15 14 13 11 17 9 8 7 6 18 4 2 1 0*2|1 3 1*14 3 14 3*4 4 12 3 4 5 3 " +
                    "1*12 3 2|0*42|0*42|",
                loop = 17..26,
            ),
            eyeX = 9, eyeY = -20,
        ),
        // falcon_duka: 15 gambar
        Mourning(
            HeroAct(
                heroId = 2, sheet = "aksi/falcon_duka", width = 352, height = 108, front = 19, back = 27, top = -56, bottom = 0,
                "duka|0*2 1-13 13 14 13 14 13 14 13 14 13 14 13 12 11 10 9 8 7 6 5 4 3 2 1 0*2|1 3 2 1*10 2 3 16 3*4 4 15 3 4 5 " +
                    "3 1*12 3 2|0*40|0*40|",
                loop = 15..24,
            ),
            eyeX = 3, eyeY = -21,
        ),
        // doctor_strange_duka: 17 gambar
        Mourning(
            HeroAct(
                heroId = 3, sheet = "aksi/doctor_strange_duka", width = 320, height = 96, front = 25, back = 26, top = -51, bottom = 0,
                "duka|0*2 1-13 13 14 13 14 13 14 13 14 13 14 13 12 15 10 9 8 7 6 5 4 3 16 1 0*2|1 3 2 1*10 2 3 18 3*4 4 9 3 4 5 " +
                    "3 1*12 3 2|0*40|0*40|",
                loop = 15..24,
            ),
            eyeX = 3, eyeY = -23,
        ),
        // spider_man_duka: 19 gambar
        Mourning(
            HeroAct(
                heroId = 4, sheet = "aksi/spider_man_duka", width = 432, height = 42, front = 13, back = 11, top = -42, bottom = 0,
                "duka|0*2 1-15 15 16 15 16 15 16 15 16 15 16 15 14 13 11 17 9 8 7 6 18 4 2 1 0*2|1 3 1*14 3 12 3*4 4 12 3 4 5 3 " +
                    "1*12 3 2|0*42|0*42|",
                loop = 17..26,
            ),
            eyeX = -2, eyeY = -21,
        ),
        // vision_duka: 20 gambar
        Mourning(
            HeroAct(
                heroId = 5, sheet = "aksi/vision_duka", width = 328, height = 90, front = 21, back = 24, top = -48, bottom = 0,
                "duka|0*2 1-12 12 13 12 13 12 13 12 13 12 13 12 11 10 14 9 15-18 3 19 2 1 0*2|1 3 2 1*4 2 1*4 2 3 14 3*4 4 15 3 " +
                    "4 5 3 1*12 3 2|0*39|0*39|",
                loop = 14..23,
            ),
            eyeX = 3, eyeY = -23,
        ),
        // hawkeye_duka: 15 gambar
        Mourning(
            HeroAct(
                heroId = 6, sheet = "aksi/hawkeye_duka", width = 496, height = 41, front = 17, back = 17, top = -41, bottom = 0,
                "duka|0*2 1-13 13 14 13 14 13 14 13 14 13 14 13 12 11 10 9 8 7 6 5 4 3 2 1 0*2|1 3 2 1*10 2 3 16 3*4 4 9 3 4 5 3 " +
                    "1*12 3 2|0*40|0*40|",
                loop = 15..24,
            ),
            eyeX = 3, eyeY = -17,
        ),
        // scarlet_witch_duka: 22 gambar
        Mourning(
            HeroAct(
                heroId = 7, sheet = "aksi/scarlet_witch_duka", width = 576, height = 115, front = 21, back = 22, top = -58, bottom = 0,
                "duka|0*2 1-16 15 14 17 16 17 14-16 15 14 17 16 17 14 15*2 14 13 12 18 10 19 8 7 20 5 21 3 2 1 0*2|1 3 1*14 3 " +
                    "4*16 2 1*14 2 2|0*50|0*50|",
                loop = 17..32,
            ),
            eyeX = 1, eyeY = -20,
        ),
        // captain_america_duka: 19 gambar
        Mourning(
            HeroAct(
                heroId = 8, sheet = "aksi/captain_america_duka", width = 320, height = 92, front = 20, back = 14, top = -53, bottom = 0,
                "duka|0*2 1-15 15 16 15 16 15 16 15 16 15 16 15 13 12 17 10 9 8 7 6 5 18 3 2 0*2|1 3 1*14 3 12 3*4 4 15 3 4 5 3 " +
                    "1*12 3 2|0*42|0*42|",
                loop = 17..26,
            ),
            eyeX = 2, eyeY = -18,
        ),
        // thor_duka: 14 gambar
        Mourning(
            HeroAct(
                heroId = 9, sheet = "aksi/thor_duka", width = 656, height = 49, front = 28, back = 24, top = -49, bottom = 0,
                "duka|0*2 1-12 12 13 12 13 12 13 12 13 12 13 12 11 10 9 8 7 5 4 3 2 1 0*2|1 3 2 1*4 2 1*4 2 3 14 3*4 4 9 3 4 5 3 " +
                    "1 2 1*6 2 1 3 2|0*37|0*37|",
                loop = 14..23,
            ),
            eyeX = 10, eyeY = -26,
        ),
        // hulk_duka: 19 gambar
        Mourning(
            HeroAct(
                heroId = 10, sheet = "aksi/hulk_duka", width = 1000, height = 57, front = 25, back = 24, top = -57, bottom = 0,
                "duka|0*2 1-15 15 16 15 16 15 16 15 16 15 16 15 14 13 17 12 10 9 8 7 6 5 3 18 2 1 0*2|1 3 1*14 3 16 3*4 4 12 3 4 " +
                    "5 2 1*14 2 2|0*44|0*44|",
                loop = 17..26,
            ),
            eyeX = 5, eyeY = -33,
        ),
        // black_widow_duka: 21 gambar
        Mourning(
            HeroAct(
                heroId = 12, sheet = "aksi/black_widow_duka", width = 392, height = 86, front = 21, back = 18, top = -45, bottom = 0,
                "duka|0*2 1-15 15 16 15 16 15 16 15 16 15 16 15 14 13 12 17 10 18 8 7 19 5 20 3 2 1 0*2|1 3 1*14 3 12 3*4 4 9 3 " +
                    "4 5 2 1*14 2 2|0*44|0*44|",
                loop = 17..26,
            ),
            eyeX = 1, eyeY = -19,
        ),
        // black_panther_duka: 17 gambar
        Mourning(
            HeroAct(
                heroId = 13, sheet = "aksi/black_panther_duka", width = 264, height = 76, front = 21, back = 15, top = -40, bottom = 0,
                "duka|0*2 1-15 15 16 15 16 15 16 15 16 15 16 15 14 13 11 10 9 8 7 6 5 4 2 1 0*2|1 3 1*14 3 14 3*4 4 12 3 4 5 3 " +
                    "1*12 3 2|0*42|0*42|",
                loop = 17..26,
            ),
            eyeX = 3, eyeY = -20,
        ),
        // shang_chi_duka: 20 gambar
        Mourning(
            HeroAct(
                heroId = 14, sheet = "aksi/shang_chi_duka", width = 280, height = 212, front = 24, back = 22, top = -58, bottom = 0,
                "duka|0*2 1-15 13 16 17 16 13 15 14 15 13 16 17 16 13 15 13 12 18 10 9 8 7 6 5 4 3 19 1 0*2|1 3 2 1*10 2 3 4*16 " +
                    "3 1*12 3 2|0*46|0*46|",
                loop = 15..30,
            ),
            eyeX = 3, eyeY = -20,
        ),
    ).associateBy { it.act.heroId }

    fun actOf(heroId: Int): Map<ActKind, HeroAct> = all[heroId]?.let { mapOf(ActKind.MOURN to it.act) }.orEmpty()
}
