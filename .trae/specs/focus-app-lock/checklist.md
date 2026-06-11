# Focus App - 验证清单

本清单用于逐项验证「专注」Android 应用的实现完整性和正确性。
所有项目需在最终验收时标记为已验证（[x]）。

---

## 一、构建与基础配置

- [ ] 检查 `gradle/libs.versions.toml` 是否正确添加了 lifecycle、datastore-preferences、constraintlayout 依赖
- [ ] 检查 `app/build.gradle.kts` 是否正确引入所有依赖，viewBinding 配置（如使用）正确
- [ ] 使用指定 JDK 路径 `D:\Android\Android Studio\jbr` 执行 `gradlew clean assembleDebug` 构建成功，生成 `app-debug.apk`
- [ ] `gradlew testDebugUnitTest` 所有单元测试通过（WhitelistRepository、FocusHistoryRepository、FocusSession 模型等）
- [ ] 包结构检查：存在 `data/`, `service/`, `ui/permissions/`, `ui/home/`, `ui/lock/`, `ui/whitelist/`, `ui/history/`, `ui/summary/`, `model/`, `util/` 等目录
- [ ] 全局 `FocusApp` Application 类已创建并在 AndroidManifest 中注册 `android:name`

---

## 二、AndroidManifest & 权限

- [ ] 声明了 `FOREGROUND_SERVICE` 权限
- [ ] 声明了 `FOREGROUND_SERVICE_SPECIAL_USE` 权限（targetSdk 34+）
- [ ] 声明了 `WAKE_LOCK` 权限
- [ ] 声明了 `VIBRATE` 权限
- [ ] 声明了 `POST_NOTIFICATIONS` 权限（targetSdk 33+）
- [ ] 声明了 `SYSTEM_ALERT_WINDOW` 权限
- [ ] 声明了 `PACKAGE_USAGE_STATS` 权限（带 `tools:ignore`）
- [ ] 声明了 `QUERY_ALL_PACKAGES` 权限（读取已安装应用列表）
- [ ] 所有 Activity 正确声明（PermissionGuideActivity / MainActivity / LockActivity / WhitelistActivity / HistoryActivity / SummaryActivity），并设置了正确的 theme / launchMode
- [ ] FocusForegroundService 正确声明，含 `foregroundServiceType` 属性
- [ ] FocusAccessibilityService 正确声明：包含 `BIND_ACCESSIBILITY_SERVICE` 权限、`intent-filter`、`meta-data` 指向 `res/xml/accessibility_service_config.xml`
- [ ] MainActivity 或 PermissionGuideActivity 有 `LAUNCHER` category（入口 Activity）

---

## 三、权限引导（AC-9）

- [ ] 首次启动时进入 PermissionGuideActivity，而非直接进入首页
- [ ] 引导页展示三项权限卡片：无障碍服务、使用情况访问、显示在其他应用上层
- [ ] 每个权限卡片有「去开启」按钮，点击跳转正确的系统设置页
- [ ] 返回应用后（onResume），权限状态正确刷新显示（未开启 → 已开启）
- [ ] 三项权限全部开启前，「开始使用 / 完成」按钮置灰不可点击
- [ ] 全部开启后点击「开始使用」→ 正确跳转 MainActivity
- [ ] 已完成引导后，杀掉进程重启 → 直接进入 MainActivity，不经过引导页
- [ ] 在系统设置中手动关闭某项权限后重启应用 → 自动跳转回引导页，高亮缺失的权限项

---

## 四、白名单管理（AC-5）

- [ ] 首次启动时默认白名单初始化成功：包含多个常见拨号器包名（com.android.dialer 等）+ 本应用包名
- [ ] 白名单页（WhitelistActivity）展示用户已安装的第三方应用列表（含图标、名称、包名、复选框）
- [ ] 默认白名单项显示为已勾选 + 复选框置灰（不可取消），并提示「默认白名单不可移除」
- [ ] 用户勾选/取消勾选非默认应用后，点击保存按钮 → 配置正确持久化
- [ ] 杀进程重启后，白名单配置保持不变
- [ ] `WhitelistRepository.isInWhitelist(pkg)` 方法对于默认项始终返回 true
- [ ] 单元测试通过：添加、移除、查询、默认项保护逻辑全部正确

---

## 五、核心服务（AC-2, AC-3, AC-6, AC-12）

