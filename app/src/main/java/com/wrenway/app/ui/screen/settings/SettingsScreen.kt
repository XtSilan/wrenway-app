package com.wrenway.app.ui.screen.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.wrenway.app.R
import com.wrenway.core.designsystem.LocalUiMode
import com.wrenway.core.designsystem.UiMode
import com.wrenway.core.designsystem.component.dialog.rememberConfirmDialog
import com.wrenway.app.ui.navigation3.Navigator
import com.wrenway.app.ui.navigation3.Route
import com.wrenway.app.ui.viewmodel.SettingsViewModel

@Composable
fun SettingPager(
    navigator: Navigator,
    bottomInnerPadding: Dp,
    onLogout: () -> Unit,
) {
    val viewModel = viewModel<SettingsViewModel>()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        onPauseOrDispose { }
    }

    val logoutTitle = stringResource(R.string.settings_logout)
    val logoutContent = stringResource(R.string.settings_logout_confirm)
    val logoutAction = stringResource(R.string.settings_logout_action)
    val logoutCancel = stringResource(R.string.settings_cancel)
    val logoutDialog = rememberConfirmDialog(onConfirm = onLogout)

    val actions = SettingsScreenActions(
        onSetCheckUpdate = viewModel::setCheckUpdate,
        onOpenTheme = { navigator.push(Route.ColorPalette) },
        onSetUiModeIndex = { index ->
            viewModel.setUiMode(if (index == 0) UiMode.Miuix.value else UiMode.Material.value)
        },
        onOpenAbout = { navigator.push(Route.About) },
        onOpenProxySettings = { navigator.push(Route.ProxySettings) },
        onSetLanguage = { tag -> viewModel.setLanguage(context, tag) },
        onLogout = {
            logoutDialog.showConfirm(
                title = logoutTitle,
                content = logoutContent,
                confirm = logoutAction,
                dismiss = logoutCancel,
            )
        },
    )

    when (LocalUiMode.current) {
        UiMode.Miuix -> SettingPagerMiuix(uiState, actions, bottomInnerPadding)
        UiMode.Material -> SettingPagerMaterial(uiState, actions, bottomInnerPadding)
    }
}
