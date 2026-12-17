<div align="center">
  <img src="docs/images/ondune-icon.png" alt="Ondune Icon" width="108" height="108" />

  <h1>Ondune · 音潋</h1>

  <p>
    <strong>A lightweight, audiophile-grade native Android client for Music, Podcasts &amp; Audiobooks.</strong><br />
    Crafted with Kotlin, Jetpack Compose, Liquid Glass 2.0 AGSL Shaders, Media3 32-bit DSP &amp; ART Baseline Profiles.
  </p>

  <p>
    <a href="https://github.com/LexianLix/ondune/releases"><img src="https://img.shields.io/github/v/release/LexianLix/ondune?style=flat-square&color=D95D39&label=Release" alt="Latest Release" /></a>
    <a href="https://github.com/LexianLix/ondune/releases"><img src="https://img.shields.io/github/downloads/LexianLix/ondune/total?style=flat-square&color=201E1D&label=Downloads" alt="Downloads" /></a>
    <img src="https://img.shields.io/badge/Android-12%2B%20(API%2031)-201E1D?style=flat-square&logo=android&logoColor=white" alt="Android 12+" />
    <img src="https://img.shields.io/badge/Kotlin-2.1%20%2B%20Compose-1A636E?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin + Compose" />
    <img src="https://img.shields.io/badge/APK-~6.15%20MB%20(arm64)-0F766E?style=flat-square" alt="APK Size" />
    <img src="https://img.shields.io/badge/ART-Baseline%20Profiles-52525B?style=flat-square" alt="Baseline Profiles" />
  </p>

  <p>
    <a href="README_ZH.md">简体中文</a> ·
    <a href="#visual-showcase">Showcase</a> ·
    <a href="#features">Features</a> ·
    <a href="#download--install"><strong>Download</strong></a> ·
    <a href="#privacy--permissions">Privacy</a> ·
    <a href="#architecture">Architecture</a> ·
    <a href="#build-from-source">Build</a> ·
    <a href="#faq">FAQ</a>
  </p>
</div>

---

> **Sound should feel physical — without costing 200 MB of bloat.**  
> **Ondune** (*Onde + Dune*) unifies multi-platform music streaming, local lossless FLAC libraries, Navidrome / OpenSubsonic private clouds, RSS/Xiaoyuzhou podcasts, and Ximalaya audiobooks inside a single **~6.15 MB native Android APK**. Built with zero ads, zero telemetry, custom **AGSL Liquid Glass 2.0 shaders**, **32-bit Float DSP + AutoEQ**, and **zero-loss local/WebDAV backup**.

---

## Visual Showcase

<table>
  <tr>
    <td align="center" width="50%"><img src="docs/images/ondune-vinyl.webp" alt="Audio-Reactive AGSL Liquid-Glass Vinyl Turntable" /><br /><sub><b>Audio-Reactive AGSL Liquid-Glass Vinyl Turntable</b></sub></td>
    <td align="center" width="50%"><img src="docs/images/ondune-rack.webp" alt="3D Cover Flow Acrylic Record Rack" /><br /><sub><b>3D Cover Flow Acrylic Record Rack</b></sub></td>
  </tr>
</table>

<p align="center">
  <img src="docs/images/ondune-lyrics.webp" width="252" alt="Centered Word-by-Word Lyrics & Wave Scrubbing" />
  &nbsp;&nbsp;&nbsp;
  <img src="docs/images/ondune-library.webp" width="252" alt="Personal Library & Floating Liquid Glass Dock" />
</p>
<p align="center"><sub><b>120fps Word-by-Word Lyrics &amp; Wave Scrubbing</b> · <b>Unified Library &amp; Floating Liquid Glass Dock</b></sub></p>

---

## Features

