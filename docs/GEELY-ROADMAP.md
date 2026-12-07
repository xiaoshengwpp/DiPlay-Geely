# DiPlay-Geely 适配治理与路线图（2025 款星越 L 揽星）

> 本文档面向 **2025 款吉利星越 L 揽星（KX11 · 银河 OS 2.5 · 三联屏）** 整理仓库现状、第一优先级预期目标、无车/实车适配实施路径与开源参考边界。**当前状态：源码适配准备中，尚未完成星越 L 实车验证；严禁将源码构建或同步进度表述为“已兼容”。**

---

## 1. 定位与当前基线（2026-12-07 快照）

| 维度 | 当前事实 | 说明与边界 |
| --- | --- | --- |
| 第一优先级目标车型 | **2025 款吉利星越 L 揽星（KX11）**，高通骁龙 8155 / 银河 OS 2.5 / 三联屏 | “银河 OS”仅描述该车机系统背景，不代表兼容银河品牌或其他吉利/领克车型 |
| `main` 源码基线 | `0.2.22-geely.1`（`versionCode 41001`），集成提交 `c2e6f1df`（2026-12-07） | 整合官方 `v0.2.22`（`27c342ab`；云端实测通过 155 项 Python 契约 + 3,737 项 Gradle 单测 + 3 项 Lint 0 错误 + 3 个 Debug APK），见 [`GEELY-UPSTREAM-0.2.22.md`](GEELY-UPSTREAM-0.2.22.md) 与 [`gradle/geely-version.properties`](../gradle/geely-version.properties) |
| 应用包名与构建规格 | 发布包名 `io.github.xiaoshengwpp.diplay.geely`；debug 包名 `.hudtest` | `minSdk 25`、`targetSdk 37`；ABI 为 `arm64-v8a`、`armeabi-v7a`、`x86_64` |
| 默认语言策略 | 未保存应用语言时默认**简体中文（`zh`）** | 保留已显式保存的 `SYSTEM`/其他语言与 Android 13+ 系统应用语言设置（见 [`AppLocale.kt`](../common/src/main/java/com/shilapi/xcertplay/AppLocale.kt)） |
| 已发布 GitHub Release | `v0.2.18-geely.1`（2026-10-12，`DiPlay-0.2.18-geely.1.apk`） | 早于 `0.2.22-geely.1` 源码基线，同样未在 2025 款星越 L 上实车认证 |
| 云端手动发布锁 | `.github/workflows/owner-release.yml` 与 `scripts/owner_release.py` 仍锁定 `75d45016`（`0.2.19-geely.1` / `38001`） | 身份输入独立锁定官方 `v0.2.18` APK；更新源码不会自动推进云端发布锁 |
| 历史审查分支 | `origin/review/upstream-022-20261028-geely`（`1d9600ec`） | **已被 `c2e6f1df` 取代**，可随后续分支清理一并移除 |
| 上游进度差 | `shihabal3amri/DiPlay` 最新 tag 为 `v0.2.22`（2026-10-28），`main` 更新至 2026-12-04 | 相对 `v0.2.22` 领先 385 次提交；Geely/ECARX 侧仅 `EcarxWheelSpeed.kt` 新增 PR `#1221`（`c4842f90`，已移植到分支 `feat/ecarx-sensor-retry` 待云端 Gradle 校验），`GeelyWheelKeys.kt` 与 `GeelyClusterProjection.kt` 无新增提交 |
| 实车验证状态 | **未完成实车验证** | 任何未在实车上复测的能力均只能标注“源码已保留/待实车验证” |
| 应用与构建约束 | **单应用形态**；本机不装 JDK/SDK，CI 仅手动触发 | 所有能力均合入主 APK，不拆第二应用；`.github/workflows/android.yml` 与 `pages.yml` 已改为仅 `workflow_dispatch` 手动触发，重型 Gradle 构建与单测交由 **Codex Cloud**（Debian 13 x64 / 9 vCPU / ~9.7 GiB RAM / 20 GB 盘剩 17 GB）执行 |

---

## 2. 预期目标与优先级矩阵（P0–P3）

### P0（第一优先级：2025 款星越 L 银河 OS 核心闭环）

