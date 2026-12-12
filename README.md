# DiPlay-Geely · 吉利星越 L 三联屏适配

基于 [shihabal3amri/DiPlay](https://github.com/shihabal3amri/DiPlay) 开发，优先适配 **2025 款吉利星越 L 东方曜揽星版**。连接、显示、音频和车辆接口都在一个应用内，无需另装车桥。默认使用简体中文，保留用户已选的语言。

## 星越 L 适配进度

**2026-12-12 · 已完成首轮车机信息采集和源码测试，尚未装车。** 目标车机工程页显示 `KX11-A3`。车机浏览器能打开测试页，下载时提示“不支持的功能”，未进入系统安装器。USB 和无线 ADB 均未连通。下一步是确认这台车机支持的安装方式、Android 版本和处理器架构。

| 功能 | 已完成 | 还需在这台车上验证 |
| --- | --- | --- |
| 安装与连接 | 已记录工程版本和浏览器表现。源码保留有线重连、无线网络选择 | 签名包能否安装、桌面能否启动、有线与无线 CarPlay 能否分别连接和重连 |
| 中控与触控 | 按屏幕分开记录窗口尺寸，副屏不沿用默认屏分屏比例。已用浏览器报告的 1920 × 720 屏幕和 1440 × 399 窗口做触控回归 | 原生窗口大小、系统栏避让、全屏和分屏切换后的边缘点击 |
| 副驾屏、仪表与 HUD | 已确认副驾屏外设记录。手动导航提示会避开 CarPlay 当前所在屏 | Android 向应用开放了哪些屏幕、每块屏幕的用途和退出后能否恢复原厂显示。三指飞屏未实现 |
| 音频、Siri 与方控 | 诊断报告可检查麦克风选项和方控服务信息。蓝牙音频下仅向车机订阅语音键 | 车内收音、导航和通话结束后音乐恢复、按一次只切一首歌 |
| 只读车速与挡位 | 已合入 ECARX 服务启动慢或中断后的重试逻辑 | 当前固件是否允许读取，读数和单位是否正确 |

[查看 KX11-A3 实车记录](docs/GEELY-ROADMAP.md#kx11-a3-实车记录) · [分项验收清单](docs/GEELY-ROADMAP.md#实车验收清单) · [同车型开源项目对照](docs/GEELY-ROADMAP.md#同车型开源项目对照)

## 版本与下载

- **当前源码**为 [`0.2.22-geely.1`](gradle/geely-version.properties)（`41001`）。[本轮代码](https://github.com/xiaoshengwpp/DiPlay-Geely/commit/b8d1d9f320274b38cc1581b0fa82080ae020e287)通过 3,747 项 Android 单测和 155 项 Python 测试。三个模块均构建成功，Lint 共 0 个错误、30 个警告。检查产物未签名，不含运行时认证资产。
- **可下载的历史预发布包**为 [`v0.2.18-geely.1`](https://github.com/xiaoshengwpp/DiPlay-Geely/releases/tag/v0.2.18-geely.1)，不含本轮 KX11-A3 改动。当前源码尚未发布对应的签名包。两个版本均未在这台车上验证 CarPlay。
- 吉利版桌面名称为“DiPlay 星越 L”，正式包名为 `io.github.xiaoshengwpp.diplay.geely`。安装前请核对来源、签名和已装版本，避免多个投屏应用同时运行。[构建指南](docs/BUILD.md) · [更新记录](CHANGELOG.md)

## 帮忙采集车机信息（共建适配）

请将车停稳并挂 P 挡。若已有厂商支持的调试连接，先用 `adb devices -l` 确认目标设备状态为 `device`，再从仓库根目录运行[只读采集脚本](scripts/collect_geely_info.sh)。多台设备同时连接时加 `--serial <车机序列号>`。

```sh
bash scripts/collect_geely_info.sh --quick
```

未连通 ADB 时，可只提供车型、固件版本和屏幕上的提示。分享采集结果前，请逐项复查 `shareable_redacted/` 下的文件，遮盖车架号、设备序列号、账号、网络信息和位置。请勿上传原始日志、原厂安装包或密钥。

## 问题反馈与兼容性共建

吉利相关问题请提交到 **[本仓库 Issues](https://github.com/xiaoshengwpp/DiPlay-Geely/issues)**，先搜索是否已有同车型、同固件问题，再选择 [故障反馈或兼容性记录](https://github.com/xiaoshengwpp/DiPlay-Geely/issues/new/choose)。所有连接测试、日志导出和设置变更都应在车辆安全停放时完成，切勿在驾驶中操作。

### 1. 先记录现象与版本

- 车型、年款、配置（本分支第一优先级为星越 L 2025 款揽星）
- 车机系统名称、完整固件版本（不知道可写“未知”，截图请遮盖个人信息）
- 应用版本、下载来源（自行构建请附分支与提交信息）
- iPhone 型号、iOS 版本、测试时间、连接方式（有线 USB / 无线）
- 复现步骤、预期结果、实际结果与出现频率，并将“连接、画面、声音、方控、HUD”分开描述

### 2. 导出应用内诊断报告（优先）

1. 安全停车后复现一次问题，返回 **DiPlay 首页 → 设置 → 诊断 → 保存诊断报告**（英文：Settings → Diagnostics → Save diagnostic report）。
2. Android 10 及以上默认保存到下载目录的 `DiPlay` 子目录，也可通过 **选择保存位置** 或 **分享** 导出到手机或电脑查看；报告不会自动上传。
3. 若提示缺少权限或无法保存，记录完整提示并附截图即可，不需要为此 root 或破坏车机限制。

### 3. 审查隐私后提交议题

**Issues 和附件对外公开。** 上传前请务必检查日志、截图和录屏，遮盖 VIN、车牌、手机号、个人账号、热点名称/密码、MAC/IP 与导航定位信息，不要上传未经审查的完整原始系统日志或任何密钥文件。

## 上游项目

- **原始上游：** [shihabal3amri/DiPlay](https://github.com/shihabal3amri/DiPlay)。本项目基于该上游开发与持续同步，优先吸收连接、音频与稳定性改进，并保留上游版权与开源协议。

## 许可与边界

保留上游 `LICENSE`、`docs/licenses`、`docs/THIRD_PARTY_NOTICES.md` 及原有版权声明；分发修改时须遵守适用开源许可。本项目为独立社区适配，与吉利、Apple 或 BYD 无官方关联或背书。

## 上游 README（参考原文）

<details>
<summary>展开上游 0.2.21 历史说明。下载链接、适用车型和验证结果仅适用于原项目。</summary>

# DiPlay

[English](README.md) · [简体中文](README.zh-CN.md) · [繁體中文](https://github.com/shihabal3amri/DiPlay/blob/v0.2.20/README.zh-TW.md)

**CarPlay for compatible BYD Android head units.** Wired and wireless, with the familiar DiAuto interface. Independent app: `com.shihab.diplay`.

> **BYD support scope:** These projects focus on BYD cars. They may work on other brands, but other brands are unsupported and there are no plans to add support or fix brand-specific incompatibilities.

[Download & website](https://shihabal3amri.github.io/DiPlay/) · [Release](https://github.com/shihabal3amri/DiPlay/releases/tag/v0.2.21) · [Report a problem](https://github.com/shihabal3amri/DiPlay/issues/new/choose)

![DiPlay home](site/assets/home.png)

## 0.2.21 — public preview

Install on the **car**, not the iPhone. No jailbreak, dongle, Mac, account or authentication server is required for use. Core CarPlay does not require ADB; optional dashboard, battery, wheel-speed and parked-video features do. Your head unit must permit APK installation. The APK supports Android 7.0+ (API 24); Android 7.0–8.1 support is not yet confirmed on a vehicle. Wireless supports Wi-Fi Direct, the car’s existing hotspot or Existing Wi-Fi / Same LAN. Android 7.0–9 Wi-Fi Direct uses a firmware-dependent legacy path with generated group credentials and unverified requested frequency; see [Android 9 Wi-Fi Direct](docs/ANDROID9_WIFI_DIRECT.md). Android 10+ verifies its negotiated group frequency.

- Wired USB and wireless CarPlay with local authentication.
- BYD HUD navigation with arrows, distance and street names on verified firmware.
- Car hotspot support, improved audio buffering and saved receive diagnostics.
- Automatic address discovery, fixed-channel Wi-Fi fallbacks and successful-configuration memory.
- Icon/text size, resolution and frame rate; applying a display change reconnects CarPlay.
- Local diagnostic export. Reports are sent only if you choose to share them.
- Separate installation alongside DiAuto. Run one projection app at a time.

This is **not an Apple-certified product**. The APK bundles an experimental accessory identity recovered from public Carlinkit firmware, not a newly provisioned MFi identity for DiPlay. A bundled private key is extractable. Acceptance after future iOS updates, reliability across head units and suitability of that identity for general distribution are unresolved. This release invites community testing; it is not a guarantee of universal compatibility.

Earlier releases were tested on the development DiLink5.1 car: live windshield guidance and street names work, Car hotspot now starts CarPlay, and Wi-Fi Direct performance is substantially improved. Audio underrun recovery is improved in 0.2.15; remaining cutouts need current diagnostic reports. The 0.2.16 software Opus microphone fallback was accepted on a BOS Mini A1 head unit (Android 9) with an iPhone 12 on iOS 27. The floating-map test build was installed on the development DiLink 5.1 car; feedback led to the pinch corrections in 0.2.9. Earlier wheel-speed and video contributions were tested on a BYD Tang with DiLink 5.0 and an iPhone 15 Pro on iOS 27; wheel-speed dead reckoning in tunnels remains unverified. Broader head-unit and iOS compatibility is not guaranteed. The HUD firmware scope and cleanup limits are documented in [BYD navigation](docs/BYD_NAVIGATION.md).

## What’s new in 0.2.21

- Music plays in step with the iPhone again: on 0.2.20, pause, skip and track changes could come seconds late, and the speed could wobble.
- Wired CarPlay recovers by itself when the iPhone never opens CarPlay, no longer waits forever after **Disconnect**, and keeps a connection that has already recovered.
- DiPlay no longer closes when the microphone is used on head units without Android's own Opus encoder, and music comes back after a call or a short interruption.
- Wireless CarPlay says why it cannot start; on BYD head units the dashboard is handed back to the car when CarPlay ends, and DiPlay no longer closes from the DiYou desktop card.
- DiPlay installs on Android 7.0 and is available in Italian.
- New options, off by default: temporary system bars, black rounded corners, a play/pause wheel key, double press for Siri, importing the car hotspot details, a home-screen bubble and the car's own music rhythm.

See [0.2.21 release notes](docs/RELEASE-NOTES-0.2.21.md) and [validation](docs/VALIDATION.md) for contribution links and remaining physical tests. General stutter, calls/Siri, decoder and model-specific reports still need current-device evidence. [0.2.20 notes](docs/RELEASE-NOTES-0.2.20.md) remain available as historical guidance.

If a problem remains, reproduce it on **0.2.21**, then use **Settings → Diagnostics → Save diagnostic report**. Android 10+ normally saves to **Downloads/DiPlay**; Android 7.0–9 asks for storage access and saves there too. If unavailable, use **View report** or **Share** from the confirmation, which identifies external/private fallback storage. Review the `.txt` and add it to a matching [existing issue](https://github.com/shihabal3amri/DiPlay/issues), or [create one](https://github.com/shihabal3amri/DiPlay/issues/new/choose). Include vehicle/head-unit model, exact firmware and Android/DiLink, phone/iOS, connection backend, relevant settings, steps and failure time. Reports are shared only when you choose; never post your hotspot password.

## Documentation

[Existing Wi-Fi / Same LAN](docs/EXISTING_WIFI.md) keeps the iPhone and head unit
on an external router. See the guide for setup, build requirements and the
BYD DiLink 4.0 / Android 10 clean-install validation result.

- [Install and connect](docs/INSTALL.md)
- [Compatibility and troubleshooting](docs/COMPATIBILITY.md)
- [Smooth wireless CarPlay](docs/SMOOTH_WIRELESS.md)
- [Privacy and diagnostic reports](docs/PRIVACY.md)
- [Build from source](docs/BUILD.md) — select `mobile` for the main DiPlay app; `maphost` is a map sample.
- [Validation](docs/VALIDATION.md)
- [Release notes](CHANGELOG.md)
- [Credits and licenses](docs/THIRD_PARTY_NOTICES.md)

The app and the website source include English, Arabic, Russian, Ukrainian, Spanish, Simplified Chinese, Traditional Chinese (Taiwan), and Japanese. Traditional Chinese uses Taiwan wording; the app also recognizes Hong Kong/Macao and explicit Hant selections without claiming separate regional translations. Choose the app language in Settings; on Android 13+, it stays synchronized with Android’s per-app language setting. See the [Traditional Chinese guide](https://github.com/shihabal3amri/DiPlay/blob/v0.2.20/README.zh-TW.md) for installation, settings, troubleshooting, privacy and build instructions.

## Source and credits

Based on [xcertplay](https://github.com/shilapi/xcertplay), GPL-3.0. The home/settings UI and website adapt [DiAuto](https://github.com/shihabal3amri/DiAuto), AGPL-3.0; that license is included in `docs/licenses`. Preserve those notices when distributing modifications. CarPlay and its icon belong to Apple Inc.; no Apple or BYD affiliation or endorsement is implied.

This repository starts with a clean public source snapshot. Local research, tester reports and release-signing secrets are excluded. The complete source corresponding to the APK is provided with every release; experimental runtime identity assets are described separately in the build instructions and notices.

## Local release packaging

The release APK intentionally contains the experimental accessory identity. The Git repository and source archive exclude all accessory and Android signing keys; tests generate synthetic identities at runtime. Source/CI builds omit runtime identity assets by default. Local release builds explicitly select an external asset directory. Publishing the APK makes its bundled identity extractable; building locally does not preserve that identity's confidentiality.

</details>
