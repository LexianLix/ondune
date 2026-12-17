<div align="center">
  <img src="docs/images/ondune-icon.png" alt="Ondune 音潋图标" width="108" height="108" />

  <h1>Ondune · 音潋</h1>

  <p>
    <strong>轻量、发烧级的纯原生 Android 音乐、播客与听书客户端。</strong><br />
    基于 Kotlin、Jetpack Compose、Liquid Glass 2.0 AGSL 着色器、Media3 32-bit DSP 与 ART Baseline Profiles 打造。
  </p>

  <p>
    <a href="https://github.com/LexianLix/ondune/releases"><img src="https://img.shields.io/github/v/release/LexianLix/ondune?style=flat-square&color=D95D39&label=Release" alt="Latest Release" /></a>
    <a href="https://github.com/LexianLix/ondune/releases"><img src="https://img.shields.io/github/downloads/LexianLix/ondune/total?style=flat-square&color=201E1D&label=Downloads" alt="Downloads" /></a>
    <img src="https://img.shields.io/badge/Android-12%2B%20(API%2031)-201E1D?style=flat-square&logo=android&logoColor=white" alt="Android 12+" />
    <img src="https://img.shields.io/badge/Kotlin-2.1%20%2B%20Compose-1A636E?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin + Compose" />
    <img src="https://img.shields.io/badge/APK-%E7%BA%A6%206.15%20MB%20(arm64)-0F766E?style=flat-square" alt="APK 体积" />
    <img src="https://img.shields.io/badge/ART-Baseline%20Profiles-52525B?style=flat-square" alt="Baseline Profiles" />
  </p>

  <p>
    <a href="README.md">English</a> ·
    <a href="#视觉预览">视觉预览</a> ·
    <a href="#核心能力">核心能力</a> ·
    <a href="#下载与安装"><strong>下载 APK</strong></a> ·
    <a href="#隐私与权限说明">隐私与权限</a> ·
    <a href="#系统架构">系统架构</a> ·
    <a href="#从源码构建">源码构建</a> ·
    <a href="#常见问题">常见问题</a>
  </p>
</div>

---

> **让声音拥有触感，同时拒绝 200 MB 的臃肿。**  
> **音潋（Ondune）**将多平台流媒体音乐、本机无损 FLAC 曲库、Navidrome / OpenSubsonic 私有云、RSS / 小宇宙播客与喜马拉雅有声书收拢进一款 **约 6.15 MB 的纯原生 Android 应用**。零广告、零统计埋点，由自研 **AGSL Liquid Glass 2.0 光学着色器**、**32-bit Float DSP + AutoEQ 耳机校准** 与 **本地 / WebDAV 零丢失备份体系**驱动。

---

## 视觉预览

<table>
  <tr>
    <td align="center" width="50%"><img src="docs/images/ondune-vinyl.webp" alt="音频律动 AGSL 液态玻璃黑胶唱盘" /><br /><sub><b>音频律动 AGSL 液态玻璃黑胶唱盘</b></sub></td>
    <td align="center" width="50%"><img src="docs/images/ondune-rack.webp" alt="3D Cover Flow 亚克力唱片架" /><br /><sub><b>3D Cover Flow 亚克力唱片架</b></sub></td>
  </tr>
</table>

<p align="center">
  <img src="docs/images/ondune-lyrics.webp" width="252" alt="120fps 逐字居中歌词与波浪进度条" />
  &nbsp;&nbsp;&nbsp;
  <img src="docs/images/ondune-library.webp" width="252" alt="聚合曲库与悬浮液态玻璃底栏" />
</p>
<p align="center"><sub><b>120fps 逐字居中歌词 &amp; 波浪拖拽进度</b> · <b>聚合曲库 &amp; 悬浮液态玻璃底栏</b></sub></p>

---

## 核心能力