| 适配模块 | 当前源码状态 | 预期目标 | 验收标准 | 所需实车证据 |
| --- | --- | --- | --- | --- |
| **CarPlay 基础连接** | 已合入 `0.2.22` USB 重连、语音上行、网络选择与连接错误提示改进；手动热点/Same LAN 可用；自动车机热点读写适配器保持禁用 | 有线 USB 即插即用；无线优先车机 5 GHz 热点，备选 Wi-Fi Direct / Existing Wi-Fi（Same LAN） | 连续插拔/重启恢复无假死；明晰星越 L 桌面白名单入口与一次性权限配置 | 实车 USB Host 识别、首次 `adb shell appops set io.github.xiaoshengwpp.diplay.geely ACTIVATE_VPN allow`（debug 为 `.hudtest`）效果、ADB 与 USB 数据互斥核验、桌面隐藏应用图标情况 |
| **三联屏显示与触控** | `GeelyDisplayCapabilities` / `GeelyWindowDiagnostics` 仅只读采集各屏信息与当前前台窗口安全区，严禁把三屏拼成超宽画布 | 中控屏全屏/分屏比例准确、系统栏与挖孔避让正确、触控坐标不偏移、DPI/图标缩放正常；高通 8155 H.264 硬解稳定 | 1920×720 或实际车机窗口下无裁剪黑边/花屏/首帧卡死，区分中控、仪表、副驾、AR-HUD 四个角色 | `dumpsys display`、`dumpsys window displays`、`dumpsys media.codec`（确认如 `c2.qti.avc.decoder` 等解码器）及实机触控与帧率观察 |
| **音频与语音** | 保留吉利 `MEDIA/MUSIC` 路由；导航 PCM 独立衰减；Siri 麦源可选（自动 / `VOICE_RECOGNITION` / `VOICE_COMMUNICATION`）；通话扬声器显式开关默认关闭 | 媒体、导航播报、Siri、通话四通道音量与焦点互不打架；通话与打断后音乐可恢复；无杂音/漏音/无声 | 导航压低媒体不抢死、Siri 收音清晰、通话语音可听可说、切换原车音源后恢复正常 | 原车高德/音乐运行时 `dumpsys audio` 与 `AudioAttributes` 快照、Siri 麦源实测错误/帧统计、通话声学与回声消除实车验收 |
| **方向盘方控** | `GeelyWheelKeys` 仅对 `geely_fx11`/`CS11_A4`/DesaySV/Android 11 自动绑定 `com.geely.inputservice.InputService`（200085/200087/200088/200231），未知硬件须手动开启实验开关 | 在星越 L 2025 上稳定响应切歌、播放/暂停与长按语音唤醒 Siri，不与蓝牙 AVRCP 双触发，停用后无残留回调 | 单次按键仅触发一次，通话期间不抢占电话按键，退出 CarPlay 后恢复原车行为 | `InputService` 是否存在/导出/允许绑定；`getevent -lt` 与 `logcat` 键码实录（含静音/电话键、短按原车语音与长按 Siri 竞争） |
| **HUD 抬头显示与仪表导航** | 同时保留「公开副屏临时手动 `Presentation`（优先，仅箭头/距离/路名）」与「默认关闭的实验性 `GeelyClusterDisplay`/`GeelyClusterProjection` 门控与退出/重启交还（目前仅匹配 `msmnile_gvmq`/`geely_fx11`/`CS11_A4` 且要求唯一 `1920×720` 公开副屏）」 | 确定星越 L 2025 真实可行且可安全退场的 HUD / 仪表导航路线，并在断开或结束导航时无残留交还给原车 | 转向箭头、距离、路名实时更新不闪烁；退出 CarPlay 后仪表/HUD 恢复原厂显示，不破坏原厂地图 | 实车验证三条候选路径的权限、签名与协议：`① 公开副屏 Presentation`、`② 高德标准广播 AUTONAVI_STANDARD_BROADCAST_SEND (KEY_TYPE=10001)`、`③ ECARX DimInteraction / DimNaviService binder 事务 9/10` |

> **HUD / 仪表协议约束：** 上游 `v0.2.22` 引入的 `DimNaviService`（事务 9/10 `notifyDimProjectScreenSwitch`）会修改与原厂地图共用的系统级开关，目前硬件门控也仅覆盖 `msmnile_gvmq`/`geely_fx11`/`CS11_A4`。在未取得 2025 款星越 L 实车协议、权限和异常退场恢复证据前，不得默认写入原厂全局状态。

### P1（体验增强：三联屏与车况联动）

- **三指飞屏**：根据实车录包结果在两条路线中择一实现——① 遵循原厂 SystemUI/手势白名单将宿主 Activity 迁移到目标 `displayId`；② 利用 CarPlay 仪表双流（Cluster Stream）渲染副屏地图，不强行破坏原厂多屏管理。
- **副驾屏评估**：仅在银河 OS 对普通应用公开副驾屏 `Display` 且具备清晰安全边界时评估适配，不干扰主驾交互。
- **只读车况联动**：`EcarxWheelSpeed`（反射只读 `ISensor` 轮速/挡位，单应用免车桥）已随 `v0.2.22` 合入，待补入上游 PR `#1221`（`ecarx-sensor-retry`）并进行实车验证；严格保持只读，不做车辆控制写入。

