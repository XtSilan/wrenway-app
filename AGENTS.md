# AGENTS.md

本文件约束 `wrenway-app` 仓库。该仓库只维护 Wrenway Android 客户端，不包含控制面、Agent、官网或管理后台。

## 1. 项目定位

Wrenway 客户端的 Next 重构版本：

- UI 基座来自 `KernelSU-Style-UI-Kit`（Compose + Miuix）。
- 业务来自 Wrenway 控制面 `https://wren.rqyun.com.cn/api/v1`。
- 旧的 Wrenway 客户端 UI 页面不再保留；除本文件列出的保留页面外，所有页面按 Miuix 组件库重写。
- 首页（Home Tab）保持 UI kit 原样，不改布局与内容。
- 设置页保留 UI kit 的全部内容与功能（主题、界面风格、语言、模糊、悬浮底栏、手势、页面缩放、发送日志、关于）。
- “组件库”Tab 改为“设备”Tab。

## 2. 不可破坏的约束

1. **严格复用 Miuix 组件。**
   - 卡片、输入框、按钮、弹窗、底部弹层、顶栏、下拉刷新优先使用 `top.yukonga.miuix.kmp.*`。
   - 不自行绘制 Miuix 已有的组件；Material 模式下使用 Material3 对应组件。
   - 主题背景色、强调色、字体层级沿用 UI kit 的 `TemplateTheme`，不要另起一套配色。

2. **首页不动。**
   - `app/src/main/java/com/wrenway/app/ui/screen/home` 的布局和内容保持原样。
   - 仅允许把更新数据源从 GitHub 旧仓库改为 Wrenway `/api/v1/app/latest`；当前 App 更新检查已改为 GitHub Release latest（`XtSilan/wrenway-app`）。

3. **设备卡片只有 3 个元素。**
   - 左上角设备 SVG 图标（Windows / Linux），尺寸小、留边距。
   - 底部主标题：Agent 名称。
   - 底部副标题行：设备名称 + 右侧在线状态文字。
   - 禁止彩色圆点表示在线状态；禁止“在线 X 台 / 离线 Y 台”等统计卡片或介绍标题。
   - 2 列网格，卡片宽高比固定 `521:375`，使用 `aspectRatio(521f / 375f)`，不要写死像素。

4. **设备/订阅数据必须来自控制面。**
   - 设备列表、订阅、配对、重命名、删除、创建订阅全部走 `WrenwayApi`。
   - 不允许在客户端伪造隧道、端口、订阅链接。
   - Agent 令牌、用户密码、Reality 私钥、FRP token 不得出现在日志、UI 或提交中。

5. **登录是硬门槛。**
   - 设备/订阅接口需要登录；未登录时展示 `feature:auth` 的登录页。
   - Token 存 `EncryptedSharedPreferences`；刷新 token 单飞，只有服务端明确拒绝（400/401）才清会话。

6. **设备页缓存策略。**
   - 每次进程启动后，第一次进入设备 Tab 拉取一次设备与订阅。
   - 之后切换 Tab 回来不自动刷新；下拉刷新可强制刷新。
   - 详情页使用同一份缓存，不在每次进入时重复请求。
   - 设备顺序保存在本地 SharedPreferences（`wrenway_devices.order`）。

7. **更新。**
   - 设置里的“检查更新”开关控制自动检查：开 = 启动时检查，关 = 不自动检查。
   - 关于页提供手动“检查更新”；发现新版本后可下载并安装。
   - 更新检查走 GitHub `releases/latest`，要求仓库为 public、tag 形如 `vX.Y.Z`。
   - APK 下载必须校验 SHA-256，安装走 `FileProvider`。
   - 更新包生命周期：最多保留一个 APK；点击安装后标记，下次启动自动删除；新版本下载前清理旧包。
   - GitHub Actions 只在推送 tag 时构建并上传 APK 到 Release，不负责部署。

8. **只动 app。**
   - 不修改控制面、Agent、官网、管理后台、部署脚本。
   - CI 只做构建、测试和 Release 上传，不做部署。
   - 版本号 `1.1.0` / `10100`，版本规则与 Wrenway 控制面一致：`major*10000 + minor*100 + patch`。

## 3. 目录与职责

