package id.newst.ui.swipe

import id.newst.core.NewstCore
import id.newst.data.local.PromoItem
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.tanh

/** Keputusan saat jari dilepas. */
enum class SwipeDecision { SAVE, SKIP, RETURN }

/** Filter dek swipe. */
enum class DeckFilter(val label: String) {
    ALL("Semua"),
    FOOD("🍔 Makanan & Minuman"),
    FREEBIES("🎁 Gratisan"),
    EVENT("🎉 Event")
}

/** Matematika murni dek swipe 3D (dites di JVM). */
object SwipeDeckMath {
    /** Bagian lebar kartu yang harus dilewati agar dianggap swipe. */
    const val DISTANCE_THRESHOLD = 0.32f

    /** Kecepatan lempar (px/detik per lebar kartu) yang langsung dianggap swipe. */
    const val VELOCITY_THRESHOLD = 1.6f
    const val MAX_ROTATION_Y = 22f
    const val MAX_ROTATION_Z = 9f
    const val VISIBLE_STACK = 3

    /** Jarak tiap kartu belakang menyembul di bawah kartu atas. */
    const val STACK_STEP_DP = 26f

    /** Bila daftar ini berubah, ubah juga `FOOD_WORDS` di rust/newst-core/src/promos.rs (dijaga RustParityTest). */
    internal val FOOD_WORDS = listOf(
        "makan", "makanan", "minum", "minuman", "kopi", "coffee", "kafe", "cafe", "resto", "restoran", "food",
        "burger", "pizza", "ayam", "chicken", "boba", "teh", "tea", "es krim", "ice cream", "donat", "donut",
        "roti", "bakery", "mie", "ramen", "sushi", "nasi", "bakso", "sate", "martabak", "snack", "jajan",
        "dessert", "cake", "kue", "matcha", "latte", "mcd", "kfc", "starbucks", "janji jiwa", "kopi kenangan",
        "mixue", "chatime", "hokben", "solaria", "pempek", "seblak", "dimsum", "steak", "breakfast", "lunch", "dinner",
        "kuliner", "buffet", "all you can eat", "bubble tea", "seafood", "soto", "geprek", "richeese", "burger king",
        "pizza hut", "domino", "fore coffee", "tomoro", "tealive", "kopi susu", "gofood", "grabfood", "shopeefood"
    )

    fun isFoodPromo(item: PromoItem): Boolean {
        val text = listOf(item.namaEvent, item.freeItem, item.ringkasan, item.tags.joinToString(" "))
            .joinToString(" ").lowercase(Locale.ROOT)
        return NewstCore.viaRust(
            native = { NewstCore.nativeIsFoodText(text) },
            kotlin = { kotlinIsFoodText(text) }
        )
    }

    /** Satu pola gabungan: dipakai untuk seluruh feed tiap kali daftar disusun ulang bila Rust tidak ada. */
    private val FOOD_REGEX by lazy {
        Regex("(?<!\\p{L})(?:${FOOD_WORDS.joinToString("|") { Regex.escape(it) }})(?!\\p{L})")
    }

    /** Implementasi Kotlin (cadangan & acuan uji kesetaraan untuk versi Rust). [lower] sudah huruf kecil. */
    internal fun kotlinIsFoodText(lower: String): Boolean = FOOD_REGEX.containsMatchIn(lower)

    /** Isi tab Makan: makanan/minuman yang benar-benar ada promonya, bukan sekadar obrolan soal makan. */
    fun isFoodDeal(item: PromoItem): Boolean = item.cachedSection !in setOf("AI", "SOSIAL") && isFoodPromo(item)

    fun filter(items: List<PromoItem>, filter: DeckFilter): List<PromoItem> = when (filter) {
        DeckFilter.ALL -> items
        DeckFilter.FOOD -> items.filter { isFoodPromo(it) }
        DeckFilter.FREEBIES -> items.filter {
            it.kategori.code in setOf("FREEBIES", "GIVEAWAY") || it.cachedSection == "GRATISAN"
        }
        DeckFilter.EVENT -> items.filter { it.kategori.code == "EVENT" }
    }

