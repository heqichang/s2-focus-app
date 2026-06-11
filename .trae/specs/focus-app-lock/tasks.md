# Focus App - 实现计划任务清单

## 任务依赖关系图（参考）
Task1(基础架构配置) → Task2(权限引导页) → Task3(数据层 & 白名单管理) → Task4(无障碍服务 & 前台服务) → Task5(首页 & 计时器) → Task6(锁定遮罩页) → Task7(通知 & 结束总结) → Task8(历史记录页) → Task9(构建验证 & 整体联调)

---

## [x] Task 1: 项目基础架构与依赖配置
- **Priority**: P0
- **Depends On**: None
- **Description**: 
  - 在 `gradle/libs.versions.toml` 中添加缺失依赖：lifecycle-viewmodel-ktx, lifecycle-livedata-ktx, datastore-preferences, constraintlayout
  - 更新 `app/build.gradle.kts` 引入新依赖，配置正确的 `buildFeatures`（如需 viewBinding 则开启）
  - 配置全局 Gradle JDK：确保项目 gradle.properties 或 local gradle 配置指向 `D:\Android\Android Studio\jbr`（构建命令中通过 `org.gradle.java.home` 指定）
  - 创建基础包结构：`data/`, `service/`, `ui/`（含子目录 home, lock, permissions, whitelist, history, summary）, `util/`, `model/`
  - 创建全局 Application 类 `FocusApp`，并在 AndroidManifest 中注册
  - 定义核心数据模型：`FocusSession`(id, startTime, endTime, durationMinutes, isCompleted), `WhitelistApp`(packageName, appName, isDefault)
- **Acceptance Criteria Addressed**: AC-11
- **Test Requirements**:
  - `programmatic` TR-1.1: 执行 `$env:JAVA_HOME='D:\Android\Android Studio\jbr'; .\gradlew.bat assembleDebug` 构建成功，无编译错误
  - `programmatic` TR-1.2: 包结构完整，所有新建的 model 数据类可正常序列化/反序列化（简单单元测试）
  - `human-judgement` TR-1.3: 检查 build.gradle.kts，确认新依赖版本与现有版本（Kotlin 2.0.21, AGP 8.11.2）兼容
- **Notes**: viewBinding 建议开启，简化 UI 代码

---

## [x] Task 2: 权限引导页面 (PermissionGuideActivity)
- **Priority**: P0
- **Depends On**: Task 1
- **Description**:
  - 创建 `ui/permissions/PermissionGuideActivity.kt` + 布局 `activity_permission_guide.xml`
  - 三个权限卡片，每项包含：权限名称、说明文字、状态指示器（未开启/已开启）、「去开启」按钮
  - 权限 1：无障碍服务 - 跳转 `Settings.ACTION_ACCESSIBILITY_SETTINGS`，跳转后使用 `AccessibilityManager` 检测服务是否已启用
  - 权限 2：使用情况访问 - 跳转 `Settings.ACTION_USAGE_ACCESS_SETTINGS`，使用 `UsageStatsManager` 检测权限
  - 权限 3：显示在其他应用上层（悬浮窗） - 跳转 `Settings.ACTION_MANAGE_OVERLAY_PERMISSION`，使用 `Settings.canDrawOverlays()` 检测
  - 顶部进度指示器（3 步进度条），底部「下一步/完成」按钮；只有三个权限全部开启后，「开始使用」按钮才可点击，跳转至 MainActivity
  - 在 AndroidManifest.xml 中注册为 LAUNCHER Activity；MainActivity 启动时检查权限，未完成则自动跳转回引导页
  - 权限状态持久化到 DataStore（`allPermissionsGranted` 标志位），下次启动跳过引导
- **Acceptance Criteria Addressed**: AC-9
- **Test Requirements**:
  - `human-judgement` TR-2.1: 首次安装启动 → 进入引导页；逐个点击开启权限 → 每个状态正确更新为「已开启」→ 全部开启后进入首页
  - `human-judgement` TR-2.2: 已开启权限后杀进程重启 → 直接进入首页，不经过引导页
  - `human-judgement` TR-2.3: 手动在系统设置中关闭某项权限 → 下次启动应用自动跳回引导页，并高亮缺失的权限项
