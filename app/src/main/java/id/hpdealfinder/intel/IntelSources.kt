package id.hpdealfinder.intel

/**
 * Sumber bawaan Radar Global. Semua gratis dan resmi (RSS/Atom atau API publik).
 * Status awal "Menunggu verifikasi": aplikasi memvalidasi setiap sumber saat sinkronisasi
 * pertama, dan sumber yang gagal tampil sebagai "Gagal" beserta alasannya di menu Sumber.
 *
 * Catatan Reddit: sejak 2023 akses terprogram wajib lewat Reddit Data API (OAuth). Sumber Reddit
 * baru aktif setelah Client ID aplikasi Reddit yang disetujui diisi di Pengaturan.
 */
object BuiltInSources {

    private fun rss(
        id: String,
        name: String,
        url: String,
        category: IntelCategory,
        reliability: Reliability,
        intervalMinutes: Int = 180,
        enabled: Boolean = true
    ) = IntelSource(
        id = id,
        name = name,
        url = url,
        type = SourceType.RSS.name,
        category = category.name,
        reliability = reliability.name,
        enabled = enabled,
        intervalMinutes = intervalMinutes,
        isBuiltIn = true
    )

    private fun release(repo: String, category: IntelCategory = IntelCategory.GITHUB, enabled: Boolean = true) = IntelSource(
        id = "gh_rel_" + repo.lowercase().replace('/', '_'),
        name = "Rilis $repo",
        url = repo,
        type = SourceType.GITHUB_RELEASES.name,
        category = category.name,
        reliability = Reliability.OFFICIAL.name,
        enabled = enabled,
        intervalMinutes = 360,
        isBuiltIn = true
    )

    private fun reddit(sub: String, category: IntelCategory) = IntelSource(
        id = "reddit_" + sub.lowercase(),
        name = "r/$sub",
        url = sub,
        type = SourceType.REDDIT.name,
        category = category.name,
        reliability = Reliability.COMMUNITY.name,
        // Mati sampai Client ID Reddit diisi; dinyalakan otomatis oleh IntelCollector.
        enabled = false,
        status = SourceStatus.DISABLED.name,
        intervalMinutes = 180,
        isBuiltIn = true
    )

