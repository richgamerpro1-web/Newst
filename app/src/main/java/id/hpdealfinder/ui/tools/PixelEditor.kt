package id.hpdealfinder.ui.tools

import android.annotation.SuppressLint
import android.app.AlertDialog
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.InputType
import android.util.Base64
import android.util.Log
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.JsPromptResult
import android.webkit.RenderProcessGoneDetail
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.EditText
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.WebViewAssetLoader
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val TAG = "PixelEditor"
private const val HOST = WebViewAssetLoader.DEFAULT_DOMAIN
private const val PAGE = "https://$HOST/assets/pixcil/index.html"

/** Draf gambar terakhir. Ditulis lewat berkas sementara supaya aplikasi yang mati mendadak tidak merusak draf lama. */
internal class PixelDraftStore(filesDir: File) {
    val dir = File(filesDir, "pixel")
    private val file = File(dir, "draft.png")

    @Synchronized
    fun save(png: ByteArray): Boolean = try {
        dir.mkdirs()
        val temp = File(dir, "draft.tmp")
        temp.writeBytes(png)
        temp.renameTo(file)
    } catch (e: IOException) {
        Log.w(TAG, "Draf tidak tersimpan", e)
        false
    }

    @Synchronized
    fun clear() {
        file.delete()
    }
}

private val PNG_HEADER = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)

/** Isi PNG dari halaman editor; null bila bukan base64 atau bukan PNG. */
internal fun decodePng(base64: String): ByteArray? {
    val bytes = try {
        Base64.decode(base64, Base64.DEFAULT)
    } catch (_: IllegalArgumentException) {
        return null
    }
    return bytes.takeIf { it.size > PNG_HEADER.size && PNG_HEADER.indices.all { i -> it[i] == PNG_HEADER[i] } }
}

internal fun pixelFileName(nowMillis: Long): String = "pixel-" + SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date(nowMillis)) + ".png"

/** Panggilan dari JavaScript. Dijalankan WebView di thread latar, bukan thread utama. */
private class PixelBridge(
    private val draft: PixelDraftStore,
    private val onPng: (ByteArray) -> Unit,
    private val onFailed: (String) -> Unit
) {
    @JavascriptInterface
    fun ready() = Unit

    @JavascriptInterface
    fun saveDraft(base64: String) {
        decodePng(base64)?.let(draft::save)
    }

    @JavascriptInterface
    fun clearDraft() = draft.clear()

    @JavascriptInterface
    fun savePng(base64: String) {
        decodePng(base64)?.let(onPng)
    }

    @JavascriptInterface
    fun failed(message: String) = onFailed(message)
}

/** Editor pixel art Pixcil (MIT/Apache-2.0) dari assets, tanpa internet. */
@Composable
internal fun PixelEditorPage(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val draft = remember(context) { PixelDraftStore(context.applicationContext.filesDir) }
    var session by remember { mutableIntStateOf(0) }
    var failed by remember { mutableStateOf(false) }
    var askNew by remember { mutableStateOf(false) }
    var web by remember { mutableStateOf<WebView?>(null) }
    val pendingOpen = remember { arrayOfNulls<ValueCallback<Array<Uri>>>(1) }
    val pendingSave = remember { arrayOfNulls<ByteArray>(1) }

    fun save(png: ByteArray, target: Uri?) {
        scope.launch {
            val saved = try {
                withContext(Dispatchers.IO) {
                    if (target != null) writePng(context, target, png)
                    else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) saveToGallery(context, png)
                    else throw IOException("Butuh lokasi simpan")
                }
                true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Gambar tidak tersimpan", e)
                false
            }
            val text = when {
                !saved -> "Gambar gagal disimpan"
                target != null -> "Gambar tersimpan"
                else -> "Tersimpan di galeri: Pictures/MallHunt"
            }
            Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
        }
    }

    val openPng = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        pendingOpen[0]?.onReceiveValue(if (uri != null) arrayOf(uri) else null)
        pendingOpen[0] = null
    }
    // Android 9 ke bawah: pengguna memilih lokasinya sendiri, jadi tidak perlu izin penyimpanan.
    val createPng = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
        val png = pendingSave[0]
        pendingSave[0] = null
        if (uri != null && png != null) save(png, uri)
    }

    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp)) {
            Text("Draf tersimpan otomatis", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            TextButton(onClick = { askNew = true }, enabled = !failed, modifier = Modifier.testTag("btn_pixel_new")) { Text("Kanvas baru") }
        }
        if (failed) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically), modifier = Modifier.fillMaxSize().padding(24.dp)) {
                Text(
                    "Editor tidak bisa dibuka. Perbarui \"Android System WebView\" di Play Store, lalu coba lagi.",
                    style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onBackground, textAlign = TextAlign.Center
                )
                ToolButton("Coba lagi", onClick = { failed = false; session++ })
            }
        } else {
            Box(Modifier.fillMaxSize().clipToBounds()) {
                key(session) {
                    AndroidView(
                        factory = { ctx ->
                            val view = WebView(ctx)
                            fun onMain(action: () -> Unit) = view.post(action)
                            val bridge = PixelBridge(
                                draft = draft,
                                onPng = { png ->
                                    onMain {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) save(png, null) else {
                                            pendingSave[0] = png
                                            createPng.launch(pixelFileName(System.currentTimeMillis()))
                                        }
                                    }
                                },
                                onFailed = { message ->
                                    Log.w(TAG, "Editor gagal: $message")
                                    onMain { failed = true }
                                }
                            )
                            view.setUp(
                                bridge = bridge,
                                draftDir = draft.dir,
                                onPick = { callback ->
                                    pendingOpen[0]?.onReceiveValue(null)
                                    pendingOpen[0] = callback
                                    openPng.launch("image/png")
                                },
                                onGone = { failed = true }
                            )
                            view.loadUrl(PAGE)
                            web = view
                            view
                        },
                        onRelease = { view ->
                            if (web === view) web = null
                            pendingOpen[0]?.onReceiveValue(null)
                            pendingOpen[0] = null
                            // Goresan terakhir disimpan dulu, baru WebView dibuang. Halaman yang sudah mati tidak akan menjawab.
                            if (failed) view.destroy() else view.evaluateJavascript("window.flushDraft && flushDraft()") { view.destroy() }
                        },
                        modifier = Modifier.fillMaxSize().testTag("pixel_editor")
                    )
                }
            }
        }
    }

    if (askNew) {
        AlertDialog(
            onDismissRequest = { askNew = false },
            title = { Text("Mulai kanvas baru?") },
            text = { Text("Draf sekarang akan dihapus. Simpan dulu gambarnya kalau masih mau dipakai.") },
            confirmButton = {
                TextButton(onClick = { askNew = false; web?.evaluateJavascript("newDrawing()", null) }, modifier = Modifier.testTag("btn_pixel_new_ok")) { Text("Hapus & mulai baru") }
            },
            dismissButton = { TextButton(onClick = { askNew = false }) { Text("Batal") } }
        )
    }
}

