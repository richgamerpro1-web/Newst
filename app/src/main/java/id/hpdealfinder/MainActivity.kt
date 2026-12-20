package id.hpdealfinder

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import id.hpdealfinder.data.ai.configureAppCheck
import id.hpdealfinder.ui.MallHuntApp
import id.hpdealfinder.ui.RadarViewModel
import id.hpdealfinder.ui.glasmio.GlassAppearance
import id.hpdealfinder.ui.theme.MallHuntTheme

class MainActivity : ComponentActivity() {

    private val viewModel: RadarViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)

        enableEdgeToEdge()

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

    private fun handleShareIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
            if (sharedText.isNotBlank()) {
                viewModel.handleIncomingShareText(sharedText)
            }
        }
    }
}
