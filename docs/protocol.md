# AEE Mokacam 1.08 协议与实现说明

本文记录 Mokacam Open 3.1.1 使用的相机协议。内容来自原始 APK（`versionName 1.08`、`versionCode 8`、targetSdk 21）的反编译结果和原始资源文件，不来自第三方重写实现。3.0.0 是首次重写版本；3.0.1 补上 Android 17 本地网络权限，3.0.2 继续做 Miuix 界面与适配修正，3.1.0 接入 Miuix Glass 界面，3.1.1 修复页面切换的圆角裁切，协议行为沿用至今。

原始 APK 文件名：`AEE Mokacam_1.08.apk`

- SHA-256：`3c6498402b5f43d38b6afd4ea29fe94e441b4c8f0396618c7dd70cfa3cd16574`
- 包名：`com.aee.mokacam`
- 应用标签：AEE Mokacam

## 网络拓扑

相机工作在 AP 模式：

| 项目 | 值 |
| --- | --- |
| 相机地址 | `192.168.42.1` |
| 手机地址 | 由相机 DHCP 分配，通常为 `192.168.42.x` |
| 命令通道 | TCP `7878` |
| 文件上传通道 | TCP `8787` |
| HTTP 媒体服务 | `http://192.168.42.1/SD/moka/...` |
| RTSP 直播 | `rtsp://192.168.42.1/live`，默认端口 554 |

相机热点不提供互联网。现代 Android 还有两类拦截，都会让 TCP 连接表现为超时：

1. **网络路由**：系统默认网络可能是蜂窝网络，不绑定相机 Wi-Fi 时，发往 `192.168.42.1:7878` 的流量会走错接口。
2. **本地网络权限**：Android 17（API 37）起，targetSdk 37+ 的应用访问局域网必须持有 `ACCESS_LOCAL_NETWORK` 运行时权限。未授权时，即使手机已经连上相机热点、Socket 也绑定了相机网络，系统仍会静默丢弃发往 `192.168.42.1` 的 TCP，表现为 7878/8787/554/80 全部约 3 秒超时。

当前实现会：

1. 在连接/诊断前校验 `ACCESS_LOCAL_NETWORK`；未授权时抛出 `LocalNetworkPermission` 并引导用户授权，诊断页也会先显示权限检查；
2. 扫描 `ConnectivityManager` 活动网络和已知网络，找到带 `192.168.42.x` IPv4 地址的 Wi-Fi 网络；
3. 用 `Network.socketFactory` 创建命令、文件和诊断 Socket；
4. 连接相机期间调用 `bindProcessToNetwork`，让 Media3 RTSP 以及进程内其他 Socket 也使用相机网络；
5. 断开、连接失败或切换网络时解除绑定。

因此“命令端口能连、RTSP 却走蜂窝”或“文件下载走错网络”的问题在现代 Android 上应被避免。

## 命令通道帧格式

TCP 7878 上没有分隔符、长度前缀或分帧；每条请求和响应都是独立的 UTF-8 JSON 对象，多个对象可以首尾相接，也可以被 TCP 拆成任意片段。3.0.0 使用一个按花括号层级扫描的流解析器提取完整 JSON 对象。

请求：

```json
{"msg_id":3,"token":4242}
{"msg_id":2,"token":4242,"param":"on","type":"Beep"}
{"msg_id":257,"token":-1000}
```

字段：

- `msg_id`：命令编号；
- `token`：初次握手后由相机返回的会话 token，初始值为 `-1000`；
- `param`：可选，JSON 字符串或数字；
- `type`：可选，子类型/设置键；
- `offset`、`size`、`md5sum` 等额外字段仅用于固件声明。

响应：

```json
{"msg_id":3,"rval":0,"param":"[{\"Beep\":\"on\"}]"}
{"msg_id":9,"rval":0,"param":"video_resolution","options":"[\"1920x1080 30P\"]","permission":"settable"}
{"msg_id":1282,"rval":0,"listing":[{"100MEDIA/":"2024-01-01 10:00:00"}]}
```

- `rval == 0`：成功；
- `rval == -4`：token 失效，需要重新发送 `msg 257` 并重试原请求一次；
- 负数 `rval` 的其他错误（如 `-17` SD 卡已满、`-30` 无 SD 卡）按相机错误处理；
- token 握手响应本身在 `param` 中返回新 token（数字或数字字符串）。

登录握手流程：

1. 连接 `192.168.42.1:7878`；
2. 发送 `{"msg_id":257,"token":-1000}`；
3. 读取 `msg_id=257` 的响应，取 `param` 作为会话 token；
4. 后续所有请求都携带该 token；
5. 请求收到 `rval=-4` 时重新握手并重发一次。

