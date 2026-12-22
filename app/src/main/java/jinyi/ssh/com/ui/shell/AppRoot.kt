package jinyi.ssh.com.ui.shell

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animate
import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import jinyi.ssh.com.data.AppContainer
import jinyi.ssh.com.data.model.AppearancePreferences
import jinyi.ssh.com.theme.LocalOs4Ui
import jinyi.ssh.com.ui.component.animation.PagerNavigationSpringSpec
import jinyi.ssh.com.ui.hosts.HostDetailScreen
import jinyi.ssh.com.ui.hosts.HostEditScreen
import jinyi.ssh.com.ui.hosts.HostListScreen
import jinyi.ssh.com.ui.keys.KeyManagerScreen
import jinyi.ssh.com.ui.navigation.AppRoute
import jinyi.ssh.com.ui.session.TerminalScreen
import jinyi.ssh.com.ui.settings.AppearanceSettingsScreen
import jinyi.ssh.com.ui.settings.AppearanceViewModel
import jinyi.ssh.com.ui.sftp.SftpScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Computer
import top.yukonga.miuix.kmp.icon.symbol.Key
import top.yukonga.miuix.kmp.icon.symbol.Settings
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.nav.core.NavBackStack
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavDisplayEffects
import top.yukonga.miuix.kmp.nav.core.NavKey
import top.yukonga.miuix.kmp.nav.core.navBackStackOf
import top.yukonga.miuix.kmp.nav.core.rememberNavSystemCornerRadius
import top.yukonga.miuix.kmp.nav.transition.NavSwipeDirection
import top.yukonga.miuix.kmp.nav.transition.NavTransitions
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.io.File

private val TAB_LABELS = listOf("主机", "密钥", "设置")

@Composable
fun AppRoot(
    container: AppContainer,
    appearanceVm: AppearanceViewModel,
    preferences: AppearancePreferences
) {
    val hasWallpaper by produceState(initialValue = false, preferences.wallpaperUri) {
        value = withContext(Dispatchers.IO) {
            val path = preferences.wallpaperUri
            !path.isNullOrBlank() && File(path).exists()
        }
    }

    val skin = remember(preferences, hasWallpaper) {
        AppSkin(
            glassEnabled = preferences.glassEnabled,
            blurRadius = preferences.blurRadius,
            glassAlpha = preferences.glassAlpha,
            wallpaperPath = preferences.wallpaperUri,
            hasWallpaper = hasWallpaper,
            hideHostAddress = preferences.hideHostAddress
        )
    }

    val backStack = rememberSaveable(saver = NavStackSaver) { navBackStackOf(AppRoute.Main) }
    val resumeCounts = remember { mutableStateMapOf<NavKey, Int>() }
    val lastSize = remember { intArrayOf(backStack.size) }
    LaunchedEffect(backStack.size) {
        if (backStack.size < lastSize[0]) {
            backStack.lastOrNull()?.let { resumeCounts[it] = (resumeCounts[it] ?: 0) + 1 }
        }
        lastSize[0] = backStack.size
    }

    fun push(route: AppRoute) {
        if (backStack.lastOrNull() == route) return
        backStack.add(route)
    }

    fun pop() {
        if (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
    }

    fun resumeKey(route: AppRoute): Int = resumeCounts[route] ?: 0

    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val swipeDismiss = if (rtl) NavSwipeDirection.RightToLeft else NavSwipeDirection.LeftToRight

    CompositionLocalProvider(LocalAppSkin provides skin) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MiuixTheme.colorScheme.surface)
        ) {
            NavDisplay(
                backStack = backStack,
                modifier = Modifier.fillMaxSize(),
                onBack = { pop() },
                transition = NavTransitions.MiuixDefault,
                effects = NavDisplayEffects(cornerClipRadius = rememberNavSystemCornerRadius())
            ) {
                entry<AppRoute.Main>(swipeDismiss = NavSwipeDirection.None) {
                    MainScreen(
                        container = container,
                        appearanceVm = appearanceVm,
                        preferences = preferences,
                        backEnabled = backStack.size == 1,
                        onNavigate = { push(it) }
                    )
                }

                entry<AppRoute.HostDetail>(swipeDismiss = swipeDismiss) { route ->
                    HostDetailScreen(
                        container = container,
                        hostId = route.hostId,
                        refreshKey = resumeKey(route),
                        onBack = { pop() },
                        onOpenTerminal = { push(AppRoute.Terminal(route.hostId)) },
                        onOpenSftp = { push(AppRoute.Sftp(route.hostId)) },
                        onEdit = { push(AppRoute.HostEdit(route.hostId)) }
                    )
                }

                entry<AppRoute.HostEdit>(swipeDismiss = swipeDismiss) { route ->
                    HostEditScreen(
                        container = container,
                        hostId = route.hostId,
                        onBack = { pop() },
                        onSaved = { pop() }
                    )
                }

                entry<AppRoute.Terminal>(swipeDismiss = swipeDismiss) { route ->
                    TerminalScreen(
                        container = container,
                        hostId = route.hostId,
                        onBack = { pop() },
                        onOpenSftp = { push(AppRoute.Sftp(route.hostId)) }
                    )
                }

                entry<AppRoute.Sftp>(swipeDismiss = swipeDismiss) { route ->
                    SftpScreen(
                        container = container,
                        hostId = route.hostId,
                        onBack = { pop() }
                    )
                }
            }
        }
    }
}

