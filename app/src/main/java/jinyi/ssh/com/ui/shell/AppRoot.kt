package jinyi.ssh.com.ui.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import jinyi.ssh.com.data.AppContainer
import jinyi.ssh.com.data.model.AppearancePreferences
import jinyi.ssh.com.ui.hosts.HostDetailScreen
import jinyi.ssh.com.ui.hosts.HostEditScreen
import jinyi.ssh.com.ui.hosts.HostListScreen
import jinyi.ssh.com.ui.keys.KeyManagerScreen
import jinyi.ssh.com.ui.navigation.AppRoute
import jinyi.ssh.com.ui.session.TerminalScreen
import jinyi.ssh.com.ui.settings.AppearanceSettingsScreen
import jinyi.ssh.com.ui.settings.AppearanceViewModel
import jinyi.ssh.com.ui.sftp.SftpScreen
import top.yukonga.miuix.kmp.basic.NavigationBar
import top.yukonga.miuix.kmp.basic.NavigationBarItem
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.io.File

private val TAB_LABELS = listOf("主机", "密钥", "设置")

@Composable
fun AppRoot(
    container: AppContainer,
    appearanceVm: AppearanceViewModel,
    preferences: AppearancePreferences
) {
    val navController = rememberNavController()
    val backdrop = rememberLayerBackdrop()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route.orEmpty()
    val showBottomBar = currentRoute == AppRoute.Hosts.route ||
        currentRoute == AppRoute.Keys.route ||
        currentRoute == AppRoute.Settings.route

    val tabIcons = listOf(Icons.Outlined.Dns, Icons.Outlined.Key, Icons.Outlined.Tune)
    val selected = when (currentRoute) {
        AppRoute.Keys.route -> 1
        AppRoute.Settings.route -> 2
        else -> 0
    }

    val skin = remember(backdrop, preferences) {
        val wallpaper = preferences.wallpaperUri
        AppSkin(
            backdrop = backdrop,
            glassEnabled = preferences.glassEnabled,
            blurRadius = preferences.blurRadius,
            glassAlpha = preferences.glassAlpha,
            wallpaperPath = wallpaper,
            hasWallpaper = !wallpaper.isNullOrBlank() && File(wallpaper).exists(),
            hideHostAddress = preferences.hideHostAddress
        )
    }

    CompositionLocalProvider(LocalAppSkin provides skin) {
        // Base fill only: each screen paints the real background inside its own backdrop layer, so
        // painting the wallpaper here too would just be an extra full-screen draw.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MiuixTheme.colorScheme.background)
        ) {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = Color.Transparent,
                bottomBar = {
                    if (showBottomBar) {
                        BlurredBar {
                            NavigationBar(
                                color = Color.Transparent,
                                showDivider = false
                            ) {
                                TAB_LABELS.forEachIndexed { index, label ->
                                    NavigationBarItem(
                                        selected = selected == index,
                                        onClick = {
                                            val target = when (index) {
                                                0 -> AppRoute.Hosts.route
                                                1 -> AppRoute.Keys.route
                                                else -> AppRoute.Settings.route
                                            }
                                            navController.navigate(target) {
                                                popUpTo(AppRoute.Hosts.route) { saveState = true }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        },
                                        icon = tabIcons[index],
                                        label = label
                                    )
                                }
                            }
                        }
                    }
                }
            ) { padding ->
                // Screens must reach the window bottom so their backdrop layer covers the strip the
                // navigation bar sits on; otherwise the bar blurs an area the layer never recorded.
                // The reserved height is handed down instead, as content padding.
                CompositionLocalProvider(
                    LocalBottomBarHeight provides padding.calculateBottomPadding()
                ) {
                NavHost(
                    navController = navController,
                    startDestination = AppRoute.Hosts.route,
                    modifier = Modifier.fillMaxSize()
                ) {
                    composable(AppRoute.Hosts.route) {
                        HostListScreen(
                            container = container,
                            onAdd = { navController.navigate(AppRoute.HostEdit.withId(null)) },
                            onOpen = { id -> navController.navigate(AppRoute.HostDetail.withHost(id)) },
                            onConnect = { id -> navController.navigate(AppRoute.Terminal.withHost(id)) }
                        )
                    }
                    composable(
                        route = "host_detail/{hostId}",
                        arguments = listOf(navArgument("hostId") { type = NavType.LongType })
                    ) { entry ->
                        val hostId = entry.arguments?.getLong("hostId") ?: return@composable
                        HostDetailScreen(
                            container = container,
                            hostId = hostId,
                            onBack = { navController.popBackStack() },
                            onOpenTerminal = { navController.navigate(AppRoute.Terminal.withHost(hostId)) },
                            onOpenSftp = { navController.navigate(AppRoute.Sftp.withHost(hostId)) },
                            onEdit = { navController.navigate(AppRoute.HostEdit.withId(hostId)) }
                        )
                    }
                    composable(
                        route = "host_edit?id={id}",
                        arguments = listOf(
                            navArgument("id") {
                                type = NavType.StringType
                                nullable = true
                                defaultValue = null
                            }
                        )
                    ) { entry ->
                        val id = entry.arguments?.getString("id")?.toLongOrNull()
                        HostEditScreen(
                            container = container,
                            hostId = id,
                            onBack = { navController.popBackStack() },
                            onSaved = { navController.popBackStack() }
                        )
                    }
                    composable(AppRoute.HostEdit.route) {
                        HostEditScreen(
                            container = container,
                            hostId = null,
                            onBack = { navController.popBackStack() },
                            onSaved = { navController.popBackStack() }
                        )
                    }
                    composable(AppRoute.Keys.route) {
                        KeyManagerScreen(container = container)
                    }
                    composable(AppRoute.Settings.route) {
                        AppearanceSettingsScreen(
                            appearanceVm = appearanceVm,
                            preferences = preferences
                        )
                    }
                    composable(
                        route = "terminal/{hostId}",
                        arguments = listOf(navArgument("hostId") { type = NavType.LongType })
                    ) { entry ->
                        val hostId = entry.arguments?.getLong("hostId") ?: return@composable
                        TerminalScreen(
                            container = container,
                            hostId = hostId,
                            onBack = { navController.popBackStack() },
                            onOpenSftp = { navController.navigate(AppRoute.Sftp.withHost(hostId)) }
                        )
                    }
                    composable(
                        route = "sftp/{hostId}",
                        arguments = listOf(navArgument("hostId") { type = NavType.LongType })
                    ) { entry ->
                        val hostId = entry.arguments?.getLong("hostId") ?: return@composable
                        SftpScreen(
                            container = container,
                            hostId = hostId,
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
                }
            }
        }
    }
}
