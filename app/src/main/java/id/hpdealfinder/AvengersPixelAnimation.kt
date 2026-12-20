// AvengersPixelAnimation.kt
package id.hpdealfinder

import android.content.Context
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import id.hpdealfinder.pixelengine.data.CharacterCatalog
import id.hpdealfinder.pixelengine.engine.*
import id.hpdealfinder.pixelworlds.core.model.EffectDefinition
import id.hpdealfinder.pixelworlds.core.model.EffectKnobs
import id.hpdealfinder.pixelworlds.core.model.Pivot
import id.hpdealfinder.pixelworlds.core.model.VfxLayer
import id.hpdealfinder.pixelworlds.core.vfx.ParticlePool
import id.hpdealfinder.pixelworlds.core.vfx.ParticleSystem
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import kotlin.random.Random

/*
 * AVENGERS PIXEL ANIMATION — pusat implementasi 13 karakter x 5 kategori = 65 animasi.
 *
 * Sumber data animasi: CharacterCatalog + AnimBuilders (frame asli atlas char_01..char_13,
 * 12 kolom x 5 baris, cell 80x80 — IDLE/MOVEMENT/ATTACK/SPECIAL/ULTIMATE). Tidak ada frame
 * sintetis, tidak ada aset diubah. File ini menambahkan LAPISAN PERILAKU di atas engine:
 * profil gerak unik per karakter, penjadwal aksi, pemilihan karakter, dan composable stage.
 */

/** Identitas kategori animasi per karakter (5 x 13 = 65, tervalidasi oleh CharacterDef.init). */
data class AvengersCategoryRef(
    val characterId: Int,
    val type: AnimType,
) {
    override fun toString() = "char_%02d/%s".format(characterId, type.name)
}

/** Semua 65 kategori, urut karakter lalu tipe. */
val AllAvengersCategories: List<AvengersCategoryRef> by lazy {
    CharacterCatalog.characters.flatMap { def ->
        AnimType.entries.map { AvengersCategoryRef(def.id, it) }
    }
}

/**
 * Profil gerak khusus per karakter. Bobot menentukan kecenderungan pemilihan aksi,
 * rentang cooldown menentukan ritme — sehingga tidak ada dua karakter bergerak sama.
 */
data class AvengersMotionProfile(
    val characterId: Int,
    val label: String,
    val signature: String,
    val movementWeight: Int,
    val attackWeight: Int,
    val specialWeight: Int,
    val cooldownMinMs: Float,
    val cooldownMaxMs: Float,
) {
    init {
        require(movementWeight >= 0 && attackWeight >= 0 && specialWeight >= 0) {
            "bobot aksi tidak boleh negatif"
        }
        require(cooldownMinMs > 0f && cooldownMaxMs >= cooldownMinMs) {
            "rentang cooldown tidak valid"
        }
    }

    fun pickAction(seed: Int): AnimType {
        val total = movementWeight + attackWeight + specialWeight
        require(total > 0) { "profil $label tanpa aksi" }
        var roll = (seed xor 0x5BF03635) % total
        if (roll < 0) roll += total
        return when {
            roll < movementWeight -> AnimType.MOVEMENT
            roll < movementWeight + attackWeight -> AnimType.ATTACK
            else -> AnimType.SPECIAL
        }
    }
}

/**
 * 13 profil gerak sesuai spesifikasi karakter (hover/dive/portal/aim/smash/dst.).
 * Travel frame-level tetap ditangani TravelMode di CharacterCatalog; profil ini
 * mengatur KAPAN dan APE aksi dimainkan supaya tiap hero punya gaya sendiri.
 */
