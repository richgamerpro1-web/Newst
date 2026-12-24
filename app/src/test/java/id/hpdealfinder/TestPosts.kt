package id.hpdealfinder

import id.hpdealfinder.data.EffortLevel
import id.hpdealfinder.data.KategoriPromo
import id.hpdealfinder.data.MallHuntConstants
import id.hpdealfinder.data.Places
import id.hpdealfinder.data.PromoDateParser
import id.hpdealfinder.data.SourceLink
import id.hpdealfinder.data.StockStatus
import id.hpdealfinder.data.local.PromoItem
import id.hpdealfinder.data.scraper.RawThreadPost
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer

/** Selasa 22 Desember 2026, 12.00 WIB. */
internal val TUESDAY_NOON: Long = MallHuntConstants.parseIsoDateToWibStartMillis("2026-12-22")!! + 12 * 3_600_000L

internal fun linkOf(id: String, author: String = "@akun_$id") = "https://www.threads.com/$author/post/$id"

/** Kartu di aplikasi. */
internal fun card(
    id: String,
    title: String,
    text: String = title,
    benefit: String = PromoDateParser.NOT_MENTIONED,
    city: String = Places.NATIONWIDE,
    mall: String = Places.UNKNOWN_MALL,
    ends: String = PromoDateParser.NOT_MENTIONED,
    kategori: KategoriPromo = KategoriPromo.PROMO,
    section: String = kategori.name.takeIf { it == "AI" } ?: "PROMO",
    author: String = "@akun_$id",
    channel: String = "PUBLIC",
    ageHours: Long = 1,
    likes: Int = 0,
    steps: List<String> = emptyList(),
    tags: List<String> = emptyList(),
    stock: StockStatus = StockStatus.TERSEDIA
) = PromoItem(
    id = id, namaEvent = title, freeItem = benefit, ringkasan = text, syaratKlaim = steps, namaMall = mall, kotaLokasi = city,
    kategori = kategori, effortLevel = EffortLevel.GRATIS_MURNI, tanggalMulai = PromoDateParser.NOT_MENTIONED, tanggalBerakhir = ends,
    periodeTeks = "", kuotaInfo = "", statusStok = stock, sourceLinks = listOf(SourceLink("Threads", linkOf(id, author))), tags = tags,
    likeCount = likes, authorHandle = author, sourceChannel = channel, cachedSection = section,
    eventTimestampMillis = TUESDAY_NOON - ageHours * 3_600_000L, isInFeed = true, isSaved = false, savedAtMillis = null,
    expiresAtMillis = null, updatedAtMillis = TUESDAY_NOON
)

/** Postingan mentah dari Threads. */
internal fun post(
    text: String,
    author: String = "@akun",
    postedAt: Long = TUESDAY_NOON,
    channel: String = "PUBLIC",
    verified: Boolean = false,
    reply: String? = null
) = RawThreadPost(
    postId = "id_${text.hashCode()}", author = author, text = text, postUrl = linkOf("kode", author),
    publishedAtIso = MallHuntConstants.currentWibDateIso(postedAt), sourceMethod = "uji", takenAtMillis = postedAt,
    isAuthorVerified = verified, sourceChannel = channel, authorReplyNote = reply
)

/** Server palsu di belakang penjaga gratis: mencatat semua yang dikirim aplikasi. */
internal class RecordingServer(private val answer: (path: String, body: String) -> Pair<Int, String>) : Interceptor {
    class Sent(val host: String, val path: String, val body: String, val headers: Set<String>)

    val sent = mutableListOf<Sent>()

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val body = request.body?.let { b -> Buffer().also { b.writeTo(it) }.readUtf8() }.orEmpty()
        synchronized(sent) { sent += Sent(request.url.host, request.url.encodedPath, body, request.headers.names().map { it.lowercase() }.toSet()) }
        val (code, text) = answer(request.url.encodedPath, body)
        return Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(code).message("uji")
            .body(text.toResponseBody("application/json".toMediaType())).build()
    }
}
