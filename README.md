# Ondune · 音潋

Android 原生音乐客户端工程，应用 ID 为 `app.ondune.music`。前端入口位于 `:app`，其余模块提供 Kotlin 数据模型、QQ 音乐协议、Media3 播放与本地存储。默认未登录时进入模拟数据模式。

- `:core:model` 公共数据类型
- `:core:network` 网关、登录协议、歌词和播放授权
- `:core:data` Hilt Repository、Room、凭据与缓存
- `:core:player` Media3、后台会话、队列和播放进度
- `:app` Hilt 与 Compose 占位入口

使用 JDK 17 与 Android SDK 35。Android Studio 也可通过 `local.properties` 指定 SDK。

```sh
./gradlew assembleDebug test lintDebug
./gradlew assembleRelease
```

Windows 使用 `gradlew.bat`。APK 位于 `app/build/outputs/apk/`。接口及接入说明见 [前端交接](docs/FRONTEND_HANDOFF.md)。签名与流水线设置也在该文档中。

本工程用于个人学习与自用。每次真实播放以 QQ 音乐返回的当前账号授权为准。
