package id.newst.data

import java.util.Locale

/**
 * Postingan soal AI yang layak dibaca: pengumuman, fitur atau model baru, cara pakai, daftar alat, harga, akses gratis.
 *
 * Hasil pencarian Threads untuk "ai" dan "chatgpt" sebagian besar obrolan, keluhan, dan pertanyaan dari seluruh dunia.
 * Yang dinilai bentuk isinya, bukan jumlah like. Diukur pada 109 postingan asli yang dinilai satu per satu (22 Desember
 * 2026): 35 dari 38 yang berguna lolos, dan hanya 1 dari 59 obrolan yang ikut.
 */
object AiNewsJudge {
    const val THRESHOLD = 2

    private fun words(pattern: String) = Regex("(?<![a-z0-9])(?:$pattern)(?![a-z0-9])")

    private val ANNOUNCEMENT = words(
        "introduc(?:es?|ed|ing)|launch(?:es|ed|ing)?|releas(?:es|ed|ing)|roll(?:s|ed|ing)? out|now (?:generally )?available|(?:both |now )?live in|" +
            "announc(?:es|ed|ing|ements?)|updates?|expanding|shuts? down|partner(?:ing|s|ship)|unveil(?:s|ed)?|open[- ]sourc(?:e|ed|es|ing)|just in|breaking|banned|" +
            "(?:me)?rilis|dirilis|(?:me)?luncurkan|meluncur|diluncurkan|resmi|menghadirkan|hadirkan|hadir di|(?:mem|di)?perbarui|(?:meng|di)?umumkan|" +
            "(?:fitur|versi|model) (?:baru|terbaru)|kini (?:bisa|hadir|tersedia)|sekarang bisa|dikabarkan|dilaporkan|(?<!no |tanpa )limit(?:nya)?"
    )
    private val NAMED_VERSION = Regex("(?<![a-z])(?:gpt|claude|opus|sonnet|haiku|gemini|llama|deepseek|qwen|grok|sora|veo|kimi|mistral|codex)[- ]?(?:[a-z]+ )?v?\\d+(?:\\.\\d+)?")
    private val HOW_TO = words(
        "cara(?:nya)?|tips?|trik|tutorial|langkah|panduan|guide|how to|step[- ]by[- ]step|repo(?: github)?|" +
            "\\d+\\+? (?:ai|tools?|prompts?|repo|cara|tips|skills?|hal|things|categories|biggest)|here(?:['’]s| are| is)|berikut|template"
    )
    /** "Prompt below 😊" tanpa isi: prompt-nya ada di kolom komentar atau di gambar, tidak ikut terbaca. */
    private val PROMPT = words("prompt(?:nya)?")
    private val NUMBERS = Regex("\\d+(?:[.,]\\d+)? ?(?:%|persen|juta|ribu|miliar|billion|million)|\\$ ?\\d|(?<![a-z])rp\\.? ?\\d")
    private val COST = words("gratis|free|diskon|promo|harga|deadline|beasiswa")
    private val LIST_LINE = Regex("(?m)^[ \\t]*(?:\\d{1,2}[.)]|[•*✅-])[ \\t]*\\S")

