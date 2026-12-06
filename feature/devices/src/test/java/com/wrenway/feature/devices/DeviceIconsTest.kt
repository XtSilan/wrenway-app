package com.wrenway.feature.devices

import com.wrenway.core.model.Device
import com.wrenway.core.model.DeviceStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceIconsTest {

    @Test
    fun `agent platform wins over display names`() {
        val linux = device(agentName = "nodaroo德国", platform = "linux")
        assertTrue(DeviceIcons.isLinux(linux))

        val windows = device(agentName = "Debian机顶盒", platform = "windows")
        assertFalse(DeviceIcons.isLinux(windows))
    }

    @Test
    fun `falls back to name hints when platform is missing`() {
        assertTrue(DeviceIcons.isLinux(device(hostname = "VM-0-5-ubuntu")))
        assertFalse(DeviceIcons.isLinux(device(hostname = "DESKTOP-25GBK8D")))
    }

    @Test
    fun `distro selects a bundled distribution logo`() {
        val ubuntu = device(platform = "linux", distro = "ubuntu")
        assertEquals("device-icons/distros/ubuntu.png", DeviceIcons.assetFor(ubuntu))

        val unknown = device(platform = "linux", distro = "nixos")
        assertEquals("device-icons/linux.svg", DeviceIcons.assetFor(unknown))

        val windows = device(platform = "windows", distro = "windows")
        assertEquals("device-icons/windows.svg", DeviceIcons.assetFor(windows))
    }

    private fun device(
        agentName: String = "agent",
        hostname: String = "host",
        platform: String = "",
        distro: String = "",
        distroLike: String = "",
    ) = Device(
        id = "device-1",
        name = "name",
        room = "",
        agentName = agentName,
        status = DeviceStatus.ONLINE,
        hostname = hostname,
        platform = platform,
        distro = distro,
        distroLike = distroLike,
    )
}
