package id.hpdealfinder.pixelworlds.data.export

/**
 * Kotlin representation of the data model documented by Jeff FX forge (MIT).
 * JavaScript is used only offline to render PNG/JSON; it never enters the APK.
 */
data class JeffFxPreset(
    val id: String,
    val globals: Globals,
    val layers: List<Layer>
) {
    data class Globals(
        val seed: Long,
        val fps: Int,
        val loop: Boolean,
        val canvasWidth: Int,
        val canvasHeight: Int,
        val pivotX: Int,
        val pivotY: Int
    )

    data class Layer(
        val module: String,
        val enabled: Boolean = true,
        val startFrame: Int,
        val endFrame: Int,
        val palette: List<Int>,
        val params: Map<String, Float>
    )
}
