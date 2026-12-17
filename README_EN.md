<div align="center">
  <img src="docs/images/ondune-icon.png" alt="Ondune" width="96" height="96" />

  <h1>Ondune · 音潋</h1>

  <p>Lightweight native Android music, podcast &amp; audiobook client — ~6.15 MB, zero ads, AGSL Liquid Glass &amp; 32-bit DSP</p>

  <p>
    <a href="https://github.com/LexianLix/ondune/releases"><img src="https://img.shields.io/github/v/release/LexianLix/ondune?style=flat-square&color=D95D39&label=Release" alt="Release" /></a>
    <a href="https://github.com/LexianLix/ondune/releases"><img src="https://img.shields.io/github/downloads/LexianLix/ondune/total?style=flat-square&color=201E1D&label=Downloads" alt="Downloads" /></a>
    <img src="https://img.shields.io/badge/Android-12%2B-201E1D?style=flat-square&logo=android&logoColor=white" alt="Android 12+" />
    <img src="https://img.shields.io/badge/Kotlin-Compose%20%2B%20Media3-1A636E?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin" />
  </p>

  <p>
    <a href="README.md">简体中文</a> · English · <a href="https://github.com/LexianLix/ondune/releases/latest">GitHub Releases</a> · <a href="https://myhexu.xyz/dl/ondune">Edge Mirror</a> · <a href="https://myhexu.xyz/work/ondune.html">Website</a>
  </p>
</div>

---

## Screenshots

<table>
  <tr>
    <td align="center" width="33%"><img src="docs/images/ondune-home.webp" alt="Home" /><br /><sub><b>3-Channel Home &amp; Liquid Dock</b></sub></td>
    <td align="center" width="33%"><img src="docs/images/ondune-vinyl.webp" alt="Vinyl Player" /><br /><sub><b>AGSL Liquid Vinyl &amp; Auto-Fallback</b></sub></td>
    <td align="center" width="33%"><img src="docs/images/ondune-lyrics.webp" alt="Lyrics" /><br /><sub><b>120fps Bilingual &amp; Romanized Lyrics</b></sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/images/ondune-rack.webp" alt="3D Rack" /><br /><sub><b>3D Cover Flow Acrylic Rack</b></sub></td>
    <td align="center"><img src="docs/images/ondune-dsp.webp" alt="DSP & AutoEQ" /><br /><sub><b>AutoEQ Calibration &amp; 10-Band DSP</b></sub></td>
    <td align="center"><img src="docs/images/ondune-audiobooks.webp" alt="Audiobooks" /><br /><sub><b>Ximalaya Audiobooks &amp; Podcasts</b></sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/images/ondune-library.webp" alt="Library" /><br /><sub><b>Library, Local FLAC &amp; Navidrome</b></sub></td>
    <td align="center"><img src="docs/images/ondune-settings.webp" alt="Settings" /><br /><sub><b>LRU Cache, AVRCP Lyrics &amp; Keep-Alive</b></sub></td>
    <td align="center"><img src="docs/images/ondune-backup.webp" alt="Backup & WebDAV" /><br /><sub><b>.ondune Backup, WebDAV &amp; Icons</b></sub></td>
  </tr>
</table>

---

## Highlights

- **Multi-Source Streaming & Auto-Fallback**: Unified auth for QQ Music, NetEase, KuGou, KuWo, Ximalaya & Navidrome, with automatic cross-source fallback for grey tracks and 30s previews.
- **Local Lossless & Long-Form Audio**: On-device FLAC / WAV / MP3 scanner with 1-tap online cover & LRC enrichment, plus RSS / OPML / Xiaoyuzhou podcasts and Ximalaya audiobooks (chapter resume, intro/outro skip, Skip Silence).
- **Audiophile 32-bit DSP**: Dynamic LUFS leveling (`-14` music / `-16 dB` spoken), 20+ AutoEQ headphone curves, per-Bluetooth device EQ memory, 10-band parametric EQ, gapless playback & 0–8s crossfade.
- **Tactile UI & Lyrics**: AGSL Liquid Glass & vinyl turntable, 3D acrylic rack, 120fps word-by-word bilingual lyrics, floating desktop lyrics, Bluetooth car/watch AVRCP lyric push & 4×2 home widget.
- **Offline Cache & Data Ownership**: Configurable LRU stream-while-playing cache (512 MB / 1 GB / 2 GB), 15s cosine sleep fade-out, `.ondune` JSON backup & encrypted WebDAV sync.
- **Ultra-Lightweight**: Pure native Kotlin + Compose + ART Baseline Profiles, zero ads/telemetry, **~6.15 MB** (`arm64-v8a`).

---

## Download

Requires **Android 12+ (`arm64-v8a`)**:

- **GitHub Releases**: [Latest Release](https://github.com/LexianLix/ondune/releases/latest)
- **Fast Edge Mirror**: [myhexu.xyz/dl/ondune](https://myhexu.xyz/dl/ondune)

## Build

Requires JDK 17 & Android SDK 35:

```bash
git clone https://github.com/LexianLix/ondune.git
cd ondune
./gradlew assembleRelease
```

---

## Disclaimer

For personal learning and self-use only. Streaming authorization strictly follows your own linked account's upstream entitlement.
