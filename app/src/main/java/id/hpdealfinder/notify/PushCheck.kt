package id.hpdealfinder.notify

import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import id.hpdealfinder.worker.PromoSyncWorker

/**
 * Pesan push hanya berarti "ada yang baru di situs resmi, silakan periksa". HP sendiri yang mengambil promonya dan
 * menyaringnya dengan wilayah tersimpan, jam tenang, dan batas per hari, jadi pengirim push tidak pernah tahu
 * wilayah atau minat pengguna. Tidak ada GPS di jalur ini.
 */
class PushService : FirebaseMessagingService() {
    override fun onMessageReceived(message: RemoteMessage) {
        if (PushCheck.isCheckRequest(message.data)) PromoSyncWorker.checkOfficialSoon(applicationContext)
    }

    /** Newst memakai topik umum, jadi token perangkat tidak perlu dikirim atau disimpan di mana pun. */
    override fun onNewToken(token: String) = Unit
}

object PushCheck {
    const val TOPIC = "cek_promo"

    fun isCheckRequest(data: Map<String, String>): Boolean = data["type"] == TOPIC

    /** Layanan push; dipisah supaya aturannya bisa diuji tanpa Firebase. */
    interface Channel {
        fun subscribe(onDone: (Boolean) -> Unit)
        fun unsubscribe(onDone: (Boolean) -> Unit)
    }

    /**
     * Berlangganan hanya selama pengguna ingin notifikasi promo baru dan Android mengizinkannya; selain itu tokennya dihapus.
     * Tanpa google-services.json atau tanpa layanan Google tidak terjadi apa-apa: pemeriksaan berkala tetap berjalan.
     */
    fun sync(context: Context, wanted: Boolean, channel: Channel? = firebase(context)) {
        if (channel == null) return
        val state = context.getSharedPreferences("push", Context.MODE_PRIVATE)
        if (state.getBoolean(SUBSCRIBED, false) == wanted) return
        val done = { ok: Boolean -> if (ok) state.edit().putBoolean(SUBSCRIBED, wanted).apply() }
        try {
            if (wanted) channel.subscribe(done) else channel.unsubscribe(done)
        } catch (e: Exception) {
            Log.w(TAG, "Push tidak tersedia: ${e.message}")
        }
    }

    private fun firebase(context: Context): Channel? {
        if (runCatching { FirebaseApp.getApps(context).isEmpty() }.getOrDefault(true)) return null
        val messaging = runCatching { FirebaseMessaging.getInstance() }.getOrNull() ?: return null
        return object : Channel {
            override fun subscribe(onDone: (Boolean) -> Unit) {
                messaging.isAutoInitEnabled = true
                messaging.subscribeToTopic(TOPIC).addOnCompleteListener { onDone(it.isSuccessful) }
            }

            override fun unsubscribe(onDone: (Boolean) -> Unit) {
                messaging.isAutoInitEnabled = false
                messaging.unsubscribeFromTopic(TOPIC).continueWithTask { messaging.deleteToken() }.addOnCompleteListener { onDone(it.isSuccessful) }
            }
        }
    }

    private const val TAG = "PushCheck"
    private const val SUBSCRIBED = "berlangganan"
}