### FocusAccessibilityService
- [ ] `res/xml/accessibility_service_config.xml` 配置正确（监听 `typeWindowStateChanged` 等）
- [ ] 服务正确监听 `TYPE_WINDOW_STATE_CHANGED` 事件
- [ ] 获取当前前台包名后，查询 WhitelistRepository，不在白名单时触发拦截逻辑
- [ ] 拦截逻辑具备时间窗口限流，避免快速连续启动 LockActivity
- [ ] 静态方法 `isServiceEnabled(context)` 能正确检测服务运行状态

### FocusForegroundService
- [ ] `onCreate` 中创建了通知渠道（Android O+），ID 正确
- [ ] 使用 `startForeground()` 启动为前台服务，通知显示正确
- [ ] 内部持有倒计时器，每秒 tick 正确更新剩余时间
- [ ] 倒计时结束时：更新历史记录为已完成 → 播放提示音/震动 → 停止服务 → 跳转 SummaryActivity
- [ ] 持有 WakeLock（PARTIAL_WAKE_LOCK），锁屏时 CPU 保持运行
- [ ] 通知 Action「停止专注」PendingIntent 配置正确

### FocusServiceManager
- [ ] 暴露 `isFocusing`, `currentRemainingTimeMillis`, `currentSession` 三个 LiveData，观察者能收到正确更新
- [ ] `startSession(duration)` 正确启动前台服务、初始化 FocusSession、开始计时
- [ ] `stopSession(isCompleted)` 正确停止服务、保存历史记录、清理状态

### 前台应用拦截（AC-3）
- [ ] 专注期间，点击 Home 键回到桌面 → 立即被覆盖回 LockActivity
- [ ] 专注期间，打开最近任务切换到其他应用 → 目标应用打开后 < 1 秒被 LockActivity 覆盖
- [ ] 专注期间，点击通知栏跳转到其他应用 → 同样被拦截
- [ ] 专注期间，打开默认白名单中的电话应用 → 正常打开不被拦截

### 服务异常恢复（AC-12）
- [ ] 专注模式下，模拟无障碍服务被系统回收（开发者选项 - 正在运行的服务中停止）
- [ ] 返回应用时正确检测到服务未运行，弹窗提示用户重新开启，并提供跳转按钮

---

## 六、首页 & 时长选择（AC-1, AC-2）

- [ ] 顶部标题「专注当下」，右上角白名单入口、历史记录入口按钮存在且跳转正确
- [ ] 中部大倒计时显示区域：未选择时长时显示提示文字
- [ ] 三个快捷按钮（25/45/60 分钟）点击后，选中态高亮，中间显示对应 `00:25:00` 格式
- [ ] 自定义时长输入控件，允许 5-240 分钟范围
- [ ] 输入 3 分钟（<5）或 300 分钟（>240）→ Toast 提示并禁止启动
- [ ] 未选择时长时，「开始专注」按钮置灰不可点击
- [ ] 选择时长后点击「开始专注」→ 弹出二次确认弹窗 → 确认后正确启动专注模式
- [ ] 专注模式运行中返回首页 → 按钮变为「查看专注中」，点击跳转 LockActivity

---

## 七、锁定遮罩页（AC-3, AC-4, AC-6, AC-8）

- [ ] 全屏深色背景，沉浸式状态栏无 ActionBar
- [ ] 大字号 HH:MM:SS 剩余时间显示，每秒更新
- [ ] 进度圆环 / ProgressBar 随时间推进，从 0% 到 100%
- [ ] 中部鼓励文字随机或定时切换
- [ ] 「📞 电话」按钮点击 → 调起系统拨号盘（Intent.ACTION_DIAL），正常打开不被拦截
- [ ] 「🆘 紧急联系人」按钮点击 → 弹出紧急号码选择（110/120/119/122）或调起系统紧急界面 → 拨号正常
- [ ] 按返回键 → 无响应，不退出锁定页
- [ ] 按 Home → 被覆盖回锁定页
- [ ] 「紧急退出」按钮点击流程：
  - 第 1 次 → 弹窗提示「还需点击确认 2 次」
  - 第 2 次 → 弹窗提示「还需点击确认 1 次」
  - 第 3 次 → 弹窗最终确认「确定终止本次专注？」
  - 确认后 → 调用 stopSession(false) → 跳转 SummaryActivity → 历史记录标记为中途放弃
- [ ] 紧急退出计数具备防抖（短时间快速点击不计入多次）