原始 APK 对握手失败有重试；3.0.0 在握手阶段做两次尝试，并对 `-4` 做一次 token 刷新重试。

## 命令表

下表中的 `msg_id`、`type`、`param` 均来自原始 APK 和扫描结果。

| msg_id | 用途 | 请求参数示例 | 说明 |
| --- | --- | --- | --- |
| 1 | 相机应用状态 | `type=app_status` | 响应 `param` 为 `idle` / `vf` / `record` 等 |
| 2 | 设置参数 | `type=Beep,param=on` | 通用写入；特殊键见下文 |
| 3 | 读取全部设置 | 无 | 响应 `param` 为设置 JSON（字符串或数组） |
| 4 | 格式化 SD 卡 | `param=C` | 成功后相机会格式化并断开连接 |
| 5 | SD 卡剩余空间 | `type=free` | 响应 `param` 为数字；非 0 表示可用 |
| 8 | 重启相机 | 无 | 固件上传后发送 |
| 9 | 读取设置可用选项 | `param=video_resolution` | 响应 `options` 为选项 JSON 字符串，`permission=settable` 表示可写 |
| 13 | 电池 | `type=video_bat` | 响应 `param` 为 1–5 的档位；响应 `type=adapter` 表示充电中 |
| 257 | 登录握手 | token `-1000` | 响应 `param` 为新 token |
| 259 | 取消强制模式 | `param=none_force` | 实时取景/拍摄前恢复相机自动逻辑 |
| 260 | 取消当前操作 | 无 | 进入设置等场景前尽力发送 |
| 261 | 通知相机文件服务 | `param=<手机 Wi-Fi IP>, type=TCP` | 固件升级前通知；原始 APK 使用手机 IP，而不是相机地址 |
| 513 | 开始录像 | 无 | 成功后状态变为录像 |
| 514 | 停止录像 | 无 | |
| 515 | 录像时长 | `type=video_time` | 响应为秒数（数字或数字字符串） |
| 769 | 拍照 | 无 | 连拍/自拍模式通过 `msg 2` 写入 `photo_burstRate` / `photo_selfTimer` |
| 1281 | 删除文件 | `param=/tmp/SD0/moka/<folder>/<file>` | |
| 1282 | 列目录 | `param=/tmp/SD0/moka/` 或 `/tmp/SD0/moka/<folder>/` | 响应 `listing` 为对象数组 |
| 1283 | 列 SD 根目录 | `param=/tmp/SD0` | 固件升级准备步骤 |
| 1286 | 固件上传声明 | `param=firmware.bin`，额外 `offset`、`size`、`md5sum` | 声明成功后走 8787 原始上传 |

### `msg 2` 的特殊 type

| type | param | 含义 |
| --- | --- | --- |
| `camera_clock` | `yyyy-MM-dd HH:mm:ss` | 同步时间 |
| `Switch_mode` | `nil` | 在录像/拍照之间切换 |
| `default_setting` | `on` | 恢复出厂设置 |
| `wifi_ssid` | 新 SSID | 修改相机热点名；相机随后重启 Wi-Fi |
| `wifi_password` | 新密码 | 修改热点密码 |
| `photo_burstRate` | `off` / `3p` / `5p` / `10p` | 连拍速度；非 `off` 时 `photo_selfTimer` 应为 `off` |
| `photo_selfTimer` | `off` / `2s` / `3s` / `5s` / `10s` / `30s` / `60s` | 自拍延时；非 `off` 时 `photo_burstRate` 应为 `off` |

## 设置

3.0.0 的“相机设置”页面按当前模式加载：

- 录像：`video_resolution`、`video_quality`、`video_stamp`，以及相机支持时的 `video_fov`；
- 拍照：`photo_size`、`photo_burstRate`、`photo_selfTimer`、`photo_stamp`；
- 通用：`Loop_Record`、`Beep`、`TV_Mode`、`Language`，以及相机支持时的 `Status_LED`。

`msg 9` 的 `options` 可能以字符串形式返回 JSON 数组；`permission` 不是 `settable` 时页面只显示不能修改。

原始资源中的选项值：

- `video_quality`：`sfine` / `fine` / `normal`；
- `video_stamp`、`photo_stamp`：`off` / `date` / `time` / `date/time`；
- `Loop_Record`：`off` / `60s` / `120s` / `180s` / `300s`；
- `TV_Mode`：`NTSC` / `PAL`；
- `Language`：`language_chs`、`language_cht`、`language_eng`、`language_rus`、`language_ger`、`language_jap`、`language_fre`、`language_ita`、`language_spa`、`language_por`；
- 连拍和自拍：见 `msg 2` 特殊 type。

