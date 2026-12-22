package id.hpdealfinder

import id.hpdealfinder.data.scraper.ThreadsScraperService
import id.hpdealfinder.data.scraper.ThreadsSessionGuard
import id.hpdealfinder.intel.FeedParser
import okhttp3.Interceptor
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy
import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.concurrent.thread

/** Cookie login Threads tidak boleh sampai ke situs lain, apa pun bentuk tautannya. */
class ThreadsCookieSafetyTest {

    private val lookalikes = listOf(
        "https://situs-jahat.example/?r=threads.com",
        "https://situs-jahat.example/https://www.threads.com/@a/post/1",
        "https://threads.com.situs-jahat.example/@a/post/1",
        "https://www.threads.com@situs-jahat.example/@a/post/1",
        "https://situs-jahat.example#https://www.threads.com/",
        "https://bukanthreads.com/@a/post/1",
        "https://l.threads.com/?u=https://situs-jahat.example",
        "threads.com"
    )

    @Test
    fun onlyRealThreadsHostsCountAsThreadsLinks() {
        listOf(
            "https://www.threads.com/@a/post/ABC", "https://threads.com/@a", "https://www.threads.net/@a/post/ABC?xmt=1",
            "http://threads.net/@a", " https://WWW.Threads.com/@a "
        ).forEach { assertTrue(it, ThreadsSessionGuard.isThreadsUrl(it)) }
        lookalikes.forEach { assertFalse(it, ThreadsSessionGuard.isThreadsUrl(it)) }
    }

    @Test
    fun lookalikeLinksAreRefusedBeforeAnyRequest() {
        val scraper = ThreadsScraperService(context = null)
        lookalikes.forEach {
            assertEquals(it, "Tautan ini bukan dari Threads.", scraper.fetchSinglePublicPostUrl(it).exceptionOrNull()?.message)
        }
    }

    @Test
    fun cookieIsKeptForThreadsAndRemovedForEveryoneElse() {
        assertEquals("sessionid=rahasia", cookieReaching("https://www.threads.com/@a"))
        assertEquals("sessionid=rahasia", cookieReaching("https://www.threads.net/@a"))
        listOf("http://www.threads.com/@a", "https://situs-jahat.example/", "https://www.threads.com.situs-jahat.example/")
            .forEach { assertNull(it, cookieReaching(it)) }
    }

    /** Memakai klien asli: server pertama mengalihkan ke server kedua, keduanya bukan Threads. */
    @Test
    fun scraperClientDropsCookieAlsoAfterRedirect() {
        val requests = CopyOnWriteArrayList<String>()
        ServerSocket(0, 5, InetAddress.getByName("127.0.0.1")).use { server ->
            val base = "http://127.0.0.1:${server.localPort}"
            val worker = thread(isDaemon = true) {
                repeat(2) { i ->
                    server.accept().use { socket ->
                        val reader = socket.getInputStream().bufferedReader()
                        requests += generateSequence { reader.readLine() }.takeWhile { it.isNotEmpty() }.joinToString("\n")
                        val head = if (i == 0) "302 Found\r\nLocation: $base/tujuan" else "200 OK"
                        socket.getOutputStream().write("HTTP/1.1 $head\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray())
                    }
                }
            }
            val request = Request.Builder().url("$base/awal").header("Cookie", "sessionid=rahasia").build()
            ThreadsScraperService(context = null).client.newCall(request).execute().use { assertEquals(200, it.code) }
            worker.join(5_000)
        }
        assertEquals(2, requests.size)
        requests.forEach { assertFalse(it, it.contains("rahasia")) }
    }

    /** Feed jebakan: ribuan tag bertumpuk dengan namespace berbeda (pola CVE-2026-75140). Menjaga pembaruan jsoup berikutnya. */
    @Test(timeout = 20_000)
    fun deeplyNestedNamespaceFeedDoesNotExhaustMemory() {
        val depth = 30_000
        val bomb = buildString {
            append("<rss><channel><item><title>Judul</title><link>https://example.com/a</link></item>")
            repeat(depth) { append("<n$it:x xmlns:n$it=\"urn:$it\">") }
        }
        assertEquals("Judul", FeedParser.parse(bomb, "https://example.com/feed.xml").single().title)
    }

    private fun cookieReaching(url: String): String? {
        var sent: Request? = null
        val original = Request.Builder().url(url).header("Cookie", "sessionid=rahasia").build()
        val chain = Proxy.newProxyInstance(javaClass.classLoader, arrayOf(Interceptor.Chain::class.java)) { _, method, args ->
            when (method.name) {
                "request" -> original
                "proceed" -> {
                    sent = args[0] as Request
                    Response.Builder().request(sent!!).protocol(Protocol.HTTP_1_1).code(200).message("OK").build()
                }
                else -> error(method.name)
            }
        } as Interceptor.Chain
        ThreadsSessionGuard.intercept(chain)
        return sent!!.header("Cookie")
    }
}
