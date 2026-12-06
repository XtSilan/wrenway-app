package com.wrenway.app.ui.screen.about

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.dropUnlessResumed
import com.wrenway.app.BuildConfig
import com.wrenway.app.R
import com.wrenway.core.data.WrenwayGraph
import com.wrenway.core.designsystem.LocalUiMode
import com.wrenway.core.designsystem.UiMode
import com.wrenway.app.ui.navigation3.LocalNavigator
import com.wrenway.app.ui.navigation3.Route
import kotlinx.coroutines.launch

@Composable
fun AboutScreen() {
    val navigator = LocalNavigator.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val updateRepository = WrenwayGraph.container.updateRepository
    val update by updateRepository.state.collectAsStateWithLifecycle()
    val htmlString = stringResource(
        id = R.string.about_source_link,
        "<b><a href=\"https://github.com/XtSilan/wrenway-app\">Github</a></b>"
    )
    val state = AboutUiState(
        title = stringResource(R.string.about),
        appName = stringResource(R.string.app_name),
        versionName = BuildConfig.VERSION_NAME,
        links = extractLinks(htmlString),
        update = update,
    )
    val actions = AboutScreenActions(
        onBack = dropUnlessResumed { navigator.pop() },
        onOpenLink = uriHandler::openUri,
        onCheckUpdate = {
            scope.launch { updateRepository.check(auto = false) }
        },
        onStartUpdate = updateRepository::startUpdate,
        onSkipUpdate = updateRepository::skipUpdate,
        onDismissUpdate = updateRepository::dismiss,
        onOpenLicenses = { navigator.push(Route.Licenses) },
    )

    when (LocalUiMode.current) {
        UiMode.Miuix -> AboutScreenMiuix(state, actions)
        UiMode.Material -> AboutScreenMaterial(state, actions)
    }
}
