# dashboard-icons (device distribution logos)

Distribution logos used by the Wrenway Android client. Only the pre-rendered
PNGs under `feature/devices/src/main/assets/device-icons/distros/` are shipped;
the original SVGs are kept here for traceability and regeneration.

- Source: https://github.com/homarr-labs/dashboard-icons
- License: Apache-2.0 (see `LICENSE`)
- Files taken from `svg/` at the repository `main` branch.

## Regenerate the PNG assets

```bash
npm install @resvg/resvg-js
node render.mjs
```

`render.mjs` renders every SVG listed in its mapping table to a 192x192
transparent PNG. Copy the output to
`feature/devices/src/main/assets/device-icons/distros/`.

## File mapping

| Source SVG            | Packaged PNG      | Distribution     |
| --------------------- | ----------------- | ---------------- |
| ubuntu-linux.svg      | ubuntu.png        | Ubuntu           |
| debian-linux.svg      | debian.png        | Debian           |
| raspberry-pi.svg      | raspberrypi.png   | Raspberry Pi OS  |
| fedora.svg            | fedora.png        | Fedora           |
| arch-linux.svg        | arch.png          | Arch Linux       |
| centos.svg            | centos.png        | CentOS           |
| redhat-linux.svg      | redhat.png        | Red Hat          |
| rocky-linux.svg       | rocky.png         | Rocky Linux      |
| alma-linux.svg        | almalinux.png     | AlmaLinux        |
| opensuse.svg          | opensuse.png      | openSUSE         |
| alpine-linux.svg      | alpine.png        | Alpine Linux     |
| openwrt.svg           | openwrt.png       | OpenWrt/iStoreOS |
| kali-linux.svg        | kali.png          | Kali Linux       |
| linux-mint.svg        | linuxmint.png     | Linux Mint       |
| gentoo-linux.svg      | gentoo.png        | Gentoo           |
| proxmox.svg           | proxmox.png       | Proxmox VE       |
