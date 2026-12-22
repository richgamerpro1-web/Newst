package id.hpdealfinder.intel

import id.hpdealfinder.core.NewstCore
import java.util.Locale
import kotlin.math.abs

/**
 * robots.txt (RFC 9309): grup user-agent paling spesifik, aturan terpanjang menang,
 * Allow menang saat seri, wildcard `*` dan akhiran `$` didukung.
 */
class RobotsRules internal constructor(private val rules: List<Pair<Boolean, String>>) {

    fun isAllowed(pathAndQuery: String): Boolean {
        val path = pathAndQuery.ifEmpty { "/" }
        var bestLen = -1
        var bestAllow = true
        for ((allow, pattern) in rules) {
            if (pattern.isEmpty()) continue
            if (matches(pattern, path)) {
                val len = pattern.length
                if (len > bestLen || (len == bestLen && allow)) {
                    bestLen = len
                    bestAllow = allow
                }
            }
        }
        return bestAllow
    }

    private fun matches(pattern: String, path: String): Boolean {
        val anchored = pattern.endsWith("$")
        val body = if (anchored) pattern.dropLast(1) else pattern
        val regex = buildString {
            append('^')
            body.forEach { c ->
                if (c == '*') append(".*") else append(Regex.escape(c.toString()))
            }
            if (anchored) append('$')
        }
        return runCatching { Regex(regex).containsMatchIn(path) }.getOrDefault(false)
    }

    companion object {
        val ALLOW_ALL = RobotsRules(emptyList())
        val DISALLOW_ALL = RobotsRules(listOf(false to "/"))
    }
}

object RobotsParser {

    fun parse(body: String, productToken: String): RobotsRules {
        val token = productToken.lowercase(Locale.ROOT)
        data class Group(val agents: MutableList<String> = mutableListOf(), val rules: MutableList<Pair<Boolean, String>> = mutableListOf())

        val groups = mutableListOf<Group>()
        var current: Group? = null
        var lastWasAgent = false
        body.lineSequence().forEach { rawLine ->
            val line = rawLine.substringBefore('#').trim()
            if (line.isEmpty()) return@forEach
            val key = line.substringBefore(':').trim().lowercase(Locale.ROOT)
            val value = line.substringAfter(':', "").trim()
            when (key) {
                "user-agent" -> {
                    if (current == null || !lastWasAgent) {
                        current = Group().also { groups.add(it) }
                    }
                    current?.agents?.add(value.lowercase(Locale.ROOT))
                    lastWasAgent = true
                }
                "allow", "disallow" -> {
                    current?.rules?.add((key == "allow") to value)
                    lastWasAgent = false
                }
                else -> lastWasAgent = false
            }
        }

        val specific = groups.filter { g -> g.agents.any { it != "*" && token.contains(it) } }
        val chosen = specific.ifEmpty { groups.filter { g -> g.agents.contains("*") } }
        if (chosen.isEmpty()) return RobotsRules.ALLOW_ALL
        return RobotsRules(chosen.flatMap { it.rules })
    }
}

/** Klasifikasi topik berbasis kata kunci untuk sumber umum (tanpa LLM berbayar). */
object TopicClassifier {

    private val rules: List<Pair<IntelCategory, List<String>>> = listOf(
        IntelCategory.SECURITY to listOf(
            "cve-", "vulnerability", "vulnerabilities", "exploit", "zero-day", "0-day", "ransomware",
            "malware", "breach", "phishing", "security update", "patch tuesday", "kerentanan", "peretas", "backdoor"
        ),
        IntelCategory.AI to listOf(
            " ai ", "a.i.", "llm", "gpt", "openai", "chatgpt", "gemini", "claude", "anthropic", "deepmind",
            "hugging face", "huggingface", "machine learning", "neural network", "diffusion model", "mistral",
            "llama", "deepseek", "copilot", "kecerdasan buatan", "transformer model", "agentic"
        ),
        IntelCategory.LINUX to listOf(
            "linux", "kernel", "ubuntu", "debian", "fedora", "arch linux", "linux mint", "gnome", "kde",
            "wayland", "systemd", "mesa ", "open source", "open-source", "foss", "flatpak"
        ),
        IntelCategory.MOBILE to listOf(
            "android", "ios ", "iphone", "ipad", "pixel ", "galaxy s", "one ui", "hyperos", "xiaomi", "play store", "app store"
        ),
        IntelCategory.HARDWARE to listOf(
            "gpu", "cpu", "nvidia", "geforce", "radeon", "ryzen", "intel core", "snapdragon", "chipset",
            "motherboard", "ssd", "dram", "tsmc", "semiconductor", "semikonduktor"
        ),
        IntelCategory.GAMING to listOf("game", "gaming", "steam", "playstation", "xbox", "nintendo", "esports"),
        IntelCategory.DEV to listOf(
            "programming", "developer", "kotlin", "python", "rust ", "javascript", "typescript", "compiler",
            "framework", "api ", "sdk", "github"
        ),
        IntelCategory.SCIENCE to listOf("research", "study", "scientist", "nasa", "space", "physics", "biology", "riset", "penelitian")
    )

