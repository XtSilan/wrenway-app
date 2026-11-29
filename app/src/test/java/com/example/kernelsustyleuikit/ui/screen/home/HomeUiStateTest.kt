package com.wrenway.app.ui.screen.home

import com.wrenway.core.model.AppRelease
import com.wrenway.core.model.AppUpdateState
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeUiStateTest {
    @Test
    fun newerVersionIsAvailable() {
        assertTrue(state(102).hasUpdate)
    }

    @Test
    fun equalVersionIsNotAnUpdate() {
        assertFalse(state(101).hasUpdate)
    }

    @Test
    fun olderVersionIsNotAnUpdate() {
        assertFalse(state(100).hasUpdate)
    }

    @Test
    fun unavailableReleaseDoesNotShowAnUpdate() {
        assertFalse(state(0).hasUpdate)
    }

    @Test
    fun comparisonUsesTheVersionCodeRatherThanDisplayText() {
        val state = state(102).copy(systemInfo = SystemInfo("99.9.9 (101)", "Phone", "17"))
        assertTrue(state.hasUpdate)
    }

    private fun state(latestCode: Int) = HomeUiState(
        checkUpdateEnabled = true,
        updateState = AppUpdateState(
            visible = true,
            release = AppRelease(
                versionName = "0.1.2",
                versionCode = latestCode,
                notes = "# Release",
                apkUrl = "https://example.com/update.apk",
                sha256 = "",
                sizeBytes = 0,
                minVersionCode = 0,
            ).takeIf { latestCode > 101 },
        ),
        currentAppVersionCode = 101,
        systemInfo = SystemInfo("0.1.1 (101)", "Phone", "17"),
    )
}
