# DiPlay-Geely（适配 2025 款吉利星越 L）

DiPlay-Geely 为 **2025 款吉利星越 L** 提供 CarPlay 接收功能。KX11 的 A2 和 A3 三联屏车机共用一个安装包，无需另装助手。

**0.2.22.2 暂未公开发布。** A2 和 A3 的实车兼容性均待确认。[历史版本 0.2.18-geely.1](https://github.com/xiaoshengwpp/DiPlay-Geely/releases/tag/v0.2.18-geely.1) 不包含本轮改进。

## 如何开始

以下步骤供适配版本发布后使用。请先停稳车辆、挂入 P 挡。

1. 在[项目发布页](https://github.com/xiaoshengwpp/DiPlay-Geely/releases)核对版本与适用车机，通过车机允许的安装入口安装 **一个 DiPlay-Geely APK**。连接、设置和车辆适配集中在同一个应用中，不用另装桌面或地图助手，iPhone 也无需安装应用。
2. 打开应用，按四步设置向导操作：**连接方式 → 配对 iPhone（USB 显示接线说明）→ 常用功能 → 完成**。第一步任选一种连接方式：
   - **无线连接（无需 ADB）**：开启车载热点、车机蓝牙和 iPhone 的 Wi-Fi 与蓝牙。在应用中选择车载热点，核对热点信息，按两端提示完成配对并允许 CarPlay。
   - **有线连接**：用数据线接入支持数据传输的 USB 口，确认 USB 授权。如 Android 弹出 VPN 连接请求，请核对应用名称后自行决定是否同意。若车机不允许授权，请改用无线连接。

[安装与排查](docs/INSTALL.md) · [车型与兼容性](docs/COMPATIBILITY.md) · [版本记录](CHANGELOG.md)

## 适配范围（2025 款星越 L）

下表列出本版的适配目标。实际可用功能取决于车机固件、可用屏幕和音频设备，以及 iPhone 提供的导航数据。

| 场景 | 适配目标 |
| --- | --- |
| 三联屏 | 中控显示 CarPlay 主画面，适配全屏、分屏和触控；可用的仪表或副驾屏作为地图目标，不是三屏同步镜像 |
| 抬头显示（HUD） | 显示转向与距离提示，按目标屏幕调整位置和大小 |
| 方向盘按键 | 播放、暂停、切歌、长按语音键唤起 Siri，按车型学习按键 |
| 音频 | 分别选择音乐和导航输出，协调播报、通话及 Siri 的音量与恢复播放 |
| 连接 | 识别车载热点，改善短暂断线后的重连 |

[适配与验证进度](docs/GEELY-ROADMAP.md) · [下版说明](docs/RELEASE-NOTES-NEXT.md)

## 车主反馈

[提交问题](https://github.com/xiaoshengwpp/DiPlay-Geely/issues/new/choose)时请说明车机版本、应用版本、连接方式及复现步骤。反馈公开可见，请遮住车牌、车架号、账号、设备编号、位置和路线，不要上传密码、配对信息或完整日志。

## 免责声明与许可

DiPlay-Geely 是基于 [DiPlay](https://github.com/shihabal3amri/DiPlay) 的非官方第三方开源项目，与吉利汽车、亿咖通（ECARX）及苹果（Apple）无关联，未获上述公司的官方认可或授权。CarPlay 是 Apple Inc. 的商标。

向车机侧载第三方应用可能影响车机稳定性、OTA 升级及整车质保，请在安装前自行评估风险。请在车辆停稳后操作，行车安全第一。应用显示的信息仅供参考，请以车辆仪表和交通信号为准。

软件按「现状」提供，不附带任何担保。

[GPL-3.0 许可](LICENSE) · [上游致谢与第三方声明](docs/THIRD_PARTY_NOTICES.md)
