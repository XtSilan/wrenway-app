package com.wrenway.app

import android.app.Application
import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Build
import android.os.UserManager
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import com.github.kr328.clash.common.Global
import com.wrenway.core.data.WrenwayGraph
import com.wrenway.core.designsystem.util.LocaleHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

lateinit var wrenwayApp: WrenwayApplication

class WrenwayApplication : Application(), ViewModelStoreOwner {

    companion object {
        fun setEnableOnBackInvokedCallback(appInfo: ApplicationInfo, enable: Boolean) {
            runCatching {
                val applicationInfoClass = ApplicationInfo::class.java
                val method = applicationInfoClass.getDeclaredMethod(
                    "setEnableOnBackInvokedCallback",
                    Boolean::class.javaPrimitiveType,
                )
                method.isAccessible = true
                method.invoke(appInfo, enable)
            }
        }
    }

    private val appViewModelStore by lazy { ViewModelStore() }
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private fun isUserUnlocked(): Boolean =
        getSystemService(UserManager::class.java)?.isUserUnlocked == true

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(LocaleHelper.wrap(base))
        Global.init(this)
    }

    override fun onCreate() {
        super.onCreate()
        wrenwayApp = this
        WrenwayGraph.initialize(this, BuildConfig.VERSION_CODE)

        if (!isUserUnlocked()) {
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val prefs = this.getSharedPreferences("settings", MODE_PRIVATE)
            val enable = prefs.getBoolean("enable_predictive_back", true)
            HiddenApiBypassCompat.enable(applicationInfo, enable)
        }

        val prefs = getSharedPreferences("settings", MODE_PRIVATE)
        appScope.launch {
            runCatching { WrenwayGraph.container.updateRepository.cleanup() }
            if (prefs.getBoolean("check_update", true)) {
                runCatching { WrenwayGraph.container.updateRepository.check(auto = true) }
            }
        }
    }

    override val viewModelStore: ViewModelStore
        get() = appViewModelStore
}

private object HiddenApiBypassCompat {
    fun enable(appInfo: ApplicationInfo, enable: Boolean) {
        runCatching {
            org.lsposed.hiddenapibypass.HiddenApiBypass.addHiddenApiExemptions(
                "Landroid/content/pm/ApplicationInfo;->setEnableOnBackInvokedCallback",
            )
            WrenwayApplication.setEnableOnBackInvokedCallback(appInfo, enable)
        }
    }
}