### P2（仓库与工程治理）

- **文档与口径统一**：已完成将 `README.md`、`README.zh-CN.md`、`docs/BUILD.md` 与 `docs/GEELY-ROADMAP.md` 对齐至 `0.2.22-geely.1` / 默认简体中文 / 极简对外 `README`，保留历史评审记录不篡改。
- **分支与 Issue/PR 清理**：已清理 18 个已合入 `main` 的远端历史分支并自动关闭过期 PR `#2`；仅保留 `origin/review/upstream-022-20261028-geely` 待确认移除（公开 Issue `#4`、`#5` 保持不回复）。
- **无耗额构建协作**：保持本机零大文件安装与 GitHub Actions 仅手动触发，日常 Gradle 聚合单测与编译统一通过工作分支交给 Codex Cloud 执行（使用 `--no-daemon -Dorg.gradle.jvmargs="-Xmx4g"` 适配 9.7 GiB 内存，总工具链+缓存占用约 6–8 GB，不安装模拟器）。
- **上游同步决策**：`v0.2.22` 已完成集成并门控；后续优先精选上游 PR `#1221`（`ecarx-sensor-retry`），再视实车采集证据评估其他上游或社区改动。
- **发布流水线升级时机**：待上述源码与实车基线稳定并经独立评审后，再升级 `scripts/owner_release.py` 与 `.github/workflows/owner-release.yml` 中的提交锁。

### P3（远期与明确边界）

- **多车型扩展**：仅在 2025 款星越 L 揽星形成完整实车闭环后，再凭各自固件证据逐步评估其他银河 OS / 吉利车型。
- **永久排除项（Fail-Closed 安全边界）**：继续禁用比亚迪 DiLink 专属写入、驻车本地视频、自动 ADB/静默改写系统权限、以及官方上游原版 APK 自动更新。

---

## 3. 适配实施路径（工位无车 + 5 分钟实车采集 + 验收闭环）

### 阶段 1 · 工位准备（无需上车）

1. **配置 macOS 编译与逆向环境**：安装 JDK 25、Android SDK Platform 37、Build-Tools 36.0.0、Platform-Tools（`adb`）、NDK `28.2.13676358` 以及 `jadx-gui`（详见 [构建指南](BUILD.md)）。
2. **跑通本地验证**：
   - 运行 Python 公开树与边界契约检查（macOS 上因为 `/var` 指向 `/private/var` 软链，`test_owner_release.py` 需加 `TMPDIR=/private/tmp`）：
     ```sh
     python3 scripts/check_public_tree.py
     TMPDIR=/private/tmp python3 -m unittest discover -s scripts -p "test_*.py"
     python3 common/src/test/python/test_geely_0216_ui_boundary.py
     python3 -m unittest discover -s shared/src/test/python -p "test_*.py"
     ```
   - 运行源码构建检查：`./gradlew -I scripts/source-only.init.gradle :mobile:assembleDebug`（完整 CI 命令见仓库根目录 `AGENTS.md`）。
3. **工位无车联调（推荐优先于拆车台架）**：
   - **闲置安卓机替身**：通过 ADB 临时模拟星越 L 中控分辨率比例，用 5 GHz 热点或 `Existing Wi-Fi / Same LAN` 连真机 iPhone 验证界面、触控和音视频通路：
     ```sh
     adb shell wm size 1920x720
     adb shell wm density 160
     # 测试完成后恢复：
     adb shell wm size reset && adb shell wm density reset
     ```
   - **Android Studio AVD**：可建立 `12.3 英寸 / 1920×720 / 横屏 / API 29 或 30` 模拟器调试横屏布局和 BYD 隔离逻辑；注意 AVD 无真实蓝牙协议栈与高通硬件解码器，不能替代真机握手。

### 阶段 2 · 实车 5 分钟只读采集（挂 P 档静止，macOS + 双 Type-C 线）

直接使用仓库自带的通用交互式只读脚本 [`scripts/collect_geely_info.sh`](../scripts/collect_geely_info.sh)（兼容 macOS 默认 Bash 3.2、Linux 与 Windows Git Bash）：