    /** Emoji tema untuk kartu tanpa gambar dan semburan partikel. */
    fun themeEmoji(item: PromoItem): String {
        val text = (item.namaEvent + " " + item.freeItem).lowercase(Locale.ROOT)
        return when {
            listOf("kopi", "coffee", "latte", "matcha").any { it in text } -> "☕"
            listOf("burger").any { it in text } -> "🍔"
            listOf("pizza").any { it in text } -> "🍕"
            listOf("boba", "teh", "tea", "chatime", "mixue").any { it in text } -> "🧋"
            listOf("es krim", "ice cream").any { it in text } -> "🍦"
            listOf("donat", "donut", "kue", "cake", "roti").any { it in text } -> "🍩"
            listOf("ayam", "chicken", "kfc").any { it in text } -> "🍗"
            listOf("mie", "ramen").any { it in text } -> "🍜"
            isFoodPromo(item) -> "🍽️"
            item.kategori.code == "EVENT" -> "🎉"
            item.kategori.code == "AI" -> "✨"
            else -> "🎁"
        }
    }

    /** -1..1: seberapa jauh kartu digeser relatif terhadap ambang swipe. */
    fun progress(offsetX: Float, width: Float): Float =
        if (width <= 0f) 0f else (offsetX / (width * DISTANCE_THRESHOLD)).coerceIn(-1f, 1f)

    /** Seperti [progress], tetapi melandai mendekati -1 dan 1, jadi kemiringan kartu tidak pernah mentok mendadak. */
    fun tilt(offsetX: Float, width: Float): Float =
        if (width <= 0f) 0f else tanh(offsetX / (width * DISTANCE_THRESHOLD))

    /** Putaran 3D sumbu Y (miring ke arah geser) dan Z (berayun seperti kartu dipegang). */
    fun rotationY(offsetX: Float, width: Float): Float = -tilt(offsetX, width) * MAX_ROTATION_Y

    /** [grip] dari [gripAt]: kartu yang dipegang di bawah berayun ke arah sebaliknya, seperti kartu sungguhan. */
    fun rotationZ(offsetX: Float, width: Float, grip: Float = 1f): Float = tilt(offsetX, width) * MAX_ROTATION_Z * grip

    /** Satuan `cameraDistance` di Android dalam px. */
    private const val CAMERA_PX = 72f

    /**
     * Tengah tepi kartu terhadap tengah kartunya, sesudah kartu dimiringkan [rotationY] dan [rotationZ] derajat dan dilihat dengan
     * perspektif [cameraDistance] (nilai graphicsLayer). [half] = setengah lebar kartu; negatif = tepi kiri.
     */
    fun tiltedEdge(half: Float, rotationY: Float, rotationZ: Float, cameraDistance: Float): Pair<Float, Float> {
        return tiltedPoint(half, 0f, rotationY, rotationZ, cameraDistance)
    }

    /** Letak titik ([px], [py]) kartu (terhadap tengahnya, saat tegak) di layar sesudah kartunya miring. */
    fun tiltedPoint(px: Float, py: Float, rotationY: Float, rotationZ: Float, cameraDistance: Float): Pair<Float, Float> {
        val y = rotationY * (Math.PI / 180).toFloat()
        val z = rotationZ * (Math.PI / 180).toFloat()
        val camera = cameraDistance * CAMERA_PX
        val x1 = px * cos(z) - py * sin(z)
        val y1 = px * sin(z) + py * cos(z)
        val near = camera / (camera + x1 * sin(y))
        return x1 * cos(y) * near to y1 * near
    }

    /** 1 = dipegang di atas atau tengah, turun halus sampai -0,7 di tepi bawah. [y] 0..1 dari atas kartu. */
    fun gripAt(y: Float): Float = 1f - 1.7f * smooth((y - 0.55f) / 0.35f)

