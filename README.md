# SSHbox

> Android SSH / SFTP 客户端

SSHbox 是一个面向移动场景的轻量 SSH 工具，内置交互式终端、SFTP 文件管理与服务器实时监控，界面采用 [Miuix](https://github.com/miuix-kotlin-multiplatform/miuix)（HyperOS 风格）组件库

## 功能特性

- **SSH 终端**
- **SFTP 文件管理**
- **服务器监控**
- **主机管理**
- **密钥管理**
- **外观定制**
- **隐私保护**
- **会话保持**

## 技术栈

| 分类 | 选型 |
| --- | --- |
| 语言 | Kotlin |
| UI | Jetpack Compose + [compose-miuix-ui](https://github.com/miuix-kotlin-multiplatform/miuix)（0.9.3） |
| 网络 | [sshj](https://github.com/hierynomus/sshj)（SSH / SFTP 协议）、Bouncy Castle |
| 图片 | Coil |
| 存储 | DataStore Preferences、AndroidX Security（加密凭据） |
| 导航 | Jetpack Navigation Compose |


## 构建

环境要求：JDK 17、Android SDK 35（`local.properties` 中配置 `sdk.dir`）。

```bash
# Debug 包
gradlew.bat assembleDebug

# Release 包（自动复制到 apk/ 目录）
gradlew.bat assembleRelease
```

构建产物输出到 `apk/` 目录（`SSHbox-debug.apk` / `SSHbox-release.apk`），也可直接使用仓库内的一键脚本：

```bash
build-apk.bat
```

Release 签名：读取根目录 `keystore.properties`；缺失时自动回退到 Debug 签名，便于新环境直接出包。

## 隐私说明

- 主机密码加密存储于系统 Keystore（AndroidX Security），数据库中仅保存密文引用
- 设置中开启「隐藏主机地址」后，界面全局不再显示 `用户名@IP:端口`，改为展示服务器备注，适合演示或公共场合使用
- IP 归属地查询仅发起公网定位请求，不上传任何主机凭据

## 开源许可

本项目仅用于学习与个人使用。核心依赖：

- [compose-miuix-ui](https://github.com/miuix-kotlin-multiplatform/miuix) — Apache-2.0
- [sshj](https://github.com/hierynomus/sshj) — Apache-2.0
- [Bouncy Castle](https://github.com/bcgit/bc-java) — MIT
- [Coil](https://github.com/coil-kt/coil) — Apache-2.0

## 开源协议

Apache-2.0 license