- **Notes**: 在 `onResume()` 中重新检测权限状态，确保用户返回应用时立即刷新

---

## [x] Task 3: 数据层 - DataStore 存储 & 白名单管理
- **Priority**: P0
- **Depends On**: Task 1
- **Description**:
  - 创建 `data/FocusPreferencesRepository.kt` 封装 DataStore 操作
  - 存储 Key：
    - `PREFS_ALL_PERMISSIONS_GRANTED` (Boolean)
    - `PREFS_DEFAULT_WHITELIST_INITIALIZED` (Boolean)
    - `PREFS_CURRENT_SESSION_JSON` (String, 可空，存储当前进行中的会话)
  - 创建 `data/FocusHistoryRepository.kt`：使用 `Context.getSharedPreferences` + JSON 数组存储历史会话列表（`Set<String>` 或 Gson 序列化 List），提供 `addSession()`, `getAllSessions()`, `clearAll()` 方法
  - 创建 `data/WhitelistRepository.kt`：白名单存储（Set<String> 存储包名集合），提供 `getWhitelist()`, `addApp(pkg)`, `removeApp(pkg)`, `isInWhitelist(pkg)` 方法
  - 首次启动初始化默认白名单：系统电话常见包名列表 `["com.android.dialer", "com.google.android.dialer", "com.samsung.android.dialer", "com.miui.dialer"]` + 本应用自身包名；标记默认项不可被用户删除
  - 创建 `ui/whitelist/WhitelistActivity.kt` + 布局：
    - 使用 PackageManager 获取已安装应用列表（排除系统核心应用），展示 RecyclerView
    - 每项显示应用图标、名称、包名、复选框；默认白名单项复选框置灰勾选，提示「默认白名单不可移除」
    - 顶部确认按钮保存配置
- **Acceptance Criteria Addressed**: AC-5, AC-10
- **Test Requirements**:
  - `programmatic` TR-3.1: 单元测试 `WhitelistRepository`：添加/移除/查询操作正确，默认项不可删
  - `programmatic` TR-3.2: 单元测试 `FocusHistoryRepository`：添加会话后查询列表正确，包含刚添加的记录
  - `human-judgement` TR-3.3: 打开白名单页 → 勾选 3 个应用保存 → 重启应用 → 再次打开仍保持勾选
  - `human-judgement` TR-3.4: 默认电话应用复选框无法取消勾选
- **Notes**: 已安装应用列表加载使用异步协程，避免阻塞主线程；使用 Glide 或 PackageManager.getApplicationIcon() 显示图标（可先用简单 drawable 占位，后续任务 9 优化）

---

