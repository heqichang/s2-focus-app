# Focus App - 专注当下手机锁定应用 产品需求文档

## Overview
- **Summary**: 一款帮助用户专注当下、远离手机干扰的 Android 应用。用户可设定专注时长，在专注期间应用会锁定手机，仅允许访问白名单中的应用（系统电话、紧急联系人），从而帮助用户减少手机依赖，提高专注力。
- **Purpose**: 解决现代社会手机成瘾、注意力分散的问题。通过强制限制非必要应用使用，帮助用户在工作、学习、休息等场景下保持专注，提升效率与生活质量。
- **Target Users**: 学生、职场人士、自由职业者，以及任何希望减少手机干扰、提高专注力的用户。

## Goals
- 用户可便捷地设定专注时长（预设快捷选项 + 自定义时长）
- 专注期间锁定手机，阻止用户切换到非白名单应用
- 白名单机制：默认允许系统电话应用 + 紧急联系人功能
- 提供实时倒计时显示和专注状态通知
- 完整的权限引导流程（无障碍服务、UsageStats 等）
- 专注历史记录与统计（基础版）

## Non-Goals (Out of Scope)
- iOS 版本（仅 Android）
- 云端数据同步
- 社交功能/排行榜
- 高级统计分析图表（仅基础历史记录）
- 开机自启后自动进入专注模式
- 多设备协同

## Background & Context
- 项目使用 Android Gradle Plugin 8.11.2 + Kotlin 2.0.21
- minSdk = 31 (Android 12), targetSdk = 36, compileSdk = 36
- 包名：io.github.heqichang.focus
- Gradle JDK 路径：D:\Android\Android Studio\jbr
- Android 12+ 对后台启动、无障碍服务、应用overlay 有严格权限限制，需特别处理权限引导
- 技术选型说明：
  - 锁定机制：采用 **无障碍服务 (AccessibilityService)** 方案，监听窗口变化并拦截非白名单应用跳转，辅以 **全屏 Overlay Activity** 作为锁定遮罩
  - 不使用 Device Owner / 工作资料模式（配置复杂，用户难以启用）
  - 使用 UsageStatsManager 辅助检测前台应用包名

## Functional Requirements
- **FR-1**: 首页展示专注计时器，提供预设时长快捷按钮（25分钟、45分钟、60分钟）和自定义时长输入
- **FR-2**: 点击「开始专注」后，启动倒计时，进入锁定模式
- **FR-3**: 锁定模式下，监听前台应用切换；若切换到非白名单应用，立即拦截并返回锁定遮罩页面
- **FR-4**: 白名单默认包含：系统电话应用（包名匹配 com.android.dialer / com.google.android.dialer 等）、紧急联系人入口；用户不可删除默认白名单项
- **FR-5**: 用户可在白名单管理页面添加/移除其他应用到白名单
- **FR-6**: 锁定页面实时显示剩余时间、已专注时间进度、鼓励文字
- **FR-7**: 锁定期间通知栏常驻通知，显示剩余时间和「停止专注」动作（需二次确认）
- **FR-8**: 权限引导页面：首次使用时引导用户开启「无障碍服务」、「允许使用情况访问」、「显示在其他应用上层」三项权限
- **FR-9**: 专注结束时发出提示音/震动，自动解除锁定，展示本次专注总结（时长、完成状态）
- **FR-10**: 历史记录页面：展示最近的专注记录列表（日期、时长、是否完成）
- **FR-11**: 支持「紧急退出」机制：连续点击退出按钮 3 次 + 输入确认，可强制终止专注模式（防止用户陷入锁定无法操作）

## Non-Functional Requirements
- **NFR-1**: 性能：锁定模式下检测前台应用切换的响应延迟 < 500ms
- **NFR-2**: 稳定性：专注期间后台服务不被系统杀死，采用前台服务 + 唤醒锁机制
- **NFR-3**: 权限兼容：适配 Android 12 - Android 15 的权限模型差异（minSdk 31 ~ targetSdk 36）
- **NFR-4**: 无障碍服务声明必须合规，明确告知用户服务用途（检测应用切换），不得收集任何用户数据
- **NFR-5**: 构建：使用指定 JDK 路径 `D:\Android\Android Studio\jbr` 可成功编译 APK
- **NFR-6**: 代码架构：采用 MVVM 模式，分层清晰（UI层 / ViewModel层 / 数据层 / Service层）
- **NFR-7**: 无障碍服务需处理各种异常情况（服务被系统关闭后自动检测并提示用户重新开启）

## Constraints
- **Technical**: 
  - 仅使用 Kotlin 开发，不引入 Java 代码
  - UI 使用 Material Design 3 组件 + Jetpack Compose 或传统 XML View（选择 XML View 以降低复杂度，匹配当前模板配置）
  - 数据持久化使用 Room 或 DataStore Preferences（选择 DataStore Preferences + 简单 JSON 存储历史记录，避免 Room 迁移复杂度）
  - 必须使用指定 JDK 路径：`D:\Android\Android Studio\jbr` 进行 Gradle 构建
  - 禁止使用任何收集用户隐私数据的第三方 SDK
