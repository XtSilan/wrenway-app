package com.wrenway.app.ui

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults.flingBehavior
import androidx.compose.foundation.pager.PagerDefaults.pageNestedScrollConnection
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import com.wrenway.app.R
import com.wrenway.app.permission.PermissionManager
import com.wrenway.app.ui.component.bottombar.BottomBar
import com.wrenway.app.ui.component.bottombar.MainPagerState
import com.wrenway.app.ui.component.bottombar.SideRail
import com.wrenway.app.ui.component.bottombar.rememberMainPagerState
import com.wrenway.app.ui.component.bottombar.useNavigationRail
import com.wrenway.app.ui.navigation3.LocalNavigator
import com.wrenway.app.ui.navigation3.NoParallaxSlideTransition
import com.wrenway.app.ui.navigation3.Navigator
import com.wrenway.app.ui.navigation3.Route
import com.wrenway.app.ui.navigation3.SharedElementPredictiveBack
import com.wrenway.app.ui.navigation3.rememberNavigator
import com.wrenway.app.ui.screen.about.AboutScreen
import com.wrenway.app.ui.screen.licenses.LicensesScreen
import com.wrenway.app.ui.screen.colorpalette.ColorPaletteScreen
import com.wrenway.feature.devices.DeviceDetailScreen
import com.wrenway.feature.devices.DevicePager
import com.wrenway.feature.devices.DevicesViewModel
import com.wrenway.app.ui.screen.home.HomePager
import com.wrenway.app.ui.screen.permission.PermissionScreen
import com.wrenway.app.ui.screen.settings.SettingPager
import com.wrenway.app.ui.screen.settings.ProxySettingsScreen
import com.wrenway.core.data.WrenwayGraph
import com.wrenway.core.designsystem.LocalUiMode
import com.wrenway.core.designsystem.UiMode
import com.wrenway.feature.auth.LoginScreen
import com.wrenway.core.designsystem.component.dialog.rememberConfirmDialog
import com.wrenway.core.designsystem.theme.TemplateTheme
import com.wrenway.core.designsystem.theme.LocalColorMode
import com.wrenway.core.designsystem.theme.LocalEnableBlur
import com.wrenway.core.designsystem.theme.LocalEnableFloatingBottomBar
import com.wrenway.core.designsystem.theme.LocalEnableFloatingBottomBarBlur
import com.wrenway.core.designsystem.util.rememberBlurBackdrop
import com.wrenway.core.designsystem.util.rememberContentReady
import com.wrenway.app.ui.viewmodel.HomeViewModel
import com.wrenway.app.ui.viewmodel.MainActivityViewModel
import com.wrenway.app.ui.viewmodel.MainPagerConfig
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavDisplayEffects
import top.yukonga.miuix.kmp.nav.core.rememberNavSystemCornerRadius
import top.yukonga.miuix.kmp.nav.transition.NavSwipeDirection
import top.yukonga.miuix.kmp.utils.PagerGestureNestedScrollConnection
import top.yukonga.miuix.kmp.utils.PagerInterceptionMode
import top.yukonga.miuix.kmp.utils.PagerNavigationSpringSpec
import top.yukonga.miuix.kmp.utils.pagerGestureOverride
import com.wrenway.core.designsystem.util.LocaleHelper

class MainActivity : ComponentActivity() {

