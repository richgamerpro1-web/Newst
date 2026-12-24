package id.hpdealfinder.discovery

import android.content.Context
import android.util.Log
import id.hpdealfinder.data.MallHuntConstants
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Mengambil mall, sumber resmi, tenant, kata kunci wilayah, dan bobot peringkat terbaru dari repositori Newst, supaya
 * datanya bisa bertambah tanpa rilis aplikasi. Yang dikirim hanya permintaan berkas publik, tanpa data pengguna.
 *
 * Katalog baru dipakai hanya bila semua berkasnya lolos pemeriksaan. Selain itu katalog lama tetap berlaku.
 */
class CatalogUpdater(
    private val context: Context,
    private val installId: Long = SmartCatalog.installId(context),
    private val fetch: (name: String, etag: String?) -> Fetched = ::download
) {
    /** [text] null = tidak berubah sejak [etag] terakhir. */
    class Fetched(val text: String?, val etag: String?)

    enum class Outcome { NOT_DUE, UNCHANGED, UPDATED, REJECTED, FAILED }

    @Serializable
    private data class Status(
        val installId: Long = -1L,
        val attemptedAtMillis: Long = 0L,
        val succeeded: Boolean = false,
        val etags: Map<String, String> = emptyMap()
    )

    private val dir get() = SmartCatalog.updateDir(context)
    private val statusFile get() = File(dir, "status.json")

    suspend fun updateIfDue(nowMillis: Long = System.currentTimeMillis()): Outcome = lock.withLock {
        withContext(Dispatchers.IO) {
            val last = readStatus()
            val gap = if (last.succeeded) CHECK_EVERY_MILLIS else RETRY_AFTER_MILLIS
            if (nowMillis - last.attemptedAtMillis in 0 until gap) return@withContext Outcome.NOT_DUE
            val outcome = try {
                update(last, nowMillis)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Katalog belum bisa diperbarui: ${e.message}")
                Outcome.FAILED
            }
            if (outcome == Outcome.FAILED) writeStatus(last.copy(installId = installId, attemptedAtMillis = nowMillis, succeeded = false))
            outcome
        }
    }

    private fun update(last: Status, nowMillis: Long): Outcome {
        val fetched = SmartCatalog.UPDATABLE.associateWith { name -> fetch(name, last.etags[name]) }
        // Katalog yang ditolak tidak diunduh lagi sampai berkasnya berubah, jadi ETag-nya tetap dicatat.
        val status = Status(
            installId, nowMillis, succeeded = true,
            etags = fetched.mapNotNull { (name, file) -> (file.etag ?: last.etags[name])?.let { name to it } }.toMap()
        )
        val changed = fetched.mapNotNull { (name, file) -> file.text?.let { name to it } }.toMap()
        if (changed.isEmpty()) {
            writeStatus(status)
            return Outcome.UNCHANGED
        }

        val active = SmartCatalog.activeUpdate(context, installId)
        val files = SmartCatalog.UPDATABLE.mapNotNull { name ->
            (changed[name] ?: active?.let { File(it, name) }?.takeIf { it.isFile }?.readText())?.let { name to it }
        }.toMap()
        val reason = rejection(files)
        if (reason != null) {
            Log.w(TAG, "Katalog baru ditolak: $reason")
            writeStatus(status)
            return Outcome.REJECTED
        }
        install(files)
        writeStatus(status)
        SmartCatalog.invalidate()
        return Outcome.UPDATED
    }

    /** Alasan menolak, atau null bila aman dipakai. */
    private fun rejection(files: Map<String, String>): String? {
        files.forEach { (name, text) ->
            val version = Json.parseToJsonElement(text).jsonObject["version"]?.jsonPrimitive?.int ?: 1
            if (version > FORMAT_VERSION) return "$name memakai format $version yang belum dikenal versi aplikasi ini"
        }
        val bundled = SmartCatalog.from { SmartCatalog.asset(context, it) }
        val updated = SmartCatalog.from { files[it] ?: SmartCatalog.asset(context, it) }
        updated.problems().firstOrNull()?.let { return it }
        // Wilayah yang mungkin sudah dipilih pengguna tidak boleh hilang.
        bundled.regions.regions.firstOrNull { updated.regions[it.id] == null }?.let { return "wilayah ${it.id} hilang" }
        if (updated.malls.malls.size < bundled.malls.malls.size / 2) return "daftar mall terpotong"
        return null
    }

    private fun install(files: Map<String, String>) {
        val staged = File(dir, "baru").apply { deleteRecursively(); mkdirs() }
        files.forEach { (name, text) -> File(staged, name).writeText(text) }
        File(staged, SmartCatalog.INSTALL_MARK).writeText(installId.toString())
        val active = File(dir, SmartCatalog.ACTIVE_DIR)
        // Bila terhenti di tengah, folder aktif tidak ada dan katalog bawaan APK yang dipakai.
        active.deleteRecursively()
        if (!staged.renameTo(active)) throw IOException("tidak bisa menyimpan katalog")
    }

    /** Setelah aplikasi diperbarui, katalog bawaannya bisa lebih baru daripada unduhan lama: mulai dari nol. */
    private fun readStatus(): Status =
        runCatching { Json.decodeFromString<Status>(statusFile.readText()) }.getOrNull()?.takeIf { it.installId == installId } ?: Status()

    private fun writeStatus(status: Status) {
        dir.mkdirs()
        statusFile.writeText(Json.encodeToString(Status.serializer(), status))
    }

    companion object {
        private const val TAG = "CatalogUpdater"
        private const val BASE_URL = "https://raw.githubusercontent.com/richgamerpro1-web/Newst/main/app/src/main/assets/smartfeed/"
        private const val FORMAT_VERSION = 1
        private const val CHECK_EVERY_MILLIS = MallHuntConstants.MILLIS_PER_DAY
        private const val RETRY_AFTER_MILLIS = 3 * MallHuntConstants.MILLIS_PER_HOUR
        private const val MAX_BYTES = 1_000_000L
        private val lock = Mutex()

        private val client by lazy { OkHttpClient.Builder().callTimeout(20, TimeUnit.SECONDS).build() }

        private fun download(name: String, etag: String?): Fetched {
            val request = Request.Builder().url(BASE_URL + name).apply { etag?.let { header("If-None-Match", it) } }.build()
            return client.newCall(request).execute().use { response ->
                if (response.code == 304) return@use Fetched(null, etag)
                val body = response.body
                if (!response.isSuccessful || body == null) throw IOException("$name: HTTP ${response.code}")
                if (body.source().request(MAX_BYTES + 1)) throw IOException("$name terlalu besar")
                Fetched(body.string(), response.header("ETag"))
            }
        }
    }
}
