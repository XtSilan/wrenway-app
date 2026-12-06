package com.wrenway.feature.devices

/**
 * Maps the Linux distribution reported by the control plane to a bundled logo.
 * `distro` wins; otherwise each token of `distroLike` is tried. Unknown Linux
 * distributions return null so callers fall back to the generic Tux icon.
 */
object DeviceDistro {
    private val exact = mapOf(
        "ubuntu" to "ubuntu",
        "debian" to "debian",
        "raspbian" to "raspberrypi",
        "raspberrypi" to "raspberrypi",
        "raspberry-pi" to "raspberrypi",
        "raspberry-pi-os" to "raspberrypi",
        "fedora" to "fedora",
        "arch" to "arch",
        "archlinux" to "arch",
        "arch-linux" to "arch",
        "centos" to "centos",
        "rhel" to "redhat",
        "redhat" to "redhat",
        "red-hat" to "redhat",
        "rocky" to "rocky",
        "rockylinux" to "rocky",
        "almalinux" to "almalinux",
        "alma" to "almalinux",
        "opensuse-leap" to "opensuse",
        "opensuse-tumbleweed" to "opensuse",
        "opensuse" to "opensuse",
        "sles" to "opensuse",
        "suse" to "opensuse",
        "alpine" to "alpine",
        "openwrt" to "openwrt",
        "istoreos" to "openwrt",
        "kali" to "kali",
        "linuxmint" to "linuxmint",
        "linux-mint" to "linuxmint",
        "mint" to "linuxmint",
        "gentoo" to "gentoo",
        "proxmox" to "proxmox",
    )

    private val like = mapOf(
        "ubuntu" to "ubuntu",
        "debian" to "debian",
        "fedora" to "fedora",
        "rhel" to "redhat",
        "redhat" to "redhat",
        "centos" to "centos",
        "suse" to "opensuse",
        "opensuse" to "opensuse",
        "arch" to "arch",
        "alpine" to "alpine",
        "openwrt" to "openwrt",
        "gentoo" to "gentoo",
    )

    /** Returns the packaged icon name (without directory or extension). */
    fun assetFor(distro: String, distroLike: String): String? {
        val id = distro.trim().lowercase()
        exact[id]?.let { return it }
        distroLike.trim().lowercase()
            .split(' ', '\t', ',')
            .filter { it.isNotBlank() }
            .forEach { token ->
                exact[token]?.let { return it }
                like[token]?.let { return it }
            }
        return null
    }
}