    /** Sumber spesifik (AI, Linux, GitHub, Keamanan) tetap di kategorinya; sumber umum diklasifikasi ulang. */
    fun refine(sourceCategory: IntelCategory, title: String, summary: String): IntelCategory {
        if (sourceCategory !in setOf(IntelCategory.TECH, IntelCategory.DEV, IntelCategory.SCIENCE)) return sourceCategory
        val text = " ${title.lowercase(Locale.ROOT)} ${summary.take(300).lowercase(Locale.ROOT)} "
        val titleText = " ${title.lowercase(Locale.ROOT)} "
        // Judul lebih menentukan daripada ringkasan.
        rules.firstOrNull { (_, words) -> words.any { titleText.contains(it) } }?.let { return it.first }
        rules.firstOrNull { (_, words) -> words.count { text.contains(it) } >= 2 }?.let { return it.first }
        return sourceCategory
    }
}

/** Sinyal untuk dedup lintas sumber. */
data class EventSignature(
    val tokens: Set<String>,
    val entities: Set<String>,
    val strongKeys: Set<String>,
    val publishedMillis: Long
)

data class ClusterConfig(
    /** Kemiripan judul (Jaccard) minimal untuk dianggap peristiwa yang sama. */
    val titleThreshold: Double = 0.6,
    /** Jendela waktu maksimal antar laporan peristiwa yang sama. */
    val windowMillis: Long = 48L * 3_600_000L
)

object EventClusterer {

    private val stopWords = setOf(
        // Inggris
        "the", "a", "an", "and", "or", "of", "to", "in", "on", "for", "with", "is", "are", "was", "be", "by",
        "at", "as", "it", "its", "this", "that", "from", "new", "now", "how", "why", "what", "you", "your",
        "will", "can", "has", "have", "after", "about", "into", "over", "more", "than", "just", "out", "up",
        // Indonesia
        "dan", "di", "ke", "dari", "yang", "untuk", "dengan", "ini", "itu", "pada", "akan", "bisa", "baru",
        "jadi", "juga", "atau", "oleh", "dalam", "sudah", "kini", "cara", "apa"
    )

    private val cveRegex = Regex("cve-\\d{4}-\\d{4,7}", RegexOption.IGNORE_CASE)
    private val ghsaRegex = Regex("ghsa(-[0-9a-z]{4}){3}", RegexOption.IGNORE_CASE)
    private val versionRegex = Regex("\\bv?\\d+\\.\\d+(\\.\\d+)?(-[a-z0-9.]+)?\\b", RegexOption.IGNORE_CASE)
    private val githubRepoRegex = Regex("github\\.com/([A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+)")

    fun tokens(title: String): Set<String> = title.lowercase(Locale.ROOT)
        .replace(Regex("\\[r/[^\\]\\s]+\\]"), " ")
        .split(Regex("[^\\p{L}\\p{N}.+#-]+"))
        .map { it.trim('.', '-', '+') }
        .filter { (it.length >= 2 || it.any(Char::isDigit)) && it !in stopWords }
        .map { if (it.length > 4 && it.endsWith("s") && !it.endsWith("ss")) it.dropLast(1) else it }
        .toSet()

