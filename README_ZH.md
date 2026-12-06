<div align="center">
  <img src="docs/images/ondune-icon.png" alt="Ondune 图标" width="104" height="104" style="border-radius: 24px;" />

  <h1>Ondune · 音潋</h1>

  <p>
    <strong>原生 Android 音乐客户端——Kotlin + Jetpack Compose + AGSL 液态玻璃黑胶唱盘 + Media3 音频引擎</strong>
  </p>

  <p>
    <a href="README.md">English</a> ·
    <a href="#核心特性">核心特性</a> ·
    <a href="#模块架构">模块架构</a> ·
    <a href="#从源码构建">源码构建</a> ·
    <a href="docs/FRONTEND_HANDOFF.md">接口与交接文档</a> ·
    <a href="https://myhexu.xyz/">作者主页</a>
  </p>

  <p>
    <img src="https://img.shields.io/badge/Android-12%2B%20(API%2031)-201E1D?style=flat-square&logo=android&logoColor=white" alt="Android 12+" />
    <img src="https://img.shields.io/badge/Kotlin-2.1%20%2B%20Compose-1A636E?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin + Compose" />
    <img src="https://img.shields.io/badge/音频引擎-Media3%20%2B%20Hilt%20%2B%20Room-D95D39?style=flat-square" alt="Media3" />
    <img src="https://img.shields.io/badge/视觉动效-AGSL%20Shader%20%2B%20Haze-52525B?style=flat-square" alt="AGSL" />
  </p>
</div>

<p align="center">
  <img src="docs/images/ondune-vinyl.webp" width="196" alt="液态玻璃黑胶唱盘" />
  &nbsp;
  <img src="docs/images/ondune-rack.webp" width="196" alt="3D 亚克力唱片架" />
  &nbsp;
  <img src="docs/images/ondune-lyrics.webp" width="196" alt="居中歌词与波浪进度" />
  &nbsp;
  <img src="docs/images/ondune-library.webp" width="196" alt="我的曲库" />
</p>

---

## 核心特性

- **物理手感黑胶与亚克力唱片架**：手搓 **AGSL RuntimeShader** 液态玻璃流光唱盘与可交互唱臂、3D 亚克力唱片陈列架，结合 `Palette` 与 `Haze` 提取封面氛围色。
- **居中歌词与 Media3 专业播放**：波浪形进度条与居中逐行歌词，底层基于 **AndroidX Media3（ExoPlayer + MediaSession）** 实现稳定后台播放、队列同步与系统媒体控制。
- **清晰的五模块分层架构**：严格解耦 UI、播放、数据、网络与模型层；未登录时默认进入模拟数据模式，开箱即可完整体验交互。
- **多套极简桌面图标与 4×2 桌面微件**：支持切换 `Aurora / Obsidian / Opal` 图标风格并内置桌面播放小组件。

---

## 模块架构

```mermaid
flowchart TB
    App[":app\nCompose 界面 · AGSL 动效 · 桌面微件 · Hilt 入口"]
    Player[":core:player\nMedia3 播放引擎 · 后台会话 · 队列与进度"]
    Data[":core:data\nHilt Repository · Room 本地缓存 · 凭据存储"]
    Net[":core:network\n网关 · 登录协议 · 歌词与播放授权"]
    Model[":core:model\n公共不可变 Kotlin 数据模型"]

    App --> Player
    App --> Data
    Player --> Data
    Data --> Net
    App --> Model
    Player --> Model
    Data --> Model
    Net --> Model
```

| 模块 | 职责说明 |
| :--- | :--- |
| `:app` | 应用 ID `app.ondune.music`，Compose 界面、AGSL 动效、图标切换与 4×2 桌面组件 |
| `:core:player` | Media3 后台播放会话、队列编排与进度同步 |
| `:core:data` | Hilt Repository、Room 本地数据库、凭据缓存与未登录模拟数据模式 |
| `:core:network` | OkHttp 网关、登录协议、歌词拉取与播放授权 |
| `:core:model` | 跨模块共享的数据模型与序列化定义 |

---

## 从源码构建

环境要求：**JDK 17** 与 **Android SDK 35**（可通过 `local.properties` 指定 `sdk.dir`）。

```bash
git clone https://github.com/LexianLix/ondune.git
cd ondune

# Debug 构建、单元测试与 Lint
./gradlew assembleDebug test lintDebug

# Release 正式构建
./gradlew assembleRelease
```

Windows 下请使用 `gradlew.bat`，编译产物位于 `app/build/outputs/apk/`。更多接口、签名与 CI 流水线说明见 [前端交接文档](docs/FRONTEND_HANDOFF.md)。

---

## 说明与更多作品

本工程用于个人学习与自用，真实播放权限以上游账号返回授权为准；未登录状态下自动运行于本地模拟数据模式。

**[Lexian](https://myhexu.xyz/) 的其他独立作品**：
[Ondune 音潋](https://github.com/LexianLix/ondune) · [Manxia 漫匣](https://github.com/LexianLix/manxia) · [Asteria](https://github.com/LexianLix/asteria) · [Echora 聆汐](https://github.com/LexianLix/echora)
