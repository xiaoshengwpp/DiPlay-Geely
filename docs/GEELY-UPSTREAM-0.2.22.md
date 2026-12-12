# DiPlay Geely 0.2.22 源码集成

> 本文保留 2026-12-07 首次合入上游版本时的验证结果。后续已合入 ECARX 重试、多屏修复与 KX11-A3 诊断。2026-12-12 的[源码验证](GEELY-ROADMAP.md#本轮代码与测试)和[实车进度](GEELY-ROADMAP.md#kx11-a3-实车记录)单独记录。

## 版本与来源

- 吉利基线为 `chore/geely-governance-collector` 的 `e84862fecc28b594f2d3f7a3a06c420cb727a1be`（`0.2.21-geely.1` / `40001`）。
- 上次集成的上游文件树来自 `49bf3bc2b011cb5ee7c7f4da9b99b18cbd3a23a2`。本次以官方 `v0.2.22` 当前指向的 `27c342ab7f73c41286153629bd977b3d5c426504` 应用源码差异。另核对 `28d6002ba00320f0ba745212160b08759e4f60b9`，与当前标签只有五处文档差异，应用源码一致。上游发布说明将这个标签称为 public preview。[官方标签](https://github.com/shihabal3amri/DiPlay/tree/v0.2.22) · [上游发布说明](RELEASE-NOTES-0.2.22.md)
- `upstreamVersionName=0.2.22`、`upstreamVersionCode=41`、`geelyRevision=1`，对应 `0.2.22-geely.1` / `41001`。

## 吉利版行为

合入 USB 重连、语音上行、触控、网络选择、连接错误提示以及韩语和土耳其语。USB 启动的补发请求仍受当前控制会话和设备枚举代次约束。音频保留吉利导航音量和通话路由的保护。

在 **设置 → 高级 → 吉利兼容性** 下，有符合条件的仪表时显示 **吉利仪表投屏（实验性）**。开关默认关闭，开启后在下次连接 CarPlay 时协商独立仪表地图流。它要求车机的 Device、Product、Model 同时匹配 `msmnile_gvmq`、`geely_fx11`、`CS11_A4`，并且只有一块有效、亮屏的公开 `1920×720` Presentation 副屏。旧仪表设置对该实验项没有授权作用。

DIM 投屏在前台且主屏已经出图、仪表流活动时才请求。连续两次确认原厂全局开关空闲后才接管。退出前台、断开、停流、撤回开关或窗口异常时会停止读取，并依据实际占用交还。进程被系统杀死时，下次启动会按持久化的占用记录尝试恢复。DIM 只提供全局状态，没有归属标识。读不到状态时保留恢复记录。手动 HUD 仍按原来的临时选择流程工作，并优先使用用户手选的屏幕。

`EcarxWheelSpeed` 通过车机已有的 ECARX 接口反射读取车速和挡位。在位置共享有效、系统授权及接口可用时，将车速和挡位样本发给已连接的 iPhone。无需第二应用。

单应用仍使用 `io.github.xiaoshengwpp.diplay.geely`，debug 带 `.hudtest`，应用最低 API 25，ABI 为 `arm64-v8a`、`armeabi-v7a`、`x86_64`。默认简体中文，保留显式 `SYSTEM`、已有语言选择和 Android 13+ 的系统应用语言。吉利的公开 README 和下载站沿用治理分支内容。

BYD 专属写入、驻车本地视频、LocalAdb、自动系统授权和车机热点凭据读写、上游 APK 更新继续禁用。Android checks 和 Pages 仍为手动触发，owner release 工作流和脚本继续使用其历史锁。

## 云端验证

使用 Debian 13 x64、Temurin JDK 25.0.1、Gradle 9.5.0、`platforms;android-37.0`、`build-tools;36.0.0`、`ndk;28.2.13676358`。按 [构建说明](BUILD.md) 执行源码检查、单元测试、Lint 和三个 debug 构建。源码构建使用 `scripts/source-only.init.gradle`。

- 公共源码树检查通过。Python 测试通过 155 项（`scripts` 121 项、`common` 10 项、`shared` 24 项）。
- 完整 Gradle 命令返回 `BUILD SUCCESSFUL`。`shared` 1805 项、`common` 1921 项、`home` 11 项单元测试全部通过。`mobile`、`home`、`maphost` 的 Lint 均为 0 错误，三个 debug APK 均成功组装。
- 从 `mobile` APK 核对了 debug 包名、`versionCode 41001`、最低 API 25 和三种 ABI。设置截图覆盖大字号窄屏、宽屏和阿拉伯语从右到左布局。

真实车机的仪表交还、CarPlay 配对和 ECARX 传感数据需实车验证。