object AvengersMotionCatalog {
    val profiles: List<AvengersMotionProfile> = listOf(
        // 1 War Machine (slot Iron Man berat): hover stabil, repulsor, energi besar
        AvengersMotionProfile(1, "War Machine", "hover/repulsor heavy", 2, 3, 1, 1800f, 3400f),
        // 2 Falcon: kepakan sayap, menyelam, serangan angin — lincah, sering bergerak
        AvengersMotionProfile(2, "Falcon", "wing flap/dive/gust", 3, 2, 2, 1200f, 2600f),
        // 3 Doctor Strange: melayang tenang, sihir tangan, portal — jarang, mistis
        AvengersMotionProfile(3, "Doctor Strange", "float/spell/portal", 1, 1, 3, 2200f, 4200f),
        // 4 Spider-Man: lincah, lompat, jaring — paling sering bergerak
        AvengersMotionProfile(4, "Spider-Man", "agile/jump/web swing", 4, 2, 2, 900f, 1900f),
        // 5 Vision: melayang, Mind Stone beam — tenang, sinar presisi
        AvengersMotionProfile(5, "Vision", "phase flight/mind beam", 2, 1, 3, 2000f, 3800f),
        // 6 Hawkeye: membidik, panah, serangan beruntun — rutme cepat beruntun
        AvengersMotionProfile(6, "Hawkeye", "aim/draw/release volley", 2, 4, 2, 1000f, 2200f),
        // 7 Scarlet Witch: melayang, telekinesis, Chaos Magic
        AvengersMotionProfile(7, "Scarlet Witch", "levitate/chaos magic", 2, 1, 4, 1700f, 3300f),
        // 8 Captain America: bertahan, lempar perisai, kombinasi
        AvengersMotionProfile(8, "Captain America", "guard/shield throw combo", 3, 3, 2, 1300f, 2800f),
        // 9 Thor: palu, petir, hantaman tanah — lambat, dahsyat
        AvengersMotionProfile(9, "Thor", "hammer arc/lightning slam", 2, 3, 3, 2000f, 4000f),
        // 10 Hulk: napas, memukul, lompat hantam — paling lambat, paling dahsyat
        AvengersMotionProfile(10, "Hulk", "breathe/smash/leap slam", 2, 4, 2, 2400f, 4600f),
        // 11 Iron Man kedua: hover, repulsor, terbang cepat, energi armor
        AvengersMotionProfile(11, "Iron Man", "hover/repulsor/fast fly", 3, 3, 2, 1100f, 2400f),
        // 12 Black Widow: bertarung, baton, pukulan-tendangan, Widow's Bite
        AvengersMotionProfile(12, "Black Widow", "combat/baton/bite", 3, 4, 2, 1000f, 2100f),
        // 13 Black Panther: merunduk, cakar, menerkam, energi kinetik
        AvengersMotionProfile(13, "Black Panther", "crouch/pounce/kinetic", 4, 3, 2, 950f, 2000f),
    )

    fun byCharacter(characterId: Int): AvengersMotionProfile =
        profiles.first { it.characterId == characterId }
}

/** Kontrol ansamble 13 karakter: jadwal aksi per karakter + resolusi kategori. */
class AvengersEnsembleState(
    val states: List<CharacterAnimState>,
    private val profiles: List<AvengersMotionProfile> = AvengersMotionCatalog.profiles,
) {
    private val nextActionAtMs = FloatArray(states.size) { 600f + it * 260f }
    private val actionCounters = IntArray(states.size) { it }
    private var elapsedMs = 0f
    private var nextUltAtMs = 1600f
    private val ultimateIndex = Random.nextInt(states.size)

    val allCategories: List<AvengersCategoryRef> get() = AllAvengersCategories

    /** Memaksa satu kategori animasi pada karakter tertentu. */
    fun play(characterId: Int, type: AnimType, force: Boolean = true) {
        states.getOrNull(characterId - 1)?.play(type, force = force)
    }

    fun characterState(characterId: Int): CharacterAnimState? =
        states.getOrNull(characterId - 1)

    /** Dipanggil dari SceneClock.onTick; memajukan perilaku semua karakter. */
    fun tick(dtMs: Float, onVfx: (characterId: Int, type: AnimType) -> Unit = { _, _ -> }) {
        elapsedMs += dtMs
        if (elapsedMs >= nextUltAtMs) {
            states.getOrNull(ultimateIndex)?.let {
                it.play(AnimType.ULTIMATE, force = true)
                onVfx(it.def.id, AnimType.ULTIMATE)
            }
            nextUltAtMs = elapsedMs + 7800f
        }
        for (i in states.indices) {
            val state = states[i]
            val profile = profiles[i]
            if (state.current.type == AnimType.ULTIMATE) continue
            if (elapsedMs < nextActionAtMs[i]) continue
            if (state.current.type == AnimType.IDLE) {
                val step = ++actionCounters[i]
                val pick = profile.pickAction(seed = i * 41 + 7 + step * 13)
                state.play(pick, force = true)
                onVfx(state.def.id, pick)
            }
            val roll = uHash(i * 19 + 3, actionCounters[i])
            val span = profile.cooldownMaxMs - profile.cooldownMinMs
            nextActionAtMs[i] = elapsedMs + profile.cooldownMinMs + (roll % 1000) / 1000f * span
        }
    }

    private fun uHash(a: Int, b: Int): Int {
        var h = a * 0x27D4EB2D xor (b + 0x9E3779B9.toInt())
        h = h xor (h ushr 15); h *= 0x2C1B3C6D
        h = h xor (h ushr 12); h *= 0x297A2D39
        h = h xor (h ushr 15)
        return h and 0x7FFFFFFF
    }
}

