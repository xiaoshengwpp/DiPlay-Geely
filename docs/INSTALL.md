# 安装与连接 iPhone

## 下载与校验

**[下载 DiPlay-0.2.22.2.apk](https://github.com/xiaoshengwpp/DiPlay-Geely/releases/download/v0.2.22.2/DiPlay-0.2.22.2.apk)**（Android 7.1 及以上）

也可以在 [GitHub 正式版发布页](https://github.com/xiaoshengwpp/DiPlay-Geely/releases/tag/v0.2.22.2) 的 **Assets** 中选择同名 APK。标有 **Source code** 的压缩包是源码，不能直接安装。

本版安装包供模拟器测试使用。2025 款吉利星越 L（KX11）的 A2 和 A3 三联屏车机均[待实车验证](GEELY-ROADMAP.md)。

下载后可用文件校验工具计算 APK 的 SHA-256。若结果与下方数值不同，请勿安装。

```text
e246e4d291a38e79f994f8cf731d2b62200387e7de27247629b9cf7bf37fd54d
```

## 安装

1. 将车辆停稳并挂入 P 挡。
2. 通过车机允许的安装入口安装 DiPlay-Geely。两款车机共用同一个安装包，仪表和副驾屏无需单独安装应用。
3. 打开 DiPlay-Geely，按设置向导选择连接方式、连接 iPhone，再设置常用功能。

如果车机没有安装入口或提示签名冲突，请停止安装并核对安装包来源。不要强制安装或直接清除应用数据。

## 无线连接

1. 在车机上打开蓝牙和车载热点，在 iPhone 上打开 Wi-Fi 和蓝牙。
2. 在 DiPlay-Geely 中选择车载热点。若未自动识别，请核对热点名称和密码。
3. 选择你的 iPhone，在两端确认蓝牙配对，并在 iPhone 上允许使用 CarPlay。

如果连接中断，请先确认车载热点仍处于开启状态。

## 有线连接

1. 用支持数据传输的线缆将 iPhone 接入车机的 USB 数据口。
2. 按提示允许 USB 访问和 CarPlay 连接。若车机请求 VPN 权限，请核对应用名称并阅读系统提示后再决定是否允许。

若车机没有提供授权入口，可改用无线连接。

## 首次连接后

保持停车状态，检查中控触控、音乐播放和导航播报。若车机提供可选副屏，可以在应用里选择地图显示位置。没有可选副屏时，请继续使用中控导航。

## 免责声明

DiPlay-Geely 是基于 [DiPlay](https://github.com/shihabal3amri/DiPlay) 的非官方第三方开源项目，与吉利汽车、亿咖通（ECARX）及苹果（Apple）无关联，未获上述公司的官方认可或授权。CarPlay 是 Apple Inc. 的商标。

向车机侧载第三方应用可能影响车机稳定性、OTA 升级及整车质保，请在安装前自行评估风险。请在车辆停稳后操作，行车安全第一。应用显示的信息仅供参考，请以车辆仪表和交通信号为准。

软件按「现状」提供，不附带任何担保。

[常见问题](COMPATIBILITY.md) · [反馈问题](../README.md#车主反馈)
