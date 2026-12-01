# Roadmap Improvement — CarAALink (XL7 Custom)

**Status Update — Desember 2026:**
- ✅ Phase 1: Custom Home Screen + Bahasa Indonesia
- ✅ Phase 2: Radio Streaming Indonesia (18 stasiun)
- ✅ Bonus: Foto latar launcher dari galeri HP
- ✅ Bonus: YouTube via WebView di head unit
- ⏳ Phase 3: Media Player Lokal — belum dikerjakan
- ⏳ Car Settings Screen di head unit — belum dikerjakan
- 🔲 Verifikasi hardware XL7 — belum dilakukan (prioritas sebelum Phase 3)

---

## Rekomendasi Langkah Selanjutnya

Urutan ini berlaku setelah semua yang sudah diimplementasi:

### Langkah 1 — Test di XL7 dulu (prioritas tertinggi)

Semua fitur Phase 1 & 2 belum diverifikasi di hardware nyata.
Checklist minimum sebelum lanjut ke Phase 3:

- [ ] Home screen launcher muncul di head unit setelah USB konek
- [ ] Tap tile "Android Auto" di head unit membuka AA
- [ ] Tap tile "Radio" di head unit membuka radio screen
- [ ] Tap tile "YouTube" di head unit membuka WebView YouTube
- [ ] Touch scroll & tap di YouTube WebView berfungsi dari head unit
- [ ] Tombol ◀ Back di YouTube kembali ke halaman sebelumnya atau home
- [ ] Video YouTube bisa diputar (audio via BT ke head unit)
- [ ] Touch pada stasiun radio memulai streaming
- [ ] Audio radio terdengar di speaker head unit via Bluetooth
- [ ] Tombol Back (◀) di radio screen kembali ke home
- [ ] AA keluar → kembali ke home screen (bukan layar CLOSED)
- [ ] Foto wallpaper yang dipilih dari HP tampil sebagai background launcher
- [ ] Teks tetap terbaca di atas foto (gradient overlay cukup gelap)
- [ ] UI tampil dalam Bahasa Indonesia kalau setting diubah

### Langkah 2 — Phase 3: Media Player Lokal

Baru dikerjakan setelah Langkah 1 selesai dan stabil.

**Scope**: putar video/audio dari storage HP, tampil di head unit.

Yang perlu dibuat:
- Tile "Media" di `CarHomePresentation` (saat ini hanya 2 tile)
- `media/LocalMediaPlayer.kt` — ExoPlayer untuk file lokal
- `video/CarMediaPresentation.kt` — UI browser + player di head unit
- `CarDisplay.Mode.MEDIA` + `showMedia()` di `CarDisplay`
- Integrasi di `CarSession.openMedia()`

Catatan desain:
- Tidak bisa jalan bersamaan dengan AA — keduanya butuh encoder surface yang sama
- YouTube tidak bisa di-embed (ToS); alternatif WebView tapi ada limitasi DRM
- Audio keluar via BT A2DP, sama seperti radio

### Langkah 3 — Car Settings Screen di Head Unit

Tombol ⚙ di home screen head unit saat ini hanya kembali ke home (placeholder).
Prioritas paling rendah karena semua pengaturan sudah bisa dilakukan dari HP.

Yang perlu dibuat:
- `video/CarSettingsPresentation.kt` — pilihan langsung dari head unit
- Minimum: pilihan bahasa, info versi
- Opsional: shortcut ke pengaturan video/audio

---

---

## Konteks: Cara Kerja App Saat Ini

```
HP (app running di background)
  │
  ├── Kaki 1: local TCP 127.0.0.1:5277
  │     ↕  Android Auto (Gearhead / AA developer server)
  │     • Version exchange → TLS handshake → Service Discovery
  │     • AA kirim H.264 + AAC-LC
  │     • App balas AV_MEDIA_ACK per frame
  │
  └── Kaki 2: USB (ADB-over-AOA) atau Wi-Fi Direct TCP
        ↕  Head unit XL7
        • tcp:10922  PXC control (JSON, heartbeat 1 Hz)
        • tcp:10921  Mirror control (resolusi, touch, key)
        • tcp:10920  Mirror data (H.264 Annex-B frames)
```

**HP adalah pivot** — dia decode video dari AA, re-encode, lalu kirim ke
head unit. Head unit tidak punya kemampuan render sendiri; semua logika
dan rendering ada di HP.

**Audio** saat ini tidak punya transport ke head unit lewat protokol
CarbitLink. Audio AA keluar dari speaker HP atau via Bluetooth A2DP —
head unit dengar karena HP sudah pair BT dengan head unit.

---

## Batasan Fundamental (Tidak Berubah)

| Hal | Status | Alasan |
|-----|--------|--------|
| Split screen YouTube + Maps di head unit | ❌ Tidak bisa | Domain Android Auto, dikontrol Google |
| Launcher 3D render langsung di head unit | ❌ Tidak bisa | Head unit tidak punya renderer, hanya display receiver |
| App jalan tanpa HP | ❌ Tidak bisa | Semua encoding ada di HP |
| HP harus dibuka / dilihat | ✅ Tidak perlu | Foreground service + wake lock sudah ada |
| HP layar mati, di saku | ✅ Bisa | Sudah diimplementasi sejak awal |
| Audio langsung ke speaker head unit via kabel | ⚠️  Belum ada | CarbitLink audio transport belum ter-reverse-engineer |