```sh
# 完整交互引导模式（含三指飞屏、HUD/仪表、方控录制与可选本地分析包拉取）
bash scripts/collect_geely_info.sh

# 仅约 15 秒采集基础静态环境（跳过交互与录制）
bash scripts/collect_geely_info.sh --quick
```

脚本内置安全退出清理、自动生成 `SUMMARY.txt` 与 `PRIVACY_CHECKLIST.txt`，并将常见敏感字段做基础自动脱敏后仅打包 `shareable_redacted/`。若在阶段 3 选择拉取原厂框架 JAR/APK，会单独存放在 `local_only_do_not_upload/`，绝不混入可分享压缩包。

> **采集与隐私红线：** 仅执行只读查询，严禁卸载、禁用或覆写任何原厂系统包；若拉取的系统 APK 不含 `classes.dex`（odex 分离编译），需一并排查同目录下 `oat/` 文件用于本地分析；**绝对不要将原厂 APK/JAR、未脱敏系统日志、VIN、车牌、MAC/SSID 或位置信息提交到 Git 或公开 Issue**。

### 阶段 3 · 工位离线分析与编码

1. 使用 `jadx-gui` 核对 `framework_jars/` 与 `apks/` 中 `InputService`、`DimInteraction`/`DimNaviService`、桌面白名单及三指飞屏广播/Activity 迁移签名。
2. 所有新增适配必须继续遵守仓库门控原则：不破坏 `GeelyVendorPolicy` 边界，默认 fail-closed 或置于实验开关之后，新增 Settings 文案须同步补齐全部 `values-*` 多语言资源并通过 `SettingsTranslationsTest` / `SettingsLayoutPolicyTest`。

### 阶段 4 · 实车分步验收

1. **免认证阶段**：安装 `:mobile:assembleDebug`（包名 `io.github.xiaoshengwpp.diplay.geely.hudtest`），验证安装入口、横屏 UI、系统栏避让与权限状态。
2. **真机 CarPlay 阶段**：在仓库外部准备合法运行时认证资产目录 `DIPLAY_AUTH_ASSETS_DIR`，执行 `./gradlew :mobile:assembleStandaloneDebug` 构建含认证测试包。
3. **USB 与无线专项注意点**：
   - 有线 CarPlay 首次连接前需放行 VPN 权限（release 包名 `io.github.xiaoshengwpp.diplay.geely`，debug 包名 `io.github.xiaoshengwpp.diplay.geely.hudtest`）：
     ```sh
     adb shell appops set io.github.xiaoshengwpp.diplay.geely ACTIVATE_VPN allow
     ```
   - 吉利车机 USB ADB 开关常与正常 USB 数据口互斥：测试有线 CarPlay 时须关闭车机 ADB，或先 `adb tcpip 5555` 再 `adb connect <车机IP>:5555` 通过无线抓取 `adb logcat -v threadtime`。
4. 实车逐项登记“通过 / 失败 / 未测”，并在安全停车后导出 **设置 → 诊断 → 保存诊断报告** 留存脱敏证据。

---

## 4. GitHub 开源参考项目（2026-12-07 核验）