    /**
     * Entitas sederhana bebas bahasa: CVE/GHSA, versi, repo GitHub, dan nama diri (kata berawalan
     * huruf besar yang bukan kata pertama, atau akronim).
     */
    fun entities(title: String, url: String, extraKeys: Set<String> = emptySet()): Set<String> {
        val out = mutableSetOf<String>()
        cveRegex.findAll(title).forEach { out.add("cve:${it.value.lowercase(Locale.ROOT)}") }
        ghsaRegex.findAll(title).forEach { out.add("ghsa:${it.value.lowercase(Locale.ROOT)}") }
        githubRepoRegex.find(url)?.groupValues?.getOrNull(1)?.let { out.add("repo:${it.lowercase(Locale.ROOT).removeSuffix(".git")}") }
        versionRegex.findAll(title).forEach { out.add("ver:${it.value.lowercase(Locale.ROOT).removePrefix("v")}") }
        val words = title.replace(Regex("\\[r/[^\\]\\s]+\\]"), " ").split(Regex("[^\\p{L}\\p{N}-]+")).filter { it.isNotBlank() }
        words.forEachIndexed { index, word ->
            val isAcronym = word.length in 2..8 && word.all { it.isUpperCase() || it.isDigit() } && word.any { it.isLetter() }
            val isProperNoun = index > 0 && word.length >= 3 && word.first().isUpperCase() && word.drop(1).any { it.isLowerCase() }
            if ((isAcronym || isProperNoun) && word.lowercase(Locale.ROOT) !in stopWords) {
                out.add("ent:${word.lowercase(Locale.ROOT)}")
            }
        }
        out.addAll(extraKeys)
        return out
    }

    fun signature(title: String, url: String, publishedMillis: Long, extraKeys: Set<String> = emptySet()): EventSignature =
        NewstCore.viaRust(
            native = {
                val (tokens, entities) = (NewstCore.nativeTitleSignature(title, url) ?: error("null")).split('\n')
                signatureOf(splitKeys(tokens), splitKeys(entities) + extraKeys, publishedMillis)
            },
            kotlin = { kotlinSignature(title, url, publishedMillis, extraKeys) }
        )

    /** Implementasi Kotlin (cadangan & acuan uji kesetaraan untuk versi Rust). */
    internal fun kotlinSignature(title: String, url: String, publishedMillis: Long, extraKeys: Set<String>): EventSignature =
        signatureOf(tokens(title), entities(title, url, extraKeys), publishedMillis)

    fun splitKeys(joined: String): Set<String> = joined.split(' ').filter { it.isNotBlank() }.toSet()

    fun signatureOf(tokens: Set<String>, entities: Set<String>, publishedMillis: Long) = EventSignature(
        tokens = tokens,
        entities = entities,
        strongKeys = entities.filter { it.startsWith("cve:") || it.startsWith("ghsa:") || it.startsWith("rel:") }.toSet(),
        publishedMillis = publishedMillis
    )

    fun jaccard(a: Set<String>, b: Set<String>): Double {
        if (a.isEmpty() || b.isEmpty()) return 0.0
        val inter = a.count { it in b }
        return inter.toDouble() / (a.size + b.size - inter).toDouble()
    }

    /**
     * Sama peristiwa jika: kunci kuat sama (CVE/GHSA/rilis repo@versi), ATAU dalam jendela waktu
     * dan judul sangat mirip, ATAU judul cukup mirip + minimal 2 entitas sama.
     * Satu nama perusahaan yang sama saja TIDAK cukup untuk menggabungkan.
     */
    fun isSameEvent(candidate: EventSignature, event: EventSignature, config: ClusterConfig = ClusterConfig()): Boolean {
        if (candidate.strongKeys.isNotEmpty() && candidate.strongKeys.any { it in event.strongKeys }) return true
        // Dua rilis/CVE berbeda tidak pernah digabung walau judulnya mirip.
        if (candidate.strongKeys.isNotEmpty() && event.strongKeys.isNotEmpty()) return false
        if (abs(candidate.publishedMillis - event.publishedMillis) > config.windowMillis) return false
        // Versi berbeda (mis. Linux 6.19 vs 6.20) = peristiwa berbeda, semirip apa pun judulnya.
        val sharedVersions = candidate.entities.count { it.startsWith("ver:") && it in event.entities }
        val candidateHasVersion = candidate.entities.any { it.startsWith("ver:") }
        val eventHasVersion = event.entities.any { it.startsWith("ver:") }
        if (candidateHasVersion && eventHasVersion && sharedVersions == 0) return false
        val similarity = jaccard(candidate.tokens, event.tokens)
        if (similarity >= config.titleThreshold) return true
        val sharedEntities = candidate.entities.count { it.startsWith("ent:") && it in event.entities }
        return similarity >= (config.titleThreshold - 0.25).coerceAtLeast(0.2) && sharedEntities + sharedVersions >= 2
    }

