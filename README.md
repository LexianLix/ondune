<div align="center">
  <img src="docs/images/ondune-icon.png" alt="Ondune Icon" width="104" height="104" />

  <h1>Ondune · 音潋</h1>

  <p>
    <strong>Native Android Music, Podcast &amp; Audiobook Client crafted with Kotlin, Jetpack Compose, Liquid Glass 2.0 AGSL Shaders, ScreenBench Physics Motion &amp; Media3.</strong>
  </p>

  <p>
    <a href="https://github.com/LexianLix/ondune/releases"><img src="https://img.shields.io/github/v/release/LexianLix/ondune?include_prereleases&style=flat-square&color=D95D39&label=Release" alt="Latest Release" /></a>
    <a href="https://github.com/LexianLix/ondune/releases"><img src="https://img.shields.io/github/downloads/LexianLix/ondune/total?style=flat-square&color=201E1D&label=Downloads" alt="Downloads" /></a>
    <img src="https://img.shields.io/badge/Android-12%2B%20(API%2031)-201E1D?style=flat-square&logo=android&logoColor=white" alt="Android 12+" />
    <img src="https://img.shields.io/badge/Kotlin-2.1%20%2B%20Compose-1A636E?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin + Compose" />
    <img src="https://img.shields.io/badge/Shaders-AGSL%20Liquid%20Glass%202.0-52525B?style=flat-square" alt="AGSL Liquid Glass 2.0" />
  </p>

  <p>
    <a href="README_ZH.md">简体中文</a> ·
    <a href="#visual-showcase">Showcase</a> ·
    <a href="#highlights-v0110">Highlights</a> ·
    <a href="#download--install"><strong>Download APK</strong></a> ·
    <a href="#architecture">Architecture</a> ·
    <a href="#build-from-source">Build</a> ·
    <a href="docs/FRONTEND_HANDOFF.md">Integration Docs</a>
  </p>
</div>

---

> **Sound should feel physical.** **Ondune** (*Onde + Dune*) unifies multi-platform music streaming, local lossless FLAC libraries, Navidrome / OpenSubsonic clouds, RSS podcasts, and Ximalaya audiobooks inside a single **~6 MB native Android app** — driven by custom **AGSL Liquid Glass 2.0 optical shaders**, a **3D Cover Flow acrylic record rack**, and **120Hz ScreenBench spring-physics motion**.

---

## Visual Showcase

<table>
  <tr>
    <td align="center" width="50%"><img src="docs/images/ondune-vinyl.webp" alt="AGSL Liquid-Glass Vinyl Turntable" /><br /><sub><b>Audio-Reactive AGSL Liquid-Glass Vinyl Turntable</b></sub></td>
    <td align="center" width="50%"><img src="docs/images/ondune-rack.webp" alt="3D Cover Flow Acrylic Record Rack" /><br /><sub><b>3D Cover Flow Acrylic Record Rack</b></sub></td>
  </tr>
</table>

<p align="center">
  <img src="docs/images/ondune-lyrics.webp" width="248" alt="Centered Lyrics & Wave Progress" />
  &nbsp;&nbsp;&nbsp;
  <img src="docs/images/ondune-library.webp" width="248" alt="Personal Library & Liquid Glass Dock" />
</p>
<p align="center"><sub><b>Viewport-Centered Lyrics &amp; Wave Scrubbing</b> · <b>Personal Library &amp; Floating Liquid Glass Dock</b></sub></p>

---

## Highlights (v0.11.0)

### Visual Craft & Motion Physics
- **Editorial Hero & 3-Channel Color Worlds**: Distinct atmospheric palettes across **Music**, **Podcasts**, and **Audiobooks**, paired with a real-time album-palette living backdrop that breathes gently with playback.
- **Liquid Glass 2.0 Optical Kit**: Custom AGSL refraction, specular rim lighting, tactile glass capsules, and a matching **4×2 Liquid Glass Home Screen Widget**.
- **Dual-Mode Full Player & 3D Cover Flow Rack**: Switch fluidly between the **Audio-Reactive AGSL Vinyl Turntable** and **Borderless Artwork Mode**, or browse your queue/collection across a tactile **3D Cover Flow acrylic shelf**.
- **ScreenBench Physics Motion Kit**: Spring-driven MiniPlayer morphing, continuous gesture-driven sheets, interactive wave-bar scrubbing, and precision micro-haptics throughout the app.

