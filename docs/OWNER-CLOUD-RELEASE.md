# 星越 L 版构建与发布

本页供仓库维护者使用。车主请查看[版本与下载](../README.md#版本与下载)和[安装说明](INSTALL.md)。

## 构建目标

| 项目 | 当前配置 |
| --- | --- |
| 吉利版 | `0.2.22-geely.1`，版本码 `41001` |
| 上游版本 | [DiPlay v0.2.22](https://github.com/shihabal3amri/DiPlay/tree/27c342ab7f73c41286153629bd977b3d5c426504) |
| 应用 | `:mobile`，包名 `io.github.xiaoshengwpp.diplay.geely` |
| 最低系统版本 | Android 7.1（API 25） |
| 桌面启动入口 | `com.shilapi.xcertplay.DiPlayActivity` |
| 支持的架构 | `arm64-v8a`、`armeabi-v7a`、`x86_64` |

[构建配置](../scripts/owner_release.py)分别锁定吉利版源码、上游源码和实验性配件身份的来源。配件身份来源仍为上游 0.2.18，升级应用版本不会自动更换它。

更新目标时，先核对[版本文件](../gradle/geely-version.properties)，再将已审查的完整提交号同步到构建配置、[手动工作流](../.github/workflows/owner-release.yml)和[工作流模板](templates/owner-release.yml.example)。工作流会核对提交号、工作区状态、版本名和版本码。校验通过后，应用文件名与归档名称共用该版本名。

## 签名前

- 日常开发请按[源码构建指南](BUILD.md)运行检查。源码检查无需签名材料，也不会生成可独立连接 iPhone 的发行包。
- 保持 Android 签名与已发布版本一致。通过仓库的 Actions Secrets 管理 `OWNER_ANDROID_KEYSTORE_BASE64`、`ANDROID_KEYSTORE_PASSWORD`、`ANDROID_KEY_ALIAS` 和 `ANDROID_KEY_PASSWORD`。请单独安全备份签名库和密码，勿将它们放入源码、日志、聊天或附件。
- Android 签名用于应用升级。CarPlay 连接另需配件身份。实验性身份可从完整安装包中提取，分发前应核实使用授权和适用范围。不要将其视为 Apple 认证。

## 手动构建

仅仓库所有者能在 [GitHub Actions](https://github.com/xiaoshengwpp/DiPlay-Geely/actions/workflows/owner-release.yml) 的 `main` 分支启动或重跑构建。运行前需分别确认使用实验性配件身份及将含该身份的安装包存入仓库构建产物。推送代码、合并分支和创建标签均不会自动触发构建。

流程会核对来源文件的大小和摘要，并从安装包读取应用标识、版本、最低系统版本、桌面启动入口和架构。Android 签名证书须与[吉利版 0.2.18](https://github.com/xiaoshengwpp/DiPlay-Geely/releases/tag/v0.2.18-geely.1) 一致。任一项不符时，流程会在上传前停止。请复核构建配置和原有签名库，保留校验。

签名库和临时身份文件应始终留在源码目录之外，禁止上传这些文件、完整工作目录或构建日志。

## 发布前核对

构建产物在 GitHub Actions 保留一天，包含 `DiPlay-0.2.22-geely.1.apk`、`SHA256SUMS.txt` 和 `build-manifest.json`。请核对安装包摘要、构建清单中的源码提交号，以及签名证书指纹与已发布版本是否一致。

构建完成后，仓库所有者仍需单独决定是否发布。请保留对应源码、许可与[第三方声明](THIRD_PARTY_NOTICES.md)，沿用已发布版本的签名，不重复使用版本号或替换旧安装包。仅为已确认可用的车型和功能标注兼容性。
