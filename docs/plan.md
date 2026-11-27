# 任务与落地记录

## P0 仓库与骨架

- [x] `git init`，remote 指向 `https://github.com/XtSilan/wrenway-app.git`
- [x] 从 `kernelsu-style-ui-kit` 迁移 Gradle Wrapper、Miuix 主题、共享组件
- [x] 分层：`app` / `core:*` / `feature:*`
- [x] 移除 Gallery（组件库）页面
- [x] 本地 SDK 指向 `D:\ProgramData\AndroidSDK`

## P1 核心能力

- [x] `core:model` 领域模型
- [x] `core:network` OkHttp + kotlinx.serialization Wrenway API
- [x] `core:auth` EncryptedSharedPreferences + refresh 单飞
- [x] `core:data` Repository + 内存缓存 + `WrenwayGraph`
- [x] `AppUpdater`：续传、SHA-256、FileProvider 安装
- [x] `AppUpdateRepository`：自动 / 手动检查、跳过版本

## P2 UI

- [x] 登录 / 注册 / 找回密码（Miuix + Material）
- [x] 底部 Tab：首页 / 设备 / 设置
- [x] 首页保持 UI kit 原样，仅更新数据源
- [x] 设置保持全部功能（主题、风格、语言、模糊、悬浮底栏、手势、缩放、日志、关于）
- [x] 设备 Tab：2 列卡片、521:375 比例、Windows/Linux SVG
- [x] 设备 Tab：下拉刷新、首次进入刷新、切换 Tab 不刷新
- [x] 设备卡片：单击进详情、长按菜单、长按拖拽排序
- [x] 设备详情：标题更新、设备信息、订阅卡片、右上角新增订阅
- [x] 新增订阅：名称 / 流量 / 限速
- [x] 订阅详情：二维码 / 复制链接 / 在 Clash 打开
- [x] 添加设备：LAN 发现 / 扫码 / 配对码 / 二维码登录
- [x] 关于：Wrenway logo、版本、GitHub 仓库、检查更新
- [x] 检查更新开关：开 = 自动检查，关 = 不检查

## P3 验证

- [x] `:app:assembleDebug`
- [x] `:app:assembleRelease`
- [x] `:app:testDebugUnitTest`
- [x] MuMu Android 12（API 32）安装并启动
- [x] Miuix 登录 / 注册 / 找回密码截图验证
- [x] Material 登录页截图验证
- [ ] 使用真实账号验证设备列表 / 详情 / 订阅 / 扫码（需要测试账号）

## 待办 / 已知项

- Geetest 428 行为验证尚未接入。
- 订阅编辑、删除、重置流量接口已封装，UI 入口按当前需求未加。
- 拖拽排序只保存在本地。
- 低版本 Android 的悬浮底栏兼容性由 UI kit 上游决定。