## [x] Task 4: 核心服务 - 无障碍服务 & 前台服务 & 计时器
- **Priority**: P0
- **Depends On**: Task 1, Task 3
- **Description**:
  - 创建 `service/FocusAccessibilityService.kt`，继承 AccessibilityService：
    - 在 `onAccessibilityEvent(event)` 中监听 `TYPE_WINDOW_STATE_CHANGED` 事件，获取当前前台包名 `event.packageName`
    - 通过 `WhitelistRepository` 检查包名是否在白名单中；若不在 → 发送广播 `ACTION_BLOCK_APP` 或使用 EventBus/LiveData 通知拦截
    - 在 Meta-data xml 中声明 `accessibility_service_config.xml`（`res/xml/` 下），配置 `packageNames` 留空（监听所有应用），`accessibilityEventTypes="typeWindowStateChanged"`，`description` 提供服务用途说明
    - 静态辅助方法 `isServiceEnabled(context)` 检测服务是否运行
  - 创建 `service/FocusForegroundService.kt`，继承 Service：
    - `onCreate` 中创建通知渠道 `CHANNEL_ID_FOCUS`，调用 `startForeground()`
    - 内部持有 `CountDownTimer` 或 `Timer` + `Handler`，每秒 tick 更新剩余时间（毫秒级存储）
    - tick 时：① 更新 LiveData/通知文字 ② 持久化当前 session 状态（防止杀进程后丢失进度）
    - 计时结束：发送广播 `ACTION_FOCUS_COMPLETED`，停止服务，更新历史记录
    - 提供 `actionStop` PendingIntent 绑定到通知按钮
    - 添加 `WAKE_LOCK`（`PowerManager.PARTIAL_WAKE_LOCK`）确保 CPU 在锁屏时保持运行
    - 在 AndroidManifest 中注册服务，声明 `FOREGROUND_SERVICE_TYPE_SPECIAL_USE`（Android 14+）和相应权限
  - 创建 `service/FocusServiceManager.kt` 单例：统一管理启动/停止专注会话，对外暴露 `currentRemainingTimeMillis: LiveData<Long>`, `isFocusing: LiveData<Boolean>`, `currentSession: LiveData<FocusSession?>`
  - 拦截处理：收到 `ACTION_BLOCK_APP` 后，立即启动 `LockActivity`（FLAG_ACTIVITY_NEW_TASK | FLAG_ACTIVITY_CLEAR_TOP），覆盖非白名单应用
  - 安全机制：`FocusAccessibilityService` 内部做时间窗口限流，避免快速连续启动 LockActivity
- **Acceptance Criteria Addressed**: AC-2, AC-3, AC-6, AC-12
- **Test Requirements**:
  - `human-judgement` TR-4.1: 启动专注模式 → 下拉通知栏可见常驻通知，每秒更新剩余时间
  - `human-judgement` TR-4.2: 启动专注后，尝试打开微信/浏览器/设置等 → 1 秒内返回锁定页，连续测试 10 次不同应用
  - `human-judgement` TR-4.3: 专注模式下按 Home → 返回桌面 → 立即被锁定页覆盖回来
  - `human-judgement` TR-4.4: 在开发者选项中手动「停止服务」模拟系统回收 → 重新操作应用应检测到服务未运行并提示（AC-12，可在首页检查逻辑中体现）
- **Notes**: CountDownTimer 内部使用 Handler，务必在主线程创建；锁屏情况下确保唤醒锁正确获取与释放

---

## [x] Task 5: 首页 (MainActivity) - 时长选择 & 启动专注
- **Priority**: P0
- **Depends On**: Task 2, Task 3, Task 4
- **Description**:
  - 创建 `ui/home/MainActivity.kt` + 布局 `activity_main.xml`
  - UI 组件：
    - 顶部标题「专注当下」，右上角两个入口按钮：白名单设置（⟳ 或 ☰）、历史记录（📋）
    - 中部大圆倒计时显示区域：默认显示「请选择时长」，选中后显示 `00:25:00` 格式
    - 三个快捷时长按钮：25分钟（番茄）、45分钟、60分钟，点击后选中态高亮
    - 自定义时长输入：`NumberPicker` 或 EditText + 分钟单位，范围 5-240
    - 底部大按钮「开始专注」，未选时长时置灰不可点击
  - ViewModel：`MainViewModel`，持有 `selectedDurationMinutes: MutableLiveData<Int?>`，`FocusServiceManager.isFocusing` 状态观察
  - 启动逻辑：
    - 点击「开始专注」→ 二次确认弹窗（「确定开始 XX 分钟专注？期间仅可使用白名单应用」）→ 确认后调用 `FocusServiceManager.startSession(duration)`
    - 若检测到无障碍服务/前台服务权限未开启（`isServiceEnabled()` 返回 false），则弹窗提示并跳转引导页（AC-12 恢复逻辑）
  - 若 `isFocusing == true`，首页按钮变为「查看专注中」，点击跳转 LockActivity
- **Acceptance Criteria Addressed**: AC-1, AC-2
- **Test Requirements**:
  - `human-judgement` TR-5.1: 未选择时长 → 「开始专注」按钮置灰不可点击；选择 25 分钟 → 按钮高亮
  - `human-judgement` TR-5.2: 点击 25min 快捷按钮 → 中间显示 00:25:00；自定义输入 33 → 显示 00:33:00
  - `human-judgement` TR-5.3: 自定义输入 3（<5）或 300（>240）→ Toast 提示超出范围并禁止启动
  - `human-judgement` TR-5.4: 无障碍服务被关闭后回到首页 → 弹出提示「请重新开启无障碍服务」+ 跳转按钮