### Universal Audio & Engineering
| Capability | Details |
| :--- | :--- |
| **6-Platform Resilient Auth** | Dual-backup encrypted credential vault for **QQ Music / NetEase / KuGou / KuWo / Ximalaya / Navidrome**, with native NetEase QR & SMS login, dedicated full-screen modal login browser (Desktop/Mobile UA toggle + 800ms live cookie capture), and 1-tap clipboard credential binding. |
| **Grey-Track & 30s Auto-Fallback** | Detects copyright-locked or 30s VIP preview streams and transparently resolves the full track across alternate linked sources by title, artist, and duration. |
| **Audiobooks & Podcasts Overhaul** | Native Ximalaya mobile discovery/search/chapter playback (zero web WAF), persistent chapter resume (`AudiobookProgressStore`), RSS/OPML/Xiaoyuzhou podcasts, and AI transcript/summary support. |
| **Local Lossless + Private Cloud** | Direct `MediaStore` scanning for on-device **FLAC / ALAC / WAV / MP3** with sibling `.lrc` or synced cloud lyrics, plus standard **OpenSubsonic / Navidrome** streaming. |
| **32-Bit DSP & 10-Band Custom EQ** | Zero-overhead bass/RMS audio envelope feeding AGSL vinyl dynamics, interactive **10-band parametric EQ** with headphone presets, **0–8s cosine Crossfade**, and instant **Headphone Anti-Leak Guard**. |
| **1080P Vinyl Poster & Edge Updater** | Shareable monthly listening vinyl poster + rate-limit-proof Cloudflare edge updater (`myhexu.xyz/dl/ondune`) delivering an R8-shrunk **arm64-v8a APK (~6 MB)**. |

---

## Download & Install

Requires **Android 12+ (API 31+)** (`arm64-v8a`).

| Channel | Link | Notes |
| :--- | :--- | :--- |
| **GitHub Releases** | [Latest Release](https://github.com/LexianLix/ondune/releases) | Official signed APKs & changelogs |
| **Direct Edge Mirror** | [myhexu.xyz/dl/ondune](https://myhexu.xyz/dl/ondune) | Fast domestic CDN mirror (no GitHub rate limit) |
| **In-App Updater** | **Settings → Check for Updates** | Automatic semantic version check + native installer |

---

## Architecture

```mermaid
flowchart TB
    App[":app\nJetpack Compose · Liquid Glass 2.0 AGSL · ScreenBench Motion · 4×2 Widget"]
    Player[":core:player\nMedia3 ExoPlayer · 32-bit DSP & 10-Band EQ · Crossfade · Foreground Session"]
    Data[":core:data\nHilt Repositories · Room Cache · AudiobookProgressStore · Multi-Source Fallback"]
    Net[":core:network\nOkHttp Gateway · 6-Platform Auth · Ximalaya Mobile · OpenSubsonic · Lyrics"]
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
| `:app` | Jetpack Compose screens, AGSL Liquid Glass 2.0 & vinyl shaders, ScreenBench motion kit, 4×2 home widget |
| `:core:player` | Media3 playback engine, foreground `MediaSession`, 32-bit DSP / 10-band EQ, crossfade & anti-leak guard |
| `:core:data` | Hilt repositories, Room local cache, multi-platform coordinator, audiobook resume & mock preview fallback |
| `:core:network` | OkHttp gateway, 6-platform auth protocols, Ximalaya mobile API, OpenSubsonic client & lyrics resolver |
| `:core:model` | Pure Kotlin immutable domain models & serialization schemas |

---

## Build from Source

Requirements: **JDK 17** and **Android SDK 35** (set `sdk.dir` in `local.properties`).

```bash
git clone https://github.com/LexianLix/ondune.git
cd ondune

# Debug build, unit tests & lint
./gradlew assembleDebug test lintDebug

# Minified Release APK
./gradlew assembleRelease
```

On Windows, use `gradlew.bat`. Compiled APKs are output to `app/build/outputs/apk/`.
For API integration, signing, and CI details, see [docs/FRONTEND_HANDOFF.md](docs/FRONTEND_HANDOFF.md).

---

## Notice

This project is intended for personal learning and self-use. Real playback authorization is always governed by the active account's upstream entitlement; launching without signing in enters local mock-data preview mode.

---

<p align="center">
  <strong>More Independent Projects by <a href="https://myhexu.xyz/">Lexian</a></strong><br/>
  <sub>Desktop Workbenches &amp; Open Textbooks:</sub>
  <a href="https://github.com/LexianLix/Codara">Codara</a> ·
  <a href="https://github.com/LexianLix/foliora">Foliora</a> ·
  <a href="https://github.com/LexianLix/neiora">Neiora</a> ·
  <a href="https://github.com/LexianLix/OpenCS-Textbooks">OpenCS-Textbooks</a> ·
  <a href="https://github.com/LexianLix/asteria">Asteria</a><br/>
  <sub>Mobile Apps &amp; Acoustic Tools:</sub>
  <a href="https://github.com/LexianLix/ondune">Ondune</a> ·
  <a href="https://github.com/LexianLix/manxia">Manxia</a> ·
  <a href="https://github.com/LexianLix/echora">Echora</a> ·
  <a href="https://myhexu.xyz/hexu/">Hexu</a><br/>
  <sub>AI Engineering Systems:</sub>
  <a href="https://github.com/LexianLix/PromptMesh">PromptMesh</a> ·
  <a href="https://github.com/LexianLix/CodeVoyager">CodeVoyager</a>
</p>