/**
 * Composable utama: memuat atlas asli, menjalankan SceneClock, dan merender
 * 13 karakter (65 kategori) + partikel VFX. Semua frame dari atlas asli,
 * nearest-neighbor via SpriteScene (FilterQuality.None, skala integer).
 */
@Composable
fun AvengersPixelAnimationStage(
    modifier: Modifier = Modifier,
    running: Boolean = true,
    targetFps: Int = 24,
    onEnsembleReady: (AvengersEnsembleState?) -> Unit = {},
) {
    val context = LocalContext.current
    val characters = remember { CharacterCatalog.characters }
    val states = remember(characters) { characters.map { CharacterAnimState(it) } }
    val ensemble = remember(states) { AvengersEnsembleState(states) }
    val particleSystem = remember { ParticleSystem(ParticlePool(128)) }
    var particleTick by remember { mutableIntStateOf(0) }
    var heroSpawnCounter by remember { mutableIntStateOf(0) }
    var trailAccMs by remember { mutableFloatStateOf(0f) }

    var bundle by remember { mutableStateOf<AtlasBundle?>(null) }
    var problems by remember { mutableStateOf<List<String>>(emptyList()) }
    LaunchedEffect(Unit) {
        val loaded = AtlasLoader.loadAll(context, CharacterCatalog.atlasKeys)
        bundle = loaded
        problems = AtlasLoader.validate(loaded.atlases, characters) +
            loaded.missing.map { "Atlas hilang: assets/atlas/$it.png" }
    }

    LaunchedEffect(ensemble) { onEnsembleReady(ensemble) }
    LaunchedEffect(running) { if (!running) particleSystem.clear() }

    SceneClock(
        states = states,
        running = running && bundle?.isUsable == true,
        targetFps = targetFps,
    ) { dtMs ->
        // VFX per-aksi: spawn sekali per aksi (bukan per frame), mengikuti anchor+travel.
        ensemble.tick(dtMs) { characterId, type ->
            heroSpawnCounter++
            spawnHeroVfx(particleSystem, characters, states, characterId - 1, type, heroSpawnCounter)
        }
        // Jejak gerak: emit kecil berkala di posisi karakter yang sedang MOVEMENT.
        trailAccMs += dtMs
        if (trailAccMs >= 180f) {
            trailAccMs = 0f
            states.forEachIndexed { idx, st ->
                if (st.current.type == AnimType.MOVEMENT) {
                    heroSpawnCounter++
                    spawnHeroVfx(particleSystem, characters, states, idx, AnimType.MOVEMENT, heroSpawnCounter)
                }
            }
        }
        if (particleSystem.pool.active > 0) {
            particleSystem.tick(dtMs.roundToInt().coerceIn(1, 50))
            particleTick++
        }
    }

    Box(modifier = modifier) {
        val current = bundle
        if (current != null && current.isUsable) {
            SpriteScene(
                states = states,
                atlases = current.atlases,
                sceneSize = CharacterCatalog.SCENE,
                modifier = Modifier.fillMaxSize(),
                showAnchors = false,
            )
            Canvas(modifier = Modifier.fillMaxSize()) {
                @Suppress("UNUSED_EXPRESSION")
                particleTick
                if (particleSystem.pool.active == 0) return@Canvas
                val scale = integerScaleFor(size.width, size.height, CharacterCatalog.SCENE)
                val originX = ((size.width - CharacterCatalog.SCENE.width * scale) / 2f)
                val originY = ((size.height - CharacterCatalog.SCENE.height * scale) / 2f)
                particleSystem.pool.forEachActive { p ->
                    val life = 1f - p.ageMs.toFloat() / p.lifeMs.coerceAtLeast(1)
                    if (life <= 0f) return@forEachActive
                    drawRect(
                        color = Color(p.color).copy(alpha = life),
                        topLeft = Offset(originX + p.x * scale, originY + p.y * scale),
                        size = Size((p.size * scale).toFloat(), (p.size * scale).toFloat()),
                    )
                }
            }
        }
        if (problems.isNotEmpty()) {
            Text(
                text = problems.first(),
                color = Color(0xFFFFB4B4),
                fontSize = 9.sp,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.align(Alignment.BottomStart),
            )
        }
    }
}

