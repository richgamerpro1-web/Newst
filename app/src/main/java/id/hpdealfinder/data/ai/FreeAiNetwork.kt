package id.hpdealfinder.data.ai

import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

/** Request ditolak sebelum dikirim karena melanggar aturan "AI cloud gratis saja". */
class FreeOnlyViolationException(message: String) : IOException(message)

/**
 * Penjaga jaringan untuk AI tanpa akun: setiap request (termasuk setiap lompatan redirect)
 * hanya boleh ke host gratis yang dikenal dan tanpa kredensial apa pun. Redirect ke host lain
 * (mis. halaman berbayar/login) langsung diputus.
 */
class FreeOnlyInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val violation = FreeAiPolicy.keylessRequestViolation(
            host = request.url.host,
            headerNames = request.headers.names(),
            queryParamNames = request.url.queryParameterNames
        )
        if (violation != null) throw FreeOnlyViolationException(violation)
        return chain.proceed(request)
    }
}

object FreeAiHttp {
    /** Klien OkHttp khusus AI keyless. Jangan dipakai untuk host lain. */
    fun keylessClient(
        readTimeoutSeconds: Long = 15,
        callTimeoutSeconds: Long = 20,
        /**
         * Hanya untuk tes: penjawab palsu yang dipasang SETELAH penjaga, jadi setiap request tetap
         * diperiksa [FreeOnlyInterceptor] sebelum "dijawab".
         */
        testResponder: Interceptor? = null
    ): OkHttpClient {
        val guard = FreeOnlyInterceptor()
        val builder = OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(readTimeoutSeconds, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .callTimeout(callTimeoutSeconds, TimeUnit.SECONDS)
            .addInterceptor(guard)
        if (testResponder != null) builder.addInterceptor(testResponder)
        return builder.addNetworkInterceptor(guard).build()
    }
}

/**
 * Penjatah request AI tanpa akun, dipakai bersama oleh router ekstraksi dan chatbot (satu proses).
 * Batas gratis Pollinations berlaku per jaringan untuk semua model, jadi semua penyedia keyless
 * berbagi satu "slot": paling sering 1 request per [FreeAiPolicy.KEYLESS_MIN_INTERVAL_MS].
 */
object KeylessRateGate {
    private val nextAllowedAt = AtomicLong(0L)

    /** Waktu paling cepat request keyless berikutnya boleh dikirim. */
    fun nextAllowedAtMillis(): Long = nextAllowedAt.get()

    /** Ambil slot sekarang. false = harus menunggu sampai [nextAllowedAtMillis]. */
    fun tryAcquire(nowMillis: Long, intervalMs: Long = FreeAiPolicy.KEYLESS_MIN_INTERVAL_MS): Boolean {
        while (true) {
            val current = nextAllowedAt.get()
            if (nowMillis < current) return false
            if (nextAllowedAt.compareAndSet(current, nowMillis + intervalMs)) return true
        }
    }

    /** Penyedia minta menunggu (mis. "Please wait 44 seconds"): tahan semua request keyless sampai itu. */
    fun holdUntil(untilMillis: Long) {
        nextAllowedAt.accumulateAndGet(untilMillis) { a, b -> maxOf(a, b) }
    }

    /** Hanya untuk tes. */
    internal fun resetForTest() = nextAllowedAt.set(0L)
}