- **Notes**: Material 3 风格按钮使用 MaterialButton，主题颜色在 colors.xml 中配置（建议主色 #4A90E2 蓝色系，辅助色 #7ED321 绿色）

---

## [x] Task 6: 锁定遮罩页面 (LockActivity)
- **Priority**: P0
- **Depends On**: Task 4, Task 5
- **Description**:
  - 创建 `ui/lock/LockActivity.kt` + 布局 `activity_lock.xml`
  - UI 布局：
    - 全屏，背景深色（#1A1A2E），沉浸式状态栏
    - 顶部大字号剩余时间显示（HH:MM:SS），下方进度圆环（使用 ProgressBar 或自定义 View）
    - 中部鼓励文字：随机显示（如「保持专注，你正在变得更好」「距离自由还有 XX 分钟」等）
    - 下部白名单快捷入口：两个大图标按钮「📞 电话」「🆘 紧急联系人」
    - 底部小字「紧急退出」按钮
  - 电话按钮：`Intent(Intent.ACTION_DIAL)` 调起系统电话盘
  - 紧急联系人按钮：使用 `Intent(Intent.ACTION_CALL, Uri.parse("tel:110"))` 或跳转系统紧急联系人界面（选择调起拨号盘让用户手动选择，避免权限问题）；或使用 `ContactsContract.Intents.Insert.EMERGENCY` 相关（简化方案：直接弹出常用紧急号码选择列表 110/120/119/122，点击后 ACTION_DIAL）
  - `onBackPressed` / `onKeyDown` 拦截返回键（除紧急退出外不允许退出）
  - `onWindowFocusChanged(hasFocus: false)`：当失去焦点（用户切到其他应用）时，通过 `FocusServiceManager` 重新触发回到锁定页（双重保险，配合无障碍服务）
  - 紧急退出流程：
    - 点击「紧急退出」→ 弹窗「此操作将终止本次专注，记录为中途放弃。请再次点击确认（还需 2 次）」
    - 连续点击确认按钮 3 次（计数器存 ViewModel），每次递减提示次数
    - 最后一次确认后，调用 `FocusServiceManager.stopSession(isCompleted=false)`，跳转 SummaryActivity
  - 观察 `FocusServiceManager.currentRemainingTimeMillis`，每秒刷新 UI
- **Acceptance Criteria Addressed**: AC-3, AC-4, AC-6, AC-8
- **Test Requirements**:
  - `human-judgement` TR-6.1: 专注期间按返回键 → 无响应，仍停留在锁定页
  - `human-judgement` TR-6.2: 点击「电话」→ 打开系统电话应用；结束通话后按返回 → 回到锁定页
  - `human-judgement` TR-6.3: 连续点击紧急退出 3 次 → 弹窗逐步提示，第 3 次成功退出，跳转总结页
  - `human-judgement` TR-6.4: 进度条从 0% 随时间推进至 100%（测试短时长如 1 分钟）
- **Notes**: 紧急退出点击计数需防止用户快速重复点击，间隔 <500ms 不计入（防抖动）

---

