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

## 核心特性（v0.9.1-beta.1）

- **全局动态氛围背景**：全应用底层随当前播放曲目的专辑封面实时提取高饱和氛围色并叠合超柔模糊封面光晕，切歌平滑流转，播放时轻柔呼吸律动。
- **全平台防掉线账号中心与极速移动端登录**：重构六大平台（QQ 音乐 / 网易云 / 酷狗 / 酷我 / 喜马拉雅 / Navidrome 私有云）登录与凭据双备份加密存储；新增**网易云原生二维码扫码与短信验证码**、**单机一键存图并拉起客户端**、**独立全屏防遮挡网页登录器（支持桌面版切换、800ms 实时 Cookie 自动捕获与分域名退出隔离）**及**剪贴板凭据智能一键绑定**。
- **喜马拉雅听书移动直连 + 订阅同步**：听书频道直连喜马拉雅移动端发现、搜索与专辑曲目接口（零网页风控），登录喜马拉雅后自动同步「我的喜马拉雅订阅」并畅听热门有声书。
- **跨平台灰歌 / 30 秒试听智能自动换源**：播放任意平台曲目遭遇版权受限或 30 秒 VIP 试听片段时，按歌名、歌手与时长自动匹配其他可用音源无缝续播，并展示克制的 `智能换源` 标识。
- **物理音频律动 AGSL 黑胶 + 10 段自定义参数均衡器**：32-bit DSP 引擎新增零开销实时低频能量包络驱动黑胶流光与极光呼吸（支持关闭/柔和/律动三档），并升级为可交互 **10 段自定义均衡曲线**（内置 AirPods / Sony / 哈曼参考曲线）。
- **本机无损曲库（MediaStore）+ Navidrome / OpenSubsonic 私有云**：直接扫描设备 FLAC / ALAC / WAV / MP3 无损音频并自动匹配同目录 `.lrc` 或云端逐字歌词；原生接入标准 OpenSubsonic / Navidrome 私有服务器无损直出。
- **平滑淡入淡出 Crossfade + 拔耳机零延迟防漏音**：支持 0–8s 余弦平滑切歌，拔出耳机瞬间静音暂停杜绝外放社死，支持重连耳机柔和渐入自动续播。
- **听歌印记 1080P 黑胶月报 + 抗限流边缘加速更新**：内置克制的听歌时长与 Top 5 月报海报导出，应用内更新优先走 `myhexu.xyz/api/release/ondune` 与 `myhexu.xyz/dl/ondune` 边缘加速（免 GitHub 403 限流、支持预览版直下），`arm64-v8a` 精简后 Release APK 仅 **5.9 MB**。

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
