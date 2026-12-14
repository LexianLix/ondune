<div align="center">
  <img src="docs/images/ondune-icon.png" alt="Ondune 音潋图标" width="104" height="104" />

  <h1>Ondune · 音潋</h1>

  <p>
    <strong>原生 Android 音乐、播客与听书客户端 —— Kotlin + Jetpack Compose + Liquid Glass 2.0 AGSL 着色器 + ScreenBench 物理动效 + Media3 音频引擎。</strong>
  </p>

  <p>
    <a href="https://github.com/LexianLix/ondune/releases"><img src="https://img.shields.io/github/v/release/LexianLix/ondune?include_prereleases&style=flat-square&color=D95D39&label=Release" alt="Latest Release" /></a>
    <a href="https://github.com/LexianLix/ondune/releases"><img src="https://img.shields.io/github/downloads/LexianLix/ondune/total?style=flat-square&color=201E1D&label=Downloads" alt="Downloads" /></a>
    <img src="https://img.shields.io/badge/Android-12%2B%20(API%2031)-201E1D?style=flat-square&logo=android&logoColor=white" alt="Android 12+" />
    <img src="https://img.shields.io/badge/Kotlin-2.1%20%2B%20Compose-1A636E?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin + Compose" />
    <img src="https://img.shields.io/badge/视觉动效-AGSL%20Liquid%20Glass%202.0-52525B?style=flat-square" alt="AGSL Liquid Glass 2.0" />
  </p>

  <p>
    <a href="README.md">English</a> ·
    <a href="#视觉预览">视觉预览</a> ·
    <a href="#核心特性v0110">核心特性</a> ·
    <a href="#下载与安装"><strong>下载 APK</strong></a> ·
    <a href="#模块架构">模块架构</a> ·
    <a href="#从源码构建">源码构建</a> ·
    <a href="docs/FRONTEND_HANDOFF.md">接口文档</a>
  </p>
</div>

---

> **让声音拥有触感。** **音潋（Ondune）**将多平台流媒体音乐、本机无损 FLAC 曲库、Navidrome / OpenSubsonic 私有云、RSS 播客与喜马拉雅有声书收拢进一款 **~6 MB 的纯原生 Android 应用** —— 由自研 **AGSL Liquid Glass 2.0 光学液态玻璃着色器**、**3D Cover Flow 亚克力唱片架**与 **120Hz ScreenBench 物理弹簧动效体系**驱动。

---

## 视觉预览

<table>
  <tr>
    <td align="center" width="50%"><img src="docs/images/ondune-vinyl.webp" alt="音频律动 AGSL 液态玻璃黑胶唱盘" /><br /><sub><b>音频律动 AGSL 液态玻璃黑胶唱盘</b></sub></td>
    <td align="center" width="50%"><img src="docs/images/ondune-rack.webp" alt="3D Cover Flow 亚克力唱片架" /><br /><sub><b>3D Cover Flow 亚克力唱片架</b></sub></td>
  </tr>
</table>

<p align="center">
  <img src="docs/images/ondune-lyrics.webp" width="248" alt="视口居中歌词与波浪进度条" />
  &nbsp;&nbsp;&nbsp;
  <img src="docs/images/ondune-library.webp" width="248" alt="个人曲库与悬浮液态玻璃底栏" />
</p>
<p align="center"><sub><b>视口居中逐字歌词 &amp; 波浪拖拽进度</b> · <b>个人曲库 &amp; 悬浮液态玻璃底栏</b></sub></p>

---

## 核心特性（v0.11.0）

### 旗舰视觉与物理动效
- **编辑杂志风首页 & 三频道色域世界**：音乐、播客、听书三大频道拥有独立氛围色域，全应用底层随播放专辑封面实时提取高饱和色彩并平滑呼吸流转。
- **Liquid Glass 2.0 光学液态玻璃引擎**：真实 AGSL 折射高光、边缘漫反射、液态玻璃悬浮底栏，以及全新设计的 **4×2 液态玻璃桌面微件**。
- **双模式沉浸播放器 & 3D Cover Flow 唱片架**：支持 **音频律动 AGSL 黑胶唱盘 ⇄ 无边界大封面模式** 一键切换；支持在立体 **3D Cover Flow 亚克力唱片架** 中手势翻阅专辑与队列。
- **ScreenBench 物理弹簧动效体系**：MiniPlayer 连续形变展开、跟手弹簧抽屉、波浪进度条拖拽与全链路精细微震动反馈。

