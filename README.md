<p align="center">
  <img src="assets/qube.svg" alt="QubeVM" width="140"/>
</p>

<h1 align="center">QubeVM</h1>

<p align="center">A QEMU-based emulator and virtualizer for Android</p>

<p align="center">
  <a href="https://discord.gg/dZbQeakC6Y"><img src="https://img.shields.io/badge/Discord-5865F2?logo=discord&logoColor=ffffff&style=flat" alt="Discord"></a>
</p>

## What it does

Emulates full virtual machines on Android, allowing you to install and run guest operating systems natively inside the app

QubeVM currently ships with **QEMU 11.2.0 and 7.2.22**, compiled natively for Android as a `.so` library without third-party wrappers

## Requirements

- **Android 11+**
- **2 GB RAM minimum** (more depending on guest OS)
- **64-bit CPU** (ARM64 or x86_64)
- **Root (optional)** for KVM on custom kernels

## Docs

For more information, check the [docs](https://qubevm.vercel.app/docs)

## License

This project is licensed under the **GNU General Public License v3.0**
See [COPYING](COPYING) for more details

## Credits

QubeVM is a forked and improved version of the [Limbo PC Emulator](https://github.com/limboemu/limbo), however it depends on these projects too:

- [qemu](https://github.com/qemu/qemu)
- [glib](https://gitlab.gnome.org/GNOME/glib.git)
- [virglrenderer](https://gitlab.freedesktop.org/virgl/virglrenderer)
- [libepoxy](https://github.com/anholt/libepoxy)
- [pixman](https://gitlab.freedesktop.org/pixman)
- [libffi](https://github.com/libffi/libffi)
- [libslirp](https://gitlab.freedesktop.org/slirp/libslirp)
- [avnc](https://github.com/gujjwal00/avnc)
- [dxvk](https://github.com/doitsujin/DXVK)
- [qemu-vmvga](https://github.com/qemus/qemu-vmvga)
