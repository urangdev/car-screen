<p align="center">
  <a href="#download"><img src="docs/social-preview.jpg" alt="AA Bridge: Android Auto on CarbitLink and QDLink car screens. Reported working on Geely, Chery, Changan, BAIC and Livan." width="100%" /></a>
</p>

<p align="center">
  <a href="https://github.com/alimorgaan/AA-Bridge/releases/latest"><img src="https://img.shields.io/github/downloads/alimorgaan/AA-Bridge/total?label=downloads&color=0F766E" alt="Downloads" /></a>
  <a href="https://github.com/alimorgaan/AA-Bridge/stargazers"><img src="https://img.shields.io/github/stars/alimorgaan/AA-Bridge?style=flat&color=0F766E" alt="Stars" /></a>
</p>

AA Bridge brings Android Auto to cars whose screen only supports CarbitLink (also called EasyConnection) or QDLink phone mirroring.

The app runs on your phone. It starts a local Android Auto session and sends it to the car, over a USB cable or wirelessly over Wi-Fi Direct. Touches on the car screen go back to Android Auto.

## Download

> **XL7 Custom Build (v1.6.2)** — fork dengan fitur tambahan khusus Suzuki XL7:
> - 🏠 Home screen launcher (Android Auto, Radio, YouTube, Split Screen)
> - 📻 Radio streaming Indonesia — 18 stasiun (RRI, Prambors, iRadio, Gen FM, Global Radio, Jak FM, dll)
> - ▶ YouTube via WebView langsung di head unit
> - ⊞ Split Screen — YouTube + Google Maps side by side
> - 🖼 Foto latar launcher dari galeri HP
> - 🇮🇩 Antarmuka Bahasa Indonesia
> - 🎙 Perintah suara Bahasa Indonesia (50+ perintah)
> - 🌡 Adaptive bitrate — otomatis turun saat HP panas
> - ❄️ Cool mode — cap bitrate untuk kurangi beban thermal
> - 🔌 OBD-II — data kendaraan real-time via Bluetooth ELM327
>
> **[⬇ Download AA-Bridge XL7 – Versi Terbaru](https://github.com/urangdev/car-screen/releases/latest/download/AA-Bridge-v1.6.2-XL7.apk)**
>
> Atau lihat semua versi di [halaman Releases](https://github.com/urangdev/car-screen/releases/latest).
> Android akan meminta izin install dari sumber tidak dikenal — pilih **Izinkan**.

---

Download versi asli (upstream): [AA-Bridge.apk](https://github.com/alimorgaan/AA-Bridge/releases/latest/download/AA-Bridge.apk), the latest release. Android asks once to allow installs from your browser or chat app. The app checks for updates by itself.

If AA Bridge works in your car, star this repo. It helps other owners find it.

## Screenshots

<p align="center">
  <img src="docs/screenshots/android-auto-starting.webp" alt="Android Auto starting on the screen of a 2026 Geely Emgrand" width="480" />
</p>
<p align="center"><sub>2026 Geely Emgrand (head unit EC-KY-4350).</sub></p>
<p align="center">
  <img src="docs/screenshots/home-searching.png" alt="AA Bridge looking for the car" height="280" />
  <img src="docs/screenshots/home-connected.jpg" alt="AA Bridge connected, with Android Auto on the car screen" height="280" />
</p>

## Will it work in my car?

- **Tested:** 2026 Geely Emgrand (Egypt, head unit EC-KY-4350), over cable and wireless. One other CarbitLink head unit over cable. A 2026 Geely Emgrand with QDLink over cable.
- **Reported working by owners:** Geely Atlas Pro 2023 (CarbitLink, cable), Livan X3 Pro (CarbitLink), Chery Tiggo 8 (QDLink), BAIC BJ30 and Changan CS35 Plus.
- **Likely to work:** cars from Geely, Chery, Jetour, BAIC, JAC, GAC and Proton whose screen has CarbitLink, EasyConnection or a "phone link" app. This list comes from adapter listings and owner guides, not from our own tests.
- **Tried it in your car?** Open an [issue](../../issues) with the car model and year, the name of the phone-link app on the car screen, cable or wireless, and whether it worked.

## What you need

- An Android 10 or newer phone with Android Auto
- A car whose screen has CarbitLink, EasyConnection or QDLink
- A USB data cable, or Wi-Fi turned on for wireless

## Setup

Video guide in Egyptian Arabic: [Facebook](https://www.facebook.com/AliM.morgaan/videos/opensource-carbitlink-androidauto/1194070902984423/) or [Instagram](https://www.instagram.com/reel/DfsoA1Px5fV/).

The app walks you through this the first time:

1. Allow notifications, location and the microphone.
2. Turn on Android Auto developer mode: open Android Auto settings and tap Version 10 times.
3. Start Android Auto's server: tap ⋮, then Start head unit server.
4. Connect to your car:
   - **Cable:** plug the phone into the car's USB port, then choose AA Bridge and Always.
   - **Wireless:** tap Connect without a cable, then tap your car. Keep the car screen on the phone-link page.

## Every drive

- **Cable:** plug in. Android Auto opens on the car screen by itself.
- **Wireless:** open AA Bridge. It finds your car and connects. You can close the app after that.

Plugging in the cable while connected wirelessly switches over without restarting Android Auto. Music, navigation voice and calls play through the phone's Bluetooth to the car, so keep the phone paired with the car.

## If something goes wrong

- **"Android Auto needs a tap":** Android Auto's server stops when the phone restarts. Tap the notification, then ⋮ and Start head unit server.
- **Stuck on "Starting…":** go to Settings → Apps → Android Auto → Force stop, then start the server again.
- **The QDLink app opens instead:** go to Settings → Apps → QDLink → Open by default, clear it, then plug in again and choose AA Bridge.
- **Can't find your car:** make sure the car screen is on and showing the phone-link page, Wi-Fi is on, and the phone is close by.

## Known limits

- Android Auto's developer mode is not an official feature, so an Android Auto update can break it.
- QDLink cars work over cable only.

## What's new in v1.6.2 (XL7 Custom)

| Versi | Perubahan |
|---|---|
| **v1.6.2** | 🐛 Fix icon launcher — icon Android default tidak muncul lagi |
| **v1.6.1** | 🖼 Icon launcher baru (Futuristik XL7) · 🔕 Notifikasi update palsu dihilangkan |
| **v1.6.0** | 🎙 Perintah suara · 🌡 Adaptive bitrate · ❄️ Cool mode · 🔌 OBD-II |
| **v1.5.0** | 🏠 Home launcher · 📻 Radio Indonesia · ▶ YouTube · ⊞ Split Screen · 🖼 Wallpaper · 🇮🇩 Bahasa Indonesia |

Fitur lengkap di fork ini dibanding versi upstream (v1.3.0):

| Fitur | Keterangan |
|---|---|
| 🏠 Home screen launcher | Tampil di head unit setelah USB konek — pilih AA, Radio, YouTube, atau Split Screen |
| 📻 Radio Indonesia | 18 stasiun streaming: RRI, Prambors, Elshinta, iRadio, Gen FM, Jak FM, Global Radio, Hard Rock FM, dll |
| ▶ YouTube | WebView langsung di head unit, touch dari layar mobil berfungsi |
| ⊞ Split Screen | YouTube di kiri + Google Maps di kanan, keduanya touchable |
| 🖼 Foto latar launcher | Upload foto mobil kamu dari galeri HP sebagai background launcher |
| 🇮🇩 Bahasa Indonesia | Seluruh antarmuka tersedia dalam Bahasa Indonesia |
| ↩ Kembali ke home | Keluar dari AA/Radio/YouTube/Split kembali ke home launcher, bukan layar kosong |
| 🎙 Perintah suara | 50+ perintah Bahasa Indonesia: buka AA, putar radio, arahkan ke, cari di YouTube, volume, dll |
| 🌡 Adaptive bitrate | Encoder otomatis turunkan bitrate saat HP panas (thermal-aware) |
| ❄️ Cool mode | Cap bitrate di 3.5 Mbps untuk kurangi beban thermal |
| 🔌 OBD-II | Koneksi Bluetooth ELM327 — kecepatan, RPM, suhu, throttle, tegangan, BBM |

## Building

Needs JDK 17 and the Android SDK.

```bash
./gradlew assembleDebug
```

Release builds are signed only when `keystore.properties` (storeFile, storePassword, keyAlias, keyPassword) is in the project root. It is gitignored.

## Credits

Based on [CarAALink](https://github.com/JObersi10/CarAALink) by JObersi10. The Android Auto head unit certificate comes from aasdk, see [PROVENANCE.md](app/src/main/assets/aa/PROVENANCE.md).

## License

GPL-3.0, see [LICENSE](LICENSE).

Android Auto is a trademark of Google LLC. AA Bridge is not affiliated with Google or the makers of CarbitLink or QDLink.