@SuppressLint("SetJavaScriptEnabled")
private fun WebView.setUp(
    bridge: PixelBridge,
    draftDir: File,
    onPick: (ValueCallback<Array<Uri>>) -> Unit,
    onGone: () -> Unit
) {
    layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
    draftDir.mkdirs()
    val assets = WebViewAssetLoader.Builder()
        .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(context))
        .addPathHandler("/draft/", WebViewAssetLoader.InternalStoragePathHandler(context, draftDir))
        .build()
    settings.javaScriptEnabled = true
    settings.allowFileAccess = false
    settings.setSupportZoom(false)
    settings.textZoom = 100
    isVerticalScrollBarEnabled = false
    isHorizontalScrollBarEnabled = false
    addJavascriptInterface(bridge, "MallHuntPixel")
    webViewClient = object : WebViewClient() {
        // Hanya berkas lokal yang dilayani; permintaan lain dijawab kosong supaya editor tidak pernah ke internet.
        override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
            // blob: dan data: tidak punya host dan tidak menyentuh jaringan.
            if (request.url.scheme != "https" && request.url.scheme != "http") return null
            return assets.shouldInterceptRequest(request.url)
                ?: WebResourceResponse("text/plain", "utf-8", 404, "Not Found", emptyMap(), ByteArrayInputStream(ByteArray(0)))
        }

        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean = request.url.host != HOST

        override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
            onGone()
            return true
        }
    }
    webChromeClient = object : WebChromeClient() {
        override fun onJsPrompt(view: WebView, url: String, message: String, defaultValue: String?, result: JsPromptResult): Boolean {
            val input = EditText(view.context).apply {
                // Teks biasa karena ukuran boleh ditulis "32x48".
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
                setText(defaultValue.orEmpty())
            }
            AlertDialog.Builder(view.context)
                .setTitle(message)
                .setView(input)
                .setPositiveButton("OK") { _, _ -> result.confirm(input.text.toString().trim()) }
                .setNegativeButton("Batal") { _, _ -> result.cancel() }
                .setOnCancelListener { result.cancel() }
                .show()
            return true
        }

        override fun onShowFileChooser(view: WebView, callback: ValueCallback<Array<Uri>>, params: FileChooserParams): Boolean {
            onPick(callback)
            return true
        }
    }
}

private fun writePng(context: Context, target: Uri, png: ByteArray) {
    val out = context.contentResolver.openOutputStream(target) ?: throw IOException("Lokasi tidak bisa ditulis")
    out.use { it.write(png) }
}

@RequiresApi(Build.VERSION_CODES.Q)
private fun saveToGallery(context: Context, png: ByteArray) {
    val resolver = context.contentResolver
    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, pixelFileName(System.currentTimeMillis()))
        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
        put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/MallHunt")
        put(MediaStore.Images.Media.IS_PENDING, 1)
    }
    val uri = resolver.insert(MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values)
        ?: throw IOException("Galeri menolak gambar")
    try {
        writePng(context, uri, png)
        resolver.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
    } catch (e: Exception) {
        resolver.delete(uri, null, null)
        throw e
    }
}