// ---------- Per-character VFX (Bagian 5) ----------

/**
 * Spesifikasi VFX per karakter id 1..13. Palet & layer mengikuti efek khas tiap hero;
 * partikel punya posisi/kecepatan (vx/vy), umur (lifeMs) dan ukuran (size) via
 * ParticlePool tetap — tanpa alokasi per frame. Offset dy kecil menjaga efek
 * tidak menutupi seluruh tubuh.
 */
private class HeroVfxSpec(
    val palette: IntArray,
    val layers: List<VfxLayer>,
    val density: Int,
    /** offset vertikal dari anchor, piksel scene (negatif = naik). */
    val dy: Int,
    /** true = kecepatan partikel mengikuti arah hadap (sign travel.x). */
    val directional: Boolean,
)

private val HERO_VFX: Map<Int, HeroVfxSpec> = mapOf(
    1 to HeroVfxSpec( // War Machine — repulsor gold/cyan
        intArrayOf(0xFFFFD166.toInt(), 0xFF7AE2FF.toInt(), 0xFFFFFFFF.toInt()),
        listOf(VfxLayer.PROJECTILE, VfxLayer.GLOW, VfxLayer.IMPACT), 26, -20, true),
    2 to HeroVfxSpec( // Falcon — angin & speed lines cyan
        intArrayOf(0xFF7AE2FF.toInt(), 0xFFB8EFFF.toInt(), 0xFFFFFFFF.toInt()),
        listOf(VfxLayer.TRAIL, VfxLayer.DUST), 18, -14, true),
    3 to HeroVfxSpec( // Doctor Strange — sihir violet/orange mistis, portal
        intArrayOf(0xFFB46CFF.toInt(), 0xFFFF8C3C.toInt(), 0xFFFFE9A8.toInt()),
        listOf(VfxLayer.PORTAL, VfxLayer.CHARGE, VfxLayer.GLOW, VfxLayer.SPARK), 24, -22, false),
    4 to HeroVfxSpec( // Spider-Man — jaring putih + impact
        intArrayOf(0xFFFFFFFF.toInt(), 0xFFD6DCE8.toInt(), 0xFFFF6B6B.toInt()),
        listOf(VfxLayer.TRAIL, VfxLayer.IMPACT, VfxLayer.SPARK), 16, -16, true),
    5 to HeroVfxSpec( // Vision — Mind Stone beam kuning/emas
        intArrayOf(0xFFFFF07A.toInt(), 0xFFFFD166.toInt(), 0xFFFFF9D6.toInt()),
        listOf(VfxLayer.PROJECTILE, VfxLayer.GLOW, VfxLayer.CORE), 22, -20, true),
    6 to HeroVfxSpec( // Hawkeye — panah: spark emas + trail
        intArrayOf(0xFFFFD166.toInt(), 0xFFE0A83C.toInt(), 0xFFFFFFFF.toInt()),
        listOf(VfxLayer.TRAIL, VfxLayer.SPARK, VfxLayer.IMPACT), 14, -12, true),
    7 to HeroVfxSpec( // Scarlet Witch — Chaos Magic merah/pink
        intArrayOf(0xFFFF3C5E.toInt(), 0xFFFF7A9E.toInt(), 0xFFFFB4C4.toInt()),
        listOf(VfxLayer.CHARGE, VfxLayer.GLOW, VfxLayer.SHIELD, VfxLayer.SHOCKWAVE), 26, -20, false),
    8 to HeroVfxSpec( // Captain America — perisai: shockwave + spark biru/merah
        intArrayOf(0xFF4C7DFF.toInt(), 0xFFFF5A5A.toInt(), 0xFFFFFFFF.toInt()),
        listOf(VfxLayer.SHIELD, VfxLayer.SHOCKWAVE, VfxLayer.IMPACT, VfxLayer.SPARK), 20, -8, false),
    9 to HeroVfxSpec( // Thor — petir biru-putih
        intArrayOf(0xFF7AB8FF.toInt(), 0xFFFFFFFF.toInt(), 0xFF3C6EFF.toInt()),
        listOf(VfxLayer.LIGHTNING, VfxLayer.IMPACT, VfxLayer.SPARK), 28, -6, false),
    10 to HeroVfxSpec( // Hulk — debu, batu terbang, retakan tanah
        intArrayOf(0xFF9C8A6E.toInt(), 0xFF6E5C42.toInt(), 0xFFC4B090.toInt()),
        listOf(VfxLayer.DEBRIS, VfxLayer.DUST, VfxLayer.SHOCKWAVE), 30, 0, false),
    11 to HeroVfxSpec( // Iron Man — repulsor & thruster gold/cyan
        intArrayOf(0xFFFFD166.toInt(), 0xFF7AE2FF.toInt(), 0xFFFFF3C4.toInt()),
        listOf(VfxLayer.PROJECTILE, VfxLayer.GLOW, VfxLayer.TRAIL), 24, -18, true),
    12 to HeroVfxSpec( // Black Widow — Widow's Bite listrik biru
        intArrayOf(0xFF5AC8FF.toInt(), 0xFFB4E8FF.toInt(), 0xFFFFFFFF.toInt()),
        listOf(VfxLayer.LIGHTNING, VfxLayer.SPARK, VfxLayer.TRAIL), 18, -12, true),
    13 to HeroVfxSpec( // Black Panther — aura vibranium ungu + energi kinetik
        intArrayOf(0xFF9B5AFF.toInt(), 0xFFC79BFF.toInt(), 0xFF6C2BD9.toInt()),
        listOf(VfxLayer.TRAIL, VfxLayer.CHARGE, VfxLayer.IMPACT), 22, -10, true),
)

