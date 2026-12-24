package id.hpdealfinder.ui.components.desktop

/**
 * Isi sheet hero_move_*: sel yang diputar, pergeseran badan, dan lamanya tiap gambar (1/30 detik).
 * Dibuat oleh avengers-13/anim/gerak/kotlin.py dari rig yang juga menggambar sheet-nya; jangan diubah dengan tangan.
 *
 * Format satu rangkaian: nama|sel|geser|tahan|masuk=..;saat=..;tangan=x,y ... ("a-b" = berurutan, "v*n" = n kali).
 */
internal object HeroMoveData {
    val all: Map<Int, HeroMoves> = listOf(
        // war_machine: 202 gambar
        HeroMoves(
            heroId = 1, frameWidth = 59, frameHeight = 61, columns = 34, cells = 202, footX = 33, footY = 61, hoverX = -11, hoverY = 38,
            script = listOf(
                "diam|71 80 79 81-92 78|0*16|3*16",
                "mulai|32-48|0 1 0 1 0 0 1 0 1 0 1 1 0 1 0 1 1|1*17",
                "jalan|0-31|0 1*3 0 1 1 0 1 1 0 1 1 0 1 1 0 1 1 0 1 1 0 1 1 0 1*3 0 1 1|1*32",
                "henti|49-80 71|1 1 0 1 1 0 1 0 1 0 1 0 1 0 1 0 0 1 0*3 1 0*11|1*22 2 1*7 4 2 1",
                "henti2|93-104 71-80 71|0 0 1 0*5 1 0*14|1*12 2 1*7 4 2 1",
                "layang|105 173-201 171 172|0*32|1*32",
                "turun|105-136 71|0*33|1*32 9|saat=18",
                "naik|137-172 105|0*37|1*6 2 1*30|saat=12",
            ),
        ),
        // falcon: 219 gambar
        HeroMoves(
            heroId = 2, frameWidth = 75, frameHeight = 73, columns = 27, cells = 219, footX = 37, footY = 73, hoverX = -1, hoverY = 44,
            script = listOf(
                "diam|77-92|0*16|3*16",
                "mulai|30-44|0 0 1 0 1 0 1 0 1 1 0 1 1 0 1|1*15|masuk=1",
                "jalan|0-29|1 1 0 1*3 0 1*3 0 1*3 0 1 0 1*3 0 1 1 0 1*3 0 1 1|1*30",
                "henti|45-76|1 0 1 1 0 1 0 1 1 0 1 0 1 0 0 1 0 0 1 0*13|1*29 3 1 2|masuk=1",
                "henti2|93-110 72 73 111-113|0 1 0*3 1 0*17|1*20 3 1 2",
                "layang|114 188-193 193-202 187 114 203-213 213-218|0*36|1*36",
                "turun|114-155 76|0*43|1*42 4|saat=15",
                "naik|74 156-187 114|0*34|1*32 2 1|saat=15",
            ),
        ),
        // doctor_strange: 284 gambar
        HeroMoves(
            heroId = 3, frameWidth = 65, frameHeight = 74, columns = 31, cells = 284, footX = 32, footY = 73, hoverX = 1, hoverY = 43,
            script = listOf(
                "diam|93-116|0*24|2*24",
                "mulai|32-46|1 0 0 1 0 0 1 0 1 0 1 1 0 1 0|1*15",
                "jalan|0-31|0 1 1 0 1 1 0 1 1 0 1 1 0 1 1 0 0 1 1 0 1 1 0 1 1 0 1 1 0 1 1 0|1*32",
                "henti|47-93|1 1 0 1 0 1 1 0 1 0 0 1 0 1 0 0 1 0*30|1*40 2 1*5 2",
                "henti2|117-153 92 93|0 1 0 0 1 0*3 1 0*30|1*37 2 3",
                "layang|154 249-283|0*36|1*36",
                "turun|154-211 93|0*59|1*58 2|saat=16",
                "naik|212-248|0*37|1*37|saat=18",
            ),
        ),
        // spider_man: 207 gambar
        HeroMoves(
            heroId = 4, frameWidth = 40, frameHeight = 45, columns = 51, cells = 207, footX = 18, footY = 45,
            script = listOf(
                "diam|68 79 80*2 81 80*2 82-87 86*2 88|0*16|3*16",
                "mulai|28-45|0 0 1 0 1 0 1 1 0 1 0 1 1 0 1*3 0|1*18",
                "jalan|0-27|1*3 0 1*4 0 1*7 0 1*4 0 1*5 0|1*28",
                "henti|46-78 68|1 0 1*3 0 1 1 0 1 0 1 1 0 1 0 0 1 0*3 1 0*12|1*33 2|masuk=1",
                "henti2|89-97 86 68-78 68|0*7 1 0*14|1*10 2 1*10 2",
                "ancang|98-103|0*6|1*6",
                "udara|103-115 115|0*14|1*14",
                "tapak|116-129 68|0*15|1*4 2 1*10",
                "tembak|130-141|0*12|1*12|saat=7;tangan=9,-15 8,-15 8,-15 11,-17 16,-24 13,-32 10,-35 10,-36 9,-36 9,-37 10,-37 11,-37",
                "ayun|142-162|0*21|1*21|tangan=14,-39 14,-39 13,-40 13,-40 12,-40 12,-40 12,-40 11,-40 11,-40 10,-40 9,-40 9,-40 8,-40 " +
                    "8,-40 7,-40 6,-40 6,-40 6,-40 5,-40 5,-40 4,-40",
                "salto|163-170 167 171-182|0*21|1*4 2*4 1*13",
                "jatuh|183-190|0*8|2*8",
                "darat|191-206 68|0*17|1*17",
            ),
        ),
        // vision: 247 gambar
        HeroMoves(
            heroId = 5, frameWidth = 51, frameHeight = 64, columns = 40, cells = 247, footX = 28, footY = 63, hoverX = 1, hoverY = 39,
            script = listOf(
                "diam|89-112|0*24|2*24",
                "mulai|30-44|0 0 1 0 1 0 1 0 1 0 1 1 0 1 1|1*15|masuk=1",
                "jalan|0-29|0 1*3 0 1*3 0 1*4 0 1*3 0 1*4 0 1*3 0 1*3|1*30",
                "henti|45-89|1 1 0 1 1 0 1 1 0 1 0 1 0 0 1 0 1 0*28|1*36 2 1*7 2",
                "henti2|113-149 89|0 0 1 0*3 1 0*31|1*37 2|masuk=1",
                "layang|150 225-235 226 150*11 236-245 236 246|0*36|1*36",
                "turun|150-199 87 89|0*52|3 2 1*49 3|saat=12",
                "naik|200-224 152 151 150|0*28|1*26 3 4|saat=13",
            ),
        ),
        // hawkeye: 140 gambar
        HeroMoves(
            heroId = 6, frameWidth = 35, frameHeight = 44, columns = 58, cells = 140, footX = 17, footY = 44,
            script = listOf(
                "diam|80*2 85-92 92-97|0*16|3*16",
                "mulai|28-48|0 1 0 1 0 1 0 1 0 1 0 1 0 1 1 0 1 1 0 1 1|1*21",
                "jalan|0-27|1 1 0 1*4 0 1*3 0 1*4 0 1*4 0 1*3 0 1 1|1*28",
                "henti|49-84 81 80 85 80|1 0 1*3 0 1 1 0 1 0 1 1 0 1 0 1 0 1 0 1 0 1 0 0 1 0*3 1 0*10|1*37 2 2 3|masuk=1",
                "henti2|98-108 80-84 81 80 85 80|0*4 -1 0*15|1*17 2 2 3",
                "ancang|109-114|0*6|1*6",
                "udara|114-125 125*2|0*14|1*14",
                "tapak|126-139 80|0*15|1*3 2 1*11",
            ),
        ),
        // scarlet_witch: 161 gambar
        HeroMoves(
            heroId = 7, frameWidth = 52, frameHeight = 58, columns = 39, cells = 161, footX = 27, footY = 58,
            script = listOf(
                "diam|83-106|0*24|2*24",
                "mulai|28-44|0 0 1 0 1 0 1 1 0 1 0 1 1 0 1*3|1*17",
                "jalan|0-27|1*3 0 1*4 0 1*4 0 1*4 0 1*4 0 1*4|1*28",
                "henti|45-83|1 1 0 1 1 0 1 1 0 1 1 0 1 0 1 0 1 0 1 0 0 1 0*3 1 0*13|1*39|masuk=1",
                "henti2|107-123 104 124 105 125 106 126 83|0*8 1 0*15|1*24|masuk=1",
                "ancang|127-132|0*6|1*6",
                "udara|132-145|0*14|1*14",
                "tapak|146-160 83|0*16|1*16",
            ),
        ),
        // captain_america: 128 gambar
        HeroMoves(
            heroId = 8, frameWidth = 42, frameHeight = 49, columns = 48, cells = 128, footX = 21, footY = 49,
            script = listOf(
                "diam|72 79 78 80-85 85*2 86*2 87 72*2|0*16|3*16",
                "mulai|28-45|1 0 0 1 0 1 0 1 1 0 1 1 0 1 1 0 1 1|1*18",
                "jalan|0-27|1*3 0 1*4 0 1*5 0 1*4 0 1*5 0 1 1|1*28",
                "henti|46-77 72 78 79 72|1 1 0 1 1 0 1 1 0 1 1 0 1 0 1 0 1 0 1 0 0 1 0*3 1 0*10|1*33 3 1 2|masuk=1",
                "henti2|88-97 72-77 72 78 79 72|0*20|1*10 2 1*6 3 1 2",
                "ancang|98-103|0*6|1*6",
                "udara|103-114 114*2|0*14|1*14",
                "tapak|115-127 72|0*14|1*10 2 1 1 2",
            ),
        ),
        // thor: 194 gambar
        HeroMoves(
            heroId = 9, frameWidth = 55, frameHeight = 51, columns = 37, cells = 194, footX = 27, footY = 51,
            script = listOf(
                "diam|98-121|0*24|2*24",
                "mulai|30-46|1 0 0 1 0 1 0 1 0 1 0 1 1 0 1 1 0|1*17",
                "jalan|0-29|1 1 0 1*3 0 1*3 0 1 1 0 1*3 0 1*3 0 1*3 0 1 1 0 1|1*30",
                "henti|47-98|1 0 1 1 0 1 1 0 1 0 1 0 1 0 1 0 1 0 0 1 0 0 1 0*29|1*52|masuk=1",
                "henti2|122-159 98|1 0*4 1 0*33|1*39",
                "ancang|160-165|0*6|1*6",
                "udara|165-178|0*14|1*14",
                "tapak|179-193 98|0*16|1*16",
            ),
        ),
        // hulk: 184 gambar
        HeroMoves(
            heroId = 10, frameWidth = 60, frameHeight = 60, columns = 34, cells = 184, footX = 31, footY = 60,
            script = listOf(
                "diam|105 114 116 119-131|0*16|3*16",
                "mulai|36-59|0 0 1 0 1 0 1 0 1 0 1 0 1 1 0 1 1 0 1 1 0 1*3|1*24",
                "jalan|0-35|1*3 0 1*4 0 1*3 0 1 1 0 1*4 0 1*4 0 1*3 0 1 1 0 1*3|1*36",
                "henti|60-117 114 118 105|1 1 0 1*3 0 1 1 0 1 1 0 1 1 0 1 1 0 1 0 1 0 1 0 1 0 1 0 1 0 1 0 1 0 0 1 0 0 1 0*21|1*60 " +
                    "2|masuk=1",
                "henti2|132-146 105-117 114 118 105|0*31|1*30 2",
                "ancang|147-154|0*8|1*8",
                "udara|154-166 166|0*14|1*14",
                "tapak|167-183 105|0*18|1*4 2 1*13",
            ),
        ),
        // iron_man: 136 gambar
        HeroMoves(
            heroId = 11, frameWidth = 40, frameHeight = 46, columns = 51, cells = 136, footX = 19, footY = 46,
            script = listOf(
                "diam|59 65 66*2 67 68*2 69 70*3 71*2 72 59*2|0*16|3*16",
                "mulai|28-40|1 0 0 1 0 1 1 0 1 1 0 1 1|1*13",
                "jalan|0-27|1 0 1*4 0 1*4 0 1 1 0 1*4 0 1*4 0 1*3|1*28",
                "henti|41-64 59 65 66 65 59|0 1*3 0 1 0 1 1 0 1 0 0 1 0 0 1 0*12|1*26 2 1 2|masuk=1",
                "henti2|73-83 59-64 59 65 66 65 59|0 1 0 1 0*3 1 0*14|1*19 2 1 2",
                "ancang|84-89|0*6|1*6",
                "udara|89-101 101|0*14|1*14",
                "tapak|102-115 59|0*15|1*14 2",
                "bangun|116-135 65 59|0*22|2 4 1*20",
            ),
        ),
        // black_widow: 121 gambar
        HeroMoves(
            heroId = 12, frameWidth = 50, frameHeight = 48, columns = 40, cells = 121, footX = 25, footY = 48,
            script = listOf(
                "diam|54 66-76 76-79|0*16|3*16",
                "mulai|28-37|1 0 0 1 0 1 1 0 1 0|1*10",
                "jalan|0-27|1 1 0 1*4 0 1*3 0 1*3 0 1*3 0 1*3 0 1*3 0|1*28",
                "henti|38-65 54|1 0 1 1 0 1 0 1 1 0 0 1 0 0 1 0*14|1*29|masuk=1",
                "henti2|80-89 53-65 54|1 1 0 1 0 1 0 0 1 0*15|1*24",
                "ancang|90-95|0*6|1*6",
                "udara|95-107 107|0*14|1*14",
                "tapak|108-120 54|0*14|1*11 2 1 2",
            ),
        ),
        // black_panther: 141 gambar
        HeroMoves(
            heroId = 13, frameWidth = 42, frameHeight = 43, columns = 48, cells = 141, footX = 19, footY = 43,
            script = listOf(
                "diam|76 86 83 87-92 92-97 76|0*16|3*16",
                "mulai|28-47|0 0 1 0 1 0 1 1 0 1 0 1*3 0 1*3 0 1|1*20|masuk=1",
                "jalan|0-27|1*6 0 1*10 0 1*7 0 1 1|1*28",
                "henti|48-81 76 82 83 82 84 85 76|1*4 0 1*3 0 1 1 0 1 1 0 1 0 1 1 0 0 1 0 1 0*3 1 0*13|1*41|masuk=1",
                "henti2|98-108 76-81 76 82 83 82 84 85 76|0*10 -1 0*13|1*24",
                "ancang|109-114|0*6|1*6",
                "udara|114-125 125*2|0*14|1*14",
                "tapak|126-140 76|0*16|1*16",
            ),
        ),
        // shang_chi: 144 gambar
        HeroMoves(
            heroId = 14, frameWidth = 58, frameHeight = 63, columns = 35, cells = 144, footX = 29, footY = 63,
            script = listOf(
                "diam|66-89|0*24|2*24",
                "mulai|26-37|0 0 1 0 1 0 1 1 0 1 1 0|1*12|masuk=1",
                "jalan|0-25|0 1*3 0 1*4 0 1*6 0 1*4 0 1*3 0|1*26",
                "henti|38-66|1 1 0 1 1 0 1 0 1 0 1 0 1 0*3 1 0*12|1*29",
                "henti2|90-107 64 108 109 66|0 1 0*3 1 0*16|1*22|masuk=1",
                "ancang|110-115|0*6|1*6",
                "udara|115-128|0*14|1*14",
                "tapak|129-143 66|0*16|1*16",
            ),
        ),
    ).associateBy { it.heroId }

    fun of(heroId: Int): HeroMoves = all.getValue(heroId)
}