---

## Fitur yang Akan Dibangun

### Phase 1 — Custom Home Screen (Launcher)

**Tujuan**: Mengganti status screen bawaan (teks "Waiting…", "Starting…")
dengan tampilan home screen kustom yang di-mirror ke head unit.

**Cara kerja**:
- `CarDisplay` sudah capture apapun yang ada di surface encoder.
- Buat `CarHomeScreen` — sebuah Composable yang di-render ke `Surface`
  yang sama, tampil ketika AA belum dibuka.
- Dari sana user bisa tap tile untuk memilih mode.

**Komponen UI yang direncanakan**:
```
┌─────────────────────────────────────┐
│  [Logo / Branding XL7]              │
│                                     │
│  ┌──────────┐  ┌──────────┐         │
│  │ Android  │  │  Radio   │         │
│  │   Auto   │  │ Indonesia│         │
│  └──────────┘  └──────────┘         │
│                                     │
│  ┌──────────┐  ┌──────────┐         │
│  │  Media   │  │ Settings │         │
│  │  Player  │  │          │         │
│  └──────────┘  └──────────┘         │
└─────────────────────────────────────┘
```

**Touch routing**: touch dari head unit sudah sampai ke `CarSession.onTouch()`
→ `display.touch()`. Home screen tinggal pasang `pointerInput` handler di
Compose.

**Catatan desain**:
- Resolusi render mengikuti `CaptureConfig` dari head unit (1920×720 untuk XL7).
- Semua animasi/visual harus dirender di HP — tidak ada 3D hardware
  acceleration di head unit side.
- Animasi sederhana (logo pulsing, transisi antar tile) tetap bisa
  dilakukan via Compose animation APIs.

**File yang akan dibuat/diubah**:
- `ui/home/CarHomeScreen.kt` — Composable utama
- `ui/home/CarHomeTile.kt` — komponen tile
- `video/CarDisplay.kt` — tambah mode `HOME` selain `STATUS` dan `AA`
- `link/CarSession.kt` — panggil `CarHomeScreen` saat `CONFIG_CAPTURE`
  diterima dan AA belum dibuka (gantikan `openAndroidAuto()` langsung)

---

### Phase 2 — Radio Streaming Indonesia

**Tujuan**: Built-in internet radio player dengan daftar stasiun radio
Indonesia, audio keluar via Bluetooth A2DP ke speaker head unit.

**Cara kerja**:
- Pakai **ExoPlayer** (Media3) untuk streaming audio dari URL.
- UI radio tampil di home screen (di-mirror ke head unit).
- Audio tidak perlu lewat mirror protocol — keluar langsung dari HP
  via Bluetooth A2DP ke head unit, persis seperti audio AA sekarang.

**Daftar stasiun awal** (contoh, akan diperluas):

| Stasiun | URL Stream |
|---------|-----------|
| RRI Pro 1 Jakarta | `http://streaming.rri.co.id/pro1-jkt` |
| RRI Pro 2 Jakarta | `http://streaming.rri.co.id/pro2-jkt` |
| Prambors Jakarta | stream URL Prambors |
| Hard Rock FM | stream URL Hard Rock |
| Delta FM | stream URL Delta FM |
| Sonora FM | stream URL Sonora |
| Elshinta | stream URL Elshinta |

> URL stream akan diverifikasi satu per satu sebelum di-hardcode.
> Idealnya stasiun bisa diupdate via remote JSON tanpa update APK.

**UI yang direncanakan**:
```
┌─────────────────────────────────────┐
│  ◀  Radio Indonesia                 │
│─────────────────────────────────────│
│  ▶ ● RRI Pro 1 Jakarta   [playing] │
│    ○ RRI Pro 2 Jakarta              │
│    ○ Prambors Jakarta               │
│    ○ Hard Rock FM                   │
│    ○ Delta FM                       │
│    ○ Sonora FM                      │
│    ○ Elshinta                       │
│─────────────────────────────────────│
│  [◀◀]  [▶/⏸]  [▶▶]   Vol: ████░  │
└─────────────────────────────────────┘
```

**Touch routing**: tap pada list → `AaSessionProbe` kirim touch ke AA?
Tidak — radio ini **bukan bagian dari AA**. Touch dari head unit ditangkap
di `CarSession.onTouch()` lalu di-route ke `CarHomeScreen` → `RadioScreen`,
terpisah dari AA touch path.

**Komponen yang direncanakan**:
- `radio/RadioStation.kt` — data class daftar stasiun
- `radio/RadioPlayer.kt` — wrapper ExoPlayer/Media3
- `radio/RadioPlayerService.kt` — foreground service terpisah supaya
  audio tidak putus saat mode berganti
- `ui/radio/RadioScreen.kt` — Composable UI radio

