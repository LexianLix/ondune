<div align="center">
  <img src="docs/images/ondune-icon.png" alt="Ondune 音潋" width="96" height="96" />

  <h1>Ondune · 音潋</h1>

  <p>纯原生 Android 音乐、播客与听书客户端 —— 约 6.15 MB，零广告，AGSL 液态玻璃 + 32-bit DSP</p>

  <p>
    <a href="https://github.com/LexianLix/ondune/releases"><img src="https://img.shields.io/github/v/release/LexianLix/ondune?style=flat-square&color=D95D39&label=Release" alt="Release" /></a>
    <a href="https://github.com/LexianLix/ondune/releases"><img src="https://img.shields.io/github/downloads/LexianLix/ondune/total?style=flat-square&color=201E1D&label=Downloads" alt="Downloads" /></a>
    <img src="https://img.shields.io/badge/Android-12%2B-201E1D?style=flat-square&logo=android&logoColor=white" alt="Android 12+" />
    <img src="https://img.shields.io/badge/Kotlin-Compose%20%2B%20Media3-1A636E?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin" />
  </p>

  <p>
    简体中文 · <a href="README_EN.md">English</a> · <a href="https://github.com/LexianLix/ondune/releases/latest">GitHub 下载</a> · <a href="https://myhexu.xyz/dl/ondune">国内加速直链</a> · <a href="https://myhexu.xyz/work/ondune.html">官网介绍</a>
  </p>
</div>

---

## 界面预览

<table>
  <tr>
    <td align="center" width="33%"><img src="docs/images/ondune-home.webp" alt="三频道首页" /><br /><sub><b>三频道首页 &amp; 悬浮液态底栏</b></sub></td>
    <td align="center" width="33%"><img src="docs/images/ondune-vinyl.webp" alt="AGSL 液态黑胶" /><br /><sub><b>AGSL 液态黑胶 &amp; 智能换源</b></sub></td>
    <td align="center" width="33%"><img src="docs/images/ondune-lyrics.webp" alt="逐字双语歌词" /><br /><sub><b>120fps 逐字双语 / 罗马音歌词</b></sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/images/ondune-rack.webp" alt="3D 亚克力唱片架" /><br /><sub><b>3D Cover Flow 亚克力唱片架</b></sub></td>
    <td align="center"><img src="docs/images/ondune-dsp.webp" alt="AutoEQ 与 10 段均衡器" /><br /><sub><b>AutoEQ 耳机校准 &amp; 10 段 DSP</b></sub></td>
    <td align="center"><img src="docs/images/ondune-audiobooks.webp" alt="喜马拉雅听书" /><br /><sub><b>喜马拉雅听书 &amp; 播客频道</b></sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/images/ondune-library.webp" alt="聚合曲库" /><br /><sub><b>聚合曲库、本地无损与私有云</b></sub></td>
    <td align="center"><img src="docs/images/ondune-settings.webp" alt="音质缓存与车载歌词" /><br /><sub><b>边听边存、车载歌词与防杀保活</b></sub></td>
    <td align="center"><img src="docs/images/ondune-backup.webp" alt="备份同步与图标外观" /><br /><sub><b>.ondune 备份、WebDAV 与三款图标</b></sub></td>
  </tr>
</table>

---

## 主要特性

- **多平台聚合 & 自动换源**：支持 QQ 音乐、网易云、酷狗、酷我、喜马拉雅与 Navidrome 私有云；灰歌或 30 秒试听自动跨平台换源续播。
- **本机无损 & 听书播客**：扫描本机 FLAC / WAV / MP3 并支持一键补全在线封面与歌词；内置 RSS / OPML / 小宇宙播客与喜马拉雅听书（支持断点续播、跳过片头片尾与跳过静音）。
- **发烧级 32-bit DSP**：动态 LUFS 响度均衡（音乐 `-14` / 听书 `-16 dB`）、内置 20+ 款主流耳机 AutoEQ 校准、蓝牙耳机独立 EQ 自动记忆、10 段参量均衡器、真无缝播放与 0–8s 淡入淡出。
- **极致视觉与歌词**：AGSL 液态玻璃与黑胶唱盘、3D 唱片架、120fps 逐字双语/罗马音歌词、原生桌面悬浮歌词、蓝牙车载/手表 AVRCP 歌词推送与 4×2 桌面小组件。
- **边听边存 & 零丢失备份**：支持 512M / 1G / 2G LRU 边听边存缓存（离线秒开）、睡眠定时 15 秒平滑淡出、`.ondune` 一键导入导出及加密 WebDAV 云同步（坚果云 / Alist / Nextcloud）。
- **极致轻量**：纯原生 Kotlin + Compose + ART Baseline Profiles，无广告无统计，`arm64-v8a` 正式包仅约 **6.15 MB**。

---

## 下载安装

需要 **Android 12+（`arm64-v8a`）**：

- **GitHub Releases**：[下载最新正式版](https://github.com/LexianLix/ondune/releases/latest)
- **国内边缘加速直链**：[myhexu.xyz/dl/ondune](https://myhexu.xyz/dl/ondune)（无需梯子，自动同步最新版）
- **应用内更新**：打开 **设置 → 检查更新** 即可一键升级

---

## 自行构建

环境要求：JDK 17 + Android SDK 35。

```bash
git clone https://github.com/LexianLix/ondune.git
cd ondune
./gradlew assembleRelease
```

---

## 声明

本项目仅用于个人学习与自用，所有在线播放权益均取决于你自行登录账号的真实权限；未登录状态下亦可直接体验本地模式与模拟曲库。

<p align="center">
  <sub>更多独立项目：<a href="https://myhexu.xyz/">myhexu.xyz</a> · <a href="https://github.com/LexianLix/manxia">漫匣 Manxia</a> · <a href="https://github.com/LexianLix/echora">聆汐 Echora</a> · <a href="https://github.com/LexianLix/foliora">阅屿 Foliora</a> · <a href="https://myhexu.xyz/hexu/">禾序 Hexu</a></sub>
</p>
