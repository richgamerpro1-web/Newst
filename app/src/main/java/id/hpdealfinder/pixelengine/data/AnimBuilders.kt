package id.hpdealfinder.pixelengine.data

import androidx.compose.ui.geometry.Offset
import id.hpdealfinder.pixelengine.engine.AnimType
import id.hpdealfinder.pixelengine.engine.SpriteAnimation
import id.hpdealfinder.pixelengine.engine.SpriteFrame
import id.hpdealfinder.pixelengine.engine.TravelMode

/**
 * Konstanta layout atlas PNG hasil ekstraksi sprite komposit:
 * 12 kolom x 5 baris, cell 80x80 (960x400).
 */
object AtlasLayout {
    const val CELL = 80

    const val ROW_IDLE = 0
    const val ROW_MOVEMENT = 1
    const val ROW_ATTACK = 2
    const val ROW_SPECIAL = 3
    const val ROW_ULTIMATE = 4

    const val FRAMES_IDLE = 4
    const val FRAMES_MOVEMENT = 6
    const val FRAMES_ATTACK = 6
    const val FRAMES_SPECIAL = 8
    const val FRAMES_ULTIMATE = 12

    // Frame kunci yang sama di ke-13 atlas (diukur dari perubahan piksel antar frame).
    /** Ancang-ancang terakhir sebelum pukulan. */
    const val ATTACK_WINDUP = 1
    /** Pukulan pertama kali terlihat. */
    const val ATTACK_IMPACT = 2
    /** Energi penuh, tepat sebelum dilepas. */
    const val ULTIMATE_CHARGED = 4
    /** Kilatan putih saat energi dilepas. */
    const val ULTIMATE_FLASH = 5
    /** Gelombang efek paling lebar, sebelum kembali normal. */
    const val ULTIMATE_FOLLOW_THROUGH = 8
}

/**
 * Pivot bottom-center untuk karakter berpijak di tanah.
 * Pipeline menyelaraskan kaki karakter di y = CELL - 8 = 72 / 80 = 0.90f agar ada ruang FX tanah.
 */
val PIVOT_GROUND = Offset(0.5f, 0.90f)

/** Pivot center untuk karakter melayang (selaras dengan bagian tengah cell 80x80). */
val PIVOT_FLOAT = Offset(0.5f, 0.5f)

fun rowFrames(
    row: Int,
    count: Int,
    holds: Map<Int, Int> = emptyMap(),
): List<SpriteFrame> = (0 until count).map { i ->
    SpriteFrame(col = i, row = row, holdTicks = holds[i] ?: 1)
}

fun idleAnim(
    atlasKey: String,
    pivot: Offset,
    tickMs: Int = 150,
) = SpriteAnimation(
    type = AnimType.IDLE,
    atlasKey = atlasKey,
    frameWidth = AtlasLayout.CELL,
    frameHeight = AtlasLayout.CELL,
    frames = rowFrames(AtlasLayout.ROW_IDLE, AtlasLayout.FRAMES_IDLE),
    tickMs = tickMs,
    loop = true,
    pivot = pivot,
    nextOnFinish = null,
    travelMode = TravelMode.NONE,
)

fun movementAnim(
    atlasKey: String,
    pivot: Offset,
    travelMode: TravelMode,
    travelPx: Int,
    tickMs: Int = 90,
) = SpriteAnimation(
    type = AnimType.MOVEMENT,
    atlasKey = atlasKey,
    frameWidth = AtlasLayout.CELL,
    frameHeight = AtlasLayout.CELL,
    frames = rowFrames(AtlasLayout.ROW_MOVEMENT, AtlasLayout.FRAMES_MOVEMENT),
    tickMs = tickMs,
    loop = false,
    pivot = pivot,
    nextOnFinish = AnimType.IDLE,
    travelMode = travelMode,
    travelPx = travelPx,
)

/** Tempo pixel art diatur lewat lama tahan frame: ancang-ancang, lalu hit-stop di frame pukulan. */
fun attackAnim(
    atlasKey: String,
    pivot: Offset,
    tickMs: Int = 70,
    windupHold: Int = 2,
    impactHold: Int = 2,
) = SpriteAnimation(
    type = AnimType.ATTACK,
    atlasKey = atlasKey,
    frameWidth = AtlasLayout.CELL,
    frameHeight = AtlasLayout.CELL,
    frames = rowFrames(
        AtlasLayout.ROW_ATTACK,
        AtlasLayout.FRAMES_ATTACK,
        holds = mapOf(AtlasLayout.ATTACK_WINDUP to windupHold, AtlasLayout.ATTACK_IMPACT to impactHold),
    ),
    tickMs = tickMs,
    loop = false,
    pivot = pivot,
    nextOnFinish = AnimType.IDLE,
)

fun specialAnim(
    atlasKey: String,
    pivot: Offset,
    travelMode: TravelMode = TravelMode.NONE,
    travelPx: Int = 0,
    tickMs: Int = 80,
) = SpriteAnimation(
    type = AnimType.SPECIAL,
    atlasKey = atlasKey,
    frameWidth = AtlasLayout.CELL,
    frameHeight = AtlasLayout.CELL,
    frames = rowFrames(
        AtlasLayout.ROW_SPECIAL,
        AtlasLayout.FRAMES_SPECIAL,
        holds = mapOf(4 to 2),
    ),
    tickMs = tickMs,
    loop = false,
    pivot = pivot,
    nextOnFinish = AnimType.IDLE,
    travelMode = travelMode,
    travelPx = travelPx,
)

fun ultimateAnim(
    atlasKey: String,
    pivot: Offset,
    tickMs: Int = 85,
    chargeHold: Int = 3,
) = SpriteAnimation(
    type = AnimType.ULTIMATE,
    atlasKey = atlasKey,
    frameWidth = AtlasLayout.CELL,
    frameHeight = AtlasLayout.CELL,
    frames = rowFrames(
        AtlasLayout.ROW_ULTIMATE,
        AtlasLayout.FRAMES_ULTIMATE,
        holds = mapOf(
            AtlasLayout.ULTIMATE_CHARGED to chargeHold,
            AtlasLayout.ULTIMATE_FLASH to 2,
            AtlasLayout.ULTIMATE_FOLLOW_THROUGH to 2,
        ),
    ),
    tickMs = tickMs,
    loop = false,
    pivot = pivot,
    nextOnFinish = AnimType.IDLE,
)