    private val LAUGHTER = Regex("(?<![a-z])(?:lol|lmao|wkwk[a-z]*|ha+ha[a-z]*|awok[a-z]*|hehe[a-z]*|tbh|tbf|bjir|anjir|anjay)(?![a-z])|😂|🤣|😭")
    private val FIRST_PERSON = words("i|i['’](?:m|ve|ll)|my|me|mine|we|aku|gw|gue|gua|saya|ku|kita")
    private val SECOND_PERSON = words("you['’]re|yall|y['’]all|your|you|u|lo|lu|kamu")
    private val REPLY_OPENING = Regex(
        "^(?:@[a-z0-9_.]+[\\s-]+)?(?:kak|tapi|tp|iy+a*h?|oh+|o+h+|wah|well|yes|yea+h*|yep|yo|no|tbf|so|weew|woah|wow|maaf|kl|kalo|dua-duanya|betul|be?ne?r|udah|belum|" +
            "that['’]s|it['’]s|is it)(?![a-z])"
    )
    /** "Adanya GEO aja Mas, ...": menjawab seseorang. */
    private val TO_SOMEONE = Regex("^[^\\n]{0,60}(?<![a-z])(?:mas|mbak|kak|bang|om|bro)\\s*[,.!\\n]")
    /** "Comment “AI” for prompt", "ketik 'mau' nanti aku kirim": pancingan komentar, isinya tidak ada. */
    private val BAIT = Regex("(?<![a-z])(?:comment|komen|ketik|type|reply)\\s+[\"“”'‘’][^\"“”'‘’\\n]{1,30}[\"“”'‘’]")
    /** "Mau?" atau "komen mau" di ujung: skill atau prompt-nya baru dikirim sesudah berkomentar. */
    private val ASKS_FOR_COMMENT = Regex(
        "(?<![a-z])(?:comment|komen|ketik|type|reply) (?:aja |ya )?mau(?![a-z])|(?:^|[.!?\\n])\\s*(?:pada )?mau(?: ikut(?:an)?| gabung| link(?:nya)?| file(?:nya)?| prompt(?:nya)?)?\\s*\\?[^\\p{L}\\p{N}]*$"
    )
    /** "Ready lagi Claude Team, harga miring": orang menjual akun, bukan kabar AI. "Daftar lewat DM" saja belum tentu jualan. */
    private val ACCOUNT_SELLER = words("ready+ (?:lagi|kembali|stock|stok)|harga miring|(?:jual|sewa|sharing) (?:akun|seat)|akun (?:sharing|private)")
    private val ENDS_ASKING = Regex("\\?[^\\p{L}\\p{N}]*$")

    private const val SHORT_CHARS = 60
    private const val BRIEF_CHARS = 100
    private const val LONG_CHARS = 140
    private const val ESSAY_CHARS = 220

    private fun plain(text: String): String =
        PlainText.withoutLinks(PlainText.unstyle(text)).lowercase(Locale.ROOT).replace(Regex("[ \\t]+"), " ").trim()

    private fun isBait(plainText: String): Boolean =
        BAIT.containsMatchIn(plainText) || ASKS_FOR_COMMENT.containsMatchIn(plainText) || ACCOUNT_SELLER.containsMatchIn(plainText)

    /** Pancingan komentar atau jualan akun AI. Kata "gratis" di dalamnya tidak menjadikannya gratisan. */
    fun isBaitOrSale(text: String): Boolean = isBait(plain(text)) && ClaudeReferral.links(text).isEmpty()

    fun score(text: String, isVerified: Boolean = false): Int {
        val t = plain(text)
        val isHowTo = HOW_TO.containsMatchIn(t) || (t.length >= BRIEF_CHARS && PROMPT.containsMatchIn(t))
        val firstPerson = FIRST_PERSON.findAll(t).count()

        var score = 0
        if (isVerified) score += 1
        if (ANNOUNCEMENT.containsMatchIn(t)) score += 2
        if (NAMED_VERSION.containsMatchIn(t)) score += 1
        if (isHowTo) score += 2
        if (LIST_LINE.findAll(t).count() >= 3) score += 1
        if (NUMBERS.containsMatchIn(t)) score += 1
        if (COST.containsMatchIn(t)) score += 1
        if (t.length >= LONG_CHARS) score += 1

        if (t.length < SHORT_CHARS) score -= 1
        if (ENDS_ASKING.containsMatchIn(t) || ('?' in t && t.length < BRIEF_CHARS && !isHowTo)) score -= if (t.length < ESSAY_CHARS) 3 else 1
        if (!isHowTo && t.count { it == '?' } >= 2) score -= 1
        if (REPLY_OPENING.containsMatchIn(t) || TO_SOMEONE.containsMatchIn(t)) score -= 2
        if (isBait(t)) score -= 5
        // Cerita kantor yang di ujungnya menyebut "dapat akun AI" bukan kabar AI.
        if (!isHowTo && t.length >= LONG_CHARS && !MallHuntConstants.isAiTopicText(t.take(t.length * 3 / 5))) score -= 4
        if (firstPerson > 0) score -= if (firstPerson <= 2) 1 else 2
        if (LAUGHTER.containsMatchIn(t)) score -= 1
        if (!isHowTo && SECOND_PERSON.containsMatchIn(t)) score -= 1
        return score
    }