### 全平台音源与发烧级音频工程
| 模块 | 能力说明 |
| :--- | :--- |
| **六大平台防掉线账号中心** | QQ 音乐 / 网易云 / 酷狗 / 酷我 / 喜马拉雅 / Navidrome 凭据双备份加密存储；支持网易云原生二维码与短信登录、全屏防遮挡网页登录器（桌面/移动 UA 切换 + 800ms Cookie 自动捕获）及剪贴板凭据一键绑定。 |
| **灰歌 / 30 秒试听智能换源** | 自动识别版权受限或 30 秒 VIP 试听片段，按歌名、歌手与时长跨平台无缝解析完整音源续播。 |
| **听书与播客全面重构** | 直连喜马拉雅移动端发现、搜索与章节接口（免网页风控），支持独立章节断点记忆（`AudiobookProgressStore`）、显式书架管理、RSS/OPML/小宇宙播客与 AI 转写摘要。 |
| **本机无损 + 私有云直连** | 直接扫描设备 `MediaStore` 中的 **FLAC / ALAC / WAV / MP3** 并匹配同目录 `.lrc` / 云端歌词；原生接入 **Navidrome / OpenSubsonic** 私有音乐库。 |
| **32-bit DSP & 10 段自定义 EQ** | 零开销实时低频包络驱动黑胶律动、可交互 **10 段参数均衡器**（内置主流耳机参考曲线）、**0–8s 余弦 Crossfade** 及拔耳机零延迟防漏音保护。 |
| **1080P 黑胶月报 & 边缘加速更新** | 内置听歌印记与 1080P 典藏黑胶海报导出；内置抗限流 Cloudflare 边缘镜像更新（`myhexu.xyz/dl/ondune`），`arm64-v8a` 精简包仅 **~6 MB**。 |

---

## 下载与安装

适用于 **Android 12 及以上（API 31+，arm64-v8a）**：

| 下载渠道 | 链接 | 说明 |
| :--- | :--- | :--- |
| **GitHub Releases** | [最新版本页](https://github.com/LexianLix/ondune/releases) | 正式签名安装包与完整更新日志 |
| **国内边缘加速直链** | [myhexu.xyz/dl/ondune](https://myhexu.xyz/dl/ondune) | 绕过 GitHub 限流，极速直下最新 APK |
| **应用内自动更新** | **设置 → 检查更新** | 自动检测语义化版本并拉起系统安装 |

---

## 模块架构

```mermaid
flowchart TB
    App[":app\nCompose UI · Liquid Glass 2.0 AGSL · ScreenBench 动效 · 4×2 微件"]
    Player[":core:player\nMedia3 引擎 · 32-bit DSP / 10段EQ · Crossfade · 后台会话"]
    Data[":core:data\nHilt Repository · Room 缓存 · 听书断点 · 跨源换源协调"]
    Net[":core:network\nOkHttp 网关 · 六平台鉴权 · 喜马拉雅移动接口 · OpenSubsonic"]
    Model[":core:model\n跨模块不可变 Kotlin 领域模型"]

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
| `:app` | Jetpack Compose 界面、Liquid Glass 2.0 & 黑胶 AGSL 着色器、ScreenBench 物理动效与 4×2 桌面微件 |
| `:core:player` | Media3 播放引擎、前台 `MediaSession`、32-bit DSP / 10 段均衡器、平滑淡入淡出与防漏音守卫 |
| `:core:data` | Hilt Repository、Room 缓存、多平台聚合调度、听书进度持久化与未登录预览模式 |
| `:core:network` | OkHttp 网关、六大平台登录协议、喜马拉雅移动端 API、OpenSubsonic 客户端与歌词引擎 |
| `:core:model` | 纯 Kotlin 共享数据模型与序列化定义 |

---

## 从源码构建

环境要求：**JDK 17** 与 **Android SDK 35**（在 `local.properties` 中配置 `sdk.dir`）。

```bash
git clone https://github.com/LexianLix/ondune.git
cd ondune

# Debug 构建、单元测试与 Lint
./gradlew assembleDebug test lintDebug

# R8 精简 Release 正式包
./gradlew assembleRelease
```

Windows 下请使用 `gradlew.bat`，编译产物输出于 `app/build/outputs/apk/`。更多接口、签名与 CI 说明见 [docs/FRONTEND_HANDOFF.md](docs/FRONTEND_HANDOFF.md)。

---

## 使用说明

本工程用于个人学习与自用，真实播放权限以上游账号返回授权为准；未登录状态下自动进入本地模拟数据体验模式。

---

<p align="center">
  <strong><a href="https://myhexu.xyz/">Lexian</a> 独立作品矩阵</strong><br/>
  <sub>桌面工作台 &amp; 开源教材：</sub>
  <a href="https://github.com/LexianLix/Codara">构川 Codara</a> ·
  <a href="https://github.com/LexianLix/foliora">阅屿 Foliora</a> ·
  <a href="https://github.com/LexianLix/neiora">邻栖 Neiora</a> ·
  <a href="https://github.com/LexianLix/OpenCS-Textbooks">知序 OpenCS</a> ·
  <a href="https://github.com/LexianLix/asteria">Asteria</a><br/>
  <sub>移动应用 &amp; 声场：</sub>
  <a href="https://github.com/LexianLix/ondune">音潋 Ondune</a> ·
  <a href="https://github.com/LexianLix/manxia">漫匣 Manxia</a> ·
  <a href="https://github.com/LexianLix/echora">聆汐 Echora</a> ·
  <a href="https://myhexu.xyz/hexu/">禾序 Hexu</a><br/>
  <sub>AI 工程系统：</sub>
  <a href="https://github.com/LexianLix/PromptMesh">PromptMesh</a> ·
  <a href="https://github.com/LexianLix/CodeVoyager">CodeVoyager</a>
</p>