### 1. Audiophile 32-bit DSP & Playback Engine
- **Dynamic ITU-R BS.1770-4 LUFS Loudness Leveling**: Automatically levels cross-platform volume jumps with content-aware targets (**`-14 LUFS`** for music, **`-16 LUFS`** for spoken podcasts & audiobooks) and a transparent **`-0.3 dBFS`** soft-knee peak limiter.
- **20+ AutoEQ Headphone Calibration Curves**: Built-in 10-band Harman target calibration catalog (AirPods Pro 2 / AirPods 4 / AirPods Max, Sony WH-1000XM5 / WF-1000XM5, Moondrop Aria 2 / Kato / Chu II, Sennheiser HD 650 / IE 200 / Momentum 4, Huawei FreeBuds Pro 3, Xiaomi Buds 4 Pro, Edifier NeoBuds Pro 2, Bose QC Ultra, etc.) with searchable picker and automatic Bluetooth model suggestion.
- **Per-Device Bluetooth / Audio EQ Memory**: Listens to `AudioDeviceCallback` and automatically remembers & switches your EQ, AutoEQ curve, and loudness preference per Bluetooth headphone, USB DAC, wired headset, or speaker with **35ms click-free cosine crossfade**.
- **True Bit-Perfect & Gapless Playback**: Zero-mutation PCM passthrough when DSP is flat, tuned Media3 `DefaultLoadControl` pre-buffering for gapless album transitions, optional **0–8s cosine Crossfade**, and instant **Headphone Anti-Leak Guard** (zero-latency mute & pause on disconnect + optional fade-in auto-resume).
- **15-Second Smooth Sleep Fade-Out**: Supports countdown timers, end-of-track, and N-episodes stop — all gently fading out via a 15-second cosine envelope instead of cutting abruptly.

### 2. Unified 6-Platform, Local Lossless & Long-Form Audio
- **6-Platform Resilient Auth Hub**: Dual-backup AES-256-GCM encrypted credential vault supporting **QQ Music, NetEase Cloud Music, KuGou, KuWo, Ximalaya, and Navidrome / OpenSubsonic** — featuring native NetEase QR & SMS login, unobstructed full-screen web login (Mobile/Desktop UA toggle + live cookie capture), and 1-tap clipboard credential binding.
- **Grey-Track & 30s Preview Auto-Fallback**: Automatically detects copyright-restricted or 30s VIP preview streams and seamlessly resolves the full track across linked sources by title, artist, and duration.
- **Local Lossless Library + Auto Metadata Enrichment**: Scans device **FLAC / ALAC / WAV / MP3 / M4A** via `MediaStore`, reads sibling `.lrc` files, and offers 1-tap online high-res cover art & offline LRC lyrics enrichment.
- **Native Audiobooks & Podcasts**: Direct Ximalaya mobile discovery/search/chapter playback (zero web WAF), persistent chapter checkpoints (`AudiobookProgressStore`), per-book intro/outro skip, Skip Silence, RSS/OPML/Xiaoyuzhou subscriptions, and AI chapter transcripts.

### 3. Smart Offline Caching, Lyrics & System Polish
- **Stream-While-Playing LRU Disk Cache**: Configurable cache cap (`Off / 512 MB / 1 GB / 2 GB`) atomically persists completed streams so replays start in 0ms and stay playable offline in subways or flights.
- **Bluetooth Car / Smartwatch AVRCP Lyric Push**: Zero-glitch `ForwardingPlayer` metadata injection streams live synced lyrics to Bluetooth car dashboards and wearables while playing, instantly restoring original track title/artist when paused or disabled.
- **120fps Bilingual & Romanized Lyrics**: Frame-interpolated Apple Music–style word-by-word lyrics with 1-tap **Translation (`译`)** & **Romanization (`音`)** pills, custom alignment/font/offset, floating **Liquid Glass Desktop Lyrics**, and shareable lyric posters.
- **Rock-Solid Resilience**: Automatic exponential-backoff reconnect on transient Wi-Fi ↔ 5G drops (preserving exact playback position), 1-tap system battery-optimization exemption for Chinese OEM ROMs, and bundled **ART Baseline Profiles** for fast cold starts.

### 4. Zero-Loss Data Ownership & Visual Craft
- **One-Tap `.ondune` Backup & Encrypted WebDAV Sync**: Export/import all local & cross-platform playlists, podcast subscriptions, audiobook checkpoints, lyric offsets, DSP/AutoEQ/Bluetooth device profiles, and UI preferences via Android SAF or WebDAV (**Jianguoyun / Alist / Nextcloud**).
- **Liquid Glass 2.0 & ScreenBench Physics**: Real-time album-palette living backdrop, audio-reactive AGSL vinyl turntable ⇄ borderless artwork toggle, 3D Cover Flow acrylic shelf, 4×2 Liquid Glass home screen widget, and 1080P vinyl listening report poster.

