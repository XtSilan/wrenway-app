# Wrenway App 架构

## 1. 目标

把 Wrenway 客户端从旧的暖色手绘 UI 迁移到 `KernelSU-Style-UI-Kit` 的 Miuix / Material 体系，同时保留 Wrenway 的账号、设备、订阅和更新能力。

约束：

- 首页保留 UI kit 原样。
- 设置页功能一个不差。
- “组件库”Tab 改为“设备”Tab。
- 设备卡片、详情页、订阅流程全部使用 Miuix 原版组件。
- Material 界面风格必须可用。
- 只维护 app，不碰控制面。

## 2. 模块图

```text
:app
 ├─ :feature:auth      登录 / 注册 / 找回密码
 ├─ :feature:devices   设备列表 / 设备详情 / 添加设备 / 订阅
 ├─ :core:designsystem 主题 + 共享 UI + 共享字符串
 ├─ :core:data         仓库 / 缓存 / 更新 / 依赖图
 ├─ :core:auth         Token / AuthManager
 ├─ :core:network      HTTP + DTO
 └─ :core:model        领域模型
```

依赖方向单向：`app -> feature -> core`。`core:designsystem` 不反向依赖业务。

## 3. 启动与登录

```text
WrenwayApplication.onCreate()
  ├─ WrenwayGraph.initialize(context, BuildConfig.VERSION_CODE)
  ├─ 读取 settings.check_update（默认 true）
  └─ 若开启：updateRepository.check(auto = true)

MainActivity
  ├─ 读取主题 / UI 风格 / 模糊 / 悬浮底栏 / 手势设置
  ├─ authManager.hasSession()
  │    ├─ false -> LoginScreen
  │    └─ true  -> NavDisplay
  └─ 订阅 authManager.unauthorizedEvents：401 后回到登录页
```

登录成功后写入 `EncryptedSharedPreferences`（`wrenway_auth`）。刷新 token 串行化，避免单次 refresh token 被并发消费。

## 4. 主题

沿用 UI kit：

- `TemplateTheme(appSettings, uiMode)` 根据 `settings.ui_mode` 选择 `MiuixTemplateTheme` 或 `MaterialTemplateTheme`。
- 强调色、色彩风格、色彩标准、Monet、AMOLED 全部由 `ColorPaletteScreen` 控制。
- `LocalUiMode`、`LocalColorMode`、`LocalEnableBlur`、`LocalEnableFloatingBottomBar` 等 CompositionLocal 由 `MainActivity` 提供。
- 共享组件在 Miuix 模式使用 Miuix 组件，在 Material 模式使用 Material3 组件。

## 5. 设备列表

### 数据

`DevicesViewModel`（Activity 作用域）：

```kotlin
ensureLoaded()  // 首次进入设备 Tab 时触发一次
refresh()       // 下拉刷新 / 手动刷新
moveDevice()    // 本地排序
renameDevice()  // PUT agent_name
deleteDevice()  // DELETE
```

缓存策略：

- `loadedOnce` 在首次成功 `loadAll()` 后置 true。
- 切换 Tab 回来不会重新请求。
- 下次冷启动第一次进入设备 Tab 才重新请求。
- 设备顺序保存在 `wrenway_devices.order`，刷新后按本地顺序重排，新设备追加到末尾。

### 卡片

- 2 列 `LazyVerticalGrid`，间距 12dp。
- `aspectRatio(521f / 375f)`：对应 414ppi 下 521x375px（约 3.2cm x 2.3cm），不写死像素。
- 内容只有 3 个元素：
  1. 左上角 30dp SVG 图标（Windows / Linux）。
  2. Agent 名称（主标题）。
  3. 设备名称（副标题）+ 右侧状态文字。
- 状态文字：在线 / 离线 / 异常 / 连接中，不使用彩色圆点。
- 无统计卡片、无“全部设备”等介绍标题。

### 手势

