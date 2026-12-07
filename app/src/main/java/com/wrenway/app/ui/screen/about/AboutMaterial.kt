package com.wrenway.app.ui.screen.about

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Update
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.wrenway.app.R
import com.wrenway.core.designsystem.component.material.ExpressiveScaffold
import com.wrenway.core.designsystem.component.material.SegmentedColumn
import com.wrenway.core.designsystem.component.material.SegmentedListItem
import com.wrenway.core.designsystem.component.material.TopBarBackButton
import com.wrenway.core.designsystem.component.material.expressiveTopAppBarColors

@Composable
fun AboutScreenMaterial(
    state: AboutUiState,
    actions: AboutScreenActions,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())

    ExpressiveScaffold(
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text(state.title) },
                navigationIcon = {
                    TopBarBackButton(onClick = actions.onBack)
                },
                colors = expressiveTopAppBarColors(),
                scrollBehavior = scrollBehavior
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .nestedScroll(scrollBehavior.nestedScrollConnection)
        ) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .padding(vertical = 48.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(180.dp, 96.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.wren_logo),
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(10.dp)
                        )
                    }
                    Text(
                        modifier = Modifier.padding(top = 12.dp),
                        text = state.appName,
                        fontWeight = FontWeight.Medium,
                        fontSize = MaterialTheme.typography.headlineMedium.fontSize
                    )
                    Text(
                        text = state.versionName,
                        fontSize = MaterialTheme.typography.bodyMedium.fontSize
                    )
                }
            }
            item {
                SegmentedColumn(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    content = buildList {
                        add {
                            SegmentedListItem(
                                onClick = actions.onCheckUpdate,
                                colors = ListItemDefaults.segmentedColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceBright,
                                    disabledContainerColor = MaterialTheme.colorScheme.surfaceBright,
                                    supportingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                                leadingContent = {
                                    Icon(Icons.Rounded.Update, contentDescription = null)
                                },
                                headlineContent = {
                                    Text(stringResource(R.string.about_check_update))
                                },
                                supportingContent = aboutUpdateSummary(state.update)?.let { summary ->
                                    { Text(summary) }
                                },
                            )
                        }
                        add {
                            SegmentedListItem(
                                onClick = actions.onOpenLicenses,
                                colors = ListItemDefaults.segmentedColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceBright,
                                    disabledContainerColor = MaterialTheme.colorScheme.surfaceBright,
                                    supportingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                                headlineContent = {
                                    Text(stringResource(R.string.about_open_source))
                                },
                            )
                        }
                        state.links.forEach { linkInfo ->
                            add {
                                SegmentedListItem(
                                    onClick = { actions.onOpenLink(linkInfo.url) },
                                    // Match upstream About without restyling other template screens.
                                    colors = ListItemDefaults.segmentedColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceBright,
                                        disabledContainerColor = MaterialTheme.colorScheme.surfaceBright,
                                        supportingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    ),
                                    headlineContent = { Text(linkInfo.fullText) }
                                )
                            }
                        }
                    }
                )
                Spacer(
                    Modifier.height(
                        WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() +
                                WindowInsets.captionBar.asPaddingValues().calculateBottomPadding()
                    )
                )
            }
        }
    }

    AboutUpdateDialogMaterial(state, actions)
}

@Composable
private fun AboutUpdateDialogMaterial(state: AboutUiState, actions: AboutScreenActions) {
    val release = state.update.release
    if (release == null || !state.update.visible) return
    val percent = if (state.update.totalBytes > 0) {
        ((state.update.downloadedBytes * 100) / state.update.totalBytes).toInt().coerceIn(0, 100)
    } else {
        0
    }
    AlertDialog(
        onDismissRequest = actions.onDismissUpdate,
        title = { Text(stringResource(R.string.about_update_found, release.versionName)) },
        text = {
            Column {
                if (release.notes.isNotBlank()) {
                    Text(release.notes)
                }
                if (state.update.downloading) {
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.about_downloading_progress, percent))
                } else if (state.update.resumable) {
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.about_download_paused, percent))
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = actions.onStartUpdate,
                enabled = !state.update.downloading,
            ) {
                Text(
                    when {
                        state.update.downloaded -> stringResource(R.string.about_install_update)
                        state.update.resumable -> stringResource(R.string.about_resume_download, percent)
                        else -> stringResource(R.string.about_update_download)
                    },
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = actions.onSkipUpdate,
                enabled = !state.update.downloading,
            ) {
                Text(stringResource(R.string.about_update_skip))
            }
        },
    )
}

@Composable
private fun aboutUpdateSummary(update: com.wrenway.core.model.AppUpdateState): String? {
    val release = update.release
    val percent = if (update.totalBytes > 0) {
        ((update.downloadedBytes * 100) / update.totalBytes).toInt().coerceIn(0, 100)
    } else {
        0
    }
    return when {
        update.checking -> stringResource(R.string.about_checking_update)
        update.downloading -> stringResource(R.string.about_downloading_progress, percent)
        update.paused -> stringResource(R.string.about_download_paused, percent)
        !update.error.isNullOrBlank() -> update.error
        release != null -> stringResource(R.string.about_update_found, release.versionName)
        update.upToDate -> stringResource(R.string.about_update_latest)
        else -> null
    }
}
