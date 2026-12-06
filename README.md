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

## ✨ Highlights

- **Tactile Vinyl & Acrylic Craft**: Custom **AGSL RuntimeShader** liquid-glass vinyl turntable with interactive tonearm physics, 3D acrylic record rack browsing, and real-time album palette extraction (`Palette` + `Haze`).
- **Focused Lyrics & Audio Engine**: Centered synchronized lyrics with wave progress bar, backed by **AndroidX Media3 (`ExoPlayer` + `MediaSession`)** for rock-solid background playback, queue orchestration, and lock-screen controls.
- **Clean Multi-Module Android Architecture**: Strictly separated Kotlin/Gradle modules with Hilt DI, Room persistence, Coroutines Flow state management, and offline mock-data preview mode when signed out.
- **Selectable Minimalist App Icons & Home Widget**: Built-in launcher icon themes (`Aurora`, `Obsidian`, `Opal`) and a 4×2 desktop playback widget.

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
