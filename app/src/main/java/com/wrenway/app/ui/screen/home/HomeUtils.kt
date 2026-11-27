package com.wrenway.app.ui.screen.home

import androidx.compose.runtime.Immutable

@Immutable
data class SystemInfo(
    val appVersion: String,
    val deviceModel: String,
    val androidVersion: String,
)
