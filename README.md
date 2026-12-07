# DiPlay-Geely · 吉利车机社区适配

本项目基于原始上游 [shihabal3amri/DiPlay](https://github.com/shihabal3amri/DiPlay) 开发，面向 **2025 款吉利星越 L 揽星（银河 OS · 三联屏）**开展社区适配，欢迎车主、开发者和测试者一起共建。“银河 OS”仅描述该目标车辆的系统背景，不表示覆盖银河品牌其他车型。

**当前阶段：适配准备中，尚未完成实车验证。** 已隔离非吉利车辆专属功能；未手动设置语言时默认简体中文，并保留已有语言选择。上游主要支持 BYD；其兼容性结论不能直接套用于星越 L。

Community adaptation based on [shihabal3amri/DiPlay](https://github.com/shihabal3amri/DiPlay) for the Geely Xingyue L 2025 Lanxing trim only. Not yet vehicle-tested; no verified compatibility or installable release is claimed.

## 预期目标与第一优先级

本项目采用**单应用**形态（所有适配直接集成在 `DiPlay-Geely` 主应用内，无需额外安装配套应用）。当前第一优先级聚焦 **2025 款吉利星越 L 揽星（银河 OS · 三联屏）** 的以下能力，各项均处于规划与源码准备中、尚未完成实车验证：

1. **CarPlay 基础连接**：支持有线与无线 CarPlay 连接，兼顾吉利车机应用入口与稳定重连。
2. **三联屏适配**：中控主屏比例、安全区与触控体验准确，不与原厂多屏显示冲突。
3. **音频适配**：媒体播放、导航播报、语音助手与通话四类声音互不干扰，打断后可正常恢复。
4. **方向盘方控适配**：支持切歌、播放/暂停与语音唤醒等常用方向盘按键，不与原车控制冲突。
5. **HUD 抬头显示与仪表导航**：将导航指引安全输出至原车 HUD / 仪表区域，并在结束时恢复原厂显示。
6. **后续体验规划**：探索三指飞屏联动与基础只读车况显示等体验提升。

## 版本与下载

本分支沿用原始上游版本并增加星越 L 适配修订号：当前源码版本为 **`0.2.22-geely.1`**（独立包名 `io.github.xiaoshengwpp.diplay.geely`，默认桌面名称为“DiPlay 星越 L”）。

- 可安装 APK 统一在[本仓库 GitHub Releases](https://github.com/xiaoshengwpp/DiPlay-Geely/releases)发布（当前最新已发布包仍为历史版本 `v0.2.18-geely.1`）；源码构建检查产物不含认证资产，不能直接当成可安装成品
- 发布说明会逐项列出已测 / 未测项目、目标固件与已知限制；目前所有实车连接、音频及交互均仍为未测状态
- 需要从源码构建或查看内部适配资料的开发者，请参见 [构建指南](docs/BUILD.md) 与 [docs/GEELY-ROADMAP.md](docs/GEELY-ROADMAP.md)

### 安装与升级

本分支使用独立包名 `io.github.xiaoshengwpp.diplay.geely`，可与上游版本并存；但同一时间请勿运行多个投屏应用争抢连接或声音。后续同分支升级需保留相同签名与更高版本，覆盖安装即可保留本地设置。所有安装和验证请在车辆安全停放后进行。

## 兼容性记录

| 目标车型 / 范围 | 车机背景 | 连接、音频及交互验证 | 状态 |
| --- | --- | --- | --- |
| 吉利星越 L 2025 款（揽星） | 银河 OS 2.5，三联屏 | 尚未实测 | 适配准备中 / 未验证 |

不得以某一车型或固件的结果推断整个车系可用。仪表、HUD、方向盘按键和三联屏交互均需实车逐项验证。

## 帮忙采集车机信息（共建适配）

如果你手头有 **2025 款星越 L 揽星**（或其他银河 OS 车机）并且有空闲时间，欢迎使用仓库自带的通用采集脚本帮忙收集一份脱敏车机信息，帮助我们更快完成适配。

- 脚本位置：[`scripts/collect_geely_info.sh`](scripts/collect_geely_info.sh)
- **安全说明**：脚本全程**纯只读**，带中文一步步引导，绝不会修改、禁用或卸载车机上的任何应用和系统设置。

### 3 步完成采集

1. **准备电脑与连接线**：一台 macOS、Linux 或安装 Git Bash 的 Windows 电脑，一根支持传输数据的双头连接线，并提前装好 `adb`（macOS 可运行 `brew install android-platform-tools`；Ubuntu/Debian 可运行 `sudo apt install android-tools-adb`）。
2. **安全停车后运行脚本**：将车辆安全停放并挂入 **P 档**，打开车机 ADB 调试并连上电脑，在项目根目录运行：
   ```sh
   bash scripts/collect_geely_info.sh
   ```
   （如果时间紧张，可运行 `bash scripts/collect_geely_info.sh --quick`，约 15 秒只采集基础环境；交互过程中任意可选录制步骤都可以直接输入 `s` 跳过。）
3. **复查隐私并提交**：运行完成后，打开提示路径下的 `shareable_redacted/` 目录，先查看 `SUMMARY.txt` 和里面的文本文件，确认车架号（VIN）、车牌、手机号、个人账号、Wi-Fi 名称与密码等隐私信息已全部遮盖后，再附到 [本仓库 Issues](https://github.com/xiaoshengwpp/DiPlay-Geely/issues/new/choose)。**切勿上传任何原厂安装包或密钥文件。**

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

下方为保留的上游 README。其下载、版本和测试描述属于上游，**不代表本项目的吉利适配状态**。

---

## 上游 README（参考原文）

下文所述发布与网站属于官方上游。本次不修改本 fork 网站；缺失的上游本地译文链接已改为官方版本链接。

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