| 路径 | 职责 |
|---|---|
| `app` | 应用壳：MainActivity、导航、登录门禁、首页、设置、关于、主题设置、权限页、资源 |
| `core:model` | 纯数据模型：Device、Subscription、AppRelease、User 等 |
| `core:network` | OkHttp + kotlinx.serialization 的 Wrenway API、DTO、错误解析、TokenProvider |
| `core:auth` | TokenStore、EncryptedTokenStore、AuthManager、refresh 单飞 |
| `core:data` | WrenwayRepository、内存缓存、AppUpdater、AppUpdateRepository、WrenwayGraph |
| `core:designsystem` | TemplateTheme、Miuix/Material 主题、共享组件、弹窗、Markdown、工具、共享字符串 |
| `feature:auth` | 登录 / 注册 / 找回密码，Miuix + Material 双实现 |
| `feature:devices` | 设备列表、卡片、排序、添加设备、设备详情、订阅创建与详情、二维码 |

依赖方向：`app -> feature -> core`。`core:designsystem` 不依赖业务模块。

## 4. 构建与验证

```powershell
# SDK
# local.properties: sdk.dir=D:\\ProgramData\\AndroidSDK

.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:assembleRelease
```

- Debug APK：`app/build/outputs/apk/debug/Wrenway_v1.1.0_10100-debug.apk`
- Release APK：`app/build/outputs/apk/release/Wrenway_v1.1.0_10100-release.apk`
- 本地设备：`adb connect 127.0.0.1:5555`（MuMu / 模拟器）。
- 低版本 Android 上悬浮底栏可能失效，这是已知兼容性问题；高版本正常。

## 5. 关键业务契约

### 登录

- `GET /api/v1/auth/runtime`：注册开关、注册字段、是否邮箱验证。
- `POST /api/v1/auth/login`、`/register`、`/refresh`、`/logout`。
- `POST /api/v1/auth/email-code`、`/password/forgot`、`/password/verify`、`/password/reset`。
- 428 行为验证（Geetest）暂未在客户端实现；服务端开启时登录会返回可读错误。

### 设备

- `GET /api/v1/devices`
- `PUT /api/v1/devices/{id}`：改名只传 `agent_name`，`name` 保持空串。
- `DELETE /api/v1/devices/{id}`
- `POST /api/v1/devices/{id}/agent/update`

### 订阅

- `GET /api/v1/subscriptions`
- `POST /api/v1/devices/{deviceId}/subscriptions`
- `GET /api/v1/pair/sessions/{id}`、`POST /touch`、`POST /claim`
- `POST /api/v1/qr/sessions/{id}/approve`

### 更新

- `GET https://api.github.com/repos/XtSilan/wrenway-app/releases/latest` → `tag_name`（`vX.Y.Z`）与 assets（`.apk`、`.apk.sha256`）。
- 版本号由 tag 计算：`major*10000 + minor*100 + patch`。
- 自动检查开关：SharedPreferences `settings.check_update`，默认 `true`。
- 关于页手动检查会忽略“跳过此版本”。

## 6. 修改流程

1. 改 UI 前先确认是否已有 Miuix 组件；能用组件就不写自绘。
2. 改数据契约时同步：
   - `core/network` DTO
   - `core/data` 映射
   - `core/model`
   - 相关 UI
3. 改设备卡片时保持 3 元素、2 列、`521:375` 比例、无彩色状态点。
4. 改更新逻辑时同时验证：
   - 开关关闭时不请求 GitHub Release
   - 开关打开时启动检查
   - 关于页手动检查
   - SHA-256 校验与安装
5. 提交前至少跑 `:app:assembleDebug` 与 `:app:testDebugUnitTest`。

## 7. 已知限制

- Geetest 行为验证未接入；控制面开启 428 时只能提示错误。
- 设备 SVG 使用 AndroidSVG 在运行时渲染；Linux SVG 路径较多，首次渲染有一次性开销。
- 拖拽排序为本地顺序，服务端不保存顺序。
- 订阅编辑/删除/重置流量接口已在 `core:network` 暴露，但当前 UI 只实现创建与查看；按需求暂不加入入口。
- 首页“了解更多”链接已改为 `https://github.com/XtSilan/wrenway-app`。
- 低版本 Android 的悬浮底栏/模糊效果可能不完整，属于 UI kit 上游兼容性范围。
