# DiPlay-Geely 协作指南

使用简体中文沟通。修改前查看工作区差异，保留已有改动。

## 车型与适配边界

- 仅面向 2025 款吉利星越 L（KX11）。A2、A3 三联屏车机共用一个 `:mobile` APK。`:home` 和 `:maphost` 是示例模块，车主无需另装。
- 先看 [兼容性](docs/COMPATIBILITY.md) 和 [适配进度](docs/GEELY-ROADMAP.md)。合入上游改动时核对 `GeelyVendorPolicy`，保持比亚迪专用入口和调用关闭。旧偏好、包名或屏幕名称不能单独证明车机支持某项功能。
- 中控承载 CarPlay 主画面，仪表和副驾屏按可用能力投放地图，HUD 显示导航提示。按运行时能力选择目标，避免写死显示器编号。副屏不可用或断开时保留中控会话。
- 车辆属性读取保持只读。排查问题时先确认设备和固件，公开反馈前移除车辆标识、位置、配对信息和凭据。

## 设置页

分类定义在 [DiPlayActivity.kt](common/src/main/java/com/shilapi/xcertplay/DiPlayActivity.kt) 的
`SettingsCategory`、`SettingsSection` 和 `SettingsInformationArchitecture.sectionsByCategory`。按驾驶员要完成的操作选择分类。

| 分类 | 内容 |
| --- | --- |
| CONNECTION | 连接向导、自动连接、车载热点、iPhone 选择、USB 和系统权限 |
| DISPLAY | 日夜模式、画面尺寸、分辨率、帧率、系统栏和多窗口 |
| AUDIO | 音乐和导航输出、音频流、音乐缓冲 |
| NAVIGATION | 位置共享、吉利 HUD、车载地图投放 |
| VEHICLE | 车机能力、方向盘按键、Siri、驾驶位置、车辆按钮与手势 |
| LANGUAGE | 简体中文、英语、跟随系统 |
| DIAGNOSTICS | 诊断报告与排障信息 |
| ADVANCED | 实验性显示、音视频和可能影响连接稳定性的选项 |
| ABOUT | 应用与版本信息 |
| OVERVIEW | 连接状态、分类入口与常用快捷设置 |

依赖特定固件或可能中断声音、画面、连接的实验选项默认放入高级。仅向具备相应能力的用户展示、用于完成日常操作的控件可留在对应分类。

### 新增或移动控件

1. 优先在已有卡片的 `filteredSection(...)` 内添加控件。新卡片须新增 `SettingsSection`，且只映射到一个分类。在 `allSettingsSections()` 中使用 `filteredSection(content, SettingsSection.X, …)`，直接调用 `section(...)` 会让卡片出现在所有分类。
2. 同一设置只归属一个分类。总览应链接到其他所有分类，快捷设置建议最多四项。总览快捷项和页头显示快捷项须与原控件共用持久化逻辑。
3. 选择型控件用 `button()` 和 `标题 · 当前值` 格式，保留箭头和搜索索引。减少重复标签与说明。
4. 明确写出重连时机。下次连接才生效的设置保存后调用 `markReconnectNeeded()`，由用户选择立即重连。仅在用户点击“应用并重连”或说明已明确告知会重连时调用 `reconnectIfRunning()`。
5. 设置文案在 `common/src/main/res/values/`（英语）和 `values-zh-rCN/`（简体中文）同步维护，优先使用 `settings_` 前缀。保持占位符编号和类型一致。实验性标题统一以中文“（实验性）”或英文“ (experimental)”结尾。
6. 移动分类时同步更新 `AdaptiveSettingsUiTest.settingsLiveWhereDriversLookForThem`。检查 `overviewLinksToEveryOtherCategory`、`SettingsLayoutPolicyTest` 和 `SettingsTranslationsTest`。

### 布局验收

- 间距复用具名 dp 常量（如 `SETTINGS_BLOCK_GAP_DP`）。尺寸用 dp 并限制在可用窗口宽度内，避免固定像素值。
- 同行控件等高，圆角随高度统一计算。菜单和面板需覆盖窄窗口与高密度屏幕。
- 布局变更附大字号下紧凑和完整布局的截图。涉及行对齐时检查中英文长文本、当前值和箭头是否重叠或截断。

## 提交结果前的检查

在仓库根目录按 [Android CI](.github/workflows/android.yml) 执行。CI 使用 Temurin 25，Android SDK、Build Tools 和 NDK 版本见工作流。通过 `ANDROID_HOME` 或 `local.properties` 指定 SDK 路径。

```sh
python3 scripts/check_public_tree.py
python3 -m unittest discover -s scripts -p "test_*.py" -v
python3 common/src/test/python/test_geely_0216_ui_boundary.py -v
python3 -m unittest discover -s shared/src/test/python -p "test_*.py" -v
./gradlew -I scripts/source-only.init.gradle :shared:testDebugUnitTest :common:testDebugUnitTest :home:testDebugUnitTest \
  :mobile:lintDebug :home:lintDebug :maphost:lintDebug \
  :mobile:assembleDebug :home:assembleDebug :maphost:assembleDebug --stacktrace
```

分别报告源码检查、单元测试与模拟验证、Lint、Debug 构建和实车验证结果。缺少环境或设备时注明未执行项。A2 和 A3 的实车结论分别记录，不能从离车测试推断两款车机均已适配。

## 版本与发布

- 版本由 [geely-version.properties](gradle/geely-version.properties) 管理。同一上游基线递增 `geelyRevision`，切换上游版本或版本码时重置为 1。保留已发布标签，禁止复用版本码。
- 发布时按 [owner_release.py](scripts/owner_release.py) 核对签名证书、最低系统要求和桌面入口。源码 Debug 构建通过只说明对应检查通过。更新 README 和发布说明时区分源码目标、已发布版本与实车验证范围。