/** Efek VFX satu karakter+aksi; seed divariasikan per spawn supaya pola partikel tidak berulang persis. */
private fun heroVfxEffect(charId: Int, type: AnimType, spawnCounter: Int): EffectDefinition? {
    val spec = HERO_VFX[charId] ?: return null
    val density = when (type) {
        AnimType.ULTIMATE -> spec.density * 2
        AnimType.SPECIAL -> (spec.density * 1.5f).toInt().coerceAtLeast(1)
        AnimType.MOVEMENT -> (spec.density / 4).coerceAtLeast(3)
        else -> spec.density
    }
    return EffectDefinition(
        id = "hero_${charId}_${type.name.lowercase()}",
        frameCount = 1,
        frameDurationsMs = intArrayOf(100),
        loop = false,
        pivot = Pivot(8, 8),
        layers = spec.layers,
        seed = charId * 31L + type.ordinal * 7L + spawnCounter * 101L,
        palette = spec.palette,
        densityBase = density,
        beats = null,
        impactFrame = 0,
        environmentEventId = null,
        params = emptyMap(),
        knobs = EffectKnobs(
            brightness = 1f,
            particleDensity = 1f,
            hitStop = 0f,
            screenShake = 0f,
            flash = 0f,
            pacingContrast = 1f,
            dither = false,
            outline = false
        )
    )
}

