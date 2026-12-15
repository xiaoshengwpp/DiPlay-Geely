# DiPlay-Geely 下载与安装

目标车型：**2025 款吉利星越 L**（车型代号 KX11，A2 和 A3 两版三联屏车机共用一个安装包）。安装时无需区分版本，详见[车型与兼容性](COMPATIBILITY.md)。

**0.2.22.2 尚未发布**，本轮未在本地构建或实车验证。[0.2.18-geely.1](https://github.com/xiaoshengwpp/DiPlay-Geely/releases/tag/v0.2.18-geely.1) 是历史版本，不是这次适配的安装包。以下为适配版发布后的操作指引。

## 安装一个应用

1. 停稳车辆并挂入 P 挡。在[项目发布页](https://github.com/xiaoshengwpp/DiPlay-Geely/releases)确认版本、适用车机及安装包来源。
2. 通过车机允许的安装入口安装 DiPlay-Geely（`io.github.xiaoshengwpp.diplay.geely`）。无需另装桌面、地图助手或手机端应用。
3. 如无安装入口或提示签名不兼容，请停止安装，核对原应用来源。不要强制安装或为排查问题直接卸载，以免丢失设置和配对记录。

## 四步设置向导

打开 DiPlay-Geely，依次选择 **连接方式 → 配对 iPhone（USB 模式显示接线说明）→ 常用功能 → 完成**。第一步任选以下一种方式：

**无线：手动开启车载热点，无需 ADB。** 打开车机蓝牙和 iPhone 的 Wi-Fi、蓝牙。在应用连接设置中选择车载热点；如未自动识别，请核对并填写热点名称和密码。按提示完成蓝牙配对，在 iPhone 上允许 CarPlay。连接不稳时先检查热点是否仍开启。

**有线：使用支持数据传输的 USB 口和线缆。** 连接 iPhone 后按系统提示确认 USB 访问和 CarPlay。首次出现 Android VPN 连接请求时，请确认请求来自 DiPlay-Geely，了解提示后再决定是否同意。如系统未提供授权入口或拒绝连接，请改用无线方式。

连接后先在停车状态下检查中控触控、播放和导航声音。副屏未列出时请保留中控显示，不要假设所有屏幕都可用。

## 免责声明

DiPlay-Geely 是基于 [DiPlay](https://github.com/shihabal3amri/DiPlay) 的非官方第三方开源项目，与吉利汽车、亿咖通（ECARX）及苹果（Apple）无关联，未获上述公司的官方认可或授权。CarPlay 是 Apple Inc. 的商标。

向车机侧载第三方应用可能影响车机稳定性、OTA 升级及整车质保，请在安装前自行评估风险。请在车辆停稳后操作，行车安全第一。应用显示的信息仅供参考，请以车辆仪表和交通信号为准。

软件按「现状」提供，不附带任何担保。

[常见问题](COMPATIBILITY.md) · [反馈问题](../README.md#车主反馈)