    private fun smooth(t: Float): Float = t.coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }

    // ---- Kartu keluar: meneruskan kecepatan jari, lalu makin cepat sampai hilang di tepi layar.
    const val EXIT_MS = 340
    private const val EXIT_MIN_MS = 150

    /** Lama kartu keluar sejauh [distance] px bila dilepas pada [velocity] px/detik (searah = positif). */
    fun exitMs(distance: Float, velocity: Float): Int {
        val speed = velocity * (if (distance < 0f) -1f else 1f)
        if (speed <= 0f) return EXIT_MS
        return (2f * abs(distance) / speed * 1000f).coerceIn(EXIT_MIN_MS.toFloat(), EXIT_MS.toFloat()).toInt()
    }

    /** Kecepatan awal sebagai kelipatan kecepatan rata-rata geraknya; dibatasi supaya kurvanya tidak pernah berbalik jauh. */
    fun startSlope(distance: Float, velocity: Float, ms: Int): Float =
        if (distance == 0f) 0f else (velocity * ms / 1000f / distance).coerceIn(-0.6f, 3f)

    /** Kurva 0..1 dengan kecepatan awal [start] dan kecepatan akhir [end] (kelipatan kecepatan rata-rata). */
    fun carry(u: Float, start: Float, end: Float): Float {
        val t = u.coerceIn(0f, 1f)
        val t2 = t * t
        val t3 = t2 * t
        return (t3 - 2f * t2 + t) * start + (3f * t2 - 2f * t3) + (t3 - t2) * end
    }

    fun decide(offsetX: Float, velocityX: Float, width: Float): SwipeDecision {
        if (width <= 0f) return SwipeDecision.RETURN
        val far = abs(offsetX) >= width * DISTANCE_THRESHOLD
        val flung = abs(velocityX) >= width * VELOCITY_THRESHOLD && sign(velocityX) == sign(offsetX).let { if (it == 0f) sign(velocityX) else it }
        return when {
            !far && !flung -> SwipeDecision.RETURN
            (if (far) offsetX else velocityX) > 0f -> SwipeDecision.SAVE
            else -> SwipeDecision.SKIP
        }
    }

    /** Kartu di belakang (depth 1, 2) membesar & naik saat kartu atas digeser: efek tumpukan 3D. */
    fun stackScale(depth: Int, dragProgress: Float): Float {
        return stackScaleAt(depth - rise(dragProgress))
    }

    /** Ukuran kartu pada kedalaman pecahan: 0 = kartu atas, 1 = tepat di belakangnya. */
    fun stackScaleAt(depth: Float): Float = 1f - 0.07f * depth

    fun stackOffsetDp(depth: Int, dragProgress: Float): Float {
        return STACK_STEP_DP * depth - STACK_STEP_DP * rise(dragProgress)
    }

    /** Kemiringan sumbu X kartu belakang: seperti tumpukan yang condong ke belakang. */
    fun stackTiltX(depth: Int, dragProgress: Float): Float = 6f * (depth - rise(dragProgress))

    /** Gelapnya kartu belakang; terang penuh tepat saat ia menjadi kartu atas. */
    fun stackDim(depth: Int, dragProgress: Float): Float = 0.35f * (depth - rise(dragProgress))

    /** Kartu paling belakang muncul perlahan, bukan tiba-tiba. */
    fun stackAlpha(depth: Int, dragProgress: Float): Float = if (depth < VISIBLE_STACK) 1f else rise(dragProgress)

    /** Naiknya tumpukan, 0..1: melambat halus saat kartu berikutnya sampai di tempatnya. */
    fun rise(dragProgress: Float): Float = abs(dragProgress).coerceIn(0f, 1f).let { it * (2f - it) }

    /**
     * Posisi partikel semburan ke-[index] dari [count] pada waktu [t] (0..1), relatif terhadap pusat.
     * Mengembalikan (dx, dy, skala, alpha). Deterministik.
     */
    fun burstParticle(index: Int, count: Int, t: Float, radius: Float): FloatArray {
        val tt = t.coerceIn(0f, 1f)
        val angle = (index.toFloat() / count) * 2f * Math.PI.toFloat() + index * 0.37f
        val ease = 1f - (1f - tt) * (1f - tt) * (1f - tt)
        val r = radius * (0.55f + 0.45f * ((index * 7) % 5) / 4f) * ease
        val gravity = radius * 0.35f * tt * tt
        val scale = (0.6f + 0.6f * sin(tt * Math.PI.toFloat())).coerceAtLeast(0f)
        val alpha = if (tt < 0.7f) 1f else ((1f - tt) / 0.3f).coerceIn(0f, 1f)
        return floatArrayOf(cos(angle) * r, sin(angle) * r + gravity, scale, alpha)
    }
}
