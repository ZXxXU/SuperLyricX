# SuperLyricX × 词幕（Lyricon）适配说明

本源码基于 [HChenX/SuperLyricX](https://github.com/HChenX/SuperLyricX) 的上游提交 `99fb06d`
（`v1.0.0` 定位）修改，新增了一个标准的**词幕 Provider 出口**：SuperLyricX 作为歌词提供端，
把系统媒体会话匹配到的歌词同步给 [词幕](https://github.com/tomakino/lyricon)。词幕原版无需修改。

## 改动内容

| 文件 | 说明 |
| --- | --- |
| `core-service/src/main/kotlin/com/hchen/superlyricx/service/publisher/LyriconProviderPublisher.kt` | 新增。把 SuperLyricApi 4.0 歌词转换为词幕的 `Song`，按播放器包名注册 Provider，串行发送歌曲、播放状态与进度。 |
| `core-service/src/main/java/com/hchen/superlyricx/service/core/LyricRuntime.java` | 在 3.x/4.x 原生发布、通用引擎取词、偏移校准、行切换、播放状态广播、停止/清理等路径接入词幕出口。 |
| `core-service/build.gradle.kts`、`gradle/libs.versions.toml` | 引入词幕 Provider SDK `io.github.proify.lyricon:provider:0.1.85` 与模型 `io.github.proify.lyricon.lyric:model:0.1.85`。 |
| `app/src/main/AndroidManifest.xml`、`app/src/main/res/values*/strings.xml` | 添加 `lyricon_module*` 元数据，让词幕 App 把 SuperLyricX 识别为歌词提供模块。 |
| `app/proguard-rules.pro` | 为词幕 SDK 与 kotlinx.serialization 模型添加 R8 保留规则，避免 release 混淆破坏 Binder 序列化。 |
| `README.md` | 增加词幕出口的说明。 |

## 工作方式

- SuperLyricX 仍在 `system_server` 内运行原有引擎与 SuperLyricApi 3.x / 4.x 服务；词幕出口是**并行的第二个出口**，
  不参与原有发布校验，也不改变原生 SuperLyricApi 发布者的优先级。
- Provider 的 `providerPackageName` 固定为 `com.hchen.superlyricx`，`playerPackageName` 使用实际音乐 App 的包名，
  `processName` 显式写为 `system_server`。每个音乐 App 对应一个 Provider，切换 App 时不会复用错误的身份。
- 歌曲支持逐字歌词、翻译与注音/罗马音；播放进度由词幕中心的 PlaybackState 驱动模式根据基点、速度与时间推算。
- 所有词幕 Binder 调用都在独立单线程执行器中串行执行，不阻塞 AMS/MediaSession 回调线程。
- 未安装词幕或词幕服务未启用时静默降级，不影响 SuperLyricX 原有功能。
- 如果音乐 App 自己也安装了词幕的独立歌词提供插件，词幕会按“先上报者优先”选择活跃来源；
  想强制使用 SuperLyricX 时，请停用对应 App 的独立词幕歌词插件。

## 词幕状态栏显示兼容处理

词幕的状态栏按 `isPlaying` 判断显隐，并按活跃 Provider 选择当前歌词来源。以下处理专门避免
拖动进度条或切换播放器后状态栏消失：

- 完整歌词发布时固定按 `STATE_PLAYING` 上报，避免切歌/切应用瞬间的 PAUSED/BUFFERING 让词幕隐藏。
- 状态更新保留系统原始状态码：`BUFFERING` / `CONNECTING` 交给词幕中心忽略，而不是压成 `PAUSED`。
- 检测到进度跳变（超过 1 秒）时显式调用词幕的 `seekTo`，刷新词幕的进度、超时和显隐状态。
- 切换活跃播放器时主动暂停上一个 Provider；停止歌词时同时暂停 Provider，避免旧的“正在播放”来源
  一直挡住新的播放器。
- 发布完整歌词时会暂停其他已注册的 Provider，进一步保证词幕能抢占到新的活跃来源。

> 词幕在真正的暂停状态下会隐藏歌词，这是词幕自身的显示规则；恢复播放后应重新显示。如果恢复播放后
> 仍不显示，请检查词幕里的隐藏规则、超时设置，以及是否有音乐 App 自己的词幕歌词插件在抢占来源。

## 性能与功耗

- 交付的测试 APK 使用 **release 构建**（R8、资源压缩、非 debuggable），而不是 debug 构建；
  这能显著降低 Compose 界面开销，并关闭 system_server 里的调试日志。版本名为 `1.0.0-debug`，
  但仍使用 debug 证书签名，方便覆盖安装测试。
- 词幕 Provider 出口是事件驱动的，没有额外的轮询定时器。暂停时向词幕如实上报 PAUSED，
  让词幕停止 30 FPS 的进度推算；切换播放器或停止歌词时会暂停旧 Provider，旧 Provider 的
  进度轮询也会停止。
- 如果在 release 构建下仍觉得界面偏重，可以在词幕/模块设置里关闭背景模糊或减少动画；
  本仓库当前的界面效果沿用上游 Miuix 设计。
- 上游的「偏移校准」「特权捕获」等功能会使用音频采集。需要进一步省电时，可在模块设置中关闭
  这些开关；这不会影响词幕 Provider 出口本身。

## 构建

需要 JDK 21、Android SDK Platform 37.2 与 Build-Tools 36.0.0（上游工程原有要求）。

```bash
./gradlew :core-service:compileDebugKotlin :core-service:compileDebugJavaWithJavac
./gradlew :app:assembleDebug
# 性能优化包：
./gradlew :app:assembleRelease
```

`assembleRelease` 默认会走上游的 release 签名配置（需要 `local.properties` 里的签名信息）；
没有签名信息时产物是未签名 APK，需要自行用 `apksigner` 签名后才能安装。

本次交付前已验证：

- `:core-service:compileDebugKotlin`、`:core-service:compileDebugJavaWithJavac` 通过
- `:app:assembleDebug` 通过
- `:core-service:testDebugUnitTest` 通过

## 使用

1. 在设备上正常安装并启用词幕（需要词幕服务）。
2. 安装本模块，在 LSPosed 中启用并勾选「系统框架」，重启设备。
3. 打开词幕，其模块列表中应能看到 SuperLyricX；播放音乐后，词幕会收到 SuperLyricX 的歌词。
4. 词幕的歌词显示样式、位置、动画等仍由词幕自身设置控制。

## 许可与致谢

- 本修改版整体仍按 GPL-3.0 提供，上游版权与许可证保持不变。
- 词幕 Provider SDK（[tomakino/lyricon-api](https://github.com/tomakino/lyricon-api)）采用 Apache-2.0，
  仅作为接口/协议依赖引入，保留其许可声明。
- 适配思路参考了社区对旧版 SuperLyric 的词幕适配实现，并按 SuperLyricX 的运行时结构重新实现。
