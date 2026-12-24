package id.hpdealfinder.ui.swipe

import id.hpdealfinder.ui.components.desktop.HeroAct

/**
 * Gerakan hero khusus Mode Swipe, 30 gambar per detik, menghadap kanan. Yang terbang jauh (perisai, jaring, petir, kartu) digambar
 * aplikasi karena jaraknya mengikuti layar; bodyX dan bodyY di sini = titik yang memegang benda itu, terhadap titik pijak.
 * Dibuat oleh avengers-13/anim/gerak/paket_aksi.py dari aksi_geser.py; jangan diubah dengan tangan.
 */
internal object SwipeActData {
    /** Melompat masuk, melempar perisai, menunggu, menangkapnya, lalu melompat keluar. Titiknya = pusat perisai di tangannya. */
    val CAP_THROW = HeroAct(
        heroId = 8, sheet = "aksi/captain_america_lempar", width = 304, height = 298, front = 33, back = 21, top = -71, bottom = 0,
        script = "geser|0-47|1*48|7*7 6 5 21 21 22*4 21 20 19*3 18 17*7 18 19 20*6 18 16 16 15 17*4 16*4|-39 -40 -40 -39 -37 -33 " +
            "-28 -17 -15 -28 -32 -29 -26 -26 -25 -24 -23 -21 -22 -21 -22 -21*4 -22 -22 -21 -23 -25 -28 -29 -30 -29*3 -21 -18 " +
            "-18 -19 -33 -39 -43 -47 -48 -49 -49 -48|",
    )

    /** Perisai yang terbang: 3 gambar memipih, lalu 12 gambar berputar. Titik pijaknya = pusat perisai. */
    val SHIELD = HeroAct(
        heroId = 8, sheet = "aksi/captain_america_perisai", width = 304, height = 21, front = 11, back = 10, top = -10, bottom = 11,
        script = "geser|0-14|1*15|0*15|0*15|",
    )

    /** Mendarat, menembakkan jaring, menyentaknya dua kali, lalu melompat keluar. Titiknya = tangan yang memegang jaring. */
    val SPIDER_PULL = HeroAct(
        heroId = 4, sheet = "aksi/spider_man_tarik", width = 296, height = 183, front = 20, back = 19, top = -69, bottom = 0,
        script = "geser|0-31|1*32|-14 -15 -16 -17 -15 -7 -1 9*3 6 3 2 1 4 5 3 0 -2 -3 -3 -5 -11 -13 -14 -20*7|-40*3 -36 -27 -13 " +
            "-10 -32 -32 -31 -26 -22 -21 -21 -23 -27 -22 -20 -18*3 -12 -11 -10 -12 -37 -47 -52 -56 -59 -61 -60|",
    )

    /** Datang di dalam kilat, mengacungkan pedang ke kartu, lalu lenyap di dalam kilat. Titiknya = ujung pedang. */
    val THOR_STRIKE = HeroAct(
        heroId = 9, sheet = "aksi/thor_petir", width = 416, height = 431, front = 30, back = 29, top = -145, bottom = 12,
        script = "geser|0-26|1*27|20 18 15 14*12 15 19 21 21 20 20 19 18 16 15 13 12|-29 -43 -47 -49 -48*11 -46 -42 -34 -28 -25 " +
            "-24 -22 -19 -16 -14 -12 -11|",
    )

    /** Terbang masuk, menahan kartu, lalu mendorongnya. Titiknya = telapak yang menekan kartu. */
    val WAR_PUSH = HeroAct(
        heroId = 1, sheet = "aksi/war_machine_dorong", width = 528, height = 158, front = 38, back = 33, top = -60, bottom = -4,
        script = "geser|0-23|1*24|26 27 27 28*3 27 27 22 22 25 27 28*6 29*6|-31 -31 -32 -35 -35 -37 -38 -37 -36*4 -37 -38 -38 -37 " +
            "-37 -36 -36 -37 -37 -38 -38 -37|",
    )

    val all: List<HeroAct> = listOf(CAP_THROW, SHIELD, SPIDER_PULL, THOR_STRIKE, WAR_PUSH)
}