### 1. 发烧级 32-bit DSP 与音频引擎
- **动态场景响度均衡（ITU-R BS.1770-4 LUFS）**：自动识别播放内容并动态对齐目标响度（音乐 **`-14 LUFS`**、播客/听书 **`-16 LUFS`**），搭配透明 **`-0.3 dBFS`** 软拐点防削波限幅器，跨平台切歌与切节目音量平稳不刺耳。
- **20+ 款主流耳机 AutoEQ 哈曼校准**：内置 10 段哈曼曲线耳机库（覆盖 AirPods Pro 2 / AirPods 4 / AirPods Max、Sony WH-1000XM5 / WF-1000XM5、水月雨 Aria 2 / Kato / 竹 II、Sennheiser HD 650 / IE 200 / Momentum 4、华为 FreeBuds Pro 3、小米 Buds 4 Pro、漫步者 NeoBuds Pro 2、Bose QC Ultra 等），支持关键词检索与蓝牙设备名自动匹配推荐。
- **蓝牙 / 有线 / USB 设备独立 EQ 记忆**：监听系统 `AudioDeviceCallback`，为每副蓝牙耳机、USB DAC、有线耳机与扬声器独立记住 EQ、AutoEQ 曲线与响度设置，切换设备时经 **35ms 余弦双滤波器零爆音切换** 自动生效。
- **真原声直通与无缝播放（Gapless）**：关闭 EQ 与响度时执行零修改 Bit-Perfect PCM 直通；定制 Media3 `DefaultLoadControl`（15s–50s 预缓冲）实现专辑曲目真无缝衔接；同时支持 **0–8 秒余弦 Crossfade** 及拔耳机零延迟静音防漏音守卫。
- **睡眠定时 15 秒平滑淡出**：支持倒计时定时、本首/本集播完以及按集停止，结束前最后 15 秒按余弦曲线柔滑渐隐音量后暂停。

### 2. 六平台聚合、本机无损与播客听书
- **六大平台双备份加密账号中心**：支持 **QQ 音乐、网易云、酷狗、酷我、喜马拉雅、Navidrome / OpenSubsonic**，采用 AndroidKeyStore AES-256-GCM + 本地防失活密钥双备份存储；提供网易云原生二维码与短信登录、全屏防遮挡网页登录器（桌面/移动 UA 切换 + 800ms 自动捕获 Cookie）及剪贴板凭据一键绑定。
- **灰歌 / 30 秒试听智能跨源续播**：自动识别版权受限或 30 秒试听片段，按歌名、歌手与时长透明匹配其它已连通音源播放完整曲目。
- **本机无损曲库 + 一键封面歌词刮削**：直接扫描设备 `MediaStore` 中的 **FLAC / ALAC / WAV / MP3 / M4A**，优先读取同目录 `.lrc`，并支持一键在线匹配高清封面与离线 LRC 同步歌词缓存。
- **听书与播客完整体验**：直连喜马拉雅移动端发现、搜索与章节接口（免网页风控），支持独立章节断点持久化（`AudiobookProgressStore`）、单书跳过片头片尾、跳过静音（Skip Silence）、RSS / OPML / 小宇宙订阅与章节 AI 转写摘要。

### 3. 边听边存、车载歌词与系统级打磨
- **边听边存 LRU 磁盘智能缓存**：支持 `关闭 / 512 MB / 1 GB / 2 GB` 上限控制，顺序听完原子落盘，再次播放 0 毫秒本地秒开，地铁或飞行离线也能继续听，超限按最近最少使用自动清理。
- **蓝牙车载 / 智能手表 AVRCP 歌词推送**：基于零音频中断的 `ForwardingPlayer` 实时向车载中控与手表推送当前滚动歌词，暂停或关闭立即还原原歌名与歌手。
- **120fps 双语与罗马音逐字歌词**：支持逐字高亮、一键外显 `译`（译文）/ `音`（罗马音）切换胶囊、对齐与字号微调、原生 **液态玻璃桌面悬浮歌词**（支持触摸穿透锁）与歌词海报分享。
- **弱网自愈与后台保活加固**：Wi-Fi 切 5G 或 CDN 瞬断自动指数退避重连并保留精确进度；设置页提供「后台防杀保活优化」一键直达；随包内嵌 **ART Baseline Profiles** 显著加速冷启动与首帧渲染。

