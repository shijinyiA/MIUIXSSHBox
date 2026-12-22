# SSHbox

> Android SSH / SFTP 客户端

SSHbox 是一个面向移动场景的轻量 SSH 工具，内置交互式终端、SFTP 文件管理与服务器实时监控，界面采用 [compose-miuix-ui](https://github.com/compose-miuix-ui/miuix)（HyperOS 风格）组件库，支持 HyperOS 4 玻璃与液态玻璃视觉效果。

## 功能特性

- **SSH 终端**：UTF-8 流式读取，支持 ANSI CSI / OSC（BEL、ST）/ `\r` 原地覆写 / `\b` 退格处理、PTY 窗口尺寸自适应、点击聚焦、智能滚底、断开/重连快捷操作及 `Ctrl+C` / `Ctrl+D` / `Ctrl+Z` / `Ctrl+L` / `Tab` / `Esc` / 方向键快捷栏
- **SFTP 文件管理**：自动解析规范绝对路径（支持返回 `/`）、POSIX 上级目录导航、文件上传与文件名清洗、通过 `MediaStore.Downloads` 下载至 `下载/SSHbox/`、新建目录、重命名与删除二次确认
- **服务器监控**：独立 SSH 连接定时采集 CPU、内存、交换分区、磁盘、网络速率与系统信息，弹簧动画仪表盘与进度条，支持一键重连
- **主机管理**：增删改查、认证方式下拉切换、端口范围校验与活跃会话状态高亮（编辑时保留最近连接时间）
- **密钥管理**：基于 `net.i2p.crypto.eddsa` 生成标准 OpenSSH v1 格式 Ed25519 密钥，支持 OpenSSH / PKCS#8 / PKCS#1 与带口令私钥导入、公钥复制、口令显隐开关及弹窗内联错误提示
- **外观定制与动效**：
  - **界面风格**：HyperOS 4 玻璃 / HyperOS 3 经典双模式（支持 `RuntimeShader` 的设备默认启用 OS4 玻璃，并可独立开关卡片高光描边与阴影）
  - **配色模式**：跟随系统、浅色、深色以及莫奈动态色（跟随系统 / 浅色 / 深色）
  - **底栏样式**：OS4 玻璃胶囊（`GlassNavigationBar`）、液态玻璃（AGSL 折射色散、重力感应高光与阻尼拖拽）、悬浮胶囊（`FloatingNavigationBar` + 边缘高光）、经典底栏
  - **壁纸与模糊**：自定义壁纸自动清理旧文件、实时毛玻璃强度与透明度调节、OS3 顶栏渐进模糊
  - **导航与动画**：迁移至 `miuix-nav` `NavDisplay`（支持侧滑返回）+ `HorizontalPager` 弹簧切页与联动设置项折叠动画
- **隐私保护与安全**：隐藏主机地址、内网/回环/CGNAT IP 本地识别不外发、禁用明文 HTTP 流量、Keystore 损坏自动恢复及 JSON 原子写盘
- **会话保持**：前台服务保持 SSH 会话运行（`START_NOT_STICKY`），通知栏显示当前主机名并提供「断开连接」操作按钮；终端与 SFTP 页面间切换不中断会话

## 技术栈

| 分类 | 选型 |
| --- | --- |
| 语言与构建 | Kotlin `2.5.0`（JVM 21）、AGP `9.5.3`、Gradle `9.9.3` |
| UI | Jetpack Compose（BOM `2026.12.00`）+ [compose-miuix-ui](https://github.com/compose-miuix-ui/miuix)（`0.9.5-rc06`：`miuix-core` / `miuix-ui` / `miuix-glass` / `miuix-blur` / `miuix-material` / `miuix-nav` / `miuix-preference` / `miuix-icons-symbol` / `miuix-squircle`） |
| 网络与加密 | [sshj](https://github.com/hierynomus/sshj)（`0.39.0`）、[eddsa](https://github.com/str4d/ed25519-java)（`0.3.0`）、[Bouncy Castle](https://github.com/bcgit/bc-java)（`1.79`） |
| 图片 | [Coil](https://github.com/coil-kt/coil)（`2.7.0`） |
| 存储 | DataStore Preferences、AndroidX Security（加密凭据）、原子化本地 JSON 存储 |
| 导航 | `miuix-nav`（`NavDisplay`）+ `HorizontalPager` |

## 构建

环境要求：JDK 21、Android SDK 37.2（`build-tools 37.0.0`，`local.properties` 中配置 `sdk.dir`），`minSdk 33` / `targetSdk 37`。

```bash
# 运行单元测试（Linux / macOS）
./gradlew testDebugUnitTest

# Debug 包（自动复制到 apk/ 目录）
./gradlew assembleDebug

# Release 包（自动复制到 apk/ 目录）
./gradlew assembleRelease
```

Windows 下将 `./gradlew` 替换为 `gradlew.bat`。

构建产物输出到 `apk/` 目录（`SSHbox-debug.apk` / `SSHbox-release.apk`）。

Release 签名：读取根目录 `keystore.properties`；缺失时自动回退到 Debug 签名，便于新环境直接出包。

## 隐私说明

- 主机密码与私钥/口令加密存储于系统 Keystore（AndroidX Security），本地数据文件中仅保存密文引用且采用临时文件原子写入
- 设置中开启「隐藏主机地址」后，界面全局不再显示 `用户名@IP:端口`，改为展示服务器备注，适合演示或公共场合使用
- 回环、私有、链路本地与 CGNAT（`100.64.0.0/10`、`fc00::/7`）地址仅在本地识别为「本机 / 局域网」，不向外部归属地服务发送请求
- 公网 IP 归属地查询仅发起 HTTPS 请求，不上传任何主机凭据，且全局禁用明文 HTTP 流量

## 开源许可与致谢

本项目仅用于学习与个人使用。核心依赖：

- [compose-miuix-ui](https://github.com/compose-miuix-ui/miuix) — Apache-2.0
- [sshj](https://github.com/hierynomus/sshj) — Apache-2.0
- [eddsa](https://github.com/str4d/ed25519-java) — CC0-1.0
- [Bouncy Castle](https://github.com/bcgit/bc-java) — MIT
- [Coil](https://github.com/coil-kt/coil) — Apache-2.0

界面玻璃美学与动效设计参考：

- [HyperMusicCover](https://github.com/zyl6932/HyperMusicCover) — OS4 玻璃、液态玻璃导航栏、折叠与弹簧动效参考
- [HyperCeiler](https://github.com/ReChronoRain/HyperCeiler) — 悬浮胶囊与底栏交互参考

## 开源协议

MIT + NO CLAUDE License (MITNC-1.0)