    /** Laporan utama: sumber paling andal, lalu ringkasan terlengkap, lalu yang lebih dulu terbit. */
    fun isBetterPrimary(
        candidateReliability: Reliability,
        candidateSummaryLength: Int,
        candidatePublished: Long,
        currentReliability: Reliability,
        currentSummaryLength: Int,
        currentPublished: Long
    ): Boolean {
        if (candidateReliability.rank != currentReliability.rank) return candidateReliability.rank > currentReliability.rank
        if (abs(candidateSummaryLength - currentSummaryLength) > 80) return candidateSummaryLength > currentSummaryLength
        return candidatePublished < currentPublished
    }
}

/**
 * Daftar peristiwa kandidat saat sinkronisasi, terbaru di depan. Pencarian berjalan di Rust
 * (`rust/newst-core/src/events.rs`); bila Rust tidak tersedia atau gagal, daftar Kotlin yang sama dipindai.
 * Tidak aman dipakai dari beberapa thread sekaligus: `IntelCollector` memakainya di dalam `ingestLock`.
 */
internal class EventMatcher(
    initial: List<Pair<IntelEvent, EventSignature>>,
    useRust: Boolean = NewstCore.isLoaded
) : AutoCloseable {
    private val candidates = initial.toMutableList()
    private var handle = 0L

    init {
        if (useRust) {
            handle = runCatching { NewstCore.nativeEventIndexNew() }.getOrDefault(0L)
            native { h -> initial.asReversed().forEach { (_, sig) -> pushFront(h, sig) } }
        }
    }

    val usesRust: Boolean get() = handle != 0L

    operator fun get(index: Int): Pair<IntelEvent, EventSignature> = candidates[index]

    /** Indeks peristiwa pertama yang sama dengan [signature], atau -1. */
    fun find(signature: EventSignature, config: ClusterConfig): Int =
        native { h ->
            NewstCore.nativeEventIndexFind(
                h, signature.tokens.joinToString("\n"), signature.entities.joinToString("\n"),
                signature.publishedMillis, config.titleThreshold, config.windowMillis
            )
        } ?: candidates.indexOfFirst { (_, sig) -> EventClusterer.isSameEvent(signature, sig, config) }

    fun addFirst(event: IntelEvent, signature: EventSignature) {
        candidates.add(0, event to signature)
        native { h -> pushFront(h, signature) }
    }

    fun replace(index: Int, event: IntelEvent, signature: EventSignature) {
        candidates[index] = event to signature
        native { h ->
            check(
                NewstCore.nativeEventIndexReplace(
                    h, index, signature.tokens.joinToString("\n"), signature.entities.joinToString("\n"), signature.publishedMillis
                )
            )
        }
    }

    override fun close() {
        val h = handle
        handle = 0L
        if (h != 0L) NewstCore.nativeEventIndexFree(h)
    }

    private fun pushFront(h: Long, signature: EventSignature) = NewstCore.nativeEventIndexPushFront(
        h, signature.tokens.joinToString("\n"), signature.entities.joinToString("\n"), signature.publishedMillis
    )

    /** Sekali Rust gagal, isinya bisa berbeda dari [candidates]; jadi dilepas dan sisanya memakai Kotlin. */
    private inline fun <T : Any> native(block: (Long) -> T): T? {
        if (handle == 0L) return null
        return try {
            block(handle)
        } catch (t: Throwable) {
            close()
            null
        }
    }
}
