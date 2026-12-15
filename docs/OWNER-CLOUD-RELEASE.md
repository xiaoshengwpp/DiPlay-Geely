# DiPlay-Geely 构建与签名核对

本页供维护者核对安装包。车主请查看[本版功能](../CHANGELOG.md)和[安装指南](INSTALL.md)。

## 0.2.22.2 正式版

[v0.2.22.2](https://github.com/xiaoshengwpp/DiPlay-Geely/releases/tag/v0.2.22.2) 于 2026 年 12 月 15 日发布。以下信息用于核对发布页上的模拟器安装包，A2 和 A3 的实车验证进度见[适配记录](GEELY-ROADMAP.md)。

| 项目 | 预期值 |
| --- | --- |
| 应用版本 | `0.2.22.2`（版本码 `41002`） |
| 构建提交 | [`9bde35d2a3bd963008d694134d9146691de0a3e7`](https://github.com/xiaoshengwpp/DiPlay-Geely/commit/9bde35d2a3bd963008d694134d9146691de0a3e7) |
| 发布文件 | [`DiPlay-0.2.22.2.apk`](https://github.com/xiaoshengwpp/DiPlay-Geely/releases/download/v0.2.22.2/DiPlay-0.2.22.2.apk)（16,709,466 字节） |
| APK SHA-256 | `e246e4d291a38e79f994f8cf731d2b62200387e7de27247629b9cf7bf37fd54d` |
| 构建任务 | `:mobile:assembleRelease` |
| 包名 | `io.github.xiaoshengwpp.diplay.geely` |
| 最低系统 | Android 7.1（API 25） |
| 桌面入口 | `com.shilapi.xcertplay.DiPlayActivity` |
| 架构 | `arm64-v8a`、`armeabi-v7a`、`x86_64` |

## 签名

本版按独立安装验收。使用本项目私有云端的独立 Release 签名，并核对 Android 签名证书的 SHA-256 指纹。

```text
0aef9fd4c3f043c7a5746ca25fbae27b09843ec774e7d9d372b388e063b8952e
```

证书指纹标识签名方。每次构建还需单独记录 APK 文件的 SHA-256，用于核对交付文件是否完整。

## 交付检查

1. 从[版本配置](../gradle/geely-version.properties)核对版本，记录构建所用的完整提交号。按[构建指南](BUILD.md)运行源码检查和构建。
2. 使用 `apksigner verify --print-certs` 验证签名并比对上面的指纹。核对包名、版本、最低系统要求、桌面入口和架构。任一项不符时停止交付。
3. APK 内的运行时认证材料可被读取，发布前须确认分发授权。认证源文件应保存在仓库外，不单独上传。Android 签名库和密码仅保留在安全的构建环境中，不得随包分发。详见[安全说明](../SECURITY.md)。
4. 分别记录 A2 和 A3 车机上的安装、iPhone 连接、声音与屏幕表现。仅按已验证的范围标注[兼容性](COMPATIBILITY.md)。

仓库中的手动 Actions 工作流有独立的源码和证书校验配置，当前不用于本版交付。提交源码不会自动发布安装包。