---

## Download & Install

Requires **Android 12+ (API 31+)** on `arm64-v8a` devices.

| Channel | Link | Notes |
| :--- | :--- | :--- |
| **GitHub Releases** | [Latest Stable (`v1.0.0`)](https://github.com/LexianLix/ondune/releases/latest) | Official signed release APK & full changelog |
| **Direct Edge Mirror** | [myhexu.xyz/dl/ondune](https://myhexu.xyz/dl/ondune) | Domestic Cloudflare edge mirror (no GitHub rate limit) |
| **In-App Updater** | **Settings → Check for Updates** | Semantic version check & native installer handoff |

> **Upgrading from Beta (`v0.11.0-beta.1`)?**  
> Official GitHub Releases share the same signing key — simply install `v1.0.0` directly over your existing beta build without losing any accounts, playlists, or checkpoints.

---

## Privacy & Permissions

Ondune is strictly **local-first**: zero analytics SDKs, zero ad networks, and zero third-party telemetry servers. Account cookies and WebDAV credentials are sealed locally using **AndroidKeyStore AES-256-GCM** with an app-private encrypted fallback key.

| Permission | Purpose | Required? |
| :--- | :--- | :--- |
| `INTERNET` / `ACCESS_NETWORK_STATE` | Audio streaming, lyrics, cover art, WebDAV sync, and update checks | Core |
| `FOREGROUND_SERVICE_MEDIA_PLAYBACK` / `WAKE_LOCK` | Uninterrupted background & lock-screen audio playback | Core |
| `POST_NOTIFICATIONS` | Media playback notification controls (Android 13+) | Recommended |
| `READ_MEDIA_AUDIO` | Scanning local on-device FLAC / MP3 / WAV audio files | Optional (on demand) |
| `SYSTEM_ALERT_WINDOW` | Native floating Liquid Glass desktop lyrics | Optional (on demand) |
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | Optional user-triggered ROM keep-alive exemption in Settings | Optional |
| `REQUEST_INSTALL_PACKAGES` | Launching Android's package installer for in-app updates | Optional |

---

## Architecture

```mermaid
flowchart TB
    App[":app\nCompose UI · Liquid Glass 2.0 AGSL · ScreenBench Motion · 4×2 Widget · Baseline Profile"]
    Player[":core:player\nMedia3 ExoPlayer · 32-bit DSP · AutoEQ · Device EQ Memory · LRU Stream Cache · AVRCP Lyrics"]
    Data[":core:data\nHilt Repositories · Room DB · Local Enricher · .ondune Backup & WebDAV · Fallback Engine"]
    Net[":core:network\nOkHttp Gateway · 6-Platform Auth · Ximalaya Mobile · OpenSubsonic · Lyrics Parser"]
    Model[":core:model\nPure Kotlin Immutable Domain Models & Serialization Schemas"]

    App --> Player
    App --> Data
    Player --> Data
    Data --> Net
    App --> Model
    Player --> Model
    Data --> Model
    Net --> Model
```

| Module | Key Responsibilities |
| :--- | :--- |
| `:app` | Jetpack Compose screens, AGSL Liquid Glass 2.0 & vinyl shaders, 120fps lyrics, 4×2 widget, SAF backup UI, ART Baseline Profile |
| `:core:player` | Media3 ExoPlayer engine, 32-bit DSP & dynamic LUFS, 20+ AutoEQ catalog, per-device Bluetooth EQ memory, LRU stream cache, 15s sleep fade-out, AVRCP `ForwardingPlayer` |
| `:core:data` | Hilt repositories, Room database, AES-256-GCM `CredentialVault`, `LocalTrackEnricher`, `OnduneBackupManager` & `WebDavSyncClient`, multi-source fallback coordinator |
| `:core:network` | OkHttp gateway, 6-platform protocols, Ximalaya mobile API, OpenSubsonic / Navidrome client, QRC/LRC/YRC word-by-word lyrics parser |
| `:core:model` | Pure Kotlin immutable data models & `kotlinx.serialization` schemas |

### Tech Stack
- **Language & UI**: Kotlin 2.1, Jetpack Compose (BOM 2026.06), Material 3, Android AGSL `RuntimeShader`, Haze, Coil 3
- **Audio & Media**: AndroidX Media3 (ExoPlayer 1.6.1, MediaSession, OkHttp DataSource), custom 32-bit Float/PCM `BaseAudioProcessor`
- **Data & DI**: Hilt 2.56, Room 2.7, OkHttp 4.12, Kotlinx Coroutines & Serialization, AndroidKeyStore AES-256-GCM
- **Optimization**: R8 Full Minification + Resource Shrinking + `androidx.profileinstaller` ART Baseline Profiles

---

## Build from Source

### Prerequisites
- **JDK 17** (Temurin recommended)
- **Android SDK 35** (`compileSdk = 35`, `minSdk = 31`) configured in `local.properties`

```bash
git clone https://github.com/LexianLix/ondune.git
cd ondune

# Run all JVM unit tests (35+ tests across :core:network, :core:data, :core:player)
./gradlew testDebugUnitTest

# Build Debug APK + Lint
./gradlew assembleDebug lintDebug

# Build R8-minified Release APK (includes ART Baseline Profile compilation)
./gradlew assembleRelease
```

On Windows PowerShell, use `.\gradlew.bat`. Compiled APKs are output to `app/build/outputs/apk/release/app-release.apk`.

For CI signing environment variables (`ONDUNE_KEYSTORE_FILE`, `ONDUNE_STORE_PASSWORD`, `ONDUNE_KEY_ALIAS`, `ONDUNE_KEY_PASSWORD`) and API architecture notes, see [docs/FRONTEND_HANDOFF.md](docs/FRONTEND_HANDOFF.md).

---

## FAQ

<details>
<summary><b>How is a full-featured music, podcast &amp; audiobook player only ~6.15 MB?</b></summary>

Ondune is 100% native Kotlin + Compose targeting `arm64-v8a` with R8 code/resource shrinking and zero bloated WebView frameworks, ad SDKs, or bundled raster texture packs. Visual depth is computed procedurally on the GPU via lightweight AGSL shaders.
</details>

<details>
<summary><b>How do I configure Jianguoyun (坚果云) WebDAV Sync?</b></summary>

1. Open Jianguoyun Web → **Account Info → Security Options → Third-Party App Management** and generate an **App Password**.
2. In Ondune, go to **Settings → WebDAV Cloud Sync**:
   - **Server URL**: `https://dav.jianguoyun.com/dav/`
   - **Username**: your Jianguoyun login email
   - **Password**: the generated App Password (stored locally with AES-256-GCM encryption)
3. Tap **Upload to Cloud** or **Restore from Cloud**.
</details>

<details>
<summary><b>How do I prevent background playback from being killed on MIUI / HyperOS / ColorOS / HarmonyOS?</b></summary>

Go to **Settings → Background Keep-Alive Optimization** to grant Android's Ignore Battery Optimization exemption, and lock Ondune in the system recent-apps switcher if your ROM aggressively reclaims background services.
</details>

---

## Notice

This project is intended for personal learning and self-use. Real streaming authorization is always governed by your own linked account's upstream entitlement; launching without signing in enters local preview mode.

---

<p align="center">
  <strong>More Independent Projects by <a href="https://myhexu.xyz/">Lexian</a></strong><br/>
  <sub>Desktop Workbenches:</sub>
  <a href="https://github.com/LexianLix/Codara">Codara</a> ·
  <a href="https://github.com/LexianLix/foliora">Foliora</a> ·
  <a href="https://github.com/LexianLix/neiora">Neiora</a><br/>
  <sub>Mobile Apps &amp; Acoustic Tools:</sub>
  <a href="https://github.com/LexianLix/ondune">Ondune</a> ·
  <a href="https://github.com/LexianLix/manxia">Manxia</a> ·
  <a href="https://github.com/LexianLix/echora">Echora</a> ·
  <a href="https://myhexu.xyz/hexu/">Hexu</a><br/>
  <sub>AI Engineering Systems:</sub>
  <a href="https://github.com/LexianLix/PromptMesh">PromptMesh</a> ·
  <a href="https://github.com/LexianLix/CodeVoyager">CodeVoyager</a>
</p>
