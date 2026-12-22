package id.hpdealfinder.intel

import android.util.Log
import com.google.android.gms.tasks.Task
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import id.hpdealfinder.core.NewstCore
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private const val TAG = "IntelTranslator"

/**
 * Terjemahan ke Bahasa Indonesia sepenuhnya di HP dengan Google ML Kit:
 * gratis, tanpa API key, tanpa kuota, tetap jalan offline setelah model terunduh.
 * Model bahasa (~30 MB per bahasa) diunduh sekali, lalu dipakai ulang.
 */
class IntelTranslator {

    private val languageId by lazy { LanguageIdentification.getClient() }
    private val translators = mutableMapOf<String, Translator>()

    /** Kode BCP-47 ("en", "id", ...) atau "und" jika tidak yakin. */
    suspend fun identify(text: String): String = runCatching {
        languageId.identifyLanguage(text.take(400)).await()
    }.getOrDefault("und")

    fun isSupported(lang: String): Boolean = TranslateLanguage.fromLanguageTag(lang) != null

    suspend fun isModelDownloaded(lang: String): Boolean {
        val code = TranslateLanguage.fromLanguageTag(lang) ?: return false
        return runCatching {
            val manager = RemoteModelManager.getInstance()
            val idReady = manager.isModelDownloaded(TranslateRemoteModel.Builder(TranslateLanguage.INDONESIAN).build()).await()
            val srcReady = code == TranslateLanguage.ENGLISH ||
                manager.isModelDownloaded(TranslateRemoteModel.Builder(code).build()).await()
            idReady && srcReady
        }.getOrDefault(false)
    }

    /** Pastikan model tersedia; unduh bila diizinkan. */
    suspend fun ensureModel(lang: String, wifiOnly: Boolean): Boolean {
        val translator = translatorFor(lang) ?: return false
        val conditions = DownloadConditions.Builder().apply { if (wifiOnly) requireWifi() }.build()
        return runCatching { translator.downloadModelIfNeeded(conditions).await() }
            .onFailure { Log.w(TAG, "Model $lang belum bisa diunduh: ${it.message}") }
            .isSuccess
    }

    suspend fun translate(text: String, lang: String): String? {
        if (text.isBlank()) return text
        val translator = translatorFor(lang) ?: return null
        return runCatching { translator.translate(text).await() }
            .onFailure { Log.w(TAG, "Gagal menerjemahkan dari $lang: ${it.message}") }
            .getOrNull()
    }

    private fun translatorFor(lang: String): Translator? {
        val code = TranslateLanguage.fromLanguageTag(lang) ?: return null
        if (code == TranslateLanguage.INDONESIAN) return null
        return translators.getOrPut(code) {
            Translation.getClient(
                TranslatorOptions.Builder()
                    .setSourceLanguage(code)
                    .setTargetLanguage(TranslateLanguage.INDONESIAN)
                    .build()
            )
        }
    }

    fun close() {
        translators.values.forEach { runCatching { it.close() } }
        translators.clear()
        runCatching { languageId.close() }
    }
}

/** Await untuk Task Google Play tanpa dependensi tambahan. */
internal suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { value -> if (cont.isActive) cont.resume(value) }
    addOnFailureListener { error -> if (cont.isActive) cont.resumeWithException(error) }
    addOnCanceledListener { cont.cancel() }
}

/** Heuristik cepat sebelum ML Kit: teks yang jelas berbahasa Indonesia tidak perlu diproses. */
internal fun looksIndonesian(text: String): Boolean = NewstCore.viaRust(
    native = { NewstCore.nativeLooksIndonesian(text) },
    kotlin = { kotlinLooksIndonesian(text) }
)

/** Implementasi Kotlin (cadangan & acuan uji kesetaraan untuk versi Rust). */
internal fun kotlinLooksIndonesian(text: String): Boolean {
    val words = text.lowercase().split(Regex("[^a-z]+")).filter { it.isNotBlank() }
    if (words.size < 4) return false
    val markers = setOf("yang", "dan", "di", "ke", "dari", "untuk", "dengan", "ini", "itu", "akan", "tidak", "adalah", "pada", "bisa", "juga", "sudah")
    return words.count { it in markers }.toDouble() / words.size >= 0.12
}
