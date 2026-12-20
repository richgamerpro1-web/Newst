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
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import id.hpdealfinder.data.ai.configureAppCheck
import id.hpdealfinder.notify.PromoNotifier
import id.hpdealfinder.ui.MallHuntApp
import id.hpdealfinder.ui.RadarViewModel
import id.hpdealfinder.ui.glasmio.GlassAppearance
import id.hpdealfinder.ui.theme.MallHuntTheme

class MainActivity : ComponentActivity() {

    private val viewModel: RadarViewModel by viewModels()

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (!granted) {
                viewModel.showMessage("Notifikasi promo dimatikan. Bisa diaktifkan lagi di pengaturan Android.")
            }
        }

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
                            Unit
                        )
                    }
                    .distinctUntilChanged()
            }.collectAsStateWithLifecycle(
                initialValue = Triple(
                    viewModel.screenState.value.prefs.themeMode,
                    GlassAppearance(),
                    Unit
                )
            )
            MallHuntTheme(
                themeMode = themeConfig.first,
                glassAppearance = themeConfig.second
            ) {
                MallHuntApp(viewModel = viewModel)
            }
        }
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
        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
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