    private val intentState = MutableStateFlow(0)

    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(LocaleHelper.wrap(newBase))
    }

    @SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            val viewModel = viewModel<MainActivityViewModel>()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val selectedMainPage by viewModel.selectedMainPage.collectAsStateWithLifecycle()
            val appSettings = uiState.appSettings
            val uiMode = uiState.uiMode
            val darkMode = appSettings.colorMode.isDark || (appSettings.colorMode.isSystem && isSystemInDarkTheme())

            DisposableEffect(darkMode) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT
                    ) { darkMode },
                    navigationBarStyle = SystemBarStyle.auto(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT
                    ) { darkMode },
                )
                window.isNavigationBarContrastEnforced = false
                onDispose { }
            }

            val navigator = rememberNavigator(Route.Main)
            val systemDensity = LocalDensity.current
            val density = remember(systemDensity, uiState.pageScale) {
                Density(systemDensity.density * uiState.pageScale, systemDensity.fontScale)
            }

            val authManager = remember { WrenwayGraph.container.authManager }
            var authenticated by remember { mutableStateOf(authManager.hasSession()) }
            LaunchedEffect(Unit) {
                authManager.unauthorizedEvents.collect { authenticated = false }
            }
            val intentTick by intentState.collectAsStateWithLifecycle()
            LaunchedEffect(intentTick, authenticated) {
                if (!authenticated) return@LaunchedEffect
                val data = intent?.data ?: return@LaunchedEffect
                if (data.scheme == "wrenway" && data.host == "share") {
                    val deviceId = data.pathSegments.firstOrNull().orEmpty()
                    if (deviceId.isNotBlank()) {
                        navigator.push(
                            Route.DeviceDetail(
                                deviceId = deviceId,
                                deviceTitle = getString(R.string.page_devices),
                            ),
                        )
                    }
                    intent?.data = null
                }
            }

            CompositionLocalProvider(
                LocalNavigator provides navigator,
                LocalDensity provides density,
                LocalColorMode provides appSettings.colorMode.value,
                LocalEnableBlur provides uiState.enableBlur,
                LocalEnableFloatingBottomBar provides uiState.enableFloatingBottomBar,
                LocalEnableFloatingBottomBarBlur provides uiState.enableFloatingBottomBarBlur,
                LocalUiMode provides uiMode,
            ) {
                TemplateTheme(appSettings = appSettings, uiMode = uiMode) {
                    FirstLaunchPermissionPrompt()
                    if (!authenticated) {
                        LoginScreen(onLoggedIn = { authenticated = true })
                    } else {
                        val swipeDismiss = if (uiState.enableSwipeDismiss) {
                            if (LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl) {
                                NavSwipeDirection.RightToLeft
                            } else {
                                NavSwipeDirection.LeftToRight
                            }
                        } else {
                            NavSwipeDirection.None
                        }
                        val devicesViewModel = viewModel<DevicesViewModel>()
                        val homeViewModel = viewModel<HomeViewModel>()
                        // Lives outside the pager so a relay change is noticed
                        // even when the app resumes on the devices or settings tab.
                        LifecycleResumeEffect(Unit) {
                            homeViewModel.onAppForeground()
                            onPauseOrDispose { }
                        }
                        val appContext = LocalContext.current
                        val scope = rememberCoroutineScope()
                        val handleLogout = {
                            scope.launch { authManager.logout() }
                            devicesViewModel.clear()
                            authenticated = false
                            Toast.makeText(
                                appContext,
                                R.string.settings_logout_done,
                                Toast.LENGTH_SHORT,
                            ).show()
                        }
                        val mainScreenEntry = @Composable {
                            MainScreen(
                                initialPage = selectedMainPage,
                                pagerInterceptionMode = uiState.pagerInterceptionMode,
                                onPageChanged = viewModel::setSelectedMainPage,
                                devicesViewModel = devicesViewModel,
                                onLogout = handleLogout,
                            )
                        }

                        val navDisplay = @Composable {
                            NavDisplay(
                                backStack = navigator.backStack,
                                transition = NoParallaxSlideTransition,
                                effects = NavDisplayEffects(cornerClipRadius = rememberNavSystemCornerRadius()),
                                onBack = {
                                    navigator.pop()
                                },
                            ) {
                                entry<Route.Main>(swipeDismiss = swipeDismiss) { mainScreenEntry() }
                                entry<Route.About>(swipeDismiss = swipeDismiss) {
                                    SharedElementPredictiveBack(
                                        active = navigator.backStack.lastOrNull() == Route.About,
                                        onBack = { navigator.pop() },
                                    ) {
                                        AboutScreen()
                                    }
                                }
                                entry<Route.Licenses>(swipeDismiss = swipeDismiss) {
                                    SharedElementPredictiveBack(
                                        active = navigator.backStack.lastOrNull() == Route.Licenses,
                                        onBack = { navigator.pop() },
                                    ) {
                                        LicensesScreen()
                                    }
                                }
                                entry<Route.ColorPalette>(swipeDismiss = swipeDismiss) {
                                    SharedElementPredictiveBack(
                                        active = navigator.backStack.lastOrNull() == Route.ColorPalette,
                                        onBack = { navigator.pop() },
                                    ) {
                                        ColorPaletteScreen()
                                    }
                                }
                                entry<Route.ProxySettings>(swipeDismiss = swipeDismiss) {
                                    SharedElementPredictiveBack(
                                        active = navigator.backStack.lastOrNull() == Route.ProxySettings,
                                        onBack = { navigator.pop() },
                                    ) {
                                        ProxySettingsScreen()
                                    }
                                }
                                entry<Route.Permissions>(swipeDismiss = swipeDismiss) {
                                    SharedElementPredictiveBack(
                                        active = navigator.backStack.lastOrNull() == Route.Permissions,
                                        onBack = { navigator.pop() },
                                    ) {
                                        PermissionScreen()
                                    }
                                }
                                entry<Route.DeviceDetail>(swipeDismiss = swipeDismiss) { key ->
                                    SharedElementPredictiveBack(
                                        active = navigator.backStack.lastOrNull() == key,
                                        onBack = { navigator.pop() },
                                    ) {
                                        DeviceDetailScreen(
                                            deviceId = key.deviceId,
                                            deviceTitle = key.deviceTitle,
                                            onBack = { navigator.pop() },
                                            viewModel = devicesViewModel,
                                        )
                                    }
                                }
                                entry<Route.Home>(swipeDismiss = swipeDismiss) { mainScreenEntry() }
                                entry<Route.Settings>(swipeDismiss = swipeDismiss) { mainScreenEntry() }
                            }
                        }

                        when (uiMode) {
                            UiMode.Material -> androidx.compose.material3.Scaffold { navDisplay() }
                            UiMode.Miuix -> Scaffold { navDisplay() }
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        // Increment intentState to trigger LaunchedEffect re-execution
        intentState.value += 1
    }
}

val LocalMainPagerState = staticCompositionLocalOf<MainPagerState> { error("LocalMainPagerState not provided") }

@Composable
private fun FirstLaunchPermissionPrompt() {
    val context = LocalContext.current
    val prefs = remember(context) {
        context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    }
    val manager = remember(context) { PermissionManager(context) }
    var visible by remember {
        mutableStateOf(!prefs.getBoolean(KEY_FIRST_PERMISSION_PROMPTED, false))
    }

    fun markPrompted() {
        prefs.edit().putBoolean(KEY_FIRST_PERMISSION_PROMPTED, true).apply()
        visible = false
    }

    val settingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        manager.refresh()
    }

    fun openStorageIfNeeded() {
        if (!manager.hasStoragePermission()) {
            runCatching { settingsLauncher.launch(manager.storageSettingsIntent()) }
        }
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        manager.refresh()
        if (granted) {
            openStorageIfNeeded()
        } else {
            runCatching { settingsLauncher.launch(manager.notificationSettingsIntent()) }
        }
    }

    val dialog = rememberConfirmDialog(
        onConfirm = {
            markPrompted()
            val permission = manager.notificationRuntimePermission()
            when {
                permission != null && !manager.hasNotificationPermission() ->
                    notificationLauncher.launch(permission)

                else -> openStorageIfNeeded()
            }
        },
        onDismiss = { markPrompted() },
    )

    if (visible) {
        LaunchedEffect(Unit) {
            dialog.showConfirm(
                title = context.getString(R.string.permission_prompt_title),
                content = context.getString(R.string.permission_prompt_message),
                confirm = context.getString(R.string.permission_prompt_confirm),
                dismiss = context.getString(R.string.permission_prompt_later),
            )
        }
    }
}

private const val KEY_FIRST_PERMISSION_PROMPTED = "first_permission_prompted"

@SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
@Composable
fun MainScreen(
    initialPage: Int = 0,
    pagerInterceptionMode: Int = PagerInterceptionMode.TapToHalt.ordinal,
    onPageChanged: (Int) -> Unit = {},
    devicesViewModel: DevicesViewModel,
    onLogout: () -> Unit,
) {
    val navController = LocalNavigator.current
    val enableBlur = LocalEnableBlur.current
    val enableFloatingBottomBar = LocalEnableFloatingBottomBar.current
    val enableFloatingBottomBarBlur = LocalEnableFloatingBottomBarBlur.current
    val useNavigationRail = useNavigationRail(enableFloatingBottomBar)
    val pagerState = rememberPagerState(initialPage = initialPage, pageCount = { MainPagerConfig.PAGE_COUNT })
    val mainPagerState = rememberMainPagerState(pagerState, animatePageChanges = !useNavigationRail)
    val pagerMode = PagerInterceptionMode.entries.getOrElse(pagerInterceptionMode) { PagerInterceptionMode.Native }
    val interceptPagerGestures = pagerMode == PagerInterceptionMode.CrossAxisInterceptor
    val uiMode = LocalUiMode.current
    val surfaceColor = when (uiMode) {
        UiMode.Material -> MaterialTheme.colorScheme.surface // Blur is not used in Material, this is just a placeholder
        UiMode.Miuix -> MiuixTheme.colorScheme.surface
    }
    val blurBackdrop = rememberBlurBackdrop(enableBlur)

    val backdrop = rememberLayerBackdrop {
        drawRect(surfaceColor)
        drawContent()
    }

    val settledPage = mainPagerState.pagerState.settledPage
    LaunchedEffect(settledPage) {
        onPageChanged(settledPage)
    }

    val currentPage = mainPagerState.pagerState.currentPage
    LaunchedEffect(currentPage) {
        mainPagerState.syncPage()
    }

    MainScreenBackHandler(mainPagerState, navController)

    CompositionLocalProvider(
        LocalMainPagerState provides mainPagerState
    ) {
        val contentReady = rememberContentReady()
        val pagerContent = @Composable { bottomInnerPadding: Dp ->
            Box(modifier = if (blurBackdrop != null) Modifier.layerBackdrop(blurBackdrop) else Modifier) {
                HorizontalPager(
                    modifier = Modifier
                        .pagerGestureOverride(pagerState = mainPagerState.pagerState, mode = pagerMode)
                        .then(if (enableFloatingBottomBar && enableFloatingBottomBarBlur) Modifier.layerBackdrop(backdrop) else Modifier),
                    state = mainPagerState.pagerState,
                    beyondViewportPageCount = if (contentReady) 1 else 0,
                    overscrollEffect = null,
                    userScrollEnabled = !interceptPagerGestures,
                    pageNestedScrollConnection = if (interceptPagerGestures) {
                        PagerGestureNestedScrollConnection
                    } else {
                        pageNestedScrollConnection(
                            state = mainPagerState.pagerState,
                            orientation = androidx.compose.foundation.gestures.Orientation.Horizontal,
                        )
                    },
                    flingBehavior = flingBehavior(
                        state = mainPagerState.pagerState,
                        snapAnimationSpec = PagerNavigationSpringSpec,
                    ),
                ) { page ->
                    val isCurrentPage = page == settledPage
                    when (page) {
                        0 -> if (isCurrentPage || contentReady) HomePager(navController, bottomInnerPadding, isCurrentPage)
                        1 -> if (isCurrentPage || contentReady) DevicePager(
                            bottomInnerPadding = bottomInnerPadding,
                            isCurrentPage = isCurrentPage,
                            viewModel = devicesViewModel,
                            onOpenDevice = { device ->
                                navController.push(
                                    Route.DeviceDetail(
                                        deviceId = device.id,
                                        deviceTitle = device.agentName.ifBlank { device.name },
                                    ),
                                )
                            },
                        )
                        2 -> if (isCurrentPage || contentReady) SettingPager(
                            navController,
                            bottomInnerPadding,
                            onLogout,
                        )
                    }
                }
            }
        }

        if (useNavigationRail) {
            val startInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout)
                .only(WindowInsetsSides.Start)
            val navBarBottomPadding = WindowInsets.systemBars.asPaddingValues().calculateBottomPadding()

            when (uiMode) {
                UiMode.Material -> androidx.compose.material3.Scaffold {
                    Row {
                        SideRail()
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .consumeWindowInsets(startInsets)
                        ) {
                            pagerContent(navBarBottomPadding)
                        }
                    }
                }

                UiMode.Miuix -> Scaffold { _ ->
                    Row {
                        SideRail()
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .consumeWindowInsets(startInsets)
                        ) {
                            pagerContent(navBarBottomPadding)
                        }
                    }
                }
            }
        } else {
            val bottomBar = @Composable {
                Box(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    BottomBar(
                        blurBackdrop = blurBackdrop,
                        backdrop = backdrop,
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
            }

            when (uiMode) {
                UiMode.Material -> androidx.compose.material3.Scaffold(bottomBar = bottomBar) { innerPadding ->
                    pagerContent(innerPadding.calculateBottomPadding())
                }

                UiMode.Miuix -> Scaffold(bottomBar = bottomBar) { innerPadding ->
                    pagerContent(innerPadding.calculateBottomPadding())
                }
            }
        }
    }
}

@Composable
private fun MainScreenBackHandler(
    mainState: MainPagerState,
    navController: Navigator,
) {
    val isPagerBackHandlerEnabled by remember {
        derivedStateOf {
            navController.current() is Route.Main && navController.backStackSize() == 1 && mainState.selectedPage != 0
        }
    }

    val navEventState = rememberNavigationEventState(NavigationEventInfo.None)

    NavigationBackHandler(
        state = navEventState,
        isBackEnabled = isPagerBackHandlerEnabled,
        onBackCompleted = {
            mainState.animateToPage(0)
        }
    )
}