## [x] Task 7: 通知更新 & 专注总结页 (SummaryActivity)
- **Priority**: P1
- **Depends On**: Task 4, Task 6
- **Description**:
  - 通知管理集成到 `FocusForegroundService`：
    - Android 13+ 声明 `POST_NOTIFICATIONS` 运行时权限，在 MainActivity 首次启动时请求
    - 通知构建器 `NotificationCompat.Builder`，设置：
      - 小图标（使用现有 ic_launcher 或新增简单图标）
      - ContentTitle:「专注中」，ContentText: 剩余 HH:MM:SS
      - ContentIntent: PendingIntent 跳转 LockActivity
      - Action 按钮「停止专注」：PendingIntent 发送自定义广播 `ACTION_REQUEST_STOP`
      - `setOngoing(true)` 不可被滑动删除
      - `setPriority(PRIORITY_LOW)` + `setSilent(true)`（专注时不打扰）
    - 每秒 `NotificationManager.notify()` 更新通知文字（为避免频繁通知，实际每 5 秒更新一次即可，通知栏时间显示略延迟可接受）
  - `ACTION_REQUEST_STOP` 广播接收器：在 `FocusForegroundService` 内部注册，收到后触发「是否停止专注」确认流程 → 通过 `PendingIntent.getActivity()` 启动 LockActivity 并携带 extra `SHOW_STOP_CONFIRM=true`，LockActivity 收到后自动弹出确认
  - 创建 `ui/summary/SummaryActivity.kt` + 布局 `activity_summary.xml`：
    - 成功完成：大勾号图标 + 「太棒了！」 + 本次专注时长 HH:MM
    - 中途放弃：叹号图标 + 「本次专注未完成」 + 已专注时长 / 总时长
    - 下方显示「本次专注：2026年6月11日 10:30-11:15」
    - 底部按钮「返回首页」
  - `FocusServiceManager.stopSession()` 调用时：
    - 计算会话数据 → 存入 `FocusHistoryRepository.addSession()`
    - 播放提示音 `RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)` + 震动 `Vibrator.vibrate()`（需 VIBRATE 权限）
    - 启动 SummaryActivity
- **Acceptance Criteria Addressed**: AC-6, AC-7
- **Test Requirements**:
  - `human-judgement` TR-7.1: 专注中下拉通知栏 → 通知显示剩余时间，不可滑动删除，每 5 秒更新
  - `human-judgement` TR-7.2: 点击通知「停止专注」→ 跳转锁定页并弹出确认停止弹窗 → 确认后正常终止
  - `human-judgement` TR-7.3: 专注正常结束 → 听到提示音和震动 → 自动跳转总结页显示「太棒了！」+ 正确时长
  - `human-judgement` TR-7.4: 紧急退出 → 总结页显示「中途放弃」+ 实际专注时长
- **Notes**: 构建器中使用 `NotificationCompat` 兼容低版本；通知渠道 ID 必须在 AndroidManifest 或 Service.onCreate 中预先创建（`NotificationManager.createNotificationChannel()`）

---

## [x] Task 8: 历史记录页面 (HistoryActivity)
- **Priority**: P1
- **Depends On**: Task 3, Task 7
- **Description**:
  - 创建 `ui/history/HistoryActivity.kt` + 布局 `activity_history.xml`
  - UI 结构：
    - 顶部标题「专注历史」+ 返回按钮
    - RecyclerView 列表，每行显示：
      - 左侧状态图标（✓ 绿色完成 / ✗ 红色放弃）
      - 第一行日期：「2026-06-11 10:30」
      - 第二行：「45 分钟 · 已完成」或「23/45 分钟 · 中途放弃」
    - 底部统计：总专注次数、总专注小时数（可加简单 TextView 展示）
    - 空状态：无历史记录时显示「暂无专注记录，开始你的第一次专注吧！」
  - ViewModel: `HistoryViewModel` 持有 `sessions: LiveData<List<FocusSession>>`，从 `FocusHistoryRepository.getAllSessions()` 加载
  - 列表按 startTime 降序排列
  - 长按某条记录 → 弹窗确认删除单条（可选功能，若时间充裕实现）
  - 右上角菜单「清空全部」→ 二次确认后清空
- **Acceptance Criteria Addressed**: AC-10
- **Test Requirements**:
  - `programmatic` TR-8.1: 单元测试：`FocusHistoryRepository.getAllSessions()` 返回按时间倒序排列的列表
  - `human-judgement` TR-8.2: 完成 2 次专注 + 放弃 1 次 → 历史列表展示 3 条，顺序正确，状态图标正确
  - `human-judgement` TR-8.3: 点击清空全部 → 弹窗确认 → 列表显示空状态
  - `human-judgement` TR-8.4: 杀掉进程重启应用 → 历史记录仍然存在
