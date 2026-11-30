package com.wrenway.app.ui.screen.settings

import androidx.compose.runtime.Immutable
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamiccolor.ColorSpec
import com.wrenway.core.designsystem.UiMode
import com.wrenway.core.designsystem.util.LocaleHelper
import com.wrenway.proxy.TransportPreference

@Immutable
data class SettingsUiState(
    val uiMode: String = UiMode.DEFAULT_VALUE,
    val checkUpdate: Boolean = true,
    val themeMode: Int = 0,
    val miuixMonet: Boolean = false,
    val keyColor: Int = 0,
    val colorStyle: String = PaletteStyle.TonalSpot.name,
    val colorSpec: String = ColorSpec.SpecVersion.Default.name,
    val enablePredictiveBack: Boolean = true,
    val enableSwipeDismiss: Boolean = true,
    val pagerInterceptionMode: Int = 2,
    val enableBlur: Boolean = true,
    val enableFloatingBottomBar: Boolean = true,
    val enableFloatingBottomBarBlur: Boolean = true,
    val pageScale: Float = 1.0f,
    val appLanguage: String = LocaleHelper.SYSTEM,
    val routeSystemTraffic: Boolean = true,
    val dnsHijacking: Boolean = true,
    val allowBypass: Boolean = true,
    val systemProxy: Boolean = true,
    val tunStack: String = "gvisor",
    val allowIpv6: Boolean = false,
    val allowLan: Boolean = false,
    val logLevel: String = "info",
    val mixedPort: Int = 7890,
    val snifferEnabled: Boolean = false,
    val dnsMode: String = "fake-ip",
    val transportPreference: TransportPreference = TransportPreference.AUTO,
)

@Immutable
data class SettingsScreenActions(
    val onSetCheckUpdate: (Boolean) -> Unit,
    val onOpenTheme: () -> Unit,
    val onSetUiModeIndex: (Int) -> Unit,
    val onOpenAbout: () -> Unit,
    val onOpenProxySettings: () -> Unit,
    val onSetLanguage: (String) -> Unit,
    val onLogout: () -> Unit,
)

@Immutable
data class ProxySettingsActions(
    val onSetRouteSystemTraffic: (Boolean) -> Unit,
    val onSetDnsHijacking: (Boolean) -> Unit,
    val onSetAllowBypass: (Boolean) -> Unit,
    val onSetSystemProxy: (Boolean) -> Unit,
    val onSetTransportIndex: (Int) -> Unit,
    val onSetTunStackIndex: (Int) -> Unit,
    val onSetIpv6: (Boolean) -> Unit,
    val onSetAllowLan: (Boolean) -> Unit,
    val onSetLogLevelIndex: (Int) -> Unit,
    val onSetMixedPortIndex: (Int) -> Unit,
    val onSetSniffer: (Boolean) -> Unit,
    val onSetDnsModeIndex: (Int) -> Unit,
    val onResetOverrides: () -> Unit,
)