- 单击：进入设备详情路由。
- 长按后松手：底部动作表（重命名 / 删除设备）。
- 长按后拖动：按格子换算目标 index，调用 `moveDevice(from, to)`，持久化顺序。
- 拖拽使用 `detectDragGesturesAfterLongPress`，未超过 10dp 视为长按菜单。

### SVG 图标

- `assets/device-icons/windows.svg`、`linux.svg`。
- `DeviceIcons` 用 AndroidSVG 渲染为小 bitmap 并缓存。
- 根据 `kind/hostname/agentName` 是否包含 `linux` 选择 Linux 图标，否则 Windows。
- 深色模式下 Linux 黑色图标会 tint 成 `onSurface`，避免不可见。

## 6. 设备详情

路由：`Route.DeviceDetail(deviceId)`。

- 顶栏标题 = Agent 名称（进入设备后更新）。
- 顶栏右上角 `+`：新增订阅。
- 信息卡：设备型号（hostname）、Agent 名称、Agent 版本、设备 ID。
- 下方订阅卡片：名称、已用 / 总量、状态。
- 点击订阅卡片：订阅详情（二维码 + 链接 + 复制 + Clash）。
- 新订阅创建成功后自动弹出同款详情弹层。

订阅创建表单：

- 名称。
- 流量：无限制 / 100GB / 自定义 GB。
- 上传 / 下载限速：Mbps，0 = 不限速。

订阅详情：

- 二维码由 ZXing 生成。
- 复制链接：系统剪贴板 + Toast。
- 在 Clash 打开：`clash://install-config?url=...&name=...`。

## 7. 添加设备

顶栏 `+` 打开 `AddDeviceSheet`：

- LAN 发现：UDP 42811，解析 `magic=wrenway-agent` 广播。
- 扫码：ZXing embedded，支持 `wrenway://pair?...` 与 `wrenway://login?...`。
- 手动配对：选设备 → 6 位配对码 → Agent 名称 → claim。
- 二维码登录：`/api/v1/qr/sessions/{id}/approve`。

## 8. 更新

```text
AppUpdateRepository
  ├─ check(auto)
  │    ├─ GET https://api.github.com/repos/XtSilan/wrenway-app/releases/latest
  │    ├─ tag vX.Y.Z -> versionCode = major*10000 + minor*100 + patch
  │    ├─ SHA-256 来自 asset digest 或 .apk.sha256
  │    ├─ versionCode > 当前版本 且 != 跳过版本 -> release
  │    └─ auto=false 时 visible=true，用于关于页反馈
  ├─ startUpdate()
  │    ├─ AppUpdater.download：Range 续传、SHA-256 校验、单一 APK
  │    └─ AppUpdater.install：FileProvider + 未知来源权限 + 标记待安装
  └─ skipUpdate()/dismiss()

启动时 AppUpdater.cleanupOnStart()：删除已标记待安装的 APK 与旧版本残留，最多保留一个包。
```

入口：

- 首页更新卡：`HomeViewModel` 观察 `updateRepository.state`，点击直接下载安装。
- 设置“检查更新”开关：开启时立即检查；启动时也检查。
- 关于页“检查更新”：手动检查，展示检查中 / 已是最新 / 错误 / 新版本弹窗。

## 9. 资源与本地化

- `app`：首页、设置、关于、主题、权限、应用名、图标。
- `core:designsystem`：共享组件字符串（确认、处理中、搜索、日志等）。
- `feature:auth`：登录相关字符串。
- `feature:devices`：设备 / 订阅相关字符串。
- 支持 `en`、`zh-rCN`、`zh-rTW`、`zh-rHK`。

## 10. 构建

- AGP 9.4.1，Kotlin 2.4.20（AGP 内置 Kotlin），Compose BOM 2026.09.00，Miuix 0.9.4。
- compileSdk / targetSdk 37，minSdk 31。
- 本地 SDK：`D:\ProgramData\AndroidSDK`。
- 无 CI；本地 `assembleDebug` / `assembleRelease`。