    private val PRODUCTS = listOf(
        "ChatGPT", "Gemini", "Claude", "Copilot", "DeepSeek", "Grok", "Perplexity", "Midjourney", "NotebookLM", "Qwen", "Mistral", "Llama", "Kimi", "Codex", "Cursor",
        "Sora", "Veo", "Runway", "ElevenLabs", "Stable Diffusion", "Hugging Face", "OpenAI", "Anthropic"
    ).map { it to words(Regex.escape(it.lowercase(Locale.ROOT))) }

    /** Produk AI yang pertama disebut, ditulis seperti nama aslinya. null bila tidak ada. */
    fun productIn(text: String): String? {
        val lower = PlainText.unstyle(text).lowercase(Locale.ROOT)
        return PRODUCTS.mapNotNull { (name, pattern) -> pattern.find(lower)?.let { name to it.range.first } }.minByOrNull { it.second }?.first
    }

    /** Kabar tentang sesuatu yang baru, bukan tips atau contoh prompt. */
    fun isAnnouncement(text: String): Boolean = plain(text).let { ANNOUNCEMENT.containsMatchIn(it) && !HOW_TO.containsMatchIn(it) }

    private val COMING_OR_ADDED = words("siapkan|menyiapkan|bakal hadir|akan hadir|menambahkan|memperkenalkan|perkenalkan|kenalkan")
    /** Kejadian yang cuma menyebut nama produknya: tersangka yang memakai ChatGPT, harga kripto yang dipuji Claude. */
    private val INCIDENT = words(
        "tersangka|terdakwa|penembakan|pembunuhan|pelaku|polisi|hakim|dipenjara|penjara|viral|ramal(?:an)?|kripto|crypto|bitcoin|zcash|saham"
    )
    /** Kegiatan sekolah dan dinas: "Peserta Gemini Academy Diimbau Aktifkan Verifikasi" dari situs madrasah. */
    private val INSTITUTION = words("man|mtsn?|sman?|smkn?|smpn?|sdn?|madrasah|kemenag|dinas|pemkab|pemkot|peserta|pelatihan|bimtek")

    /**
     * Urutan judul berita, yang kecil dulu: peluncuran produk AI, kabar lain tentang produknya, tips dan AI secara umum,
     * lalu [SIDE_STORY]: kejadian atau kegiatan yang cuma menyebut nama produknya.
     */
    fun headlineRank(title: String, publisher: String = ""): Int {
        val t = plain(title)
        val howTo = HOW_TO.find(t)?.range?.first
        val product = PRODUCTS.mapNotNull { (_, pattern) -> pattern.find(t)?.range?.first }.minOrNull()
        return when {
            INCIDENT.containsMatchIn(t) || INSTITUTION.containsMatchIn("$t ${plain(publisher)}") -> SIDE_STORY
            !PostJudge.namesAiProduct(title) -> 2
            // "5 cara pakai ChatGPT" itu tips; "Claude 3D Builds, cara membuat ..." mengabarkan produknya.
            howTo != null -> if (product != null && product < howTo) 1 else 2
            ANNOUNCEMENT.containsMatchIn(t) || COMING_OR_ADDED.containsMatchIn(t) -> 0
            else -> 1
        }
    }

    const val SIDE_STORY = 3

    /** Link referral resmi Claude selalu layak: punya tempatnya sendiri di tab AI. */
    fun isWorthReading(text: String, isVerified: Boolean = false): Boolean =
        score(text, isVerified) >= THRESHOLD || ClaudeReferral.links(text).isNotEmpty()
}
