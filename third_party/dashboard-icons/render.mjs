import fs from 'node:fs'
import path from 'node:path'
import { Resvg } from '@resvg/resvg-js'

const inputDir = path.resolve('svg')
const outputDir = path.resolve('png')
fs.mkdirSync(outputDir, { recursive: true })

const mapping = {
  'ubuntu-linux.svg': 'ubuntu.png',
  'debian-linux.svg': 'debian.png',
  'raspberry-pi.svg': 'raspberrypi.png',
  'fedora.svg': 'fedora.png',
  'arch-linux.svg': 'arch.png',
  'centos.svg': 'centos.png',
  'redhat-linux.svg': 'redhat.png',
  'rocky-linux.svg': 'rocky.png',
  'alma-linux.svg': 'almalinux.png',
  'opensuse.svg': 'opensuse.png',
  'alpine-linux.svg': 'alpine.png',
  'openwrt.svg': 'openwrt.png',
  'kali-linux.svg': 'kali.png',
  'linux-mint.svg': 'linuxmint.png',
  'gentoo-linux.svg': 'gentoo.png',
  'proxmox.svg': 'proxmox.png',
}

for (const [source, target] of Object.entries(mapping)) {
  const svg = fs.readFileSync(path.join(inputDir, source), 'utf8')
  const resvg = new Resvg(svg, {
    fitTo: { mode: 'width', value: 192 },
    background: 'rgba(0,0,0,0)',
  })
  const png = resvg.render().asPng()
  fs.writeFileSync(path.join(outputDir, target), png)
  console.log(`${source} -> ${target} (${png.length} bytes)`)
}