- **Business**: 单机应用，无后端依赖
- **Dependencies**: 
  - androidx.core:core-ktx（已引入）
  - androidx.appcompat:appcompat（已引入）
  - com.google.android.material:material（已引入）
  - 新增：androidx.lifecycle:lifecycle-viewmodel-ktx, androidx.lifecycle:lifecycle-livedata-ktx
  - 新增：androidx.datastore:datastore-preferences
  - 新增：androidx.constraintlayout:constraintlayout

## Assumptions
- 用户设备运行 Android 12 及以上系统
- 用户愿意手动开启无障碍服务等权限（系统限制无法自动开启）
- 不同厂商定制系统（MIUI、EMUI、ColorOS 等）的权限弹窗差异在测试范围内可接受，主要保证原生 Android 流程通畅
- 紧急联系人功能通过调起系统 Intent.ACTION_DIAL 或 Intent.ACTION_CALL 实现

## Acceptance Criteria

### AC-1: 首页专注时长选择
- **Given**: 用户已完成权限引导并进入首页
- **When**: 用户点击 25/45/60 分钟预设按钮或通过自定义输入设置时长
- **Then**: 页面更新显示选中的时长，「开始专注」按钮变为可点击状态
- **Verification**: `human-judgment`
- **Notes**: 自定义时长范围应限制在 5-240 分钟之间

### AC-2: 启动专注模式
- **Given**: 用户已选择时长并点击「开始专注」
- **When**: 专注模式启动
- **Then**: 前台服务启动，通知栏显示专注通知，页面跳转至锁定遮罩页，无障碍服务开始监听
- **Verification**: `human-judgment`

### AC-3: 拦截非白名单应用
- **Given**: 专注模式正在运行
- **When**: 用户尝试通过 Home 键、最近任务、快捷方式等打开非白名单应用
- **Then**: 目标应用被拦截，屏幕立即返回锁定遮罩页
- **Verification**: `human-judgment`
- **Notes**: 测试至少打开 5 个不同的非白名单应用

### AC-4: 白名单应用正常访问
- **Given**: 专注模式正在运行
- **When**: 用户点击锁定页上的「电话」或「紧急联系人」按钮
- **Then**: 系统电话应用正常打开，可拨打/接听电话，通话结束后返回锁定页
- **Verification**: `human-judgment`

### AC-5: 白名单管理
- **Given**: 用户处于非锁定状态，进入白名单设置页
- **When**: 用户勾选/取消勾选应用列表中的应用
- **Then**: 白名单配置保存，下次专注模式生效
- **Verification**: `human-judgment`

### AC-6: 专注过程倒计时显示
- **Given**: 专注模式正在运行
- **When**: 查看锁定页和通知栏
- **Then**: 两者均实时显示剩余时间（秒级更新），进度条同步更新
- **Verification**: `human-judgment`

### AC-7: 专注正常结束
- **Given**: 专注模式运行到预设时长结束
- **When**: 倒计时归零
- **Then**: 播放提示音/震动，前台服务停止，锁定解除，跳转至总结页显示本次专注结果
- **Verification**: `human-judgment`

### AC-8: 紧急退出机制
- **Given**: 专注模式正在运行
- **When**: 用户连续 3 次点击「退出」按钮并确认输入
- **Then**: 专注模式立即终止，返回首页，本次记录标记为「中途放弃」
- **Verification**: `human-judgment`
- **Notes**: 必须有二次确认弹窗，防止误触

### AC-9: 权限引导流程
- **Given**: 用户首次安装并打开应用
- **When**: 用户按引导依次开启各项权限
- **Then**: 无障碍服务、使用情况访问、悬浮窗权限全部成功开启后，才能进入首页
- **Verification**: `human-judgment`

### AC-10: 专注历史记录
- **Given**: 用户完成或放弃过至少一次专注
- **When**: 用户进入历史记录页
- **Then**: 列表展示所有记录，包含日期、时长、完成/放弃状态，按时间倒序排列
- **Verification**: `programmatic` + `human-judgment`
- **Notes**: 数据持久化在应用卸载前不丢失，可通过单元测试验证 DataStore 读写

### AC-11: 项目构建成功
- **Given**: 源码完整
- **When**: 使用 JDK 路径 `D:\Android\Android Studio\jbr` 执行 `gradlew assembleDebug`
- **Then**: 构建成功，生成 debug APK，无编译错误
- **Verification**: `programmatic`

### AC-12: 无障碍服务异常恢复
- **Given**: 专注模式运行中，系统因内存压力关闭了无障碍服务
- **When**: 用户重新操作
- **Then**: 应用检测到服务未运行，弹出提示引导用户重新开启无障碍服务
- **Verification**: `human-judgment`

## Open Questions
- [ ] 是否需要支持"专注模式下允许来电正常接听"（默认应该允许，因为电话在白名单，但需要确认来电时的行为逻辑）
- [ ] 紧急联系人是直接调起系统电话盘 + 预设号码列表，还是直接链接到系统紧急联系人页面？
- [ ] 白名单是否允许用户添加"短信"应用？（当前默认白名单仅含电话）