---

## 八、通知 & 总结页（AC-6, AC-7）

### 通知
- [ ] Android 13+ 首次启动正确请求 `POST_NOTIFICATIONS` 运行时权限
- [ ] 专注中通知栏存在常驻通知，不可滑动删除（`setOngoing(true)`）
- [ ] 通知标题「专注中」，内容显示剩余时间，每 5 秒更新一次
- [ ] 点击通知本体 → 跳转 LockActivity
- [ ] 通知上「停止专注」Action 按钮 → 跳转 LockActivity 并自动弹出停止确认弹窗
- [ ] 专注结束后通知自动移除

### 总结页（SummaryActivity）
- [ ] 专注正常完成 → 显示大勾号 + 「太棒了！」+ 本次专注完整时长
- [ ] 中途放弃（紧急退出）→ 显示叹号 + 「本次专注未完成」+ 已专注时长 / 总时长
- [ ] 显示本次时间区间（开始时间 - 结束时间）
- [ ] 「返回首页」按钮点击 → 返回 MainActivity（清空返回栈）
- [ ] 专注结束时有提示音（RingtoneManager）+ 震动（Vibrator）

---

## 九、历史记录页（AC-10）

- [ ] 首页右上角点击历史记录入口 → 正确跳转 HistoryActivity
- [ ] 列表按开始时间倒序排列（最新记录在顶部）
- [ ] 每行显示：状态图标（✓ 绿色 / ✗ 红色）、日期时间、时长 + 状态文字
- [ ] 底部显示总专注次数、累计专注小时数统计
- [ ] 无记录时显示空状态提示
- [ ] 右上角菜单「清空全部」→ 二次确认弹窗 → 确认后列表清空
- [ ] （如实现）长按单条记录 → 确认删除单条记录
- [ ] 杀进程重启应用 → 历史记录完整保留
- [ ] FocusHistoryRepository 单元测试通过：添加、查询、清空逻辑正确

---

## 十、端到端整体流程验收

以下流程需在真实设备或模拟器上完整走通一次：

- [ ] 全新安装应用 → 进入权限引导页
- [ ] 依次开启无障碍服务、使用情况访问、悬浮窗权限 → 进入首页
- [ ] 首页点击白名单入口 → 白名单页默认电话项已勾选置灰 → 添加「短信」应用到白名单 → 保存返回
- [ ] 首页选择 5 分钟（测试短时长）→ 点击「开始专注」→ 二次确认 → 锁定页显示 00:05:00
- [ ] 锁定页显示后，按 Home → 回到桌面 → <1秒被覆盖回锁定页
- [ ] 锁定页点击「电话」→ 打开系统拨号盘 → 按返回键 → 回到锁定页
- [ ] 锁定页点击「短信」（需先把短信加到白名单，并在锁定页添加白名单入口按钮或通过快捷方式打开）→ 短信正常打开不被拦截
- [ ] 点击紧急退出 3 次 → 第 3 次确认后成功退出 → 跳转总结页显示「中途放弃」+ 已专注时长
- [ ] 总结页返回首页 → 进入历史记录页 → 列表显示 1 条放弃记录
- [ ] 重新开始 1 分钟专注 → 等待倒计时结束 → 听到提示音震动 → 自动跳转总结页显示「太棒了！」+ 1 分钟
- [ ] 历史记录页显示 2 条记录（放弃 + 完成），顺序正确
- [ ] 下拉通知栏在专注中可见常驻通知，每 5 秒更新时间
- [ ] 杀进程重启 → 直接进入首页 → 历史记录仍存在 → 白名单配置仍存在

---

## 十一、代码质量 & 规范

- [ ] 所有源码文件使用 Kotlin，无 Java 代码
- [ ] 遵循 MVVM 分层：UI（Activity）→ ViewModel → Repository，无跨层直接调用
- [ ] 使用协程处理异步任务（IO 读写、应用列表加载等）
- [ ] 无内存泄漏风险：Service 中注册的广播/观察者在 onDestroy 中正确注销，WakeLock 正确释放
- [ ] 字符串资源全部定义在 strings.xml 中，无硬编码中文
- [ ] 颜色资源定义在 colors.xml 中，Material 主题（themes.xml）配置正确
- [ ] 无障碍服务配置 xml 中明确说明了服务用途（无隐私收集声明）
- [ ] 代码无 TODO/FIXME 遗留未处理的关键问题
