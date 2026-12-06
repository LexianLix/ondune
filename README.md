<div align="center">
  <img src="docs/images/ondune-icon.png" alt="Ondune Icon" width="104" height="104" style="border-radius: 24px;" />

  <h1>Ondune · 音潋</h1>

  <p>
    <strong>Native Android Music Client crafted with Kotlin, Jetpack Compose, AGSL Liquid-Glass Vinyl Shaders &amp; Media3.</strong>
  </p>

  <p>
    <a href="README_ZH.md">简体中文</a> ·
    <a href="#-highlights">Highlights</a> ·
    <a href="#-architecture">Architecture</a> ·
    <a href="#-build-from-source">Build</a> ·
    <a href="docs/FRONTEND_HANDOFF.md">Integration Docs</a> ·
    <a href="https://myhexu.xyz/">Author's Site</a>
  </p>

  <p>
    <img src="https://img.shields.io/badge/Android-12%2B%20(API%2031)-201E1D?style=flat-square&logo=android&logoColor=white" alt="Android 12+" />
    <img src="https://img.shields.io/badge/Kotlin-2.1%20%2B%20Compose-1A636E?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin + Compose" />
    <img src="https://img.shields.io/badge/Audio-Media3%20%2B%20Hilt%20%2B%20Room-D95D39?style=flat-square" alt="Media3 + Hilt + Room" />
    <img src="https://img.shields.io/badge/UI-AGSL%20Shader%20%2B%20Haze-52525B?style=flat-square" alt="AGSL + Haze" />
  </p>
</div>

<p align="center">
  <img src="docs/images/ondune-vinyl.webp" width="196" alt="Liquid-Glass Vinyl Turntable" />
  &nbsp;
  <img src="docs/images/ondune-rack.webp" width="196" alt="3D Acrylic Record Rack" />
  &nbsp;
  <img src="docs/images/ondune-lyrics.webp" width="196" alt="Centered Lyrics & Wave Progress" />
  &nbsp;
  <img src="docs/images/ondune-library.webp" width="196" alt="Personal Library" />
</p>

---

## ✨ Highlights (v0.9.1-beta.1)

- **Living Music-Adaptive App Backdrop**: Real-time high-saturation album palette extraction + ultra-blurred cover crossfade wash + gently drifting aurora mesh across the entire app, breathing with the playing track.
- **Resilient 6-Platform Auth & Mobile-First Login**: Hardened dual-backup encrypted credential vault with proactive keep-alive and domain-scoped sign-out; adds **native NetEase QR & SMS login**, one-tap **Save QR & Launch App**, a dedicated **Full-Screen Modal Login Browser** (Desktop/Mobile UA toggle, app-hijack scheme blocker, 800ms live cookie capture), and **1-tap smart clipboard credential detection**.
- **Ximalaya Mobile Audiobooks & Account Subscription Sync**: Direct mobile discovery, search, and album track endpoints (zero web WAF), plus automatic sync of logged-in user subscriptions.
- **Cross-Platform Grey-Track & 30s-Preview Auto-Fallback**: Automatically detects copyright-locked or 30s VIP trial streams and seamlessly resolves the full track across QQ / NetEase / KuGou / KuWo using title + artist + duration matching.
- **Audio-Reactive AGSL Liquid Vinyl & 10-Band Custom EQ**: Zero-overhead real-time bass/RMS envelope drives organic AGSL vinyl & aurora pulse while preserving Bit-Perfect passthrough; upgraded 32-bit DSP sheet with interactive **10-band parametric EQ curve** and headphone presets.
- **Local Lossless Library (`MediaStore`) + Navidrome / OpenSubsonic**: Scans on-device FLAC / ALAC / WAV / MP3 files with sibling `.lrc` or synced cloud lyrics, plus standard OpenSubsonic / Navidrome private cloud streaming.
- **True Smooth Crossfade (0–8s) & Headphone Anti-Leak Guard**: Cosine crossfade transitions, instantaneous speaker-leak mute on headphone disconnect, and optional soft fade-in auto-resume on reconnect.
- **Listening Report 1080P Vinyl Poster & Rate-Limit-Proof Edge Updater**: Restrained listening stats & shareable monthly vinyl poster, primary edge release & APK mirror (`myhexu.xyz/api/release/ondune` & `myhexu.xyz/dl/ondune`), and an `arm64-v8a` slimmed **5.9 MB** Release APK.

---

## 🧠 Architecture

```mermaid
flowchart TB
    App[":app\nJetpack Compose UI · AGSL Shaders · Widget · Navigation"]
    Player[":core:player\nMedia3 ExoPlayer · Background Session · Queue & Progress"]
    Data[":core:data\nHilt Repositories · Room Local Cache · Credentials"]
    Net[":core:network\nGateway · Auth Protocol · Lyrics & Stream Resolution"]
    Model[":core:model\nShared Immutable Kotlin Domain Models"]

    App --> Player
    App --> Data
    Player --> Data
    Data --> Net
    App --> Model
    Player --> Model
    Data --> Model
    Net --> Model
```

| Module | Responsibility |
| :--- | :--- |
| `:app` | Jetpack Compose screens, AGSL vinyl & liquid-glass motion, Hilt entry, 4×2 home widget |
| `:core:player` | Media3 playback engine, foreground `MediaSession`, queue state & progress synchronization |
| `:core:data` | Hilt repositories, Room database, local cache, secure credentials & mock preview fallback |
| `:core:network` | OkHttp gateway, account login protocol, lyric fetching & playback authorization |
| `:core:model` | Pure Kotlin shared domain types & serialization models |

---

## 🚀 Build from Source

Requirements: **JDK 17** and **Android SDK 35** (configure `sdk.dir` in `local.properties`).

```bash
git clone https://github.com/LexianLix/ondune.git
cd ondune

# Debug build, unit tests & lint
./gradlew assembleDebug test lintDebug

# Minified Release APK
./gradlew assembleRelease
```

On Windows, use `gradlew.bat`. Compiled APKs are output to `app/build/outputs/apk/`.
For API integration, signing, and pipeline setup, see [docs/FRONTEND_HANDOFF.md](docs/FRONTEND_HANDOFF.md).

---

## 📌 Notice & More Projects

This project is intended for personal learning and self-use. Real playback authorization is always governed by the active account's upstream entitlement; launching without signing in enters local mock-data mode.

**More indie projects by [Lexian](https://myhexu.xyz/)**:
[Ondune 音潋](https://github.com/LexianLix/ondune) · [Manxia 漫匣](https://github.com/LexianLix/manxia) · [Asteria](https://github.com/LexianLix/asteria) · [Echora 聆汐](https://github.com/LexianLix/echora)
