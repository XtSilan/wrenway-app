package com.wrenway.app.ui.screen.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.lifecycle.viewmodel.compose.viewModel
import com.wrenway.app.R
import com.wrenway.app.ui.navigation3.LocalNavigator
import com.wrenway.app.ui.viewmodel.SettingsViewModel
import com.wrenway.core.designsystem.LocalUiMode
import com.wrenway.core.designsystem.UiMode
import com.wrenway.core.designsystem.component.material.SegmentedColumn
import com.wrenway.core.designsystem.component.material.SegmentedDropdownItem
import com.wrenway.core.designsystem.component.material.SegmentedListItem
import com.wrenway.core.designsystem.component.material.SegmentedSwitchItem
import com.wrenway.core.designsystem.theme.LocalEnableBlur
import com.wrenway.core.designsystem.util.BlurredBar
import com.wrenway.core.designsystem.util.rememberBlurBackdrop
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.IconButton as MiuixIconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold as MiuixScaffold
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.basic.TopAppBar as MiuixTopAppBar
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
fun ProxySettingsScreen() {
    val navigator = LocalNavigator.current
    val viewModel = viewModel<SettingsViewModel>()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val onBack = dropUnlessResumed { navigator.pop() }

    val actions = ProxySettingsActions(
        onSetRouteSystemTraffic = viewModel::setRouteSystemTraffic,
        onSetDnsHijacking = viewModel::setDnsHijacking,
        onSetAllowBypass = viewModel::setAllowBypass,
        onSetSystemProxy = viewModel::setSystemProxy,
        onSetTransportIndex = viewModel::setTransportIndex,
        onSetTunStackIndex = viewModel::setTunStackIndex,
        onSetIpv6 = viewModel::setIpv6,
        onSetAllowLan = viewModel::setAllowLan,
        onSetLogLevelIndex = viewModel::setLogLevelIndex,
        onSetMixedPortIndex = viewModel::setMixedPortIndex,
        onSetSniffer = viewModel::setSniffer,
        onSetDnsModeIndex = viewModel::setDnsModeIndex,
        onResetOverrides = viewModel::resetOverrides,
    )

    when (LocalUiMode.current) {
        UiMode.Miuix -> ProxySettingsMiuix(uiState, actions, onBack)
        UiMode.Material -> ProxySettingsMaterial(uiState, actions, onBack)
    }
}

@Composable
private fun transportItems(): List<String> = listOf(
    stringResource(R.string.settings_transport_auto),
    "Hysteria2",
    "VLESS",
)