**Dependency baru**:
```kotlin
// app/build.gradle.kts
implementation("androidx.media3:media3-exoplayer:1.4.0")
implementation("androidx.media3:media3-ui:1.4.0")
```

**Catatan desain**:
- Radio berjalan di service terpisah supaya audio tidak putus ketika
  user kembali ke Android Auto mode.
- Volume dikontrol via `AudioManager.STREAM_MUSIC` — sama dengan
  volume AA audio sekarang.
- Routing audio eksplisit ke A2DP mengikuti pola yang sudah ada di
  `AaAudioPlayer.kt`.

---

### Phase 3 — Media Player Lokal

**Tujuan**: Putar video/audio dari storage HP, tampil di head unit.

**Cara kerja**:
- UI browser file/folder di `MediaScreen`.
- Video di-render ke `Surface` yang sama dengan encoder input.
- Audio keluar via Bluetooth A2DP.

**Catatan desain**:
- Ini **berbeda** dari AA media — tidak butuh AA sama sekali.
- Tapi tidak bisa berjalan bersamaan dengan AA (keduanya butuh encoder
  input surface yang sama).
- Perlu manajemen mode yang jelas: HOME → MEDIA atau HOME → AA,
  tidak bisa keduanya sekaligus.
- YouTube tidak bisa di-embed langsung karena ToS YouTube.
  Alternatif: browser WebView (dengan limitasi DRM).

**File yang akan dibuat**:
- `media/LocalMediaPlayer.kt`
- `ui/media/MediaBrowserScreen.kt`
- `ui/media/MediaPlayerScreen.kt`

---

## Arsitektur Screen/Mode Baru

Saat ini `CarDisplay` punya tiga mode:
```kotlin
enum class Mode { STATUS, AA, /* baru: */ HOME, RADIO, MEDIA }
```

Flow baru:
```
CONFIG_CAPTURE diterima
  │
  ├─ [pertama kali] → tampilkan HOME screen
  │     │
  │     ├─ tap "Android Auto" → openAndroidAuto() (flow existing)
  │     ├─ tap "Radio"        → openRadioScreen()
  │     └─ tap "Media"        → openMediaScreen()
  │
  └─ [HOME/RADIO/MEDIA] key HOME/BACK dari head unit → kembali ke HOME
```

---

## Prasyarat Teknis Sebelum Implementasi

Sebelum mulai Phase 1, perlu dipastikan:

- [ ] **Touch coordinate mapping di home screen**: verifikasi bahwa
  koordinat touch dari `MirrorControlChannel` (dalam koordinat 1920×720)
  mapping dengan benar ke Composable di `CarHomeScreen`.
- [ ] **Surface lifecycle**: pastikan transisi mode (HOME → AA → HOME)
  tidak meninggalkan surface yang abandoned/leaked.
- [ ] **Encoder idle handling**: saat HOME screen diam (tidak ada animasi),
  encoder tidak perlu encode terus. Perlu idle frame strategy supaya
  head unit pull request tetap terjawab tanpa menyedot CPU.

---

## Hal yang Sengaja Tidak Dibangun

| Fitur | Alasan tidak dibangun |
|-------|----------------------|
| Split screen YouTube + Maps | AA tidak support custom layout; YouTube ToS tidak izinkan embed |
| Visualisasi 3D XL7 (animasi 3D model mobil) | Butuh OpenGL/Vulkan render ke Surface; complexity tinggi vs value rendah untuk use case mengemudi |
| Audio transport ke head unit via kabel | CarbitLink audio framing belum ter-reverse-engineer; audio via BT sudah cukup |
| Launcher pengganti AA sepenuhnya | AA yang handle navigasi, Maps, calls — reimplementasi semua itu tidak realistis |

---

## Urutan Implementasi yang Disarankan

```
1. CarHomeScreen (Composable dasar, tanpa animasi dulu)
   → Verifikasi touch mapping ke head unit
   → Verifikasi surface lifecycle

2. Tambah tile Radio ke CarHomeScreen
   → Implementasi RadioPlayer (ExoPlayer)
   → Daftar stasiun + UI RadioScreen

3. Polish CarHomeScreen
   → Animasi transisi
   → Branding / theming

4. MediaPlayer (opsional, setelah radio stabil)
```

---

## Referensi Kode yang Relevan

| File | Relevansi |
|------|-----------|
| `link/CarSession.kt` | Orkestrasi utama; `onCaptureConfig()` adalah titik masuk pertama |
| `video/CarDisplay.kt` | Manajemen mode dan surface |
| `aa/AaSessionProbe.kt` | AA protocol; jangan diubah untuk fitur non-AA |
| `link/MirrorChannels.kt` | Touch/key event dari head unit |
| `settings/AppSettings.kt` | Storage preference; tambah setting baru di sini |
| `service/UsbLinkForegroundService.kt` | Service lifecycle; Radio service akan mengikuti pola yang sama |

---

*Dokumen ini akan diupdate setiap kali ada keputusan desain baru sebelum
atau selama implementasi. Jangan tambahkan detail implementasi yang belum
dikonfirmasi — tandai sebagai `TODO` atau `UNKNOWN` mengikuti konvensi
`CarbitLink-Protocol.md`.*