/**
 * Spawn VFX yang mengikuti karakter: origin = anchor + travel (posisi saat ini),
 * dan untuk hero directional kecepatan partikel baru dibalik bila karakter menghadap kiri.
 * Dipanggil per aksi (dan berkala kecil untuk jejak gerak), bukan tiap frame;
 * berhenti sendiri karena loop=false dan lifeMs partikel habis. Clock/background
 * dihentikan SceneClock, dan pool dibersihkan saat [running] mati di stage.
 */
private fun spawnHeroVfx(
    particleSystem: ParticleSystem,
    characters: List<CharacterDef>,
    states: List<CharacterAnimState>,
    index: Int,
    type: AnimType,
    spawnCounter: Int = 0,
) {
    val def = characters.getOrNull(index) ?: return
    val state = states.getOrNull(index) ?: return
    val spec = HERO_VFX[def.id]
    if (spec == null) {
        // Cadangan lama: efek world generik dari registri pixelworlds.
        val fxId = if (type == AnimType.ULTIMATE) {
            "vfx_world_%02d_ultimate".format(def.id)
        } else {
            "vfx_world_%02d_touch".format(def.id)
        }
        EffectsBridge.byId(fxId)?.let { fx ->
            particleSystem.spawn(
                fx,
                def.anchor.x.toFloat() + state.travel.x,
                def.anchor.y.toFloat() + state.travel.y - 8f,
                "LOW",
            )
        }
        return
    }
    val effect = heroVfxEffect(def.id, type, spawnCounter) ?: return
    val dirSign = if (state.travel.x < 0) -1 else 1
    val originX = def.anchor.x.toFloat() + state.travel.x + dirSign * 4f
    val originY = def.anchor.y.toFloat() + state.travel.y + spec.dy
    val quality = when (type) {
        AnimType.ULTIMATE -> "HIGH"
        AnimType.SPECIAL -> "MEDIUM"
        else -> "LOW"
    }
    particleSystem.spawn(effect, originX, originY, quality)
    if (spec.directional && dirSign < 0) {
        particleSystem.pool.forEachActive { p ->
            if (p.ageMs == 0 && kotlin.math.abs(p.x - originX) < 32f && kotlin.math.abs(p.y - originY) < 32f) {
                p.vx = -p.vx
                p.ax = -p.ax
            }
        }
    }
}

/** Jembatan tipis ke registri VFX pixelworlds (tidak mengubah engine). */
private object EffectsBridge {
    fun byId(fxId: String): EffectDefinition? = runCatching {
        id.hpdealfinder.pixelworlds.content.vfx.Effects.byId(fxId)
    }.getOrNull()
}

// =====================================================================
// Cinematic screen (karya sebelumnya — dipertahankan apa adanya).
// =====================================================================

/**
 * Cinematic screen that plays three key scenes:
 * 1. Doctor Strange sees 14,000,605 futures.
 * 2. Doctor Strange raises one finger.
 * 3. Tony Stark sacrifices himself with the Infinity Gauntlet.
 */
