# 2025 款星越 L 揽星适配进度

**2026-12-12 · KX11-A3**　本轮已采集一台实车的工程版本和浏览器窗口数据，完成首轮代码适配与自动化测试。**车机尚未安装 DiPlay。** 下一步需要确认车机支持的安装方式和原生 Android 环境，之后才能验证 CarPlay 配对。

[实车记录](#kx11-a3-实车记录) · [本轮代码与测试](#本轮代码与测试) · [实车验收清单](#实车验收清单) · [同车型开源项目对照](#同车型开源项目对照) · [构建与采集](#构建与采集)

## KX11-A3 实车记录

[吉利配置表](https://www.geely.com/-/media/project/web-portal/parallel-car/xingyuel-01/geely-xingyue-l-dongfangyao-specification-table.pdf#page=1)中，东方曜揽星版（LX）列有骁龙 8155、12.3 英寸液晶仪表、中控触屏和副驾触屏，另配 AR-HUD。以下实车观察限于本次检查的车机。物理屏数量不能用于推断普通 Android 应用能访问的显示器数量。

| 来源 | 实际观察 | 仍需确认 |
| --- | --- | --- |
| 工程模式版本页 | 项目 `DHU6A5G`，SOC Android 构建 `rb-geely-idc20_oneos_kx11-a3-sop_bosch_dev_2026.12.3`，QNX SOC 版本 `KX11_W_20260318_1` | Android API 级别、支持的 ABI、`Build.MODEL`、`Build.PRODUCT` 和厂商服务。工程版本号不能替代这些字段。 |
| 副驾屏外设页 | `DISP_COPILOT`，硬件标识 `desay` | Android 是否公开该屏、实际显示 ID 和可用权限。外设厂商不代表 Android 的 `Build.MANUFACTURER`。 |
| 中控浏览器 | 标识含 `kx11_a2a3_2.5_sop`，报告桌面平台。屏幕 1920 × 720，页面可用窗口 1440 × 399（CSS 像素），像素比 1，最多 5 个触点 | 标识同时含 A2 和 A3。原生应用需另测实际窗口、安全区、密度和多点触控。 |
| 浏览器下载 | 同一手机热点下网页可达。点击 APK 后收到下载请求，随后传输中断，车机提示“不支持的功能” | 未进入系统安装器。安装策略、签名和应用兼容性均未验证。工程页可见 U 盘日志导出入口，未验证导出，也未发现由此安装 APK 的证据。 |
| 调试连接 | 工程页 ADB 开关已开。USB 直连未识别出可用的调试设备，同一热点下也未建立无线 ADB 会话 | [Android ADB](https://developer.android.com/tools/adb) 支持 USB 和无线连接。该固件开放的方式和接口未知，现有结果不足以归因于驱动或线材。 |

## 本轮代码与测试

源码版本为 [`0.2.22-geely.1` / `41001`](../gradle/geely-version.properties)，沿用 [上游 v0.2.22 集成](GEELY-UPSTREAM-0.2.22.md) 的单应用方案。发布包名为 `io.github.xiaoshengwpp.diplay.geely`，调试包追加 `.hudtest`。最低 API 25，目标 API 37，支持 `arm64-v8a`、`armeabi-v7a`、`x86_64`。默认简体中文，保留已有语言选择。

### 多屏与诊断

[提交 `b8d1d9f3`](https://github.com/xiaoshengwpp/DiPlay-Geely/commit/b8d1d9f320274b38cc1581b0fa82080ae020e287) 解决了多屏切换时可能沿用错误窗口尺寸的问题，并增加以下诊断。

- [窗口策略](../common/src/main/java/com/shilapi/xcertplay/GeelyDisplayPolicy.kt)和[画面区域计算](../common/src/main/java/com/shilapi/xcertplay/CarPlayViewAreas.kt)只为默认屏保存历史最大窗口与分屏比例。副屏只使用本次停留期间的窗口记录，切换屏幕后重新计算，避免副屏覆盖中控设置。
- [触控回归用例](../shared/src/test/java/com/shilapi/xcertplay/media/GeelyWindowTouchRegressionTest.kt)将 1920 × 720 测试画面等比放入 1440 × 399 窗口，得到 1064 × 399 的画面，左右各留 188 像素。测试检查横坐标 188、720、1252 分别映射到画面左端、中心、右端，并检查恢复全屏。应用运行时取实际窗口。
- [副屏导航提示](../common/src/main/java/com/shilapi/xcertplay/GeelyDisplayCapabilities.kt)按显示 ID 排除默认屏和 CarPlay 当前所在屏，即使两块屏幕尺寸相同也能区分。若 CarPlay 移到已选的导航提示屏，停止提示并撤销选择。移回原屏后仍需手选。
- [诊断报告](../common/src/main/java/com/shilapi/xcertplay/GeelyCapabilityDiagnostics.kt)比对 `Build.DISPLAY` 和 `Build.VERSION.INCREMENTAL` 中的完整构建号，列出支持的 ABI、方控服务元数据可访问性和计划使用的 Siri 麦克风源。未匹配时仍需核对原生字段。读取元数据不会尝试绑定，也不能证明已收到按键。

### 方控、仪表与车况

| 功能 | 主分支行为 | 对 KX11-A3 的限制 |
| --- | --- | --- |
| 方控与麦克风 | [自动识别](../shared/src/main/java/com/shilapi/xcertplay/network/GeelyCapability.kt)需要 `geely_fx11`、`CS11_A4`、`DesaySV` 和 API 30 同时匹配。方控还要能访问目标服务。蓝牙音频下只向该服务订阅语音键，媒体键由 AVRCP 处理 | 工程版本命中只用于诊断，不能开启自动绑定。未知硬件的方控实验选项默认关闭。麦克风实际选源和收音效果需另验。 |
| 副屏、仪表、HUD | 手选公开副屏可尝试临时导航提示。独立仪表地图流[默认关闭](../shared/src/main/java/com/shilapi/xcertplay/display/GeelyClusterCapability.kt)，要求 `msmnile_gvmq`、`geely_fx11`、`CS11_A4` 和唯一符合条件的亮屏 1920 × 720 公开副屏 | 未确认仪表、HUD 或副驾屏对应用开放。未新增原厂显示模式写入，未启用三指飞屏。不能从中控分辨率推断满足仪表条件。 |
| 只读车况 | [提交 `1af78939`](https://github.com/xiaoshengwpp/DiPlay-Geely/commit/1af78939cc8f3e5b4d3d35e8f9a07b9eca42a662) 已合入[上游 #1221](https://github.com/shihabal3amri/DiPlay/pull/1221)。[ECARX 读取逻辑](../common/src/main/java/com/shilapi/xcertplay/EcarxWheelSpeed.kt)在服务尚未就绪或连接失效后重新获取传感器管理器，启动时若获取失败，至少间隔 5 秒再尝试 | 在位置共享有效、用户授权及接口可用时给已连接的 iPhone 提供样本。单独判定车速和挡位，缺少车速时不把无效值当作停车。未写入车辆控制。 |

### 2026-12-12 验证结果

云端以 `1af78939` 为基线应用本轮差异，编译前后逐个比对了 14 个 Kotlin 文件，均与 `b8d1d9f3` 一致。执行范围见 [Android 检查工作流](../.github/workflows/android.yml)。

| 检查 | 实际结果 |
| --- | --- |
| 公开源码树、Python | 公开树检查通过。155 项测试通过，其中 scripts 121、common 10、shared 24 |
| Gradle 单元测试 | 3,747 项通过，0 失败、0 跳过。其中 shared 1,807、common 1,929、home 11 |
| Android Lint | 0 错误、30 个警告。其中 mobile 18、home 10、maphost 2 |
| 源码构建 | mobile、home、maphost 三个 debug APK 均组装成功并通过完整性检查。未签名，不含运行时认证资产 |

[历史预发布包 `v0.2.18-geely.1`](https://github.com/xiaoshengwpp/DiPlay-Geely/releases/tag/v0.2.18-geely.1) 早于本次改动，不能用它验收新功能。`0.2.22-geely.1` 暂无对应的签名发行包。[手动发布工作流](../.github/workflows/owner-release.yml)仍固定在历史版本 `0.2.19-geely.1`（`75d45016`），本次没有更改发布配置。

## 实车验收清单

所有上车操作均在车辆安全停稳并挂 P 挡后进行。当前第一步是确认厂商支持的安装方式和原生环境。若车机允许直接安装签名应用，可以先看应用内诊断。已授权的 USB 或无线 ADB 也能用于只读采集，无需同时具备这两种连接。

| 顺序 | 检查内容 | 如何判断通过 | 本车进度 |
| --- | --- | --- | --- |
| 1 | 安装与应用入口 | 核对机型、API、ABI、签名和已有包。通过受支持入口安装后，分别检查包已安装、桌面可见、可正常启动。发现同包名应用先停下，不覆盖，不自动授权 | 浏览器下载中断，安装未测 |
| 2 | 原生显示与触控 | 记录 `hostDisplayId`、`hostWindow`、`insets`、`safeArea` 和密度。全屏、分屏、恢复后分别点击四角和中心，确认无遮挡、无错位 | 仅有浏览器样本 |
| 3 | 有线与无线 CarPlay | 有线检查 iPhone 枚举、权限提示、首次出图与重插。无线分别记录网络可达、热点就绪、配对、出图和断开重连 | 仅验证浏览器局域网可达 |
| 4 | 音频、Siri、通话 | 播放音乐时依次测试导航播报、Siri、通话和原车音源打断。确认双向语音清晰、打断后媒体能恢复 | 未测 |
| 5 | 方向盘按键 | 区分服务可见、实际绑定和按键回调。分别测试蓝牙音频开关、上一曲、下一曲、播放暂停与长按语音。每次动作只响应一次，通话时不抢键，断开后恢复原车行为 | 未测 |
| 6 | 副驾屏、仪表、HUD | 逐屏记录 Android 暴露的状态和实际用途。只在确认可用的目标上测试提示。系统允许换屏时检查尺寸隔离、提示撤回、断开及退出后的原厂显示 | 仅有副驾屏外设记录 |
| 7 | ECARX 只读车况 | 记录两类传感器各自的支持状态、有效样本、单位和服务恢复情况。无权限、无样本、有效零值分开记录。静止样本无法验证行驶中的精度 | 未测 |

若能进入应用，从 **设置 → 诊断 → 保存诊断报告** 导出结果，复查脱敏后按模块记录车型、固件、应用版本、连接方式、预期和实测现象。一次成功只覆盖当次固件和测试路径。

### 后续范围

- 先验证中控连接、画面、声音和按键。副驾屏和三指飞屏需先确认原厂允许的应用迁移方式。独立仪表地图和 HUD 提示分别验收，不能因副屏可见而默认接管原厂导航。
- 继续采用单应用。保留吉利适配中的语言选择、通话和手选副屏逻辑。比亚迪专属写入、驻车本地视频、自动 ADB 授权、车机热点凭据读写和上游 APK 自动更新保持禁用。
- 其他年款和车型按各自固件单独登记。新增设置遵循[项目约定](../AGENTS.md)，包括多语言、设置分类和界面回归检查。

## 同车型开源项目对照

2026-12-12 核对的公开资料中，未发现可确认与本车完整构建号相同的实测记录。以下按车型和证据来源区分，链接固定到本次查看的源码版本。

| 项目与范围 | 可核对的线索 | 对本车的影响 |
| --- | --- | --- |
| [tianwenbro 的 2025 款揽星记录](https://github.com/tianwenbro/DiPlay-GeeLy/blob/f955b91323f7bb96f5d33c3d0f579ad499feb13c/docs/GEELY-INSTALL.zh-CN.md#L3-L15) | 作者记录的是 `QTI KX11_A2`、Android 11，搭配独立车桥。[实测说明](https://github.com/tianwenbro/DiPlay-GeeLy/blob/f955b91323f7bb96f5d33c3d0f579ad499feb13c/docs/GEELY-INSTALL.zh-CN.md#L33-L48)报告媒体键可用，能读车速但读不到挡位 | 同年款和配置也要核对固件。本仓维持单应用，车速与挡位分开验收，不能据此认定当前车机是 Android 11 |
| [ilia3546 的海外 Monjaro A3](https://github.com/ilia3546/DiPlay/blob/9747958dab334c5d5e620492769dba4cf746fee3/README.md#L11-L22) | 报告为 `geely_fx11`、`KX11_A3_L1`、E172 固件，仪表与 HUD 由 QNX 绘制。[连接与车况记录](https://github.com/ilia3546/DiPlay/blob/9747958dab334c5d5e620492769dba4cf746fee3/README.md#L39-L44)提及 1920 × 720 中控、无线 CarPlay、车速和挡位 | [机型判断](https://github.com/ilia3546/DiPlay/blob/9747958dab334c5d5e620492769dba4cf746fee3/shared/src/main/java/com/shilapi/xcertplay/network/GeelyHeadUnit.kt#L36-L46)读取 Android 产品名和型号。本车的工程字符串及浏览器标识不能替代这些字段，不沿用其 HUD 尺寸或屏幕编号 |
| GeelyDiagnostics 的 [KX11_25](https://github.com/lisindima/GeelyDiagnostics/blob/b39874dd8829a4adcd75d24f3ed4f89a146f64fb/app/src/main/assets/vehicle/profiles/KX11_25.json) 和 [KX11_A2](https://github.com/lisindima/GeelyDiagnostics/blob/b39874dd8829a4adcd75d24f3ed4f89a146f64fb/app/src/main/assets/vehicle/profiles/KX11_A2.json) | 两份配置各有 69 个不同的属性编号，按编号排序后条目一致。[安全区计算](https://github.com/lisindima/GeelyDiagnostics/blob/b39874dd8829a4adcd75d24f3ed4f89a146f64fb/app/src/main/java/com/geelydiagnostics/app/ui/display/DisplaySafeAreaPolicy.kt#L10-L47)在自动模式下优先使用系统常驻边距，缺失时才采用厂商配置 | 配置文件名无法确定实车版本或接口可读性。原生窗口验收要区分系统栏与键盘等临时遮挡，避免重复扣除底部空间 |

### 方控与车速的交叉核对

- [揽星按键定义](https://github.com/tianwenbro/DiPlay-GeeLy/blob/f955b91323f7bb96f5d33c3d0f579ad499feb13c/common/src/main/java/com/shilapi/xcertplay/GeelyWheelKeyCodes.kt#L10-L17)、[海外 A3 按键定义](https://github.com/ilia3546/DiPlay/blob/9747958dab334c5d5e620492769dba4cf746fee3/common/src/main/java/com/shilapi/xcertplay/GeelyWheelKeyCodes.kt#L10-L17)与[本仓映射](../common/src/main/java/com/shilapi/xcertplay/GeelyWheelKeyCodes.kt)一致。播放/暂停为 `200085`，下一曲为 `200087`，上一曲为 `200088`，语音为 `200231`。三份代码使用相同常量，实际键值和事件来源仍需本车回调证实。
- [揽星车速配置](https://github.com/tianwenbro/DiPlay-GeeLy/blob/f955b91323f7bb96f5d33c3d0f579ad499feb13c/vehicle-bridge/src/main/res/raw/xingyue_l_kx11_properties.json#L4-L18)与[本仓 ECARX 读取](../common/src/main/java/com/shilapi/xcertplay/EcarxWheelSpeed.kt)均使用 `1048832`。对方显示时将 m/s 乘以 3.6 转成 km/h。本仓传递给定位逻辑的样本保持 m/s，不能重复换算。GeelyDiagnostics 的属性表与这里的传感器编号属于不同接口。

### 其他固件的故障线索

[本仓 KX11_A2 热点反馈](https://github.com/xiaoshengwpp/DiPlay-Geely/issues/23)提示网络可达与热点状态检测要分开记录。[上游旧款 KX11 音频反馈](https://github.com/shihabal3amri/DiPlay/issues/1343)提示要检查音频焦点变化和蓝牙暂停事件。[早期星越 L 桌面反馈](https://github.com/shihabal3amri/DiPlay/issues/564)提示安装成功后还需验证启动入口。这些个案仅用于安排测试。

## 构建与采集

### 无车时的检查

按[构建指南](BUILD.md)准备工具链。公开源码树与 Python 测试可以独立运行。macOS 上可使用解析符号链接后的临时目录。

```sh
python3 scripts/check_public_tree.py
TMPDIR="$(python3 -c 'import os,tempfile; print(os.path.realpath(tempfile.gettempdir()))')" python3 -m unittest discover -s scripts -p "test_*.py"
python3 common/src/test/python/test_geely_0216_ui_boundary.py
python3 -m unittest discover -s shared/src/test/python -p "test_*.py"
```

完整 Gradle 检查见 [AGENTS.md](../AGENTS.md#checks)。源码构建只用于核对代码。原生窗口可以在测试设备或模拟器中复现 1920 × 720 横屏与窄窗口切换，不能验证车机蓝牙、硬件解码、厂商服务或真正的 CarPlay 配对。

### 已授权的只读采集

车辆安全停稳并挂 P 挡后，先通过车厂支持的方式连接。确认 `adb devices -l` 中目标车机已授权且状态为 `device`，再运行仓库的[只读采集脚本](../scripts/collect_geely_info.sh)。同时连有其他安卓设备时，使用 `--serial` 指定车机。只有工程模式的 ADB 开关无法确认 USB 数据角色或无线调试是否可用。

```sh
# 完整交互引导模式（含三指飞屏、HUD/仪表、方控录制与可选本地分析包拉取）
bash scripts/collect_geely_info.sh

# 只采集基础静态环境（跳过交互与录制）
bash scripts/collect_geely_info.sh --quick
```

复查 `shareable_redacted/` 内的 `SUMMARY.txt`、`PRIVACY_CHECKLIST.txt` 和实际文本后，再决定是否公开。请勿上传 `local_only_do_not_upload/`、原厂 APK/JAR、未脱敏日志、车架号、设备序列号、账号、网络信息或位置。采集不需要卸载应用、修改车辆配置或重置车机。

## 延伸阅读

- [主说明与问题反馈](../README.md) · [版本记录](../CHANGELOG.md) · [构建说明](BUILD.md) · [手动发布说明](OWNER-CLOUD-RELEASE.md)
- [0.2.22 上游集成快照](GEELY-UPSTREAM-0.2.22.md) · [早期能力设计](GEELY-CAPABILITY-ADAPTERS.md) · [测试适配审查](GEELY-TEST-ADAPTATION.md) · [音频改动记录](GEELY-AUDIO-PARTIAL-PORT.md)
- 下方归档项目涉及不同车型和应用架构。后续引用源码时先核对许可证和接口权限，保留版权与来源，更新[第三方声明](THIRD_PARTY_NOTICES.md)。

<details>
<summary>展开 2026-12-07 的社区项目索引。星标和更新日期为当日快照。</summary>

### 核心活跃参考（2026-11 ~ 12 更新）

| 仓库 | Stars / 更新日期 | License | 关键参考价值与单应用边界 |
| --- | --- | --- | --- |
| [`tianwenbro/DiPlay-GeeLy`](https://github.com/tianwenbro/DiPlay-GeeLy) | 15 / 2026-11-14 | GPL-3.0 | **同款 25 揽星参考（v0.2.22.5）**：可参考 `GeelySteeringKeys.kt`（扩展键码 `210005/210006`、`200024/200025`）及 `GeelyHudProjection.kt` 布局思路；**不采用**其独立车桥 APK（`BridgeVehicleSpeedSource.kt`），本仓保持单应用。 |
| [`jiopia/DiPlay-ECARX`](https://github.com/jiopia/DiPlay-ECARX) | 27 / 2026-11-09 | GPL-3.0 | 领克 05（DCY11 / 820A），基于 DiPlay 0.2.22，重点参考其零编译期依赖的反射式 `EcarxDimApi.kt`、`EcarxHudBridge.kt`、`EcarxMediaBridge.kt` 单应用仪表整合模式。 |
| [`jianyun8023/diplay-ecarx`](https://github.com/jianyun8023/diplay-ecarx) | 19 / 2026-12-05 | GPL-3.0 | 领克 05/01（DCY11 / 820A）高频维护分支，参考 `EcarxFactoryNavigationRestore.kt`、音频与 `MediaCenter` 绑定保护。 |
| [`lqjlu/GalaxyPlay`](https://github.com/lqjlu/GalaxyPlay) | 2 / 2026-12-04 | GPL-3.0 | 吉利银河 L6 / L7 8155 竖屏（基于 DiPlay v0.2.15），参考低权限设计、解码器探测与不触碰 QNX 边界。 |
| [`shihabal3amri/DiPlay`](https://github.com/shihabal3amri/DiPlay) | 14,522 / 2026-12-04 | GPL-3.0 | 原始上游。`v0.2.22` 已内置 `EcarxWheelSpeed.kt`（反射读取 `ISensor`）、`GeelyClusterDisplay.kt` 与 `GeelyClusterProjection.kt`；后续提交包含 PR `#1221`（`ecarx-sensor-retry`）。 |
| [`serein-morii/DiPlay-CN`](https://github.com/serein-morii/DiPlay-CN) | 916 / 2026-11-15 | GPL-3.0 | 中文加强版；本仓此前云端资产流程曾参考其打包结构。 |
| [`shilapi/xcertplay`](https://github.com/shilapi/xcertplay) | 1,638 / 2026-11-21 | GPL-3.0 | CarPlay 底层协议接收端源头。 |
| [`Schum-io/Geely_Monjaro_Widgets`](https://github.com/Schum-io/Geely_Monjaro_Widgets) | 13 / 2026-12-03 | MIT | Monjaro Restyling（OS 2.0+）原生 ECARX API 桌面组件参考。 |

### 次级参考（2026-10 更新）

| 仓库 | Stars / 更新日期 | License | 关键参考价值与边界 |
| --- | --- | --- | --- |
| [`monkey-wenjun/amap-dim-bridge`](https://github.com/monkey-wenjun/amap-dim-bridge) | 12 / 2026-10-16 | Apache-2.0 | 高德标准广播 `AUTONAVI_STANDARD_BROADCAST_SEND`（`KEY_TYPE=10001`）转 `DimInteraction` 极简参考（原目标较旧，仅核对接口模式）。 |
| [`macheteHot/lynk-assistant`](https://github.com/macheteHot/lynk-assistant) | 8 / 2026-10-15 | MIT | 吉利/领克 OneOS 普通权限进工程模式与写入桌面“我的应用”参考（本车适用性未验证）。 |
| [`lllhys/GeePlay`](https://github.com/lllhys/GeePlay) | 2 / 2026-10-14 | GPL-3.0 | 吉利/亿咖通 G636 Android 11，DIM 导航、EVCC 遥测与方控参考。 |
| [`RhsR1024/CarBridge`](https://github.com/RhsR1024/CarBridge) | 2 / 2026-10-12 | GPL-3.0 | 吉利 ECARX，方控与 Direct/MediaBridge 音频分离模式参考。 |
| [`carlito12345/DiPlay`](https://github.com/carlito12345/DiPlay) | 114 / 2026-10-09 | GPL-3.0 | 社区吉利参考 fork（v0.2.16），本仓已有副屏提示曾参考其公开研究。 |

</details>
