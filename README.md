# Mokacam Open

[![Android CI](https://github.com/Tlrenhb/mokacam-open/actions/workflows/android.yml/badge.svg)](https://github.com/Tlrenhb/mokacam-open/actions/workflows/android.yml)

Mokacam Open 是 AEE Mokacam 运动相机的第三方 Android 配套应用，使用 **Kotlin + Jetpack Compose + Miuix 0.9.5-rc06** 重写。当前版本为 **3.1.1**（versionCode 15）。

本项目没有沿用旧的 2.0.x 代码，界面、状态管理、相机协议、网络绑定、下载服务和查看器都重新实现。协议依据原始 **AEE Mokacam 1.08 APK** 的反编译结果整理（见 [docs/protocol.md](docs/protocol.md)），不依赖第三方重写仓库。

- 包名：`com.aee.mokacam`
- minSdk：29（Android 10）
- targetSdk / compileSdk：37 / 37.2
- 签名：与 2.0.x 相同的发布证书（SHA-256 `8fce58531741784933978364b9a3120ed9cab2439060242a1067e9ce86e339d1`），可直接覆盖安装旧版
- 应用名：Mokacam
- 许可证：Apache-2.0

## 功能

- **相机连接**：Android 17（API 37）起先申请 `ACCESS_LOCAL_NETWORK` 局域网运行时权限；未授权时系统会静默丢弃发往 `192.168.42.1` 的连接，首页、相册和诊断页都有授权入口。随后定位 `192.168.42.x` 相机网络，使用相机网络 SocketFactory 并绑定进程网络，避免现代 Android 在相机热点无互联网时把流量继续送到蜂窝网络；支持 `msg 257` 登录握手和 `rval -4` 自动换 token 重试。
- **连接诊断**：先检查本地网络权限，再检查 7878 命令端口、8787 文件端口、554 RTSP、HTTP 服务、协议握手，并显示 Wi-Fi、默认网络、相机网络对象、会话状态和 Android SDK；可复制诊断报告。
- **实时取景**：Media3 RTSP 播放、强制横屏沉浸显示、保持亮屏；先尝试 UDP，播放器报错后自动回退 TCP；进入/恢复时发送 `none_force`。
- **录像与拍照**：录像开始/停止、录像计时（循环录像模式下持续向相机校准），拍照、连拍 3/5/10 fps、自拍延时 2/3/5/10/30/60 秒；连拍和自拍互斥。
- **相机设置**：录像参数、拍照参数、通用设置全部通过 `msg 9` 读取可用选项，`msg 2` 写入；包括分辨率、画质、时间戳、视角（相机支持时）、连拍、自拍延时、循环录像、提示音、状态指示灯（相机支持时）、电视制式、相机语言、同步时间、格式化 SD 卡、恢复出厂设置、Wi-Fi 修改、固件升级。
- **相机相册**：浏览相机文件夹与文件，按类型排序，忽略 `_thm` 缩略图文件；支持多选下载和删除，删除时逐条执行并显示进度。
- **本地相册**：读取 `DCIM/Mokacam` 下的照片/视频，兼容 Android 10–15 的分区存储和 Android 14+ 部分照片访问；支持多选分享、删除和下载完成后的查看。
- **下载**：来自相机的 HTTP 下载使用相机网络 SocketFactory，写入 MediaStore `DCIM/Mokacam`；前台服务显示进度，支持排队、取消、重试、移除、清除已完成任务。
- **查看器**：本地/远程媒体统一队列；图片支持双击缩放、双指缩放和拖动；视频使用 Media3 播放；支持分享、下载、删除。
- **Wi-Fi 与固件**：一次只提交 SSID 或密码中的一个，验证后等待相机重启并断开；固件升级支持文件选择、MD5 校验字段、TCP 8787 原始上传、等待相机重启；关键操作期间阻止误触返回。
- **其他**：帮助与支持（原始 FAQ 与 AEE 联系电话）、法律声明（原始中英文资产）、关于、应用设置和缓存清理。
- **界面**：按 Miuix 0.9.5-rc06 文档采用 Glass 风格：`GlassTopAppBar`、`GlassNavigationBar`、`GlassTabRow`、`GlassDialog`、`GlassIconButton`，统一选择协调器与自适应大标题顶栏，页签位于顶栏 bottomContent，页面内容以 `LayerBackdrop` 记录后由玻璃栏采样；页面切换过渡使用 `NavDisplayEffects` 跟随设备屏幕圆角裁切（分屏/多窗口时不强制圆角）。Android 13（API 33）以上使用真实模糊与高光；Android 10–12 保留同一套 Glass 布局并使用不透明回退（minSdk 仍为 29）。中英双语（跟随系统），浅色/深色主题。

更细的原始功能覆盖与验证范围见 [docs/feature-matrix.md](docs/feature-matrix.md)。

## 构建

需要 JDK 21、Android SDK Platform 37.2、Build-Tools 37.0.0：

```bash
export JAVA_HOME=/path/to/jdk-21
export ANDROID_HOME=/path/to/android-sdk
export ANDROID_SDK_ROOT="$ANDROID_HOME"

./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

发布签名通过环境变量注入，仓库中不保存密钥：

```bash
export MOKACAM_KEYSTORE_PATH=/path/to/mokacam-release.jks
export MOKACAM_STORE_PASSWORD='***'
export MOKACAM_KEY_ALIAS='mokacam'
export MOKACAM_KEY_PASSWORD='***'

./gradlew :app:assembleRelease
```

产物为 `app/build/outputs/apk/release/app-release.apk`。

## GitHub Actions

[`.github/workflows/android.yml`](.github/workflows/android.yml) 包含两个 Job：

1. **Test and lint**：单元测试、Android Lint、Debug APK，并上传 Debug 产物。
2. **Signed release APK**：在非 PR 事件上解码发布证书、构建并验证签名、上传 Release APK；推送 `v*` tag 时创建 GitHub Release。

仓库 Secrets 使用：`KEYSTORE_BASE64`、`KEYSTORE_PASSWORD`、`KEY_ALIAS`、`KEY_PASSWORD`。Workflow 使用 runner 自带的 Android SDK 与 `sdkmanager`，不会使用已下线的 `tools` 包。发布证书 SHA-256 会在构建后校验，防止误签。

## 结构

```
app/src/main/kotlin/com/aee/mokacam/
  app/            应用容器与 Application
  data/camera/    协议、JSON 流解析、TCP 客户端、相机仓库与轮询
  data/network/   相机网络识别、SocketFactory、绑定、端口诊断
  data/download/  MediaStore 下载与前台服务
  data/media/     本地媒体与查看器队列
  ui/             Miuix 页面、导航壳、设置、相册、实时取景、下载与查看器
```

详见 [docs/architecture.md](docs/architecture.md)。

## 验证状态

本仓库的开发环境没有 Mokacam 实机。用户已在 Android 实机上确认：允许本地网络权限后，相机连接成功。**Glass 的模糊、阴影和动画表现，以及实时取景、录像/拍照、Wi-Fi 重启、固件升级等，仍需要在实机上逐项验证**。已验证的部分：

- `./gradlew :app:testDebugUnitTest :app:lintDebug` 通过；
- 协议、JSON 流、token 刷新、设置、拍照/录像、目录与删除等数据层测试通过；
- `./gradlew :app:assembleRelease` 构建成功，`apksigner` 验证通过，签名证书 SHA-256 与旧版本一致；
- 当前开发环境没有 Android 13+ 设备或模拟器，Glass 效果只完成了编译、Lint 与打包验证，未做渲染截图验证。

拿到相机后，建议按以下顺序验证：连接与诊断 → 进入取景 → 录像开始/停止 → 拍照与自拍延时 → 修改设置 → 相机相册下载 → 删除 → 修改 Wi-Fi → 固件升级。若某一步失败，先抓取“连接诊断”页面的复制报告。

## 已知限制

- 只提供英文和简体中文界面；相机内置语言设置支持更多语言。
- 固件升级路径按原始 APK 的顺序实现，但没有实机刷写验证，请仅使用官方固件。
- 相机不提供缩略图接口，视频缩略图在手机上通过 `MediaMetadataRetriever` 生成。
- 实机表现仍以 AEE Mokacam 1.08 固件和相机热点为准；不同固件版本可能存在未记录的差异。

## 许可证

Apache License 2.0，见 [LICENSE](LICENSE)。Miuix 同样使用 Apache-2.0。

本项目与 AEE 官方无关。Mokacam 与 AEE 是其各自权利人的商标。
