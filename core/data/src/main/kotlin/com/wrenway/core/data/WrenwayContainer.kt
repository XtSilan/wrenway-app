package com.wrenway.core.data

import android.content.Context
import com.wrenway.core.auth.AuthManager
import com.wrenway.core.auth.CaptchaCoordinator
import com.wrenway.core.auth.EncryptedTokenStore
import com.wrenway.core.auth.TokenStore
import com.wrenway.core.network.ApiConfig
import com.wrenway.core.network.GitHubApi
import com.wrenway.core.network.NoopTokenProvider
import com.wrenway.core.network.createWrenwayApi

class WrenwayContainer(
    context: Context,
    currentVersionCode: Int,
) {
    val appContext: Context = context.applicationContext

    val tokenStore: TokenStore = EncryptedTokenStore(appContext)
    private val publicApi = createWrenwayApi(ApiConfig.BASE_URL, NoopTokenProvider)
    val authManager = AuthManager(tokenStore, publicApi)
    private val authenticatedApi = createWrenwayApi(ApiConfig.BASE_URL, authManager)
    val repository = WrenwayRepository(authenticatedApi, publicApi, authManager)
    val captchaCoordinator = CaptchaCoordinator()
    private val appUpdater = AppUpdater(appContext)
    val updateRepository = AppUpdateRepository(
        appContext,
        GitHubApi(GitHubApi.OWNER, GitHubApi.REPO),
        appUpdater,
        currentVersionCode,
    )
}

object WrenwayGraph {
    lateinit var container: WrenwayContainer
        private set

    fun initialize(context: Context, currentVersionCode: Int) {
        if (!::container.isInitialized) {
            container = WrenwayContainer(context, currentVersionCode)
        }
    }
}
