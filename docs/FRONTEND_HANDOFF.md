# Ondune 前端交接

## Android 工程

应用 ID 为 `app.ondune.music`，`compileSdk = 35`、`targetSdk = 35`、`minSdk = 31`。使用 JDK 17、Gradle Wrapper 和 Version Catalog。Compose 使用与 SDK 35 兼容的稳定 BOM `2026.06.01`。Activity 已调用 `enableEdgeToEdge()`。前端可在 `:app` 建立主题、图形和导航。AGSL 入口需在 API 33 以上启用，API 31–32 可使用 RenderEffect 或普通背景。

通过 `@HiltViewModel` 和构造函数注入。直接使用 `app.ondune.music.core.model` 的数据类、`app.ondune.music.core.data` 的 Repository 接口和 `app.ondune.music.core.player.PlayerController`。播放页用 `collectAsStateWithLifecycle()` 收集状态。数据类中的集合按只读快照消费。所有分页从第 1 页开始，页大小 1–100，继续页由 `nextPage` 提供。网络失败由 `OnduneException.kind` 分类。取消协程可以取消尚未完成的 HTTP 请求。

| Hilt 接口 | 前端使用的 API |
| --- | --- |
| `AuthRepository` | `state`、`beginQrLogin`、`pollQrLogin`、`cancelQrLogin`、`importCookie`、`refresh`、`signOut` |
| `HomeRepository` | `home` 返回日推、雷达、精选歌单、新歌新碟和榜单。单个区块失败时看 `HomeFeed.unavailable` |
| `BrowseRepository` | `charts`、`chartSongs`、`newSongs`、`newAlbums`、`playlistCategories`、`playlists`、`playlistSongs`、`albumSongs`、`popularArtists`、`artist` |
| `SearchRepository` | `hotKeywords`、`suggestions`、`search`。已定义单曲、专辑、歌手、歌单和歌词类型 |
| `LibraryRepository` | `recentPlays`、`likedSongs`、`setLiked`、`ownPlaylists`、`collectedPlaylists`、`collectedAlbums`、`followedArtists`、`createPlaylist`、`deletePlaylist`、`addToPlaylist`、`removeFromPlaylist`、`setPlaylistCollected` |
| `SongDetailRepository` | `lyrics`、`comments`、`lyricOffsetMs`、`setLyricOffsetMs`。偏移保存至 Room，范围 ±5000 ms |
| `DownloadRepository` | `tasks`、`enqueue`、`remove`。接收供应商授权的密文 320 kbps Ogg、FLAC 和母带流 |
| `SettingsRepository` | `settings`、`useMockData`、`setMockDataMode`、`setPreferredQuality`、`setRememberPlayback` |
| `PlayerController` | `state`、`positionMs`、`playQueue`、`play`、`pause`、`seekTo`、`skipNext`、`skipPrevious`、`playNext`、`moveQueueItem`、`removeQueueItem`、`setRepeat`、`setShuffle`、`setQuality`、`setSpeed`、`equalizerPresets`、`setEqualizerPreset`、`setSleepTimer` |

## 模拟数据与播放页

`AUTO` 按登录状态切换。 `ENABLED` 强制使用本地数据，`DISABLED` 进入真实接口。切换后观察 `useMockData`，然后重新加载页面及队列。

```kotlin
settings.setMockDataMode(MockDataMode.ENABLED)
settings.useMockData.first { it }
val feed = home.home()
player.playQueue(feed.daily, startIndex = 0, resume = false)
```

模拟曲库带有 30 首歌、四张内置 768 × 768 封面、逐字歌词、翻译、音译和评论。模拟播放走 Media3 的本地静音音轨，可测试队列、拖动、进度和时间轴。模拟资料库写入保存在本次进程。最近播放和歌词偏移持久化。

播放器的 `positionMs` 在播放中约每 33 ms 更新，供进度条和歌词使用。`state` 提供媒体事件快照。歌词区间使用媒体绝对毫秒，前端按 `positionMs - offsetMs` 查找当前句和字。字幕字段可能缺失。队列索引从 0 开始，`-1` 表示空队列。用 `setSleepTimer(null)` 取消倒计时。用 `setEqualizerPreset(null)` 关闭均衡器。设备未提供预设时列表为空。切换音质保留当前曲目与 seek 位置，禁止格式由服务端拒绝时显示 `PlaybackState.error`。

## 登录与受限内容

QQ 或微信扫码由 `beginQrLogin(provider)` 创建。`imageBase64` 是 PNG 或 JPEG 的 Base64 内容，可解码为字节后显示。按 `pollIntervalMs` 在页面协程中轮询 `pollQrLogin(session.id)`，终态为 `COMPLETED`、`EXPIRED` 或 `CANCELLED`。离开登录页取消轮询并调用 `cancelQrLogin`。QQ、微信扫码和资产写入需要实号联调。

Cookie 导入只接受本人账号主动提供的 `uin` / `qqmusic_uin` / `musicid` 和 `qqmusic_key` / `qm_keyst` / `musickey`。保留 refresh 字段时可使用 QQ 音乐提供的刷新流程。Cookie 及二维码数据不要进入日志、埋点和剪贴板历史。应用使用 Android Keystore 中的 AES-GCM 密钥加密本地凭据。播放请求使用稳定的安装级 GUID。腾讯签发的 QIMEI 尚未接入。

密钥只在接到授权的播放请求期间用于解密当前读取区间。缓存存放在应用私有目录，文件仅为 CDN 密文。缓存命中仍需要当前账号在线取到该曲目的播放授权与密钥。断网时可用模拟数据，QQ 音乐缓存的断网离线授权尚未接入。

匿名探测已确认普通音频 CDN 返回 HTTP 206。QQ 音乐匿名歌单搜索未返回可用列表，AG1 网关拒绝了匿名样例。两条路径都需要账号联调。

## 编译、测试和签名

```sh
./gradlew assembleDebug test lintDebug
./gradlew assembleRelease
./gradlew :app:connectedDebugAndroidTest
```

核心单测检查 zzcSign 签名向量、AG1 AES-GCM、QRC 解密及 LRC 降级、QMC2 Map/RC4 跨块 seek 和 EKey 解包。实体账号验收需覆盖扫码确认和过期、资料库读写、有效和无权音质、通知与耳机控制。Android 35 及以上可用于目标 SDK 行为验证。

推送 `main` 会构建 Debug APK、运行单测和 Lint，并上传 `Ondune-debug` Artifact。推送 `vX.Y.Z` 或 `vX.Y.Z-alpha.N` 标签会创建 Release 和签名 APK，预发行标签会标记成 GitHub Prerelease。四个可选 Repository Secrets 为 `ONDUNE_KEYSTORE_BASE64`、`ONDUNE_STORE_PASSWORD`、`ONDUNE_KEY_ALIAS`、`ONDUNE_KEY_PASSWORD`。启用专用签名时四项一起配置。

Secrets 全部为空时使用仓库中的固定测试证书。持有仓库读权限的人也能使用它签名，所以它仅适合验收。换成正式签名后，使用测试证书签名的旧 APK 需先卸载再安装。