@Composable
private fun MainScreen(
    container: AppContainer,
    appearanceVm: AppearanceViewModel,
    preferences: AppearancePreferences,
    backEnabled: Boolean,
    onNavigate: (AppRoute) -> Unit
) {
    val pagerState = rememberPagerState(pageCount = { TAB_LABELS.size })
    var selectedIndex by remember { mutableIntStateOf(0) }
    var isNavigating by remember { mutableStateOf(false) }
    var navJob by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()

    val icons = remember {
        listOf(
            MiuixIcons.Symbol.Computer.toImageVector(),
            MiuixIcons.Symbol.Key.toImageVector(),
            MiuixIcons.Symbol.Settings.toImageVector()
        )
    }

    val sessionState by container.sessionManager.state.collectAsStateWithLifecycle()
    val mainBackdrop = rememberBlurBackdrop()
    val backdropActive = (preferences.glassEnabled || LocalOs4Ui.current) && mainBackdrop != null

    LaunchedEffect(pagerState.currentPage) {
        if (!isNavigating && selectedIndex != pagerState.currentPage) {
            selectedIndex = pagerState.currentPage
        }
    }

    fun goToPage(index: Int) {
        if (index == selectedIndex) return
        navJob?.cancel()
        selectedIndex = index
        isNavigating = true
        navJob = scope.launch {
            val myJob = coroutineContext.job
            try {
                pagerState.scroll(MutatePriority.UserInput) {
                    val layoutInfo = pagerState.layoutInfo
                    val pageSize = layoutInfo.pageSize + layoutInfo.pageSpacing
                    val currentDistanceInPages =
                        index - pagerState.currentPage - pagerState.currentPageOffsetFraction
                    val scrollPixels = currentDistanceInPages * pageSize
                    var previousValue = 0f
                    animate(
                        initialValue = 0f,
                        targetValue = scrollPixels,
                        animationSpec = PagerNavigationSpringSpec
                    ) { currentValue, _ ->
                        previousValue += scrollBy(currentValue - previousValue)
                    }
                }
                if (pagerState.currentPage != index) {
                    pagerState.scrollToPage(index)
                }
            } finally {
                if (navJob == myJob) {
                    isNavigating = false
                    if (pagerState.currentPage != index) {
                        selectedIndex = pagerState.currentPage
                    }
                }
            }
        }
    }

    BackHandler(enabled = backEnabled && selectedIndex != 0) { goToPage(0) }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0),
        popupHost = {},
        bottomBar = {
            AppBottomNavigationBar(
                style = preferences.bottomBarStyle,
                items = TAB_LABELS,
                icons = icons,
                selectedIndex = selectedIndex,
                backdrop = mainBackdrop,
                blurActive = preferences.glassEnabled,
                blurRadius = preferences.blurRadius,
                glassAlpha = preferences.glassAlpha,
                showSessionBadge = sessionState.connected,
                onItemSelected = { goToPage(it) }
            )
        }
    ) { globalPadding ->
        val navBarHeight = globalPadding.calculateBottomPadding()
        CompositionLocalProvider(LocalBottomBarHeight provides navBarHeight) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (backdropActive) Modifier.layerBackdrop(mainBackdrop) else Modifier)
            ) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize()
                ) { page ->
                    when (page) {
                        0 -> HostListScreen(
                            container = container,
                            onAdd = { onNavigate(AppRoute.HostEdit(null)) },
                            onOpen = { id -> onNavigate(AppRoute.HostDetail(id)) },
                            onConnect = { id -> onNavigate(AppRoute.Terminal(id)) }
                        )

                        1 -> KeyManagerScreen(container = container)

                        2 -> AppearanceSettingsScreen(
                            appearanceVm = appearanceVm,
                            preferences = preferences
                        )
                    }
                }
            }
        }
    }
}

private val NavStackSaver = Saver<NavBackStack, ArrayList<String>>(
    save = { stack -> ArrayList(stack.map(::encodeRoute)) },
    restore = { encoded ->
        val seed: List<NavKey> = encoded.mapNotNull(::decodeRoute).ifEmpty { listOf(AppRoute.Main) }
        seed.toMutableStateList()
    }
)

private fun encodeRoute(route: NavKey): String = when (route) {
    AppRoute.Main -> "main"
    is AppRoute.HostDetail -> "host_detail/${route.hostId}"
    is AppRoute.HostEdit -> "host_edit/${route.hostId ?: ""}"
    is AppRoute.Terminal -> "terminal/${route.hostId}"
    is AppRoute.Sftp -> "sftp/${route.hostId}"
    else -> "main"
}

private fun decodeRoute(encoded: String): AppRoute? {
    val parts = encoded.split('/')
    return when (parts[0]) {
        "main" -> AppRoute.Main
        "host_detail" -> parts.getOrNull(1)?.toLongOrNull()?.let { AppRoute.HostDetail(it) }
        "host_edit" -> AppRoute.HostEdit(parts.getOrNull(1)?.takeIf { it.isNotEmpty() }?.toLongOrNull())
        "terminal" -> parts.getOrNull(1)?.toLongOrNull()?.let { AppRoute.Terminal(it) }
        "sftp" -> parts.getOrNull(1)?.toLongOrNull()?.let { AppRoute.Sftp(it) }
        else -> null
    }
}