- **Notes**: 使用 ListAdapter + DiffUtil 优化 RecyclerView 更新

---

## [x] Task 9: AndroidManifest 权限声明 & 主题完善 & 构建验证 & 整体联调
- **Priority**: P0
- **Depends On**: Task 1 - Task 8
- **Description**:
  - 更新 `AndroidManifest.xml`，确保声明所有权限：
    - `<uses-permission android:name="android.permission.FOREGROUND_SERVICE" />`
    - `<uses-permission android:name="android.permission.FOREGROUND_SERVICE_SPECIAL_USE" />` (Android 14+)
    - `<uses-permission android:name="android.permission.WAKE_LOCK" />`
    - `<uses-permission android:name="android.permission.VIBRATE" />`
    - `<uses-permission android:name="android.permission.POST_NOTIFICATIONS" />` (Android 13+)
    - `<uses-permission android:name="android.permission.SYSTEM_ALERT_WINDOW" />`
    - `<uses-permission android:name="android.permission.PACKAGE_USAGE_STATS" tools:ignore="ProtectedPermissions" />`
    - `<uses-permission android:name="android.permission.QUERY_ALL_PACKAGES" />` (读取已安装应用列表)
    - `<uses-permission android:name="android.permission.CALL_PHONE" />`（如直接拨号需要）
  - 注册所有 Activity、Service、AccessibilityService（含 `BIND_ACCESSIBILITY_PERMISSION` 和 meta-data）
  - 更新 `res/values/strings.xml`：app_name 改为「专注」，添加所有需要的字符串资源
  - 更新 `res/values/colors.xml` 和 `themes.xml`：配置 Material 3 主题颜色，确保无 ActionBar（锁定页全屏需要）
  - 修复构建过程中可能出现的问题（import、类型不匹配等）
  - 验证使用指定 JDK 路径构建：
    - PowerShell 执行：`$env:JAVA_HOME='D:\Android\Android Studio\jbr'; .\gradlew.bat clean assembleDebug --no-daemon`
  - 端到端测试流程：
    1. 全新安装 → 权限引导 → 依次开启 3 项权限 → 进入首页
    2. 选择 5 分钟（测试用短时长）→ 开始专注 → 锁定页显示
    3. 测试拦截：尝试打开非白名单应用 → 被覆盖回锁定页
    4. 测试白名单：点击电话按钮 → 正常打开 → 返回锁定页
    5. 测试紧急退出：连续 3 次 → 退出成功 → 总结页显示放弃
    6. 历史记录页：记录正确
    7. 白名单页：添加 1 个应用（如短信）→ 重启 → 保存成功 → 下次专注可打开短信
- **Acceptance Criteria Addressed**: AC-1 ~ AC-12 全部
- **Test Requirements**:
  - `programmatic` TR-9.1: 指定 JDK 下 `gradlew assembleDebug` 构建成功，退出码 0，生成 apk 文件 `app/build/outputs/apk/debug/app-debug.apk`
  - `programmatic` TR-9.2: `gradlew testDebugUnitTest` 所有单元测试通过
  - `human-judgement` TR-9.3: 完整走通上述端到端测试流程（1-7），每步符合预期
  - `human-judgement` TR-9.4: AndroidManifest 中所有 Activity、Service 声明正确，权限完整
- **Notes**: 如使用 `QUERY_ALL_PACKAGES`，需在 Play 商店上架时提供用途说明，但此项目为本地开发，直接使用即可

---

## 实现顺序总结（串行执行，按优先级和依赖）
1. Task 1 → 基础配置（构建验证基线）
2. Task 2 + Task 3（可并行，但为简化按串行：先 Task2 权限引导）
3. Task 3 → 数据层 & 白名单
4. Task 4 → 核心服务（关键路径）
5. Task 5 → 首页
6. Task 6 → 锁定页
7. Task 7 → 通知 & 总结页
8. Task 8 → 历史记录页
9. Task 9 → 最终集成、完善、构建验证