`photo_mode` 出现在 `msg 3` 的设置结果中；原始相机在录像模式下返回 `No in photo mode!`，其他值视为拍照模式。3.0.0 用它推导当前模式。

## 文件与媒体

### 相机文件系统

根目录：`/tmp/SD0/moka/`。

`msg 1282` 返回 `listing`，每个元素是一个 `{ "名称": "attrs" }` 对象。名称以 `/` 结尾表示文件夹；原始 APK 会在文件列表中过滤 `_thm.mp4` / `_thm.MP4` 缩略图伴生文件。文件写入路径为：

```
/tmp/SD0/moka/<folder>/<file>
```

HTTP 下载地址为：

```
http://192.168.42.1/SD/moka/<folder>/<file>
```

相机不提供缩略图 HTTP 接口，`attrs` 中前 19 位通常是 `yyyy-MM-dd HH:mm:ss` 时间；3.0.0 用它在本地生成视频缩略图或排序。

### 下载

下载使用 OkHttp，SocketFactory 绑定相机网络；响应体直接写入 MediaStore 的 `DCIM/Mokacam`，不经过中间私有文件。前台服务 `DownloadService`（`dataSync`）显示当前文件与进度。下载完成的条目会出现在“本地”相册中。

### 实时取景

RTSP 地址为 `rtsp://192.168.42.1/live`。原始 APK 通过 Media3/ExoPlayer 的 RTSP 播放器播放。3.0.0：

1. 先以默认 RTP over UDP 启动；
2. 播放器报错时自动切换到 `setForceUseRtpTcp(true)` 重新创建播放器；
3. 再次失败时显示错误页，允许手动重试；
4. 为 RTSP 工厂设置相机网络 SocketFactory，同时保留进程绑定。

### 固件升级

原始 APK 的升级顺序（`AeeCameraSettingActivity` 与 `service/g`、`service/o`）以及 3.0.0 的实现：

1. 发送 `msg 1283`，`param=/tmp/SD0`；
2. 取得手机在相机 Wi-Fi 上的 IPv4 地址；
3. 发送 `msg 261`，`param=<手机 IP>`，`type=TCP`；
4. 发送 `msg 1286`，`param=firmware.bin`，额外字段：
   - `offset = 0`
   - `size = 文件字节数`
   - `md5sum = MD5(file)`，按原始 Java `BigInteger(1, digest).toString(16)` 生成（**可能省略前导 0**）
5. 延时约 880 ms 后，连接 `192.168.42.1:8787`，把固件文件原始字节写入 Socket；
6. 等待约 5.8 s，发送 `msg 8` 重启相机；
7. 断开连接并解除网络绑定。

3.0.0 在固件上传期间禁用返回；应用侧不等待 HTTP 响应，而是按原始 APK 的时序继续重启流程。升级前会提示只使用官方固件。

## 错误与状态

- token 失效：`rval=-4`，重新 `msg 257` 后重试原命令一次；
- SD 卡已满：`rval=-17`，界面显示“SD 卡已满”；
- 无 SD 卡：`rval=-30`；
- 网络错误分类：未找到相机网络、TCP 超时、连接被拒绝、握手失败、连接关闭、请求超时、协议解析失败、I/O 错误、未知错误；
- 断线：读取线程结束、网络状态丢失或主动断开时，仓库会取消轮询、解除进程网络绑定并清空当前会话状态。

## 实现注意事项

- 命令请求在客户端串行化，避免与轮询/实时取景争用同一个响应；
- 异步事件（如 `msg 1798`）与请求响应共用 7878 连接；客户端按 `msg_id` 匹配待处理请求，其余事件进入事件流；
- 时长轮询默认 4 秒；循环录像模式下，计时器每次轮询向相机读取 `msg 515`，避免本地计时漂移；
- 拍照等待：单拍约 2.8 秒，连拍约 7 秒，自拍延时为设置的秒数；
- `msg 4`、`msg 2(default_setting=on)`、`wifi_ssid`/`wifi_password` 成功后，仓库会在相机重启/断开前完成必要清理（使用不可取消上下文），避免界面提前退出导致绑定残留。

## 参考

- 原始 APK：`AEE Mokacam_1.08.apk`（SHA-256 见上）
- 反编译资源：`apktool-out`；Java 源码恢复：`jadx-out`
- 关键原始类：`com.aee.zone.service.a`、`o`、`g`、`h`、`com.aee.zone.activity.AeeCameraSettingActivity`

本文件只描述与实现相关的协议事实；原始 APK 的商标、法律文本和资源归其权利人所有。