    val ALL: List<IntelSource> = listOf(
        // ---------------------------------------------------------------- AI (resmi)
        rss("openai_news", "OpenAI News", "https://openai.com/news/rss.xml", IntelCategory.AI, Reliability.OFFICIAL, 360),
        rss("google_ai", "Google AI Blog", "https://blog.google/technology/ai/rss/", IntelCategory.AI, Reliability.OFFICIAL, 360),
        rss("deepmind", "Google DeepMind", "https://deepmind.google/blog/rss.xml", IntelCategory.AI, Reliability.OFFICIAL, 360),
        rss("huggingface", "Hugging Face Blog", "https://huggingface.co/blog/feed.xml", IntelCategory.AI, Reliability.OFFICIAL, 360),
        rss("nvidia_blog", "NVIDIA Blog", "https://blogs.nvidia.com/feed/", IntelCategory.AI, Reliability.OFFICIAL, 360),
        rss("microsoft_ai", "Microsoft AI Blog", "https://blogs.microsoft.com/ai/feed/", IntelCategory.AI, Reliability.OFFICIAL, 360),
        rss("meta_engineering", "Engineering at Meta", "https://engineering.fb.com/feed/", IntelCategory.AI, Reliability.OFFICIAL, 360),
        rss("arxiv_cs_ai", "arXiv cs.AI (paper baru)", "https://rss.arxiv.org/rss/cs.AI", IntelCategory.AI, Reliability.MEDIA, 720),
        rss("arxiv_cs_cl", "arXiv cs.CL (bahasa & LLM)", "https://rss.arxiv.org/rss/cs.CL", IntelCategory.AI, Reliability.MEDIA, 720, enabled = false),
        rss("arxiv_cs_lg", "arXiv cs.LG (machine learning)", "https://rss.arxiv.org/rss/cs.LG", IntelCategory.AI, Reliability.MEDIA, 720, enabled = false),
        release("ollama/ollama", IntelCategory.AI),
        release("ggml-org/llama.cpp", IntelCategory.AI),
        release("huggingface/transformers", IntelCategory.AI),
        release("vllm-project/vllm", IntelCategory.AI),
        release("openai/openai-python", IntelCategory.AI),
        release("anthropics/anthropic-sdk-python", IntelCategory.AI),
        release("google-gemini/gemini-cli", IntelCategory.AI),

        // ---------------------------------------------------------------- Linux & open source
        rss("kernel_org", "kernel.org (rilis kernel)", "https://www.kernel.org/feeds/kdist.xml", IntelCategory.LINUX, Reliability.OFFICIAL, 360),
        rss("lwn", "LWN.net", "https://lwn.net/headlines/rss", IntelCategory.LINUX, Reliability.MEDIA),
        rss("phoronix", "Phoronix", "https://www.phoronix.com/rss.php", IntelCategory.LINUX, Reliability.MEDIA),
        rss("ubuntu_blog", "Ubuntu Blog", "https://ubuntu.com/blog/feed", IntelCategory.LINUX, Reliability.OFFICIAL, 360),
        rss("fedora_magazine", "Fedora Magazine", "https://fedoramagazine.org/feed/", IntelCategory.LINUX, Reliability.OFFICIAL, 360),
        rss("arch_news", "Arch Linux News", "https://archlinux.org/feeds/news/", IntelCategory.LINUX, Reliability.OFFICIAL, 360),
        rss("debian_news", "Debian News", "https://www.debian.org/News/news", IntelCategory.LINUX, Reliability.OFFICIAL, 720),
        rss("linuxmint_blog", "Linux Mint Blog", "https://blog.linuxmint.com/?feed=rss2", IntelCategory.LINUX, Reliability.OFFICIAL, 720),
        rss("planet_gnome", "Planet GNOME", "https://planet.gnome.org/atom.xml", IntelCategory.LINUX, Reliability.COMMUNITY, 360),
        rss("planet_kde", "Planet KDE", "https://planet.kde.org/index.xml", IntelCategory.LINUX, Reliability.COMMUNITY, 360),

        // ---------------------------------------------------------------- GitHub
        IntelSource(
            id = "gh_new_repos",
            name = "Repo baru populer (7 hari)",
            url = "stars:>=50",
            type = SourceType.GITHUB_NEW_REPOS.name,
            category = IntelCategory.GITHUB.name,
            reliability = Reliability.OFFICIAL.name,
            intervalMinutes = 720,
            isBuiltIn = true
        ),
        rss("github_blog", "GitHub Blog", "https://github.blog/feed/", IntelCategory.GITHUB, Reliability.OFFICIAL, 360),
        release("JetBrains/kotlin"),
        release("square/okhttp"),
        release("coil-kt/coil"),
        release("airbnb/lottie-android"),
        release("aseprite/aseprite"),
        release("LibreSprite/LibreSprite"),
        release("obsproject/obs-studio"),

        // ---------------------------------------------------------------- Keamanan
        IntelSource(
            id = "gh_advisories",
            name = "GitHub Security Advisories",
            url = "reviewed",
            type = SourceType.GITHUB_ADVISORIES.name,
            category = IntelCategory.SECURITY.name,
            reliability = Reliability.OFFICIAL.name,
            intervalMinutes = 180,
            isBuiltIn = true
        ),
        rss("cisa_advisories", "CISA Advisories", "https://www.cisa.gov/cybersecurity-advisories/all.xml", IntelCategory.SECURITY, Reliability.OFFICIAL),
        rss("bleepingcomputer", "BleepingComputer", "https://www.bleepingcomputer.com/feed/", IntelCategory.SECURITY, Reliability.MEDIA),

        // ---------------------------------------------------------------- Mobile, hardware, gaming
        rss("android_developers", "Android Developers Blog", "https://android-developers.googleblog.com/atom.xml", IntelCategory.MOBILE, Reliability.OFFICIAL, 360),
        rss("9to5google", "9to5Google", "https://9to5google.com/feed/", IntelCategory.MOBILE, Reliability.MEDIA),
        rss("9to5mac", "9to5Mac", "https://9to5mac.com/feed/", IntelCategory.MOBILE, Reliability.MEDIA),
        rss("tomshardware", "Tom's Hardware", "https://www.tomshardware.com/feeds/all", IntelCategory.HARDWARE, Reliability.MEDIA),
        rss("pcgamer", "PC Gamer", "https://www.pcgamer.com/rss/", IntelCategory.GAMING, Reliability.MEDIA, enabled = false),

        // ---------------------------------------------------------------- Teknologi umum & riset
        rss("arstechnica", "Ars Technica", "https://feeds.arstechnica.com/arstechnica/index", IntelCategory.TECH, Reliability.MEDIA),
        rss("theverge", "The Verge", "https://www.theverge.com/rss/index.xml", IntelCategory.TECH, Reliability.MEDIA),
        rss("techcrunch", "TechCrunch", "https://techcrunch.com/feed/", IntelCategory.TECH, Reliability.MEDIA),
        rss("hackernews", "Hacker News (halaman depan)", "https://hnrss.org/frontpage?count=50", IntelCategory.TECH, Reliability.COMMUNITY, 120),
        rss("detikinet", "detikInet", "https://rss.detik.com/index.php/inet", IntelCategory.TECH, Reliability.MEDIA),
        rss("antara_tekno", "ANTARA Tekno", "https://www.antaranews.com/rss/tekno.xml", IntelCategory.TECH, Reliability.MEDIA),
        rss("sciencedaily_cs", "ScienceDaily Komputer", "https://www.sciencedaily.com/rss/computers_math.xml", IntelCategory.SCIENCE, Reliability.MEDIA, 360),
        rss("nature_news", "Nature", "https://www.nature.com/nature.rss", IntelCategory.SCIENCE, Reliability.MEDIA, 720),

        // ---------------------------------------------------------------- Reddit (butuh Client ID)
        reddit("ArtificialInteligence", IntelCategory.AI),
        reddit("MachineLearning", IntelCategory.AI),
        reddit("LocalLLaMA", IntelCategory.AI),
        reddit("ChatGPT", IntelCategory.AI),
        reddit("ClaudeAI", IntelCategory.AI),
        reddit("GeminiAI", IntelCategory.AI),
        reddit("technology", IntelCategory.TECH),
        reddit("linux", IntelCategory.LINUX),
        reddit("linux_gaming", IntelCategory.LINUX),
        reddit("programming", IntelCategory.DEV),
        reddit("opensource", IntelCategory.LINUX),
        reddit("github", IntelCategory.GITHUB),
        reddit("selfhosted", IntelCategory.LINUX),
        reddit("Android", IntelCategory.MOBILE),
        reddit("hardware", IntelCategory.HARDWARE),
        reddit("netsec", IntelCategory.SECURITY)
    )
}
