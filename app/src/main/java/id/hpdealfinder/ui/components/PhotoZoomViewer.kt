package id.hpdealfinder.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.compose.AsyncImagePainter
import coil.request.ImageRequest
import coil.size.Precision
import id.hpdealfinder.ui.icons.MhIcons
import net.engawapg.lib.zoomable.ZoomState
import net.engawapg.lib.zoomable.rememberZoomState
import net.engawapg.lib.zoomable.zoomable

/** Cukup tajam untuk membaca tulisan kecil di poster, tetapi tetap aman untuk memori HP. */
private const val ZOOM_IMAGE_PX = 2048

/**
 * Foto layar penuh: cubit atau ketuk dua kali untuk memperbesar, geser untuk foto lain.
 * Memakai jendela sendiri supaya gerakannya tidak bentrok dengan geser kartu 3D di layar baca.
 */
@Composable
fun PhotoZoomViewer(urls: List<String>, startIndex: Int, onDismiss: () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        val pager = rememberPagerState(initialPage = startIndex.coerceIn(urls.indices)) { urls.size }
        Box(Modifier.fillMaxSize().background(Color.Black).testTag("photo_zoom")) {
            HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
                val zoom = rememberZoomState(maxScale = 6f)
                // Foto yang ditinggalkan kembali ke ukuran semula.
                LaunchedEffect(pager.settledPage) { if (pager.settledPage != page) zoom.reset() }
                ZoomPhoto(urls[page], "Foto ${page + 1} dari ${urls.size}", zoom)
            }
            Surface(
                onClick = onDismiss,
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.6f),
                contentColor = Color.White,
                modifier = Modifier.align(Alignment.TopEnd).safeDrawingPadding().padding(12.dp).size(48.dp).testTag("btn_photo_close")
            ) {
                Box(contentAlignment = Alignment.Center) { Icon(MhIcons.Close, contentDescription = "Tutup foto") }
            }
            if (urls.size > 1) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color.Black.copy(alpha = 0.6f),
                    contentColor = Color.White,
                    modifier = Modifier.align(Alignment.BottomCenter).safeDrawingPadding().padding(16.dp)
                ) {
                    Text(
                        "${pager.currentPage + 1} / ${urls.size}",
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp).testTag("photo_position")
                    )
                }
            }
        }
    }
}

@Composable
internal fun ZoomPhoto(url: String, description: String, zoom: ZoomState) {
    val context = LocalContext.current
    val request = remember(url) {
        ImageRequest.Builder(context)
            .data(url)
            .size(ZOOM_IMAGE_PX)
            .precision(Precision.INEXACT)
            .addHeader("Referer", "https://www.threads.com/")
            .build()
    }
    var state by remember(url) { mutableStateOf<AsyncImagePainter.State>(AsyncImagePainter.State.Empty) }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.fillMaxSize().zoomable(zoom).testTag("zoom_photo")
    ) {
        AsyncImage(
            model = request,
            contentDescription = description,
            contentScale = ContentScale.Fit,
            onState = {
                state = it
                if (it is AsyncImagePainter.State.Success) zoom.setContentSize(it.painter.intrinsicSize)
            },
            modifier = Modifier.fillMaxSize()
        )
        when (state) {
            is AsyncImagePainter.State.Error ->
                Text("Foto gagal dimuat. Cek koneksi internet.", color = Color.White, style = MaterialTheme.typography.bodyMedium)
            is AsyncImagePainter.State.Success -> Unit
            else -> CircularProgressIndicator(color = Color.White)
        }
    }
}
