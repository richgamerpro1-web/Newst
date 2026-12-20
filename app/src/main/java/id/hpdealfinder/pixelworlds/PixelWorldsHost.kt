package id.hpdealfinder.pixelworlds

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import id.hpdealfinder.pixelworlds.core.performance.PerformanceGovernor
import id.hpdealfinder.pixelworlds.core.renderer.LocalSpriteLoader
import id.hpdealfinder.pixelworlds.core.renderer.SpriteSheetLoader
import id.hpdealfinder.pixelworlds.data.settings.SettingsStore
import id.hpdealfinder.pixelworlds.feature.challenge.ChallengeScreen
import id.hpdealfinder.pixelworlds.feature.characterworld.CharacterWorldScreen
import id.hpdealfinder.pixelworlds.feature.herofeed.HeroFeedScreen
import id.hpdealfinder.pixelworlds.feature.notices.ThirdPartyNoticesScreen
import id.hpdealfinder.pixelworlds.feature.selection.CharacterSelectionScreen
import id.hpdealfinder.pixelworlds.feature.settings.SettingsScreen
import id.hpdealfinder.pixelworlds.feature.vfxlab.VfxLabScreen

object PixelWorldRoutes {
    const val FEED = "feed"
    const val CHARACTERS = "characters"
    const val SETTINGS = "settings"
    const val NOTICES = "notices"
    const val WORLD = "world/{characterId}"
    const val VFX_LAB = "vfx_lab/{characterId}"
    const val CHALLENGE = "challenge/{characterId}"

    fun world(characterId: String) = "world/$characterId"
    fun vfxLab(characterId: String) = "vfx_lab/$characterId"
    fun challenge(characterId: String) = "challenge/$characterId"
}

@Composable
fun PixelWorldsHost(
    initialCharacterId: String? = null,
    onExit: () -> Unit
) {
    val context = LocalContext.current
    val settingsStore = remember(context) { SettingsStore(context.applicationContext) }
    val governor = remember { PerformanceGovernor() }
    val spriteLoader = remember(context) { SpriteSheetLoader(context.applicationContext) }
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route

    val startDest = remember(initialCharacterId) {
        if (initialCharacterId != null) PixelWorldRoutes.world(initialCharacterId)
        else PixelWorldRoutes.CHARACTERS
    }

    val isTopTab = currentRoute == PixelWorldRoutes.FEED ||
        currentRoute == PixelWorldRoutes.CHARACTERS ||
        currentRoute == PixelWorldRoutes.SETTINGS

    BackHandler(enabled = currentRoute == startDest) {
        onExit()
    }

    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    CompositionLocalProvider(LocalSpriteLoader provides spriteLoader) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color(0xFF0E1018),
            contentColor = Color.White
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF0E1018))
            ) {
                if (isTopTab) {
                    Surface(
                        color = Color(0xFF151824),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = topInset)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            TextButton(
                                onClick = onExit,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("btn_pw_exit_mallhunt")
                            ) {
                                Text("< RADAR", color = Color(0xFFFF9070), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                TabButton(
                                    label = "HEROES",
                                    selected = currentRoute == PixelWorldRoutes.CHARACTERS,
                                    tag = "tab_pw_heroes"
                                ) {
                                    nav.navigate(PixelWorldRoutes.CHARACTERS) {
                                        launchSingleTop = true
                                    }
                                }
                                TabButton(
                                    label = "FEED",
                                    selected = currentRoute == PixelWorldRoutes.FEED,
                                    tag = "tab_pw_feed"
                                ) {
                                    nav.navigate(PixelWorldRoutes.FEED) {
                                        launchSingleTop = true
                                    }
                                }
                                TabButton(
                                    label = "SETS",
                                    selected = currentRoute == PixelWorldRoutes.SETTINGS,
                                    tag = "tab_pw_settings"
                                ) {
                                    nav.navigate(PixelWorldRoutes.SETTINGS) {
                                        launchSingleTop = true
                                    }
                                }
                            }
                        }
                    }
                }

                NavHost(
                    navController = nav,
                    startDestination = if (initialCharacterId != null) PixelWorldRoutes.WORLD else PixelWorldRoutes.CHARACTERS,
                    modifier = Modifier
                        .weight(1f)
                        .padding(bottom = if (isTopTab) bottomInset else 0.dp)
                ) {
                    composable(PixelWorldRoutes.CHARACTERS) {
                        CharacterSelectionScreen(
                            settingsStore = settingsStore,
                            onSelectWorld = { id -> nav.navigate(PixelWorldRoutes.world(id)) },
                            onOpenLab = { id -> nav.navigate(PixelWorldRoutes.vfxLab(id)) }
                        )
                    }
                    composable(PixelWorldRoutes.FEED) {
                        HeroFeedScreen(
                            settingsStore = settingsStore,
                            governor = governor,
                            onOpenWorld = { id -> nav.navigate(PixelWorldRoutes.world(id)) },
                            onOpenLab = { id -> nav.navigate(PixelWorldRoutes.vfxLab(id)) }
                        )
                    }
                    composable(PixelWorldRoutes.SETTINGS) {
                        SettingsScreen(
                            settingsStore = settingsStore,
                            governor = governor,
                            onOpenNotices = { nav.navigate(PixelWorldRoutes.NOTICES) }
                        )
                    }
                    composable(PixelWorldRoutes.NOTICES) {
                        Column(modifier = Modifier.padding(top = topInset, bottom = bottomInset)) {
                            ThirdPartyNoticesScreen(onBack = { nav.popBackStack() })
                        }
                    }
                    composable(
                        route = PixelWorldRoutes.WORLD,
                        arguments = listOf(navArgument("characterId") { type = NavType.StringType; defaultValue = initialCharacterId ?: "character_01" })
                    ) { entry ->
                        val id = entry.arguments?.getString("characterId") ?: (initialCharacterId ?: "character_01")
                        CharacterWorldScreen(
                            characterId = id,
                            settingsStore = settingsStore,
                            governor = governor,
                            onBack = {
                                if (!nav.popBackStack()) onExit()
                            },
                            onOpenLab = { nav.navigate(PixelWorldRoutes.vfxLab(id)) },
                            onOpenChallenge = { nav.navigate(PixelWorldRoutes.challenge(id)) }
                        )
                    }
                    composable(
                        route = PixelWorldRoutes.VFX_LAB,
                        arguments = listOf(navArgument("characterId") { type = NavType.StringType })
                    ) { entry ->
                        val id = entry.arguments?.getString("characterId") ?: "character_01"
                        Column(modifier = Modifier.padding(top = topInset, bottom = bottomInset)) {
                            VfxLabScreen(
                                characterId = id,
                                governor = governor,
                                onBack = { nav.popBackStack() }
                            )
                        }
                    }
                    composable(
                        route = PixelWorldRoutes.CHALLENGE,
                        arguments = listOf(navArgument("characterId") { type = NavType.StringType })
                    ) { entry ->
                        val id = entry.arguments?.getString("characterId") ?: "character_01"
                        ChallengeScreen(
                            characterId = id,
                            onBack = { nav.popBackStack() }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TabButton(
    label: String,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit
) {
    TextButton(
        onClick = onClick,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag(tag)
    ) {
        Text(
            text = label,
            color = if (selected) Color(0xFF7AE2FF) else Color(0xFF9EA8BC),
            fontFamily = FontFamily.Monospace,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            fontSize = 11.sp
        )
    }
}