仅保留 2026-10 及以后仍有更新、面向现代 Android 车机的项目；已剔除长期停更及 Android 4.3–5.1 / GKUI 旧平台仓库。引用或移植任何代码前须逐行审查差异、许可协议与车机权限边界，不得整仓盲目合并；不直接采用强传染性的 AGPL-3.0 代码。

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
| [`macheteHot/lynk-assistant`](https://github.com/macheteHot/lynk-assistant) | 8 / 2026-10-15 | MIT | 吉利/领克 OneOS 普通权限进工程模式与写入桌面“我的应用”参考（是否适用银河 OS 2.5 需实车核验）。 |
| [`lllhys/GeePlay`](https://github.com/lllhys/GeePlay) | 2 / 2026-10-14 | GPL-3.0 | 吉利/亿咖通 G636 Android 11，DIM 导航、EVCC 遥测与方控参考。 |
| [`RhsR1024/CarBridge`](https://github.com/RhsR1024/CarBridge) | 2 / 2026-10-12 | GPL-3.0 | 吉利 ECARX，方控与 Direct/MediaBridge 音频分离模式参考。 |
| [`carlito12345/DiPlay`](https://github.com/carlito12345/DiPlay) | 114 / 2026-10-09 | GPL-3.0 | 社区吉利参考 fork（v0.2.16），本仓已有副屏提示曾参考其公开研究。 |

### 单应用可复用源码结论（2026-12-07 源码核查）

1. **上游 `v0.2.22` 原生单应用能力（已集成并门控）**：已随 `c2e6f1df` 合入 `EcarxWheelSpeed.kt`（反射读取 boot classpath 中的 `ISensor` 轮速与挡位，普通应用无额外权限、**无需独立车桥**），以及 `GeelyClusterDisplay.kt` / `GeelyClusterProjection.kt`（默认关闭的 `GeelyClusterCapability` 实验开关门控，并保留退出/重启交还原厂逻辑）。后续 PR `#1221`（`c4842f90`，`ecarx-sensor-retry`）已移植至 `feat/ecarx-sensor-retry` 分支待云端 Gradle 验证后合入 `main`。
2. **`tianwenbro/DiPlay-GeeLy` 核查与选择性吸收**：已核查其 `GeelyWheelKeyCodes.kt` 与本仓完全一致（`200085`/`200087`/`200088`/`200231`）；其额外的 `GeelySteeringKeys.kt` 键码与 `BridgeVehicleSpeedSource.kt` 均依赖独立车桥 APK，**不采用**；待实车采集确认键码与副屏特征后再决定是否扩展 `GeelyHudProjection.kt` 布局思路。
3. **`jiopia/DiPlay-ECARX` 与 `jianyun8023/diplay-ecarx` 反射式 DIM**：零编译期 SDK 依赖的 `EcarxDimApi.kt`（40 KB，针对领克 05/820A 逆向）、`EcarxHudBridge.kt` 与 `EcarxMediaBridge.kt` 可作为单应用 DIM 通道参考，但不宜在未获取星越 L 2025 实车 `framework_jars/` 前盲目搬运，须先实车核对类与方法签名再决定是否接入。
4. **许可合规要求**：后续若实际移植社区仓库源码，按 GPL-3.0 / Apache-2.0 / MIT 要求把版权与来源声明记录在 `docs/THIRD_PARTY_NOTICES.md` 与 commit 说明中，**不写入对外 `README`**。

---

## 5. 仓库文档与分支索引

| 类别 | 路径 / 分支 | 角色说明 |
| --- | --- | --- |
| 入口说明 | [`README.md`](../README.md)、[`README.zh-CN.md`](../README.zh-CN.md) | 对外主说明、版本约定、安装差异与反馈规范 |
| 编译与签名 | [`docs/BUILD.md`](BUILD.md)、[`docs/OWNER-CLOUD-RELEASE.md`](OWNER-CLOUD-RELEASE.md) | 源码调试构建、`assembleStandaloneDebug` 与 owner 云端签名约束 |
| 吉利适配设计 | [`docs/GEELY-CAPABILITY-ADAPTERS.md`](GEELY-CAPABILITY-ADAPTERS.md)、[`docs/GEELY-TEST-ADAPTATION.md`](GEELY-TEST-ADAPTATION.md)、[`docs/GEELY-AUDIO-PARTIAL-PORT.md`](GEELY-AUDIO-PARTIAL-PORT.md) | 输入/麦源/副屏边界、测试审计与音频部分移植记录 |
| 最新同步记录 | [`docs/GEELY-UPSTREAM-0.2.22.md`](GEELY-UPSTREAM-0.2.22.md) | 当前 `main`（`0.2.22-geely.1` / `41001`）同步范围、实验仪表门控与禁用边界 |
| 历史同步快照（归档） | `docs/GEELY-0.2.16-REVIEW.md`、`docs/GEELY-0.2.18-REVIEW.md`、`docs/GEELY-UPSTREAM-20261013..0.2.21.md`、`docs/REVIEW-RESTORE-2026-10-12.md` | 保留当时提交的历史记录，不再回改历史数字 |
| 已取代审查分支 | `origin/review/upstream-022-20261028-geely`（`docs/GEELY-UPSTREAM-0.2.22-REVIEW.md`） | 已被 `c2e6f1df` 集成取代，待随远端分支清理一并移除 |

---

## 6. 历史对话来源说明

本路线图吸收并核对了分享对话 [`https://share.gemini.google/pcsU9sfIhRAp`](https://share.gemini.google/pcsU9sfIhRAp)（2026-12-07，「星越L适配DiPlay条件」）中的技术要点：实车准入、ADB 与 USB 数据互斥、`ACTIVATE_VPN` 授权、桌面白名单、工位 `wm size 1920x720` 替身联调、以及三指飞屏/HUD/方控采集脚本；其中的包名已校准为本分支实际使用的 `io.github.xiaoshengwpp.diplay.geely`（debug `.hudtest`），构建任务校准为 `mobile/build.gradle.kts` 中的 `:mobile:assembleDebug` / `:mobile:assembleStandaloneDebug` / `:mobile:assembleRelease`。
