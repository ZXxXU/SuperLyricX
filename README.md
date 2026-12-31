<div align="center">

# SuperLyricX

**新一代系统级通用歌词引擎与发布中枢**

[![License](https://img.shields.io/badge/License-GPL--3.0-blue.svg)](./LICENSE)
[![Plugin API](https://img.shields.io/badge/Plugin%20API-LGPL--2.1-green.svg)](./plugin-api/LICENSE)
[![JitPack](https://jitpack.io/v/HChenX/SuperLyricX.svg)](https://jitpack.io/#HChenX/SuperLyricX)
[![Android](https://img.shields.io/badge/Android-11%2B-3DDC84.svg)](https://developer.android.com)
[![Xposed API](https://img.shields.io/badge/LSPosed%20API-101%2B-orange.svg)](https://github.com/libxposed/api)
[![Telegram](https://img.shields.io/badge/Telegram-交流群-26A5E4.svg)](https://t.me/HChenX_Chat)

</div>

---

## 简介

**SuperLyricX** 是 [SuperLyric](https://github.com/HChenX/SuperLyric) 的新一代系统级继任者。为降低模块本体长期面对各音乐应用更新混淆的持续攻防与适配负担，模块本体不再走逐应用 Hook 路线——仅需勾选「系统框架」即可作为通用歌词引擎为绝大多数音乐应用提供实时歌词，同时将应用 Hook 与专属词源扩展能力下放至开放的 `.slxp` 插件体系，交由社区按需共同维护。

## 核心特性

- **系统级通用歌词引擎**：核心运行于 `system_server`，无需逐个勾选音乐应用即可基于系统媒体信息完成多源在线匹配（支持逐字、译文与音译）与本地缓存，开箱适配绝大多数播放器。
- **听歌识曲与偏移校准**：遇到歌名缺失、被蓝牙歌词覆盖或不同音源存在时间差时，可按需短时捕获系统播放音频进行听歌识曲（内置音频指纹识别，亦支持配置 AudD 密钥）并自动校准歌词时间轴。
- **完整兼容 SuperLyricApi**：原生同时提供 **SuperLyricApi 3.x** 与 **4.0 / 5.0** 协议服务，无缝对接各类已接入 SuperLyricApi 的状态栏歌词、灵动岛等接收端，并保留音乐应用原生接入的优先权。
- **社区共建的 `.slxp` 插件生态**：将应用 Hook（如读取播放器本地歌词缓存）与自定义解析源下放为独立插件，内置社区插件商店并自动管理所需作用域；配套开源 `plugin-api` 与开发模板，方便开发者按需扩展与共同维护。
- **实用控制与调试能力**：基于 Miuix 构建界面，内置应用黑名单（屏蔽视频或非音乐软件）、首页实时引擎状态监控与 API 调试预览页。

---

## 快速使用

1. 安装 **SuperLyricX** APK（要求 Android 11+、`arm64-v8a` 架构及支持 libxposed API 101+ 的 LSPosed 框架；如曾使用旧版 SuperLyric，建议先停用避免服务冲突）。
2. 在 LSPosed 管理器中启用模块，**仅需勾选「系统框架」**，然后重启设备。
3. 打开 SuperLyricX 确认服务正常；如需跳过 B 站、抖音等视频应用，可在「应用黑名单」中勾选屏蔽。
4. 播放音乐即可在已接入 SuperLyricApi 的接收端看到实时歌词；如需为特定播放器启用专属本地词源，可前往「插件 → 商店」按需安装。

---

## 插件生态与开发

当部分音乐软件无法通过常规元数据或网络准确获取歌词时，可通过插件按需扩展：

| 项目 | 说明 |
| --- | --- |
| [SuperLyricX-Plugins/submission](https://github.com/SuperLyricX-Plugins/submission) | 社区插件商店索引与开发者入驻申请（免 PR 自动同步） |
| [SuperLyricX-Plugin-Template](https://github.com/HChenX/SuperLyricX-Plugin-Template) | 官方 `.slxp` 插件开发模板（内置 HookTool 4.0 与打包任务） |
| [plugin-api](./plugin-api) | 插件开发 SDK，通过 JitPack 引入即可开发 |

在插件项目的 `build.gradle.kts` 中引入插件 API：

```kotlin
dependencies {
    compileOnly("com.github.HChenX:SuperLyricX:1.0.0")
}
```

> **提示**：第三方插件包含外部可执行代码，请在安装前自行核查插件源码仓库并区分风险。

---

## 词幕（Lyricon）Provider 出口

本修改版在原有 SuperLyricApi 3.x / 4.x 服务与帧广播之外，新增了一个标准 **词幕 Provider** 出口：
SuperLyricX 会把系统媒体会话匹配到的歌词，通过 [tomakino/lyricon-api](https://github.com/tomakino/lyricon-api)
的 `io.github.proify.lyricon:provider` 协议同步给 [词幕](https://github.com/tomakino/lyricon)。

- 无需修改词幕本体：SuperLyricX 以 `com.hchen.superlyricx` 为提供端包名、以实际音乐 App 包名为播放器包名，
  为每个音乐 App 注册一个 Provider。
- 支持逐字歌词、翻译、注音/罗马音；歌词时间轴包含 SuperLyricX 的偏移校准结果。
- 已处理拖动进度条、切换播放器时的词幕状态栏显隐：进度跳变会发送 `seekTo`，切换活跃播放器时会暂停旧 Provider。
- 测试包使用 release 构建优化界面流畅度，版本名 `1.0.0-debug`；暂停时会通知词幕停止进度轮询以降低功耗。
- 保留原生 SuperLyricApi 发布者的优先级；词幕出口与原有出口并行，不参与原有发布校验。
- 需要在设备上安装并启用词幕服务（正常安装词幕即可）；未安装时词幕出口会静默降级，不影响原有功能。
- 词幕 App 中会通过模块元数据把 SuperLyricX 识别为一个歌词提供模块。

> 该出口参考了社区对旧版 SuperLyric 的适配实现（`LyriconProviderPublisher`），并按 SuperLyricX
> 的运行时结构与错误处理方式重写。词幕 Provider SDK 采用 Apache-2.0；本修改版整体仍按 GPL-3.0 提供。

## 交流与反馈

- **Telegram 交流群**：[@HChenX_Chat](https://t.me/HChenX_Chat)
- **Telegram 发布频道**：[@HChen_Module](https://t.me/HChen_Module)
- **问题反馈**：[GitHub Issues](https://github.com/HChenX/SuperLyricX/issues)

---

## 致谢

感谢以下优秀的开源项目对本项目的支持：

- [libxposed](https://github.com/libxposed/api) — 现代 Xposed API
- [HookTool](https://github.com/HChenX/HookTool) & [SuperLyricApi](https://github.com/HChenX/SuperLyricApi) — Hook 工具链与歌词传输协议
- [Miuix](https://github.com/compose-miuix-ui/miuix) — Compose UI 组件库
- [DexKit](https://github.com/LuckyPray/DexKit) — 高性能 DEX 检索工具
- [accompanist-lyrics-core](https://github.com/6xingyv/accompanist-lyrics-core) — 歌词解析核心

---

## 开源协议

- **SuperLyricX 本体**采用 [GNU General Public License v3.0 (or later)](./LICENSE) 协议开源。
- **`:plugin-api` 子模块**采用 [GNU Lesser General Public License v2.1 (or later)](./plugin-api/LICENSE) 协议开源，插件开发者可自由选择任意开源协议发布自己的插件。