### 4. 零丢失数据主权与旗舰光学动效
- **一键 `.ondune` 备份 & 加密 WebDAV 云同步**：通过系统文件选择器导出/导入完整备份（非破坏性合并去重），同时支持加密 **WebDAV 云同步（坚果云 / Alist / Nextcloud）**，覆盖自建歌单、播客订阅、听书断点、歌词偏移、DSP/AutoEQ 与蓝牙设备配置。
- **Liquid Glass 2.0 & ScreenBench 物理动效**：封面提取实时流光氛围背景、音频律动 AGSL 黑胶唱盘 ⇄ 无边界大封面一键切换、3D Cover Flow 亚克力唱片架、4×2 液态玻璃桌面微件与 1080P 黑胶听歌月报海报。

---

## 下载与安装

适用于 **Android 12 及以上（API 31+，`arm64-v8a`）**：

| 下载渠道 | 链接 | 说明 |
| :--- | :--- | :--- |
| **GitHub Releases** | [最新稳定版（`v1.0.0`）](https://github.com/LexianLix/ondune/releases/latest) | 官方签名正式包与完整更新日志 |
| **国内边缘加速直链** | [myhexu.xyz/dl/ondune](https://myhexu.xyz/dl/ondune) | Cloudflare 边缘流式加速，绕过 GitHub 限流 |
| **应用内自动更新** | **设置 → 检查更新** | 自动检测语义化版本并拉起系统安装 |

> **从 Beta 版（`v0.11.0-beta.1`）升级？**  
> 官方 GitHub Releases 使用同一签名密钥，直接覆盖安装 `v1.0.0` 即可，所有账号凭据、歌单与听书进度无损保留。

---

## 隐私与权限说明

音潋坚持 **本地优先、零隐私上传**：不含任何广告 SDK、无第三方数据统计埋点。所有平台 Cookie 与 WebDAV 密码均由 **AndroidKeyStore AES-256-GCM** 本地加密保存。

| 权限 | 用途说明 | 是否必需 |
| :--- | :--- | :--- |
| `INTERNET` / `ACCESS_NETWORK_STATE` | 音频流播放、歌词与封面加载、WebDAV 同步及更新检查 | 核心 |
| `FOREGROUND_SERVICE_MEDIA_PLAYBACK` / `WAKE_LOCK` | 后台与锁屏持续稳定播放 | 核心 |
| `POST_NOTIFICATIONS` | 通知栏媒体控制与桌面歌词解锁提示（Android 13+） | 建议开启 |
| `READ_MEDIA_AUDIO` | 扫描本机 FLAC / MP3 / WAV 本地无损曲库 | 按需申请 |
| `SYSTEM_ALERT_WINDOW` | 桌面液态玻璃悬浮歌词 | 按需申请 |
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | 设置页手动开启国产 ROM 后台防杀白名单 | 可选 |
| `REQUEST_INSTALL_PACKAGES` | 应用内更新完成后拉起系统安装包安装器 | 可选 |

---

## 系统架构

```mermaid
flowchart TB
    App[":app\nCompose UI · Liquid Glass 2.0 AGSL · ScreenBench 动效 · 4×2 微件 · Baseline Profile"]
    Player[":core:player\nMedia3 引擎 · 32-bit DSP · AutoEQ · 设备EQ记忆 · LRU边听边存 · AVRCP车载歌词"]
    Data[":core:data\nHilt Repository · Room 缓存 · 本地刮削 · .ondune 备份 & WebDAV · 跨源换源协调"]
    Net[":core:network\nOkHttp 网关 · 六平台鉴权 · 喜马拉雅移动接口 · OpenSubsonic · 逐字歌词解析"]
    Model[":core:model\n纯 Kotlin 不可变领域模型与序列化定义"]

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
| `:app` | Jetpack Compose 界面、Liquid Glass 2.0 & 黑胶 AGSL 着色器、120fps 逐字歌词、4×2 微件、SAF 备份与 ART Baseline Profile |
| `:core:player` | Media3 播放引擎、32-bit DSP / 动态 LUFS、20+ AutoEQ 耳机库、蓝牙设备独立 EQ 记忆、LRU 边听边存、15 秒睡眠淡出与 AVRCP 歌词推送 |
| `:core:data` | Hilt Repository、Room 数据库、AES-256-GCM 凭据保险库、`LocalTrackEnricher`、`.ondune` 备份与 WebDAV 同步客户端、跨源换源协调 |
| `:core:network` | OkHttp 网关、六大平台协议、喜马拉雅移动端 API、OpenSubsonic 客户端与 QRC/LRC/YRC 逐字歌词解析 |
| `:core:model` | 纯 Kotlin 共享数据模型与 `kotlinx.serialization` 序列化定义 |

---

## 从源码构建

### 环境要求
- **JDK 17**（推荐 Temurin）
- **Android SDK 35**（`compileSdk = 35`、`minSdk = 31`，在 `local.properties` 中配置 `sdk.dir`）

```bash
git clone https://github.com/LexianLix/ondune.git
cd ondune

# 运行全量 JVM 单元测试（覆盖 :core:network / :core:data / :core:player）
./gradlew testDebugUnitTest

# Debug 构建与 Lint 检查
./gradlew assembleDebug lintDebug

# R8 精简 Release 正式包（含 ART Baseline Profile 编译）
./gradlew assembleRelease
```

Windows PowerShell 下请使用 `.\gradlew.bat`，正式包产物位于 `app/build/outputs/apk/release/app-release.apk`。接口与 CI 签名变量说明见 [docs/FRONTEND_HANDOFF.md](docs/FRONTEND_HANDOFF.md)。

---

## 常见问题

<details>
<summary><b>为什么包含这么多功能，安装包仍然只有 ~6.15 MB？</b></summary>

音潋全量使用纯原生 Kotlin + Compose 编写，仅打包 `arm64-v8a` 并启用 R8 全量压缩与资源裁剪，不含任何混合 WebView 框架、广告 SDK 或海量静态贴图，视觉光影均由轻量级 AGSL 着色器在 GPU 上实时渲染。
</details>

<details>
<summary><b>如何配置坚果云 WebDAV 云同步？</b></summary>

1. 登录坚果云网页版 → **账户信息 → 安全选项 → 第三方应用管理**，新建一个应用专用密码。
2. 打开音潋 **设置 → WebDAV 云端同步**：
   - **服务器地址**：`https://dav.jianguoyun.com/dav/`
   - **账号 / 邮箱**：你的坚果云登录邮箱
   - **应用专用密码**：刚才生成的专用密码（本地 AES-256-GCM 加密存储）
3. 点击「上传云端」或「云端恢复」即可跨机无缝迁移。
</details>

<details>
<summary><b>小米 / OPPO / vivo / 华为手机锁屏后被系统杀后台怎么办？</b></summary>

在音潋 **设置 → 后台防杀保活优化** 中点击授予「忽略电池优化」，并在系统多任务界面为音潋加锁即可稳定后台播放。
</details>

---

## 使用说明

本工程用于个人学习与自用，真实播放权限以上游已登录账号的真实权益为准；未登录状态下自动进入本地模拟数据预览模式。

---

<p align="center">
  <strong><a href="https://myhexu.xyz/">Lexian</a> 独立作品矩阵</strong><br/>
  <sub>桌面工作台：</sub>
  <a href="https://github.com/LexianLix/Codara">构川 Codara</a> ·
  <a href="https://github.com/LexianLix/foliora">阅屿 Foliora</a> ·
  <a href="https://github.com/LexianLix/neiora">邻栖 Neiora</a><br/>
  <sub>移动应用 &amp; 声场工具：</sub>
  <a href="https://github.com/LexianLix/ondune">音潋 Ondune</a> ·
  <a href="https://github.com/LexianLix/manxia">漫匣 Manxia</a> ·
  <a href="https://github.com/LexianLix/echora">聆汐 Echora</a> ·
  <a href="https://myhexu.xyz/hexu/">禾序 Hexu</a><br/>
  <sub>AI 工程系统：</sub>
  <a href="https://github.com/LexianLix/PromptMesh">PromptMesh</a> ·
  <a href="https://github.com/LexianLix/CodeVoyager">CodeVoyager</a>
</p>
