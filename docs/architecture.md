# 架构说明

## 分层

```
MainActivity
  └─ MokacamApp / NavDisplay / MiuixTheme
       ├─ AppShell（三 Tab：相机、相册、更多）
       │    ├─ HomeScreen
       │    ├─ LibraryScreen
       │    └─ MoreScreen
       └─ 详情路由：Live、CameraSettings、WifiSettings、Firmware、
                     Viewer、Downloads、Diagnostics、AppSettings、
                     Support、Legal、About
```

Miuix 负责页面壳、主题、偏好项、下拉/对话框/底部弹层、导航与图标；业务数据通过 `AppContainer` 注入的仓库提供。

## AppContainer

`app/AppContainer.kt` 在 `Application` 中创建一次，提供：

- `CameraNetworkEnvironment`：每秒扫描相机 Wi-Fi 网络和 IP，生成 `WifiState`；
- `CameraRepository`：包住 `CameraClient`，负责会话状态、设置、遥测、目录、录像/拍照、维护和固件；
- `LocalMediaRepository`：MediaStore `DCIM/Mokacam` 查询与删除；
- `DownloadManager` + `DownloadService`：排队下载与 MediaStore 写入；
- `ViewerQueue`：查看器启动时使用的本地/远程媒体队列；
- `ConnectionDiagnostics`：端口和协议检查。

`CameraRepository` 的公开状态是 StateFlow：`connection`、`settings`、`telemetry`、`cameraMode`、`photoMode`。界面只订阅这些流并调用挂起命令。

## 连接与网络

`CameraClient` 使用一个命令 Socket、一个读取循环和串行请求锁。请求等待 `msg_id` 匹配的响应；其他消息作为事件发出。读取循环使用 `JsonObjectStream` 处理无分隔 JSON。

`CameraRepository.connect()` 的顺序：

1. 检查 Android 17+ 的 `ACCESS_LOCAL_NETWORK`；未授权时抛出 `LocalNetworkPermission`，界面提供授权入口；
2. 刷新相机网络状态；
3. 没有 `192.168.42.x` 网络时抛出 `NetworkUnavailable`；
4. 绑定进程到相机网络；
5. 连接 7878 并完成 token 握手；
6. 启动遥测轮询，再尽力刷新设置和遥测。

连接失败、取消、断开、网络丢失时解绑。连接成功后，进程绑定让 Media3 RTSP 也走相机网络；命令/文件/诊断/下载/RTSP 还显式使用相机网络 SocketFactory。

## 拍照/录像状态

- `CameraRepository.startRecording/stopRecording` 发送 513/514，更新遥测 `appStatus`；
- Live 页面结合 `telemetry.appStatus` 与操作锁维护录像状态和计时器；
- 拍照命令 769 后按模式等待固定时间（单拍 2.8s、连拍 7s、自拍延时），并阻止重复点击；
- 修改 Wi-Fi、格式化、恢复出厂等操作在成功后使用不可取消上下文清理连接状态。

## 下载

`DownloadManager` 使用 Kotlin 协程和 `Semaphore(1)` 串行下载；OkHttp 的 SocketFactory 来自相机网络。下载文件通过 MediaStore 写入 `DCIM/Mokacam`。`DownloadService` 是 `dataSync` 前台服务，观察任务流并显示当前文件名/进度，活动任务清空后自动停止。

## 导航与生命周期

- 根导航使用 Miuix `NavDisplay` + 序列化路由 `Route`；三 Tab 内容使用一个 `HorizontalPager`，并固定 `overscrollEffect = null`；
- Shell 的 Tab 选择与相册分段状态提升到 `MokacamApp` 的 `ShellSelectionCoordinator`，底部导航和 Pager 共用同一份选择状态；三个同级页面采用直接切换，用户横滑仍保留原生 Pager 手势，以便 Live 页的“相册”按钮回到相机相册；
- 页面统一使用 `Scaffold(containerColor = Transparent)`、全窗口 `surface` 背景和底部悬浮导航；各页面的滚动内容通过 `miuixPageScroll` 挂载 Miuix `ScrollBehavior`、弹性 overscroll 和列表端触感；
- 可滚动列表/设置/详情页使用自适应大标题 `TopAppBar`，宽屏由 `LocalWindowInfo` 的容器尺寸固定为紧凑标题；相册页签放在顶栏 bottomContent，并使用 12dp 水平/底部留白；
- 覆盖的 Nav 条目保持组合但生命周期降级，Live 页使用 `LifecycleResumeEffect` 只在真正可见时设置横屏、隐藏系统栏和锁屏常亮；
- Live/Viewer 使用系统栏图标颜色或沉浸模式；离开时恢复；
- 所有关键详情页使用 `Scaffold` 提供的弹层宿主，`OverlayDialog`/`OverlayBottomSheet` 均位于对应 Scaffold 内容内。

## 资源与测试

- 字符串：`values/strings.xml`（英文）与 `values-zh-rCN/strings.xml`（简体中文），当前 397 个 key 一一对应；
- 法律文本：`assets/cameraLegalContent_en_cn.txt`、`cameraLegalContent_zh_cn.txt`，来自原始 APK；
- 单测位于 `app/src/test/kotlin/.../data/camera` 与 `ui/live`，使用本地 `FakeCameraServer` 验证真实 TCP/JSON 交互；
- CI 在 `.github/workflows/android.yml`，Android SDK 安装封装在 `.github/actions/setup-android`。
