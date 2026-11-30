package com.wrenway.app.ui.viewmodel

import android.content.Context
import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import com.wrenway.app.data.repository.SettingsRepository
import com.wrenway.app.data.repository.SettingsRepositoryImpl
import com.wrenway.app.wrenwayApp
import com.wrenway.core.data.WrenwayGraph
import com.wrenway.app.ui.screen.settings.SettingsUiState
import com.wrenway.core.designsystem.theme.ColorMode
import com.wrenway.core.designsystem.util.LocaleHelper
import com.wrenway.core.designsystem.util.findActivity
import com.wrenway.proxy.ProxyController
import com.wrenway.proxy.ProxyOverrides
import com.wrenway.proxy.ProxySettings
import com.wrenway.proxy.TransportPreference

class SettingsViewModel(
    private val repo: SettingsRepository = SettingsRepositoryImpl()
) : ViewModel() {

    private val proxySettings: ProxySettings? by lazy {
        runCatching { ProxySettings(wrenwayApp) }.getOrNull()
    }

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    companion object {
        val TUN_STACKS = listOf("gvisor", "system", "mixed", "mips")
        val LOG_LEVELS = listOf("debug", "info", "warning", "error", "silent")
        val MIXED_PORTS = listOf(0, 7890, 7891, 1080, 8080)
        val DNS_MODES = listOf("fake-ip", "redir-host", "normal")
    }

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            val checkUpdate = repo.checkUpdate
            val themeMode = repo.themeMode
            val miuixMonet = repo.miuixMonet
            val keyColor = repo.keyColor
            val enablePredictiveBack = repo.enablePredictiveBack
            val enableSwipeDismiss = repo.enableSwipeDismiss
            val pagerInterceptionMode = repo.pagerInterceptionMode
            val enableBlur = repo.enableBlur
            val enableFloatingBottomBar = repo.enableFloatingBottomBar
            val enableFloatingBottomBarBlur = repo.enableFloatingBottomBarBlur
            val pageScale = repo.pageScale
            val colorStyle = repo.colorStyle
            val colorSpec = repo.colorSpec
            val uiMode = repo.uiMode
            val appLanguage = repo.appLanguage

            _uiState.update {
                it.copy(
                    uiMode = uiMode,
                    checkUpdate = checkUpdate,
                    themeMode = themeMode,
                    miuixMonet = miuixMonet,
                    keyColor = keyColor,
                    enablePredictiveBack = enablePredictiveBack,
                    enableSwipeDismiss = enableSwipeDismiss,
                    pagerInterceptionMode = pagerInterceptionMode,
                    enableBlur = enableBlur,
                    enableFloatingBottomBar = enableFloatingBottomBar,
                    enableFloatingBottomBarBlur = enableFloatingBottomBarBlur,
                    pageScale = pageScale,
                    colorStyle = colorStyle,
                    colorSpec = colorSpec,
                    appLanguage = appLanguage,
                    routeSystemTraffic = proxySettings?.routeSystemTraffic ?: true,
                    dnsHijacking = proxySettings?.dnsHijacking ?: true,
                    allowBypass = proxySettings?.allowBypass ?: true,
                    systemProxy = proxySettings?.systemProxy ?: true,
                    tunStack = proxySettings?.tunStack ?: "gvisor",
                    allowIpv6 = proxySettings?.allowIpv6 ?: false,
                    allowLan = proxySettings?.allowLan ?: false,
                    logLevel = proxySettings?.logLevel ?: "info",
                    mixedPort = proxySettings?.mixedPort ?: 7890,
                    snifferEnabled = proxySettings?.snifferEnabled ?: false,
                    dnsMode = proxySettings?.dnsMode ?: "fake-ip",
                    transportPreference = proxySettings?.transportPreference ?: TransportPreference.AUTO,
                )
            }
        }
    }

    fun setCheckUpdate(enabled: Boolean) {
        repo.checkUpdate = enabled
        _uiState.update { it.copy(checkUpdate = enabled) }
        if (enabled) {
            viewModelScope.launch {
                WrenwayGraph.container.updateRepository.check(auto = true)
            }
        }
    }

    fun setUiMode(mode: String) {
        val oldMode = repo.uiMode
        val currentThemeMode = repo.themeMode

        val newThemeMode = when (oldMode) {
            "material" if mode == "miuix" -> {
                val colorMode = ColorMode.fromValue(currentThemeMode)
                val baseMode = if (colorMode == ColorMode.DARK_AMOLED) 2 else currentThemeMode
                if (repo.miuixMonet && !colorMode.isMonet) {
                    ColorMode.fromValue(baseMode).toMonetMode()
                } else if (!repo.miuixMonet && colorMode.isMonet) {
                    ColorMode.fromValue(baseMode).toNonMonetMode()
                } else baseMode
            }

            "miuix" if mode == "material" -> {
                val colorMode = ColorMode.fromValue(currentThemeMode)
                if (colorMode.isMonet) {
                    colorMode.toNonMonetMode()
                } else currentThemeMode
            }

            else -> currentThemeMode
        }

        repo.uiMode = mode
        repo.themeMode = newThemeMode
        _uiState.update { it.copy(uiMode = mode, themeMode = newThemeMode) }
    }

    fun setThemeMode(mode: Int) {
        val currentUiMode = repo.uiMode
        val effectiveMode = if (currentUiMode == "miuix" && _uiState.value.miuixMonet) {
            mode + 3
        } else {
            mode
        }
        repo.themeMode = effectiveMode
        _uiState.update { it.copy(themeMode = effectiveMode) }
    }

    fun setColorMode(mode: ColorMode) {
        repo.themeMode = mode.value
        _uiState.update { it.copy(themeMode = mode.value) }
    }

    fun setMiuixMonet(enabled: Boolean) {
        val currentThemeMode = repo.themeMode
        val colorMode = ColorMode.fromValue(currentThemeMode)
        val newThemeMode = if (enabled) {
            if (!colorMode.isMonet) colorMode.toMonetMode() else currentThemeMode
        } else {
            if (colorMode.isMonet) colorMode.toNonMonetMode() else currentThemeMode
        }
        repo.miuixMonet = enabled
        repo.themeMode = newThemeMode
        _uiState.update { it.copy(miuixMonet = enabled, themeMode = newThemeMode) }
    }

    fun setKeyColor(color: Int) {
        repo.keyColor = color
        _uiState.update { it.copy(keyColor = color) }
    }

    fun setColorStyle(style: String) {
        repo.colorStyle = style
        _uiState.update { it.copy(colorStyle = style) }
    }

    fun setColorSpec(spec: String) {
        repo.colorSpec = spec
        _uiState.update { it.copy(colorSpec = spec) }
    }

    fun setEnablePredictiveBack(enabled: Boolean) {
        repo.enablePredictiveBack = enabled
        _uiState.update { it.copy(enablePredictiveBack = enabled) }
    }

    fun setEnableSwipeDismiss(enabled: Boolean) {
        repo.enableSwipeDismiss = enabled
        _uiState.update { it.copy(enableSwipeDismiss = enabled) }
    }

    fun setPagerInterceptionMode(mode: Int) {
        val effectiveMode = mode.coerceIn(0, 2)
        repo.pagerInterceptionMode = effectiveMode
        _uiState.update { it.copy(pagerInterceptionMode = effectiveMode) }
    }

    fun setEnableBlur(enabled: Boolean) {
        repo.enableBlur = enabled
        _uiState.update { it.copy(enableBlur = enabled) }
    }

    fun setEnableFloatingBottomBar(enabled: Boolean) {
        repo.enableFloatingBottomBar = enabled
        _uiState.update { it.copy(enableFloatingBottomBar = enabled) }
    }

    fun setEnableFloatingBottomBarBlur(enabled: Boolean) {
        repo.enableFloatingBottomBarBlur = enabled
        _uiState.update { it.copy(enableFloatingBottomBarBlur = enabled) }
    }

    fun setPageScale(scale: Float) {
        repo.pageScale = scale
        _uiState.update { it.copy(pageScale = scale) }
    }

    fun setLanguage(context: Context, tag: String) {
        if (repo.appLanguage == tag) return
        repo.appLanguage = tag
        _uiState.update { it.copy(appLanguage = tag) }
        LocaleHelper.setLanguage(context, tag)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            context.findActivity()?.recreate()
        }
    }

    fun setRouteSystemTraffic(enabled: Boolean) {
        proxySettings?.routeSystemTraffic = enabled
        _uiState.update { it.copy(routeSystemTraffic = enabled) }
    }

    fun setDnsHijacking(enabled: Boolean) {
        proxySettings?.dnsHijacking = enabled
        _uiState.update { it.copy(dnsHijacking = enabled) }
    }

    fun setAllowBypass(enabled: Boolean) {
        proxySettings?.allowBypass = enabled
        _uiState.update { it.copy(allowBypass = enabled) }
    }

    fun setSystemProxy(enabled: Boolean) {
        proxySettings?.systemProxy = enabled
        _uiState.update { it.copy(systemProxy = enabled) }
    }

    fun setTransportIndex(index: Int) {
        val value = TransportPreference.entries[index.coerceIn(0, TransportPreference.entries.lastIndex)]
        if (proxySettings?.transportPreference == value) return
        proxySettings?.transportPreference = value
        _uiState.update { it.copy(transportPreference = value) }
        viewModelScope.launch {
            ProxyController.applyTransport(wrenwayApp, value)
        }
    }

    fun setTunStackIndex(index: Int) {
        val value = TUN_STACKS[index.coerceIn(0, TUN_STACKS.lastIndex)]
        proxySettings?.tunStack = value
        _uiState.update { it.copy(tunStack = value) }
    }

    fun setIpv6(enabled: Boolean) {
        proxySettings?.allowIpv6 = enabled
        _uiState.update { it.copy(allowIpv6 = enabled) }
    }

    fun setAllowLan(enabled: Boolean) {
        proxySettings?.allowLan = enabled
        _uiState.update { it.copy(allowLan = enabled) }
    }

    fun setLogLevelIndex(index: Int) {
        val value = LOG_LEVELS[index.coerceIn(0, LOG_LEVELS.lastIndex)]
        proxySettings?.logLevel = value
        _uiState.update { it.copy(logLevel = value) }
    }

    fun setMixedPortIndex(index: Int) {
        val value = MIXED_PORTS[index.coerceIn(0, MIXED_PORTS.lastIndex)]
        proxySettings?.mixedPort = value
        _uiState.update { it.copy(mixedPort = value) }
    }

    fun setSniffer(enabled: Boolean) {
        proxySettings?.snifferEnabled = enabled
        _uiState.update { it.copy(snifferEnabled = enabled) }
    }

    fun setDnsModeIndex(index: Int) {
        val value = DNS_MODES[index.coerceIn(0, DNS_MODES.lastIndex)]
        proxySettings?.dnsMode = value
        _uiState.update { it.copy(dnsMode = value) }
    }

    fun resetOverrides() {
        proxySettings?.resetOverrides()
        _uiState.update {
            it.copy(
                tunStack = proxySettings?.tunStack ?: "gvisor",
                allowIpv6 = proxySettings?.allowIpv6 ?: false,
                allowLan = proxySettings?.allowLan ?: false,
                logLevel = proxySettings?.logLevel ?: "info",
                mixedPort = proxySettings?.mixedPort ?: 7890,
                snifferEnabled = proxySettings?.snifferEnabled ?: false,
                dnsMode = proxySettings?.dnsMode ?: "fake-ip",
            )
        }
        viewModelScope.launch(Dispatchers.IO) {
            ProxyOverrides.reset()
        }
    }
}
