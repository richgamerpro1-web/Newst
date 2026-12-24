package id.hpdealfinder

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import id.hpdealfinder.data.ai.configureAppCheck
import id.hpdealfinder.notify.PromoNotifier
import id.hpdealfinder.ui.MallHuntApp
import id.hpdealfinder.ui.RadarViewModel
import id.hpdealfinder.ui.glasmio.GlassAppearance
import id.hpdealfinder.ui.intro.NewstIntro
import id.hpdealfinder.ui.motion.SmoothnessMonitor
import id.hpdealfinder.ui.theme.MallHuntTheme

class MainActivity : ComponentActivity() {

    private val viewModel: RadarViewModel by viewModels()
    private val smoothness by lazy { SmoothnessMonitor(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        PromoNotifier.ensureChannels(this)
        requestNotificationPermissionOnce()

        handleShareIntent(intent)

        setContent {
            val themeConfig by remember(viewModel) {
                viewModel.screenState
                    .map { s ->
                        Triple(
                            s.prefs.themeMode,
                            GlassAppearance(
                                liquidGlassEnabled = s.prefs.liquidGlassEnabled,
                                reduceTransparency = s.prefs.reduceTransparency,
                                glassDiffusion = s.prefs.glassDiffusion
                            ),
                            s.prefs.autoLiteMode
                        )
                    }
                    .distinctUntilChanged()
            }.collectAsStateWithLifecycle(
                initialValue = Triple(
                    viewModel.screenState.value.prefs.themeMode,
                    GlassAppearance(),
                    viewModel.screenState.value.prefs.autoLiteMode
                )
            )
            val autoLite = themeConfig.third
            LifecycleStartEffect(autoLite) {
                if (autoLite) smoothness.start() else smoothness.reset()
                onStopOrDispose { smoothness.stop() }
            }
            MallHuntTheme(
                themeMode = themeConfig.first,
                glassAppearance = themeConfig.second.copy(liteMode = autoLite && smoothness.struggling)
            ) {
                // Intro pembuka sekali per peluncuran; aplikasi sudah dimuat di bawahnya.
                var introDone by rememberSaveable { mutableStateOf(false) }
                Box(Modifier.fillMaxSize()) {
                    MallHuntApp(viewModel = viewModel)
                    if (!introDone) NewstIntro(onFinished = { introDone = true })
                }
            }
        }
    }

    /** Lokasi hanya boleh dibaca di antara onStart dan onStop. */
    override fun onStart() {
        super.onStart()
        viewModel.smart.onAppVisible()
    }

    override fun onStop() {
        viewModel.smart.onAppHidden()
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleShareIntent(intent)
    }

    /** Android 13+: minta izin notifikasi satu kali saja, tidak mengganggu di setiap pembukaan. */
    private fun requestNotificationPermissionOnce() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) return
        val store = getSharedPreferences("mallhunt_permissions", Context.MODE_PRIVATE)
        if (store.getBoolean("asked_post_notifications", false)) return
        store.edit().putBoolean("asked_post_notifications", true).apply()
        ActivityCompat.requestPermissions(
            this,
            arrayOf(Manifest.permission.POST_NOTIFICATIONS),
            REQUEST_CODE_NOTIFICATIONS
        )
    }

    private companion object {
        const val REQUEST_CODE_NOTIFICATIONS = 7301
    }

    private fun handleShareIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
            if (sharedText.isNotBlank()) {
                viewModel.handleIncomingShareText(sharedText)
            }
        }
    }
}