@Composable
private fun ProxySettingsMiuix(
    uiState: SettingsUiState,
    actions: ProxySettingsActions,
    onBack: () -> Unit,
) {
    val scrollBehavior = MiuixScrollBehavior()
    val backdrop = rememberBlurBackdrop(LocalEnableBlur.current)
    val barColor = if (backdrop != null) Color.Transparent else MiuixTheme.colorScheme.surface

    MiuixScaffold(
        topBar = {
            BlurredBar(backdrop) {
                MiuixTopAppBar(
                    color = barColor,
                    title = stringResource(R.string.settings_proxy_settings),
                    navigationIcon = {
                        MiuixIconButton(onClick = onBack) {
                            MiuixIcon(
                                imageVector = MiuixIcons.Back,
                                contentDescription = null,
                                tint = MiuixTheme.colorScheme.onBackground,
                            )
                        }
                    },
                    scrollBehavior = scrollBehavior,
                )
            }
        },
        popupHost = { },
        contentWindowInsets = WindowInsets.systemBars
            .add(WindowInsets.displayCutout)
            .only(WindowInsetsSides.Horizontal),
    ) { innerPadding ->
        Box(modifier = if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxHeight()
                    .scrollEndHaptic()
                    .overScrollVertical()
                    .nestedScroll(scrollBehavior.nestedScrollConnection)
                    .padding(horizontal = 12.dp),
                contentPadding = innerPadding,
                overscrollEffect = null,
            ) {
                item {
                    MiuixText(
                        text = stringResource(R.string.settings_network_title),
                        modifier = Modifier.padding(start = 12.dp, top = 16.dp, bottom = 6.dp),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    Card(modifier = Modifier.fillMaxWidth()) {
                        SwitchPreference(
                            title = stringResource(R.string.settings_route_system_traffic),
                            summary = stringResource(R.string.settings_route_system_traffic_summary),
                            checked = uiState.routeSystemTraffic,
                            onCheckedChange = actions.onSetRouteSystemTraffic,
                        )
                        SwitchPreference(
                            title = stringResource(R.string.settings_dns_hijacking),
                            summary = stringResource(R.string.settings_dns_hijacking_summary),
                            checked = uiState.dnsHijacking,
                            onCheckedChange = actions.onSetDnsHijacking,
                        )
                        SwitchPreference(
                            title = stringResource(R.string.settings_allow_bypass),
                            summary = stringResource(R.string.settings_allow_bypass_summary),
                            checked = uiState.allowBypass,
                            onCheckedChange = actions.onSetAllowBypass,
                        )
                        SwitchPreference(
                            title = stringResource(R.string.settings_system_proxy),
                            summary = stringResource(R.string.settings_system_proxy_summary),
                            checked = uiState.systemProxy,
                            onCheckedChange = actions.onSetSystemProxy,
                        )
                        OverlayDropdownPreference(
                            title = stringResource(R.string.settings_transport),
                            summary = stringResource(R.string.settings_transport_summary),
                            items = transportItems(),
                            selectedIndex = uiState.transportPreference.ordinal,
                            onSelectedIndexChange = actions.onSetTransportIndex,
                        )
                    }

                    MiuixText(
                        text = stringResource(R.string.settings_override_title),
                        modifier = Modifier.padding(start = 12.dp, top = 16.dp, bottom = 6.dp),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    Card(modifier = Modifier.fillMaxWidth()) {
                        SwitchPreference(
                            title = stringResource(R.string.settings_ipv6),
                            summary = stringResource(R.string.settings_ipv6_summary),
                            checked = uiState.allowIpv6,
                            onCheckedChange = actions.onSetIpv6,
                        )
                        OverlayDropdownPreference(
                            title = stringResource(R.string.settings_tun_stack),
                            summary = stringResource(R.string.settings_tun_stack_summary),
                            items = SettingsViewModel.TUN_STACKS,
                            selectedIndex = SettingsViewModel.TUN_STACKS
                                .indexOf(uiState.tunStack)
                                .coerceAtLeast(0),
                            onSelectedIndexChange = actions.onSetTunStackIndex,
                        )
                        SwitchPreference(
                            title = stringResource(R.string.settings_allow_lan),
                            summary = stringResource(R.string.settings_allow_lan_summary),
                            checked = uiState.allowLan,
                            onCheckedChange = actions.onSetAllowLan,
                        )
                        OverlayDropdownPreference(
                            title = stringResource(R.string.settings_log_level),
                            items = SettingsViewModel.LOG_LEVELS,
                            selectedIndex = SettingsViewModel.LOG_LEVELS
                                .indexOf(uiState.logLevel)
                                .coerceAtLeast(0),
                            onSelectedIndexChange = actions.onSetLogLevelIndex,
                        )
                        OverlayDropdownPreference(
                            title = stringResource(R.string.settings_mixed_port),
                            items = SettingsViewModel.MIXED_PORTS.map { it.toString() },
                            selectedIndex = SettingsViewModel.MIXED_PORTS
                                .indexOf(uiState.mixedPort)
                                .coerceAtLeast(0),
                            onSelectedIndexChange = actions.onSetMixedPortIndex,
                        )
                        SwitchPreference(
                            title = stringResource(R.string.settings_sniffer),
                            summary = stringResource(R.string.settings_sniffer_summary),
                            checked = uiState.snifferEnabled,
                            onCheckedChange = actions.onSetSniffer,
                        )
                        OverlayDropdownPreference(
                            title = stringResource(R.string.settings_dns_mode),
                            items = SettingsViewModel.DNS_MODES,
                            selectedIndex = SettingsViewModel.DNS_MODES
                                .indexOf(uiState.dnsMode)
                                .coerceAtLeast(0),
                            onSelectedIndexChange = actions.onSetDnsModeIndex,
                        )
                        ArrowPreference(
                            title = stringResource(R.string.settings_reset_overrides),
                            summary = stringResource(R.string.settings_reset_overrides_summary),
                            onClick = actions.onResetOverrides,
                        )
                    }
                    MiuixText(
                        text = stringResource(R.string.settings_reconnect_hint),
                        modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 24.dp),
                        fontSize = 12.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProxySettingsMaterial(
    uiState: SettingsUiState,
    actions: ProxySettingsActions,
    onBack: () -> Unit,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())

    Scaffold(
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text(stringResource(R.string.settings_proxy_settings)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surface,
                ),
                windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                scrollBehavior = scrollBehavior,
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                Text(
                    text = stringResource(R.string.settings_network_title),
                    modifier = Modifier.padding(start = 12.dp, top = 4.dp),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            item {
                SegmentedColumn(
                    content = listOf(
                        {
                            SegmentedSwitchItem(
                                title = stringResource(R.string.settings_route_system_traffic),
                                summary = stringResource(R.string.settings_route_system_traffic_summary),
                                checked = uiState.routeSystemTraffic,
                                onCheckedChange = actions.onSetRouteSystemTraffic,
                            )
                        },
                        {
                            SegmentedSwitchItem(
                                title = stringResource(R.string.settings_dns_hijacking),
                                summary = stringResource(R.string.settings_dns_hijacking_summary),
                                checked = uiState.dnsHijacking,
                                onCheckedChange = actions.onSetDnsHijacking,
                            )
                        },
                        {
                            SegmentedSwitchItem(
                                title = stringResource(R.string.settings_allow_bypass),
                                summary = stringResource(R.string.settings_allow_bypass_summary),
                                checked = uiState.allowBypass,
                                onCheckedChange = actions.onSetAllowBypass,
                            )
                        },
                        {
                            SegmentedSwitchItem(
                                title = stringResource(R.string.settings_system_proxy),
                                summary = stringResource(R.string.settings_system_proxy_summary),
                                checked = uiState.systemProxy,
                                onCheckedChange = actions.onSetSystemProxy,
                            )
                        },
                        {
                            SegmentedDropdownItem(
                                title = stringResource(R.string.settings_transport),
                                summary = stringResource(R.string.settings_transport_summary),
                                items = transportItems(),
                                selectedIndex = uiState.transportPreference.ordinal,
                                onItemSelected = actions.onSetTransportIndex,
                            )
                        },
                    )
                )
            }
            item {
                Text(
                    text = stringResource(R.string.settings_override_title),
                    modifier = Modifier.padding(start = 12.dp, top = 12.dp),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            item {
                SegmentedColumn(
                    content = listOf(
                        {
                            SegmentedSwitchItem(
                                title = stringResource(R.string.settings_ipv6),
                                summary = stringResource(R.string.settings_ipv6_summary),
                                checked = uiState.allowIpv6,
                                onCheckedChange = actions.onSetIpv6,
                            )
                        },
                        {
                            SegmentedDropdownItem(
                                title = stringResource(R.string.settings_tun_stack),
                                summary = stringResource(R.string.settings_tun_stack_summary),
                                items = SettingsViewModel.TUN_STACKS,
                                selectedIndex = SettingsViewModel.TUN_STACKS
                                    .indexOf(uiState.tunStack)
                                    .coerceAtLeast(0),
                                onItemSelected = actions.onSetTunStackIndex,
                            )
                        },
                        {
                            SegmentedSwitchItem(
                                title = stringResource(R.string.settings_allow_lan),
                                summary = stringResource(R.string.settings_allow_lan_summary),
                                checked = uiState.allowLan,
                                onCheckedChange = actions.onSetAllowLan,
                            )
                        },
                        {
                            SegmentedDropdownItem(
                                title = stringResource(R.string.settings_log_level),
                                items = SettingsViewModel.LOG_LEVELS,
                                selectedIndex = SettingsViewModel.LOG_LEVELS
                                    .indexOf(uiState.logLevel)
                                    .coerceAtLeast(0),
                                onItemSelected = actions.onSetLogLevelIndex,
                            )
                        },
                        {
                            SegmentedDropdownItem(
                                title = stringResource(R.string.settings_mixed_port),
                                items = SettingsViewModel.MIXED_PORTS.map { it.toString() },
                                selectedIndex = SettingsViewModel.MIXED_PORTS
                                    .indexOf(uiState.mixedPort)
                                    .coerceAtLeast(0),
                                onItemSelected = actions.onSetMixedPortIndex,
                            )
                        },
                        {
                            SegmentedSwitchItem(
                                title = stringResource(R.string.settings_sniffer),
                                summary = stringResource(R.string.settings_sniffer_summary),
                                checked = uiState.snifferEnabled,
                                onCheckedChange = actions.onSetSniffer,
                            )
                        },
                        {
                            SegmentedDropdownItem(
                                title = stringResource(R.string.settings_dns_mode),
                                items = SettingsViewModel.DNS_MODES,
                                selectedIndex = SettingsViewModel.DNS_MODES
                                    .indexOf(uiState.dnsMode)
                                    .coerceAtLeast(0),
                                onItemSelected = actions.onSetDnsModeIndex,
                            )
                        },
                        {
                            SegmentedListItem(
                                onClick = actions.onResetOverrides,
                                headlineContent = { Text(stringResource(R.string.settings_reset_overrides)) },
                                supportingContent = {
                                    Text(stringResource(R.string.settings_reset_overrides_summary))
                                },
                            )
                        },
                    )
                )
            }
            item {
                Text(
                    text = stringResource(R.string.settings_reconnect_hint),
                    modifier = Modifier.padding(start = 12.dp, top = 4.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
