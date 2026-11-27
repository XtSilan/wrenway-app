package com.wrenway.core.designsystem.util

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.core.content.pm.PackageInfoCompat

@Immutable
data class AppVersion(
    val versionName: String,
    val versionCode: Long,
)

fun getAppVersion(context: Context): AppVersion {
    val packageInfo = context.packageManager.getPackageInfo(context.packageName, 0)!!
    return AppVersion(
        versionName = packageInfo.versionName!!,
        versionCode = PackageInfoCompat.getLongVersionCode(packageInfo),
    )
}