@Composable
fun AvengersCinematicScreen(
    modifier: Modifier = Modifier,
    onComplete: () -> Unit
) {
    val context = LocalContext.current
    val characters = CharacterCatalog.characters
    val states = remember { characters.map { CharacterAnimState(it) } }

    var bundle by remember { mutableStateOf<AtlasBundle?>(null) }
    LaunchedEffect(Unit) {
        bundle = AtlasLoader.loadAll(context, CharacterCatalog.atlasKeys)
    }

    val particleSystem = remember { ParticleSystem(ParticlePool(128)) }

    var textOverlay by remember { mutableStateOf<String?>(null) }
    var textAlpha by remember { mutableStateOf(0f) }
    val animatedTextAlpha by animateFloatAsState(targetValue = textAlpha, label = "textAlpha")

    var running by remember { mutableStateOf(false) }
    LaunchedEffect(bundle) {
        if (bundle?.isUsable == true) {
            running = true
        }
    }

    SceneClock(
        states = states,
        running = running,
        targetFps = 24,
        onTick = { dtMs ->
            particleSystem.tick(dtMs.toInt().coerceIn(1, 50))
        }
    )

    LaunchedEffect(bundle) {
        if (bundle?.isUsable != true) return@LaunchedEffect

        delay(500)

        // -------------------- Scene 1: Doctor Strange sees futures --------------------
        val drStrangeIdx = 2
        val ironManIdx = 10
        val drStrange = states[drStrangeIdx]

        drStrange.play(AnimType.ULTIMATE, force = true)
        val timeStoneEffect = createTimeStoneEffect()
        particleSystem.spawn(
            timeStoneEffect,
            originX = characters[drStrangeIdx].anchor.x.toFloat(),
            originY = characters[drStrangeIdx].anchor.y.toFloat(),
            quality = "HIGH"
        )
        // Hero-specific VFX: Doctor Strange — mandala sihir
        spawnHeroVfx(particleSystem, characters, states, drStrangeIdx, AnimType.ULTIMATE)
        delay(1800)

        repeat(12) { i ->
            val idx = Random.nextInt(characters.size)
            val charState = states[idx]
            charState.play(AnimType.ATTACK, force = true)
            spawnHeroVfx(particleSystem, characters, states, idx, AnimType.ATTACK)
            particleSystem.spawn(
                timeStoneEffect,
                originX = characters[idx].anchor.x.toFloat(),
                originY = characters[idx].anchor.y.toFloat(),
                quality = "MEDIUM"
            )
            delay(150)
        }

        textOverlay = "14,000,605"
        textAlpha = 1f
        delay(2500)
        textAlpha = 0f
        delay(500)

        // -------------------- Scene 2: One finger gesture --------------------
        drStrange.play(AnimType.SPECIAL, force = true)
        spawnHeroVfx(particleSystem, characters, states, drStrangeIdx, AnimType.SPECIAL)
        particleSystem.spawn(
            timeStoneEffect,
            originX = characters[drStrangeIdx].anchor.x.toFloat() + 20,
            originY = characters[drStrangeIdx].anchor.y.toFloat() - 30,
            quality = "LOW"
        )
        delay(1200)
        textOverlay = "1"
        textAlpha = 1f
        delay(1500)
        textAlpha = 0f
        delay(800)

        // -------------------- Scene 3: Tony Stark's sacrifice --------------------
        val tony = states[ironManIdx]
        tony.play(AnimType.ULTIMATE, force = true)
        // Hero-specific VFX: Iron Man — energi armor / snap
        spawnHeroVfx(particleSystem, characters, states, ironManIdx, AnimType.ULTIMATE)
        val snapEffect = createSnapEffect()
        particleSystem.spawn(
            snapEffect,
            originX = characters[ironManIdx].anchor.x.toFloat(),
            originY = characters[ironManIdx].anchor.y.toFloat(),
            quality = "HIGH"
        )
        delay(1000)

        textOverlay = "I AM IRON MAN"
        textAlpha = 1f
        delay(2000)

        val dustEffect = createDustEffect()
        repeat(5) {
            particleSystem.spawn(
                dustEffect,
                originX = characters[ironManIdx].anchor.x.toFloat() + Random.nextFloat() * 100 - 50,
                originY = characters[ironManIdx].anchor.y.toFloat() + Random.nextFloat() * 100 - 50,
                quality = "MEDIUM"
            )
        }
        delay(1500)

        textAlpha = 0f
        delay(1000)

        onComplete()
    }

    Box(modifier = modifier.fillMaxSize()) {
        if (bundle?.isUsable == true) {
            SpriteScene(
                states = states,
                atlases = bundle!!.atlases,
                sceneSize = CharacterCatalog.SCENE,
                modifier = Modifier.fillMaxSize(),
                showAnchors = false
            )
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            val scale = integerScaleFor(size.width, size.height, CharacterCatalog.SCENE)
            val sceneW = CharacterCatalog.SCENE.width * scale
            val sceneH = CharacterCatalog.SCENE.height * scale
            val originX = (size.width - sceneW) / 2
            val originY = (size.height - sceneH) / 2

            particleSystem.pool.forEachActive { p ->
                val life = 1f - p.ageMs.toFloat() / p.lifeMs.coerceAtLeast(1)
                val x = originX + p.x * scale
                val y = originY + p.y * scale
                val sizePx = p.size * scale
                drawRect(
                    color = Color(p.color).copy(alpha = life),
                    topLeft = Offset(x - sizePx / 2, y - sizePx / 2),
                    size = Size(sizePx.toFloat(), sizePx.toFloat())
                )
            }
        }

        textOverlay?.let { text ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = animatedTextAlpha }
            ) {
                Text(
                    text = text,
                    style = TextStyle(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 36.sp,
                        color = Color.White
                    ),
                    modifier = Modifier.align(Alignment.Center)
                )
            }
        }
    }
}

