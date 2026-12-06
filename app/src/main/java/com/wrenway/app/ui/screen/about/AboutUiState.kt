package com.wrenway.app.ui.screen.about

import androidx.compose.runtime.Immutable
import com.wrenway.core.model.AppUpdateState

@Immutable
data class AboutUiState(
    val title: String,
    val appName: String,
    val versionName: String,
    val links: List<LinkInfo>,
    val update: AppUpdateState = AppUpdateState(),
)

@Immutable
data class AboutScreenActions(
    val onBack: () -> Unit,
    val onOpenLink: (String) -> Unit,
    val onCheckUpdate: () -> Unit,
    val onStartUpdate: () -> Unit,
    val onSkipUpdate: () -> Unit,
    val onDismissUpdate: () -> Unit,
    val onOpenLicenses: () -> Unit,
)
