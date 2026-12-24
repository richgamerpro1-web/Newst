package id.hpdealfinder

import org.junit.rules.ExternalResource
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.ProxySelector
import java.net.SocketAddress
import java.net.URI

/**
 * Tes yang membuka aplikasi asli tidak boleh ikut membuka internet: hasilnya jadi tergantung jaringan, dan situs sumber
 * ikut terbebani setiap kali tes jalan. Semua sambungan diarahkan ke port lokal yang tertutup.
 * Pasang dengan `order = 0`, sebelum aturan yang membuka MainActivity.
 */
class OfflineRule : ExternalResource() {
    private var original: ProxySelector? = null

    override fun before() {
        original = ProxySelector.getDefault()
        ProxySelector.setDefault(object : ProxySelector() {
            override fun select(uri: URI) = listOf(Proxy(Proxy.Type.HTTP, InetSocketAddress("127.0.0.1", 1)))
            override fun connectFailed(uri: URI, address: SocketAddress, error: IOException) = Unit
        })
    }

    override fun after() = ProxySelector.setDefault(original)
}
