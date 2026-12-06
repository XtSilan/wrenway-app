package com.wrenway.feature.devices

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DeviceDistroTest {

    @Test
    fun `distro id wins`() {
        assertEquals("ubuntu", DeviceDistro.assetFor("ubuntu", "debian"))
        assertEquals("openwrt", DeviceDistro.assetFor("istoreos", "openwrt"))
        assertEquals("linuxmint", DeviceDistro.assetFor("linuxmint", "ubuntu debian"))
    }

    @Test
    fun `distro like token is used when id is unknown`() {
        assertEquals("debian", DeviceDistro.assetFor("some-debian-derivative", "debian"))
        assertEquals("redhat", DeviceDistro.assetFor("", "rhel fedora"))
    }

    @Test
    fun `unknown or non linux distributions fall back`() {
        assertNull(DeviceDistro.assetFor("nixos", ""))
        assertNull(DeviceDistro.assetFor("", "nixos"))
        assertNull(DeviceDistro.assetFor("", ""))
        assertNull(DeviceDistro.assetFor("windows", ""))
    }
}