// ---------- Custom effect definitions (cinematic) ----------

private fun createTimeStoneEffect(): EffectDefinition {
    return EffectDefinition(
        id = "time_stone",
        frameCount = 1,
        frameDurationsMs = intArrayOf(100),
        loop = true,
        pivot = Pivot(8, 8),
        layers = listOf(VfxLayer.SPARK, VfxLayer.GLOW),
        seed = Random.nextLong(),
        palette = intArrayOf(
            0xFF00FF00.toInt(),
            0xFF00AA00.toInt(),
            0xFF008800.toInt()
        ),
        densityBase = 40,
        beats = null,
        impactFrame = 0,
        environmentEventId = null,
        params = emptyMap(),
        knobs = EffectKnobs(
            brightness = 1.0f,
            particleDensity = 1.0f,
            hitStop = 0.0f,
            screenShake = 0.0f,
            flash = 0.0f,
            pacingContrast = 1.0f,
            dither = false,
            outline = false
        )
    )
}

private fun createSnapEffect(): EffectDefinition {
    return EffectDefinition(
        id = "infinity_snap",
        frameCount = 1,
        frameDurationsMs = intArrayOf(100),
        loop = false,
        pivot = Pivot(8, 8),
        layers = listOf(VfxLayer.SPARK, VfxLayer.DEBRIS, VfxLayer.SHOCKWAVE),
        seed = Random.nextLong(),
        palette = intArrayOf(
            0xFFFF0000.toInt(),
            0xFF00FF00.toInt(),
            0xFF0000FF.toInt(),
            0xFFFFFF00.toInt(),
            0xFFFF00FF.toInt(),
            0xFF00FFFF.toInt()
        ),
        densityBase = 80,
        beats = null,
        impactFrame = 0,
        environmentEventId = null,
        params = emptyMap(),
        knobs = EffectKnobs(
            brightness = 1.0f,
            particleDensity = 1.0f,
            hitStop = 0.5f,
            screenShake = 0.8f,
            flash = 0.7f,
            pacingContrast = 1.0f,
            dither = false,
            outline = false
        )
    )
}

private fun createDustEffect(): EffectDefinition {
    return EffectDefinition(
        id = "dust",
        frameCount = 1,
        frameDurationsMs = intArrayOf(100),
        loop = false,
        pivot = Pivot(8, 8),
        layers = listOf(VfxLayer.DUST, VfxLayer.TRAIL),
        seed = Random.nextLong(),
        palette = intArrayOf(
            0xFFAAAAAA.toInt(),
            0xFF888888.toInt(),
            0xFF666666.toInt()
        ),
        densityBase = 30,
        beats = null,
        impactFrame = 0,
        environmentEventId = null,
        params = emptyMap(),
        knobs = EffectKnobs(
            brightness = 1.0f,
            particleDensity = 1.0f,
            hitStop = 0.0f,
            screenShake = 0.0f,
            flash = 0.0f,
            pacingContrast = 1.0f,
            dither = false,
            outline = false
        )
    )
}
