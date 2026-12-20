## v1.0.0 正式版

> 发布日期：2026-12-20

### 里程碑汇总

- **6 大核心页面与 6 色极简视觉体系**：今天（松绿）、日程（深海蓝）、专注（番茄红）、倒数日（琥珀黄）、回顾（暮鸢紫）、设置（冰川淡蓝）统一为低饱和、零阴影、微描边的极简视觉，并完成 6-Tab 悬浮导航、专属页面色系与右上角统一新建入口。
- **完整习惯打卡与请假防断签**：支持每日 / 指定星期 / 每周 N 次、单日计次、打卡随笔、请假与跳过、补卡、暂停与归档、有效期与自动到期处理，连续天数与最长连续规则完整可靠。
- **多套日程表**：支持新建 / 重命名 / 复制 / 删除多张日程表、同一时刻仅一张生效，提供「此刻节奏」、垂直时间轴、当前时段高亮、到点提醒与左滑删除撤销。
- **番茄钟与全品牌后台适配**：专注计时支持预设与 1～180 分钟自定义时长、系统原生倒计时通知、后台到点四重结算、免打扰与完成通知；覆盖 vivo / 小米 / OPPO / 华为荣耀 / 三星 / 通用 Android 的电池优化、后台高耗电、自启动与精确闹钟引导。
- **倒数日与 3 款桌面小组件**：倒数日支持固定日期与每周 / 每月 / 每年重复；提供今日打卡、倒数日 2×2、习惯月度格子 2×2 三款 RemoteViews 桌面小组件及配置页。
- **数据回顾与热力图**：近 7 / 30 天完成率、每日完成热力图、可进入详情的任务排行，并与番茄钟专注记录联动。
- **回收站与离线 JSON 备份回滚**：任务支持软删除、恢复、单条 / 所选 / 清空永久删除；支持本地离线 JSON 导出 / 导入，覆盖恢复前自动保存回滚快照，可一键撤销。
- **全站极简模式与 220+ 单元测试基线**：全局极简模式裁剪副标题、说明与辅助元素；23 个测试套件、220 项纯 JVM 单元测试全部通过，Lint 保持 0 errors / 0 hints。

### 兼容性说明

- 版本：`versionCode 1000` / `versionName 1.0.0`。这是「鹦鹉打卡」首个 v1.0 正式版基线。
- Room 数据库保持 **v9**，备份格式保持 **`schemaVersion 8`**，未改动业务逻辑，可直接覆盖安装 v0.9.x 并完整保留本地数据。
## v0.9.9 更新

### 右上角新建 / 添加按钮视觉统一

- 新增共享组件 `ui/components/HeaderCreateButton.kt`：标准模式为 `24.dp` 圆角实心胶囊（`padding(horizontal = 14.dp, vertical = 9.dp)`、`15.dp`＋图标、`5.dp` 间距、`14.sp SemiBold` 文案）；极简模式自动收敛为 `40.dp` 圆形纯「＋」按钮（`18.dp` 图标，不显示文字），并统一携带无障碍 `contentDescription`。
- 首页 `HomeHeader` 接入 `HeaderCreateButton`（松绿 / 「新建」），保留 `AnimatedVisibility(visible = showCreate)` 排序隐藏动画与 `top = 4.dp`。
- 日程页顶栏接入 `HeaderCreateButton`（深海蓝 / 「添加」/ `top = 8.dp`），保持 `plans` 为空时弹新建日程表、否则打开添加日程项的原有分支。
- 倒数日页顶栏移除无底色 `TextButton("新建")`，改为琥珀黄实心 `HeaderCreateButton`（「新建」）；作为一级 Tab 时右边距调整为 `20.dp`，与首页 / 日程对齐，带返回键时保持 `14.dp`。`CountdownScreen` 中其它弹窗仍在使用 `TextButton`，因此保留对应导入。
- 版本升至 `versionCode 909` / `versionName 0.9.9`（`SettingsScreen` / `BackupManager` 兜底版本同步 `0.9.9`）；Room 保持 **v9**、备份格式保持 **`schemaVersion 8`**。

### 校验与交付

- `testDebugUnitTest assembleDebug lintDebug` 全部通过：**23 个套件、220 项单元测试全部通过（0 失败 / 0 错误 / 0 跳过）**；Lint **0 errors / 20 warnings / 0 hints**，告警项与 v0.9.8 基线完全一致，无新增 warning。
- 交付 APK：`鹦鹉打卡-v0.9.9.apk`（14,693,454 字节，SHA-256 `E8892B93C727A24446434074EC1342B8489DD808C47CAAC7D2D24F7EB8207A8B`）。

## v0.9.8 更新

### 模块一：极简权限引导与「声音与震动」检测

- `PermissionOnboardingDialog` 重构为极简 4 行列表（左侧标题 + 1 行状态/路径，右侧仅 1 个轻量按钮）：通知提醒（Android 13+ 未授运行时权限直接弹原生 `POST_NOTIFICATIONS`，已授后变为「设置」）、声音与震动、后台耗电（未忽略电池优化先弹原生白名单，已忽略后直达厂商后台页并自动写回 `oemKeepAliveConfirmed = true`）、番茄钟免打扰（可选）；仅未允许精确闹钟时追加第 5 行；底部「稍后再说 / 完成」均写入已完成，`ON_RESUME` 自动刷新。
- `OemKeepAlive` 新增 `isChannelAlertReady(notificationsAllowed, importance, hasSound, vibrationEnabled)`（总开关开启、重要性 ≥ `IMPORTANCE_DEFAULT`、声音/震动至少一项）、`isNotificationSoundVibrationReady(context)`（先确保 `pomodoro_done_v4` 与 `daka_reminders` 渠道存在，再读取真实声音/震动状态，两渠道均就绪才为 true）与 `openNotificationSoundSettings(context)`（直达番茄钟完成渠道设置，不含该 Intent 时回退应用通知页）。
- `PermissionOnboardingRules.brandPowerShortHint(brand)` 提供各品牌一行极简后台路径；`SettingsScreen`「后台运行与系统适配」新增「声音与震动」状态行（`ON_RESUME` 与通知授权回调均刷新）。

### 模块二：极简模式首页纯「＋」圆形按钮

- `HomeScreen.HomeHeader` 在极简模式下将右上角「＋新建」胶囊替换为 `40.dp` 圆形松绿按钮，居中 `18.dp` 白色＋图标（描边 `2.2.dp`），保留原有点击语义、`AnimatedVisibility` 显示/隐藏动画与无障碍描述「新建」；标准模式维持原胶囊按钮。

### 模块三：6 个一级页面专属色系

- `Theme.kt` 新增 `DakaBlue* / DakaAmber* / DakaPurple* / DakaSky*` 四套精确浅/深色语义色板（含 `on / dark / soft`），`LightDakaColors` / `DarkDakaColors` 改为 `internal` 供单测校验；原松绿与番茄红值保持不变。
- 新增 `ui/theme/SectionTheme.kt`：`PageSectionTheme` 与 `sectionThemeOf(Screen)`，映射首页 `HOME_GREEN`、日程 `SCHEDULE_BLUE`、专注 `POMODORO_RED`、倒数日 `COUNTDOWN_AMBER`、回顾 `STATS_PURPLE`、设置 `SETTINGS_SKY`，二级页 `TaskDetail → HOME_GREEN`、`PausedTasks / Trash → SETTINGS_SKY`。
- 6-Tab 悬浮 Dock 选中态按各自色系着色（松绿 / 深海蓝 / 番茄红 / 琥珀黄 / 暮鸢紫 / 冰川淡蓝）；日程页全页绿系元素切换深海蓝（含时间轴当前节点、进行中徽标、到点提醒 Switch 与时间胶囊、编辑面板主按钮与保存按钮）；倒数日页切换琥珀黄（含添加按钮、卡片图标徽标与剩余天数强调）；回顾页切换暮鸢紫（含区间分段选中态、完成率强调数字、热力图、排行进度条与前三名徽标，专注卡片保留番茄红）；设置页及暂停任务 / 回收站子页切换冰川淡蓝（含外观分段选中态、开关、状态行/操作按钮、时间胶囊与选择态，DakaError 保留）。首页松绿与专注页番茄红保持不变。

### 模块四：测试、版本与构建

- 新增 `V98LogicTest.kt`（9 项）：覆盖 `isChannelAlertReady` 全边界组合、`sectionThemeOf` 全部一级/二级页面映射及 6 个一级主题互斥、浅/深色 6 套主题主色互异不透明及精确色值抽检；旧测试全部保持通过。
- **版本**：`versionCode 908` / `versionName 0.9.8`（`SettingsScreen` 与 `BackupManager` 兜底版本同步 `0.9.8`）；Room 维持 **v9**、备份格式维持 **`schemaVersion 8`** 不变，可直接覆盖安装 v0.9.7。
- `testDebugUnitTest assembleDebug lintDebug` 全部通过：**23 个套件、220 项单元测试全部通过（0 失败 / 0 错误 / 0 跳过）**；Lint **0 errors / 20 warnings / 0 hints**（`GradleDependency×10`、`UnusedAttribute×4`、`NewerVersionAvailable×2`、`AndroidGradlePluginVersion×1`、`DiscouragedApi×1`、`LockedOrientationActivity×1`、`OldTargetApi×1`，与 v0.9.7 基线完全一致，无新增 warning）。
- 交付 APK：`鹦鹉打卡-v0.9.8.apk`（15,008,427 字节，SHA-256 `56F810B1A28EAE275607D86882AC7F6020877D428CB8CEA1BE1EBC2294493C02`）；`aapt2 dump badging` 确认包名 `com.example.dakadaka`、`versionCode 908`、`versionName 0.9.8`、应用名「鹦鹉打卡」。

## v0.9.7 更新

### 模块一：首启一站式核心权限引导

- `AppSettings` 新增 `permissionOnboardingDone: Boolean = false`（DataStore 键 `permission_onboarding_done`），补齐 `SettingsRepository` / `DataStoreSettingsRepository` / `DakaViewModel.setPermissionOnboardingDone(done)`。
- 新增纯逻辑 `system/PermissionOnboardingRules.kt`：`shouldShowOnboarding(isLoading, onboardingDone, allReady)` 仅在加载结束、未完成引导且尚未全部就绪时返回 `true`；`brandPowerHint(brand)` 覆盖 `VIVO / XIAOMI / OPPO / HUAWEI_HONOR / SAMSUNG / GENERIC` 各品牌直白后台耗电设置说明。
- 新增 `ui/components/PermissionOnboardingDialog.kt`：圆角 `20.dp`、`DakaCard` 底色、可滚动；标题「开启核心权限」，副标题含当前系统名；实时展示通知与横幅、后台耗电管理（核心）、免打扰、精确闹钟（仅未允许时显示），支持 `POST_NOTIFICATIONS` 运行时请求、各品牌设置跳转、电池无限制、后台耗电、自启动、应用详情与「我已按指引开启后台耗电」勾选（绑定 `oemKeepAliveConfirmed`）；每次从系统设置返回 `ON_RESUME` 自动刷新状态。底部「完成并进入 / 稍后再说」均写回 `permissionOnboardingDone = true`，不重复打扰。
- `OemKeepAlive.kt` 同步更新 vivo 指引第 1 步为真机验证路径：`设置 → 电量 → 后台电量管理 → 鹦鹉打卡 → 允许后台耗电（关闭默认「智能控制后台耗电」，找不到时：应用详情 → 耗电）`。设置页「后台运行与系统适配」新增「打开一键权限引导」入口。

### 模块二：底部导航栏默认常驻

- `AppSettings` 将原 `dockAlwaysVisible` 持久化字段替换为 `hideBottomDock: Boolean = false`（使用新的 DataStore 键 `hide_bottom_dock`，升级用户同样立即默认常驻），并保留只读计算属性 `dockAlwaysVisible = !hideBottomDock`；设置接口改为 `setHideBottomDock(hidden)`。
- 设置页「外观」开关改为「隐藏底部导航栏」（默认关闭），副标题说明连点左上角标题 3 次可临时打开，番茄钟沉浸计时仍自动隐藏；开启时 Toast 轻提示一次。`MainActivity` 默认常驻底部 6-Tab Dock，仅开启隐藏且未提示过时显示三连击引导。

### 模块三：通知声音严格绑定系统通知音量

- `PomodoroNotifier` 完成渠道升级为 `pomodoro_done_v4`，`ensureChannels()` 自动删除 `pomodoro_done / v2 / v3` 旧渠道；渠道声音改用 `RingtoneManager.TYPE_NOTIFICATION` 配合 `AudioAttributes.USAGE_NOTIFICATION + CONTENT_TYPE_SONIFICATION`，保留高优先级、震动、绕过免打扰与公开锁屏显示。
- 完成通知 `showFinished()` 分类由 `CATEGORY_ALARM` 改为 `CATEGORY_REMINDER`，移除重复的 `setDefaults(DEFAULT_ALL)`；`ReminderNotifier` 的 `daka_reminders` 渠道显式绑定系统默认通知音轨。全项目已无 `USAGE_ALARM / STREAM_ALARM / CATEGORY_ALARM` 残留。

### 模块四：移除 v0.9.6 自测 / 诊断并保留有效成果

- 删除 `KeepAliveSelfTest.kt`、`KeepAliveSelfTestReceiver.kt`、`PomodoroSettleSource.kt`、`PomodoroDiagRules.kt`、`PomodoroDiagStore.kt`；清理 Manifest 注册、`PomodoroManager / PomodoroService / PomodoroActionReceiver / DakaApplication` 的诊断参数与调用、`PomodoroNotifier.resolveLiveChronometer`、设置页与番茄钟页的自测行 / 结算摘要 / 轮询 / 自动降级 / 延迟提示与冻结摘要，备份规则移除 `pomodoro_diag.xml` 排除（保留 `pomodoro_notify_prefs.xml`）。
- 保留 `NotificationBrand.shouldAttachLargeIcon / applyBrand`、`OemKeepAlive.backgroundPowerComponents`（vivo 首项 `ExcessivePowerManagerActivity`，不含 `AppStartUpSettingsActivity`）、冷启动实时跳秒镜像 `state.isLoading` 门控与用户手动「番茄钟通知实时跳秒」开关。`isKeepAliveReady` 恢复 6 参判定。

### 版本与校验

- **版本**：`versionCode 907` / `versionName 0.9.7`；Room 维持 **v9**，备份格式维持 **`schemaVersion 8`**，可直接覆盖安装 v0.9.6。
- `testDebugUnitTest assembleDebug lintDebug` 全部通过：**22 个套件、211 项单元测试全部通过（0 失败 / 0 错误 / 0 跳过）**，Lint **0 errors / 20 warnings / 0 hints**（告警项与 v0.9.6 基线完全一致，无新增）。
- 交付 APK：`鹦鹉打卡-v0.9.7.apk`（14,677,074 字节，SHA-256 `1AF9AA475C7469AFA303AA24176BC5E22F38CF110313441DD31F1622BE0F1D2F`）。

## v0.9.6 更新

### 模块一：通知图标品牌适配

- `reminder/NotificationBrand.kt` 新增纯逻辑 `shouldAttachLargeIcon(brand): Boolean`：`VIVO` / `XIAOMI` 返回 `false`（系统会在通知左侧统一显示桌面图标，右侧不再挂大图以免重复），其余品牌返回 `true`。
- 新增 `applyBrand(builder, context)`：统一 `setSmallIcon(R.drawable.ic_notification)`、`setColor(COLOR)`，仅在 `shouldAttachLargeIcon(OemKeepAlive.currentBrand())` 为 true 时 `setLargeIcon(largeIcon(context))`。
- 全局替换直接设置小图标 / 大图标的调用：`PomodoroNotifier`（结算中 / 常驻 / 完成）、`ReminderNotifier`（每日提醒 / 汇总 / 测试 / 临时待办 / 日程）与 `KeepAliveSelfTest` 自测通知全部改走 `NotificationBrand.applyBrand`，保证所有通知行为一致；桌面图标与 `ic_notification` 资源本身未改动。

### 模块二：后台冻结检测、自测与防负倒计时

- **结算来源与真实诊断记录**：新增 `pomodoro/PomodoroSettleSource.kt`（`PomodoroSettleSource` 枚举与 `PomodoroSettleRecord(endAtMillis, settledAtMillis, source, lateMillis)`）。`PomodoroManager.finishInternal(context, source)` 保持幂等只结算一次，并在结算时写入记录（`lateMillis = (settledAt - endAt).coerceAtLeast(0)`）；来源映射：`PomodoroActionReceiver.ACTION_FINISH → ALARM_BROADCAST`、`PomodoroService.ACTION_FINISH → ALARM_SERVICE`、服务内哨兵 → `WATCHDOG`、亮屏 / 解锁广播 → `SCREEN_ON`、前台 ticker → `TICKER`、`onHostResume` → `HOST_RESUME`、`restoreFromPrefs` → `RESTORE`、`pause()` 发现已到点 → `USER_ACTION`；`PomodoroFinished` 增加 `lateMillis`。
- **诊断存储与纯规则**：新增 `pomodoro/PomodoroDiagStore.kt`（独立 SharedPreferences `pomodoro_diag`，`org.json` 序列化，最多保留 5 条结算记录 + 最近 1 次自测结果，所有读写 `runCatching` 兜底并丢弃损坏数据）与纯逻辑 `pomodoro/PomodoroDiagRules.kt`：`PUNCTUAL_THRESHOLD_MS = 3_000L`、`isPunctual`（延迟 ≤ 3 秒且来源为 `TICKER / WATCHDOG / ALARM_BROADCAST / ALARM_SERVICE`）、`isBackgroundRestricted(latestSettle, latestSelfTest)`（取时间更新的一条判断，无记录返回 false）、`settleSummary`（如「准时 · 系统闹钟 · 延迟 0.4 秒」「延迟 34 秒 · 回到应用时才结算」）及自测结果 / 延迟秒数格式化与 JSON 编解码。
- **后台唤醒自测（30 秒）**：新增 `system/KeepAliveSelfTest.kt`、`system/KeepAliveSelfTestReceiver.kt`（Manifest 注册 `exported="false"`）。`start()` 写入 `expectedAt = now + 30_000`，主闹钟使用与番茄钟完全相同的 `setAlarmClock(AlarmClockInfo(expectedAt, showIntent), getBroadcast(selfTestReceiver))`，并加 `expectedAt + 1_500` 的 `setExactAndAllowWhileIdle` 备份广播；请求码与 data URI（`daka://selftest/{primary|backup}/{expectedAt}`）与番茄钟完全独立，不触碰番茄钟状态与免打扰。Receiver 只记录第一次到达并用 `goAsync` 发通知（`pomodoro_done_v3` 渠道 + `applyBrand`）：准时「后台自测通过 · 延迟 X 秒」，延迟「后台自测延迟 X 秒 · 系统可能在冻结本应用」；纯逻辑 `classifySelfTest` 判定 `PASSED / LATE / MISSING / RUNNING`（到达延迟 ≤ 3 秒为 PASSED，> 3 秒为 LATE；未到达且 `now > expectedAt + 15_000` 为 MISSING）。PASSED 自动 `setOemKeepAliveConfirmed(true)`，LATE / MISSING 自动设为 `false`（`DakaApplication.setOemKeepAliveConfirmedFromSelfTest`）。设置页「后台运行与系统适配」与番茄钟「后台保活向导」弹窗均新增「后台唤醒自测 · 开始」入口、Toast 文案 `已开始 30 秒自测，请立即切到其他应用或锁屏` 及最近一次结果；`ON_RESUME` 刷新并每秒轮询 RUNNING 状态，超时自动显示 MISSING。设置页同时展示最近一次结算摘要（延迟文字用 `DakaError` 色）。
- **自动防负倒计时**：`PomodoroNotifier.resolveLiveChronometer(userEnabled, backgroundRestricted) = userEnabled && !backgroundRestricted`；`ongoingNotification` 默认参数结合实时跳秒开关与 `PomodoroDiagStore.isBackgroundRestricted(context)`，检测到后台冻结时自动降级为「预计 HH:mm 结束 · 专注中」静态模式且不启用 Chronometer，不再出现负数；一次准时结算或自测通过后自动恢复实时跳秒。设置页开关仍由用户控制，开启但被自动降级时副标题（极简模式隐藏）变为 `检测到系统冻结后台，已自动改为显示结束时间；自测通过后自动恢复`。
- **就绪判定基于实测**：`OemKeepAlive.isKeepAliveReady(..., backgroundRestricted: Boolean = false)` 为 true 时一律返回 false；设置页摘要优先级为 `后台被冻结 · 去设置` → `待确认 · 系统名` → `已就绪`（否则回退系统名）。番茄钟准备态在检测到后台冻结时优先显示「检测到系统冻结后台，切出应用可能被中断 · 去设置」。完成面板在非极简且本次 `lateMillis > 3000` 时，在「去打卡」上方显示可点击轻提示 `本次结束提醒延迟了 X 秒 · 检查后台设置`，点击打开后台保活向导。
- **vivo 跳转修正**：`OemKeepAlive.kt` 抽出纯函数 `backgroundPowerComponents(brand): List<Pair<String, String>>`，`openOemBackgroundPowerSettings` 基于该列表生成 Intent 并沿用 `launchFirst` 兜底应用详情。VIVO 顺序改为：`com.vivo.abe / com.vivo.applicationbehaviorengine.ui.ExcessivePowerManagerActivity` → `com.iqoo.secure / com.iqoo.secure.ui.batterymanager.BatteryManagerActivity` → `com.vivo.settings / com.vivo.settings.VivoBatteryActivity`；已移除误放在后台高耗电列表中的自启动页 `AppStartUpSettingsActivity`（仅保留在 `openAutoStartSettings`）。VIVO 指引第 1 步改为：`设置 → 电池 → 后台耗电管理 → 鹦鹉打卡 → 选「允许后台高耗电」（找不到时：应用详情 → 电池 / 耗电）`。

### 模块三：小瑕疵修复

- `MainActivity.kt` 实时跳秒镜像的 `LaunchedEffect` 以 `state.isLoading`、`state.settings.pomodoroLiveChronometer`、`state.pomodoro?.running` 为 key，首行 `if (state.isLoading) return@LaunchedEffect`，避免冷启动先把默认值 `true` 写入镜像，加载完成后再同步真实值。
- vivo 后台高耗电候选清理见模块二。
- `res/xml/backup_rules.xml` 与 `data_extraction_rules.xml` 显式排除设备相关的 SharedPreferences `pomodoro_diag.xml`、`pomodoro_notify_prefs.xml`（实时跳秒镜像），诊断与镜像数据只属于本机、不参与云备份与设备迁移；因现有规则采用白名单 include，按要求添加 `xmlns:tools` 与 `tools:ignore="FullBackupContent"` 保持白名单语义且 Lint 0 errors。

### 版本与兼容性

- **版本**：`versionCode 906` / `versionName 0.9.6`（`SettingsScreen` 与 `BackupManager` 兜底版本同步为 `0.9.6`），未升级 AGP / Kotlin / Compose / compileSdk。
- 数据库保持 **Room v9**、备份格式保持 **`BackupCodec.SCHEMA_VERSION = 8`** 不变，可直接覆盖安装 v0.9.5 并保留全部数据。

### 校验

- `:app:testDebugUnitTest`、`:app:lintDebug`、`:app:assembleDebug` 全部通过；Lint **0 errors / 20 warnings / 0 hints**（`GradleDependency×10`、`UnusedAttribute×4`、`NewerVersionAvailable×2`、`AndroidGradlePluginVersion×1`、`DiscouragedApi×1`、`LockedOrientationActivity×1`、`OldTargetApi×1`，与 v0.9.5 基线完全一致，未新增 warning）。
- 21 个套件共 **217 项** JVM 单元测试全部通过（0 失败 0 错误 0 跳过）：新增 `V96LogicTest` 16 项，覆盖 `shouldAttachLargeIcon` 各品牌结果、`PomodoroDiagRules` 准时 / 延迟 / 非准时来源判定、`isBackgroundRestricted` 取较新记录、`settleSummary` 文案、JSON 序列化往返与损坏数据兜底、`classifySelfTest` 四种状态与 3 秒 / 15 秒边界、`resolveLiveChronometer` 四种组合、`isKeepAliveReady` 在 `backgroundRestricted = true` 时恒 false、`backgroundPowerComponents(VIVO)` 首项为 `ExcessivePowerManagerActivity` 且不含 `AppStartUpSettingsActivity` 等；既有 20 个套件全部通过。
- APK **14,677,724 字节**，根目录 `鹦鹉打卡-v0.9.6.apk`，SHA-256 `62C6A16350932FDD7B1B35C3E9F4E986BF39DB22D20C25220EC1F79059D3E316`；`aapt2 dump badging` 确认包名 `com.example.dakadaka`、`versionCode 906`、`versionName 0.9.6`、`targetSdkVersion 36`、应用名「鹦鹉打卡」。保留 `鹦鹉打卡-v0.9.5.apk` 作为回退包，`鹦鹉打卡-v0.9.4.apk` 已清理。
- Android 16（API 36）Pixel 7 模拟器实测：v0.9.5 覆盖升级 v0.9.6 后版本显示 `0.9.6`，首页任务 `1 / 1`、专注时长及临时待办 / 已完成分组数据完整保留；设置 → 后台运行与系统适配展开显示「后台唤醒自测 · 开始」入口。点击开始后 `dumpsys alarm` 同时出现主闹钟 `setAlarmClock`（`KEEP_ALIVE_SELF_TEST`，`broadcastIntent` 指向 `KeepAliveSelfTestReceiver`）与 1500ms 后的备份精确闹钟；立即按 Home 切后台 30 秒后收到标题「后台唤醒自测」、正文「后台自测通过 · 延迟 0 秒」的通知，`pomodoro_diag.xml` 写入 `self_test_result`（`PASSED`），设置页显示「后台自测通过 · 延迟 0 秒」。随后用自定义 1 分钟番茄钟到点结算：通知在运行中为 `showChronometer=true`，到点弹出「专注完成 · 「💰 Drinkwater」专注 1 分钟」，`pomodoro_diag.xml` 写入 `settle_records`（来源 `WATCHDOG`、延迟 2ms），设置页显示「准时 · 后台哨兵 · 延迟 0 秒」，`focus_sessions` 新增 1 分钟记录。为验证冻结场景，测试向 `pomodoro_diag.xml` 注入一条较新的 `LATE` 自测记录（延迟 34 秒）后冷启动：设置摘要变为「后台被冻结 · 去设置」，下方显示「后台自测延迟 34 秒 · 系统可能在冻结本应用」，番茄钟准备页出现「检测到系统冻结后台，切出应用可能被中断 · 去设置」，开始专注后常驻通知 `showChronometer=false`、正文为静态「预计 HH:mm 结束 · 专注中」；随后再次执行真实 30 秒自测并通过，`self_test_result` 更新为新的 `PASSED`，设置摘要解除冻结、实时跳秒副标题恢复默认，验证了自动降级与自动恢复闭环。模拟器品牌为 `GENERIC`，vivo / 小米「不挂大图」与国产 ROM 第 5 项确认行无法在模拟器直接呈现，由 `V96LogicTest` 与真机验证覆盖。
- **vivo 真机「后台唤醒自测」验证方法**：① 覆盖安装 `鹦鹉打卡-v0.9.6.apk` 并打开应用，进入 设置 → 后台运行与系统适配，展开后确认出现「后台唤醒自测」行与「开始」按钮；② 点击「开始」，看到 Toast「已开始 30 秒自测，请立即切到其他应用或锁屏」后立即按 Home 切到桌面并锁屏；③ 约 30 秒后观察通知栏：若收到「后台唤醒自测 · 后台自测通过 · 延迟 X 秒」，说明 OriginOS 未冻结本应用，返回应用后该行下方显示「后台自测通过 · 延迟 X 秒」，后台适配摘要不再出现「后台被冻结」；若通知延迟到达、延迟超过 3 秒或 45 秒内未到达，返回应用后自测结果会显示「后台自测延迟 X 秒 · 系统可能在冻结本应用」或「后台自测未收到 · 系统可能在冻结本应用」，同时自动把第 5 项确认置为未确认、摘要变为「后台被冻结 · 去设置」；④ 此时在设置中点「后台高耗电」应跳转到 vivo 后台耗电管理页面（而非自启动页），按指引第 1 步选择「允许后台高耗电」并保持自启动开启；⑤ 再点一次「开始」重复自测，通过后应用自动恢复确认与实时跳秒；⑥ 之后做一次 1 分钟番茄钟并锁屏，到点应准时收到完成通知；若仍延迟，完成面板「去打卡」上方会出现「本次结束提醒延迟了 X 秒 · 检查后台设置」轻提示，点击可再次打开后台保活向导，且常驻通知在检测到冻结期间已自动改为静态「预计 HH:mm 结束 · 专注中」，不会出现 `-00:34` 这类负倒计时。

## v0.9.5 更新

### 模块一：番茄钟页面导航死锁彻底修复

- **路由栈规则重构**：`MainActivity` 中番茄钟分支的 `onSelectTask` 改为压栈并保留底层 `Pomodoro(null)`，不再 `replaceTop`；`onOpenTask`（完成面板「去打卡」）固定把 `backStack` 设为 `listOf(Screen.Home, Screen.TaskDetail(taskId))`；`PomodoroScreen` / `TaskDetailScreen` 的 `onBack` 统一兜底：`backStack.size > 1` 时弹栈，否则回到 `listOf(Screen.Home)`；`BackHandler` 对单层非一级根页面（如外部 Intent 恢复的 `Pomodoro(taskId)`、`TaskDetail`）同样回首页。
- **沉浸提示仅限计时中**：`onSummonTitleTap` 仅在 `isPomodoroImmersive`（当前为番茄钟页且正在倒计时）时弹出沉浸提示，未计时的准备页三连击标题不再被占用；未计时时可通过返回箭头或系统返回自由离开番茄钟页。
- **纯逻辑抽离**：`ui/NavigationDockRules.kt` 新增 `shouldShowImmersiveHint`、`resolveBackStackAfterBack`、`resolvePomodoroSelectTask`、`resolvePomodoroOpenTask` 四个纯函数并补充 KDoc，由 `MainActivity` 调用并纳入 `V95LogicTest`。

### 模块二：全品牌后台适配与番茄钟优化

- **`<queries>` 包可见性补全**：`AndroidManifest.xml` 新增 `com.vivo.pem`、`com.vivo.powermanager`、`com.vivo.daemonService`、`com.oppo.safe`、`com.oneplus.security`、`com.huawei.powergenie` 6 个厂商包名声明。
- **真实就绪态与第 5 项手动确认**：`OemKeepAlive.kt` 新增 `requiresOemManualConfirm(brand)`（VIVO / OPPO / XIAOMI / HUAWEI_HONOR 为 `true`，SAMSUNG / GENERIC 为 `false`）与 `isKeepAliveReady(brand, batteryUnrestricted, notificationAllowed, exactAlarmAllowed, dndAccessAllowed, oemManualConfirmed)`：国产 ROM 必须显式确认「后台高耗电与自启动」并同时满足系统项才视为就绪，不再给假绿灯。
- **真实菜单名指引与强化跳转**：`guideFor` 升级为规格要求的 3 步真实菜单名（VIVO 含「允许后台高耗电」、XIAOMI「无限制」、OPPO「允许完全后台行为」「允许后台活动」、HUAWEI / HONOR「手动管理」全开三项，SAMSUNG / GENERIC 保持 3 步）；新增 `openOemBackgroundPowerSettings(context)` 按品牌探测（vivo `abe` / `pem` / iqoo secure / vivo settings；小米 `HiddenAppsConfigActivity` 带 `package_name` / `package_label="鹦鹉打卡"` 再降级；OPPO `oplus.battery` / `coloros.oppoguardelf`；华为 / 荣耀 `systemmanager` / `hihonor` power & startup；三星 `lool`；最终兜底 `openAppDetails`）。`openBatteryOptimization` 在未忽略时先弹系统白名单请求框，已忽略后再点直接进入 `openOemBackgroundPowerSettings`；`openAutoStartSettings` 增加 OnePlus security 候选；暴露 `openAppDetails`。
- **设置页与番茄钟准备态接入**：`AppSettings` 新增 `oemKeepAliveConfirmed: Boolean = false`（DataStore 键 `oem_keep_alive_confirmed`），`SettingsRepository` / `DataStoreSettingsRepository` / `DakaViewModel` 增加 setter。设置页保留 4 项状态行，国产 ROM 追加第 5 项「后台高耗电与自启动」`FlatSwitchRow`（副标题受极简模式控制）；摘要按三态显示「已就绪」「待确认 · 系统名」「系统名」，未确认时不显示绿灯；操作按钮改为两行共 5 个（电池无限制、后台高耗电、自启动、应用详情、通知与横幅）。番茄钟准备态非极简模式下，国产 ROM 未确认时仍显示「后台高耗电未确认，切出应用可能被冻结 · 去设置」入口；后台保活向导弹窗同步第 5 项状态行、手动确认 `Switch` 与 6 个跳转按钮（电池无限制 / 后台高耗电 / 自启动 / 应用详情 / 通知与横幅 / 精确闹钟）。
- **结束闹钟主备互换**：`PomodoroManager.scheduleFinishAlarm` 中 `setAlarmClock` 主闹钟改用 `buildFinishBroadcastPendingIntent`（`PomodoroActionReceiver.ACTION_FINISH`，广播路径）；`endAt + 1500ms` 备份闹钟改用 `setExactAndAllowWhileIdle`（降级 `setAndAllowWhileIdle`）配 `buildFinishServicePendingIntent`（`PomodoroService.ACTION_FINISH`，前台服务路径）；`cancelFinishAlarm` 仍同时取消两条。服务内 `finishWatchdogJob` 与亮屏 / 解锁即时补算监听保持不变。
- **通知栏「实时跳秒」开关**：`AppSettings` 新增 `pomodoroLiveChronometer: Boolean = true`（DataStore 键 `pomodoro_live_chronometer`）；`PomodoroNotifier` 增加 SharedPreferences 镜像（`pomodoro_notify_prefs`，键 `live_chronometer_enabled`）：`syncLiveChronometer(context, enabled)`、`isLiveChronometerEnabled(context)` 默认 `true`。新增纯逻辑 `buildOngoingContentText(running, endAtMillis, remainingSeconds, liveChronometer, zoneId)`：运行 + 开启为「预计 HH:mm 结束 · 保持专注」，运行 + 关闭为「预计 HH:mm 结束 · 专注中」，暂停为「`MM:SS` · 已暂停，点「继续」接着专注」，结束时间缺失降级为 `--:--`。`ongoingNotification` 在实时跳秒开启时使用 `setWhen(endAt).setShowWhen(true).setUsesChronometer(true).setChronometerCountDown(true)`；关闭时使用 `setWhen(0L).setShowWhen(false).setUsesChronometer(false)` 且正文切换为静态预计结束时间；暂停态始终停用 Chronometer 并显示剩余时间。新增 `refreshOngoing(context, state)` 以同一通知 ID 立即刷新；`PomodoroManager.refreshOngoingNotification(context)` 仅在 running 时调用；`DakaViewModel.setPomodoroLiveChronometer(enabled)` 同步镜像并存入 DataStore；`MainActivity` 通过 `LaunchedEffect(state.settings.pomodoroLiveChronometer, state.pomodoro?.running)` 同步镜像并在运行中刷新。设置页「后台运行与系统适配」底部新增 `FlatSwitchRow`「番茄钟通知实时跳秒」，副标题「关闭后改为显示预计结束时间，未开启手机后台高耗电时可避免出现负倒计时」（极简模式下由 `FlatSwitchRow` 统一隐藏）。
- **自定义时长范围扩为 1～180 分钟**：`PomodoroPresets.kt` 将 `POMODORO_MIN_MINUTES` 改为 `1`、`POMODORO_MAX_MINUTES` 改为 `180`，自定义弹窗文案自动变为「输入 1～180 分钟」。预设快捷胶囊保留工程原有 `15 / 30 / 60 / 90 / 120` 分钟不变（规格示例中的 `15 / 25 / 45 / 60` 与工程现状及既有 `V51LogicTest` 断言冲突，为避免破坏既有测试与用户习惯未改预设列表）。

### 模块三：首页临时待办与「已完成与免签」折叠状态跨进程持久化

- `AppSettings` 新增 `homeTempTodosExpanded: Boolean = true`（键 `home_temp_todos_expanded`）与 `homeDoneGroupExpanded: Boolean = true`（键 `home_done_group_expanded`），`SettingsRepository` / `DataStoreSettingsRepository` / `DakaViewModel` 增加对应 setter；`MainActivity` 传给 `HomeScreen`。
- `HomeScreen` 移除本地 `rememberSaveable` 的 `doneExpanded` / `tempTodosExpanded`，直接读取 `state.settings.homeDoneGroupExpanded` / `homeTempTodosExpanded`，点击标题行通过回调写回 DataStore。
- 防冷启动折叠闪烁：`DakaViewModel` 的 settings 流使用 `.map { it to true }.onStart { emit(AppSettings() to false) }` 区分「已加载」与「首帧默认值」，`isLoading = tasks == null || !settingsLoaded`；`HomeScreen` 临时待办标题 / 分隔线补 `!state.isLoading` 门控，冷启动时不再先展开再收起。设置页 5 个主标题仍按 `SettingsSectionRules` 每次进入默认折叠。

### 版本与兼容性

- **版本**：`versionCode 905` / `versionName 0.9.5`（`SettingsScreen` 与 `BackupManager` 兜底版本同步为 `0.9.5`），未升级 AGP / Kotlin / Compose / compileSdk。
- 数据库保持 **Room v9**、备份格式保持 **`BackupCodec.SCHEMA_VERSION = 8`** 不变，可直接覆盖安装 v0.9.4 并保留全部数据。

### 校验

- `:app:testDebugUnitTest`、`:app:lintDebug`、`:app:assembleDebug` 全部通过；Lint **0 errors / 20 warnings / 0 hints**（Warning 与 v0.9.4 基线一致，未增加）。
- 20 个套件共 **201 项** JVM 单元测试全部通过（0 失败 0 错误）：新增 `V95LogicTest` 14 项，覆盖番茄钟导航压栈 / 返回 / 去打卡 / 沉浸提示纯逻辑、6 类品牌识别与需手动确认品牌、国产 ROM 未确认不亮绿灯 / 确认后亮绿灯 / 任一系统项缺失不亮、三星与通用不要求第 5 项确认、各品牌 3 步指引非空且含关键菜单名、实时跳秒开 / 关 / 暂停 / 缺失结束时间文案、1～180 分钟边界，以及首页两个折叠默认值与 `copy()` 独立性；既有 `V51LogicTest`、`V71LogicTest`、`V82LogicTest`、`V91LogicTest`、`V93LogicTest`、`V94LogicTest` 等全部通过。
- APK **14,660,610 字节**，根目录 `鹦鹉打卡-v0.9.5.apk`，SHA-256 `223429011EA055D7CA733AD9360787A50366B31185A635C235CADFEBA69C07CC`；`aapt2 dump badging` 确认包名 `com.example.dakadaka`、`versionCode 905`、`versionName 0.9.5`、`targetSdkVersion 36`、应用名「鹦鹉打卡」。保留 `鹦鹉打卡-v0.9.4.apk` 作为回退包，`鹦鹉打卡-v0.9.3.apk` 已清理。
- Android 16（API 36）Pixel 7 模拟器实测：v0.9.4 覆盖升级 v0.9.5 后版本显示 `0.9.5`，原任务 `Drinkwater`、临时待办 `second` 与 2 条共 10 分钟专注记录保留；番茄钟任务选择页点选 `Drinkwater` 进入准备页后，返回箭头与系统返回键都回到「选择要专注的任务」，不再死锁；完成 1 分钟专注后点「去打卡」进入任务详情，按系统返回直接回到首页（未停留在番茄钟页）。首页收起「临时待办」和「已完成与免签」后执行 `am force-stop` 冷启动，两组均保持收起且无先展开再收起的闪烁。设置 → 后台运行与系统适配展开后显示「当前系统：通用 Android」、4 项状态行、两行共 5 个跳转按钮与 3 步指引，底部出现「番茄钟通知实时跳秒」开关；通用 Android 品牌不显示第 5 项确认行（符合 `requiresOemManualConfirm=false`）。自定义时长弹窗显示「输入 1～180 分钟」，输入 `1` 后准备页显示 `01:00` 与「自定义 · 1 分钟」。实时跳秒开启时开始 1 分钟专注：常驻通知（渠道 `pomodoro_ongoing_v2`）含 `android.showChronometer=true`、`android.chronometerCountDown=true`、`when=end_at`，标题「专注中 · 💰 Drinkwater」、正文「预计 15:36 结束 · 保持专注」；`dumpsys alarm` 显示主闹钟为 `setAlarmClock` 的 `POMODORO_FINISH`（`broadcastIntent` 指向 `PomodoroActionReceiver`），1500ms 后的备份为 `POMODORO_FINISH_SERVICE`（`startForegroundService` 指向 `PomodoroService`）；系统免打扰切到 `mInterruptionFilter=2`。暂停后通知正文变为「00:39 · 已暂停，点「继续」接着专注」且 `showChronometer=false`；继续并到点后弹出「专注完成 · 「💰 Drinkwater」专注 1 分钟」，免打扰恢复为 `mInterruptionFilter=1`，完成通知（`pomodoro_done_v3`）正文为「「💰 Drinkwater」专注 1 分钟完成，记得去打卡」，`focus_sessions` 新增 1 分钟记录。关闭「番茄钟通知实时跳秒」后 SharedPreferences 镜像写入 `live_chronometer_enabled=false`，再次开始专注时通知正文为「预计 15:38 结束 · 专注中」、`showChronometer=false`；到点同样完成结算并恢复免打扰；随后已把开关恢复为开启（镜像 `true`），测试 AVD 共 4 条专注记录 12 分钟。
- **国产 ROM 与 vivo 真机 1 分钟验证说明**：模拟器为 `GENERIC`，第 5 项确认行、待确认摘要与「后台高耗电未确认」提示条、各厂商真实设置页跳转无法在模拟器直接呈现，其纯逻辑由 `V95LogicTest` 覆盖。真机（以 vivo 为例）可覆盖安装 `鹦鹉打卡-v0.9.5.apk` 后按以下步骤验证：① 设置 → 后台运行与系统适配应显示「待确认 · vivo」且出现第 5 项「后台高耗电与自启动」，打开后摘要变为「已就绪」；② 未打开第 5 项时进入番茄钟准备页应出现「后台高耗电未确认，切出应用可能被冻结 · 去设置」，点击弹窗可核对第 5 项状态、确认开关与 6 个跳转按钮，其中「后台高耗电」进入 vivo 后台高耗电页面并允许本应用；③ 番茄钟选「自定义 · 1 分钟」开始后按 Home 切后台并锁屏 1 分钟，通知栏实时跳秒且归零后不出现负倒计时、能弹出「专注完成」与恢复免打扰；④ 在设置中关闭「番茄钟通知实时跳秒」后再做一次 1 分钟专注，通知应改为静态「预计 HH:mm 结束 · 专注中」并在到点后正常结算。

## v0.9.4 更新

### 模块一：番茄钟「四重到点结算机制」

- **第一重 · 服务内独立哨兵协程**：新增纯逻辑 `pomodoro/PomodoroWatchdogRules.kt`（`PRECISION_WINDOW_MS = 10_000ms`、`EARLY_WAKE_BUFFER_MS = 5_000ms`、`MAX_SLEEP_MS = 10_000ms`、`nextSleepMillis()`、`isExpired()`）。`PomodoroService` 在运行态启动独立的 `finishWatchdogJob`：剩余时间 `<= 0` 立即调用 `PomodoroManager.onFinishAlarm()` 并退出；`> 10s` 每次最多睡 `min(remaining - 5s, 10s)`；`<= 10s` 按精确剩余毫秒 `delay` 卡在 `00:00` 结算；绝不 `notify()`、绝不持长 WakeLock，暂停 / 结束 / 服务销毁时立即取消。
- **第二、三重 · 双路径 AlarmManager**：主闹钟改用 `setAlarmClock` 直连 `PendingIntent.getForegroundService` → `PomodoroService`（`ACTION_FINISH = com.example.dakadaka.action.POMODORO_FINISH_SERVICE`、独立 `data` URI 与 `FINISH_SERVICE_REQUEST_CODE`），唤醒权重高于普通后台广播；备份闹钟排在 `endAtMillis + 1_500ms`，使用 `setExactAndAllowWhileIdle`（降级 `setAndAllowWhileIdle`）触发原有 `PomodoroActionReceiver`（`ACTION_FINISH`、`FINISH_REQUEST_CODE`），两条路径动作、数据与请求码互不冲突；`cancelFinishAlarm` 同时取消两条。
- **Android 12–16 前台服务防崩**：`PomodoroService.onStartCommand` 收到 `ACTION_FINISH` 时先 `restoreIfActive`；若尚未进入前台，有会话用常驻通知、已结算则用新增 `PomodoroNotifier.settlingNotification()`（「专注结算中」低优先级静默通知）先满足 `startForeground` 契约，再调用 `onFinishAlarm()`；`finishInternal` 保持 `@Synchronized` 幂等，重复触发只结算一次、只发一条完成通知。
- **第四重 · 亮屏 / 解锁即时补算 + 结算短锁**：`PomodoroService.onCreate` 动态注册（`RECEIVER_NOT_EXPORTED`）轻量广播监听 `ACTION_SCREEN_ON` 与 `ACTION_USER_PRESENT`，收到即刻 `PomodoroManager.checkIfExpired()`，`onDestroy` 安全反注册；`finishInternal` 自身申请 5 秒有界 `PARTIAL_WAKE_LOCK`（`daka:pomodoro:finish-core`），护送「退出免打扰 → 400ms → 完成通知」全流程，在 `showFinished()` 执行后的 `finally` 且仅当 `_state.value == null` 时释放，避免误放新会话或打断新会话。
- **00:00 立即撤条与安全退场**：`PomodoroService.removeForegroundAndStop()` 第一步立刻 `stopForeground(STOP_FOREGROUND_REMOVE)` + `PomodoroNotifier.cancelOngoing()`，常驻倒计时条在归零瞬间消失、绝不出现负数；延迟 `900ms` 再 `stopSelf()`，期间若有新会话（`state != null`）则取消停止。同步修复「后台保活向导」弹窗正文不可滚动问题（`Column` 增加 `verticalScroll`）。

### 模块二：极简模式

- **偏好与全局注入**：`AppSettings` 新增 `minimalMode: Boolean = false`（DataStore 键 `minimal_mode`，默认关闭）；`SettingsRepository` / `DataStoreSettingsRepository` 新增 `setMinimalMode()`；`DakaViewModel.setMinimalMode()` 暴露给界面；`Controls.kt` 新增 `LocalMinimalMode = compositionLocalOf { false }`，`MainActivity` 在 `CompositionLocalProvider` 中与 `LocalDakaHapticsEnabled` 并列注入。
- **设置 → 外观开关**：在「常驻底部导航栏」下方新增「极简模式」，普通模式副标题为「隐藏副标题与辅助提示，仅保留核心标题、图标与必要数据」，开启后自动隐去该副标题；全站页面通过组合局部实时响应，无需重启。
- **全站裁剪范围**：
  - **首页**：隐藏顶栏日期星期；概览卡保留 `done / total` 与进度条，隐藏「今日进度 / 全部完成」、右侧「专注 X 分钟 / 距某日 X 天」与底部「数据回顾 ›」（整卡仍可点）；临时待办隐藏计数、创建日期 / 提醒时间与备注预览；普通任务行隐藏副标题；排序栏隐藏操作说明；空态只留主标题；极简模式下不再弹首次长按提示。
  - **日程**：顶部「此刻节奏」卡隐藏当前表名与「下一项」副行，只留当前核心状态大字；时间轴条目卡隐藏备注、时长胶囊与「进行中」文字徽标（保留主题色描边与节点）；空态隐藏长说明，只留图标、主标题与操作按钮。
  - **番茄钟**：任务选择页隐藏「每个任务都可以开始番茄钟」；准备态隐藏时长引导、底部免打扰说明与后台限制提示条；计时态隐藏免打扰提示；完成态隐藏「免打扰已恢复 · 没有自动帮你打卡」。
  - **倒数日**：卡片隐藏日期 / 重复副标题与「下次 …」行，只留图标 + 标题 + 右侧天数 / 就是今天；空态隐藏两行长说明，只留图标与「还没有倒数日」。
  - **数据回顾**：隐藏空数据提示（完成率副文案、热力图图例、任务排行与番茄钟空提示）；任务排行行隐藏「近 X 天 XX% · 连续 X 天」，只留排名 + 图标 + 任务名 + 右侧「X 天」。
  - **设置 / 任务详情 / 已暂停 / 回收站**：5 个折叠主标题行隐藏右侧摘要，展开后隐藏全部开关副标题、数据区「上次备份 / 14 天备份提醒」、后台适配 3 步长指引（保留状态与跳转按钮）、底部「数据仅保存在本机」（只留版本）；任务详情隐藏顶部状态小副字与「始于 / 打卡频率 / 提醒 / 有效期」等元信息、单日请假说明（保留图标 + 任务名 + 打卡圆圈、请假 / 随笔 / 番茄钟入口、3 列数据卡与月历）；已暂停 / 回收站隐藏空态长说明与列表次要状态副行。**所有输入校验报错与危险操作二次确认弹窗正文绝对保留。**

### 版本与兼容性

- **版本**：`versionCode 904` / `versionName 0.9.4`（`SettingsScreen` 与 `BackupManager` 兜底版本同步），未升级 AGP / Kotlin / Compose / compileSdk。
- 数据库保持 **Room v9**、备份格式保持 **`BackupCodec.SCHEMA_VERSION = 8`** 不变，可直接覆盖安装 v0.9.3 并保留全部数据。

### 校验

- `:app:testDebugUnitTest`、`:app:lintDebug`、`:app:assembleDebug` 全部通过；Lint **0 errors / 20 warnings / 0 hints**（Warning 与 v0.9.3 基线一致，未增加）。
- 19 个套件共 **187 项** JVM 单元测试全部通过（0 失败 0 错误）：新增 `V94LogicTest` 13 项，覆盖 `PomodoroWatchdogRules.nextSleepMillis()` 已过期 / 10 秒精准窗口 / 超出窗口缓冲与封顶 / 25 分钟迭代收敛、`isExpired()` 未到期 / 恰好到期 / 已过期 / 暂停 / 缺失结束时间边界、`PomodoroService.ACTION_FINISH` 与 `PomodoroActionReceiver.ACTION_FINISH` 动作 / 请求码 / data URI 三组独立不冲突，以及 `AppSettings.minimalMode` 默认 `false` 与 `copy()` 切换一致性、修改其它字段不丢失极简模式。
- APK **14,627,706 字节**，根目录 `鹦鹉打卡-v0.9.4.apk`，SHA-256 `D8DD674CD98409802CB789387F96BD7ECE74A82018539AABCF8771B1D9730558`；`aapt2 dump badging` 确认包名 `com.example.dakadaka`、`versionCode 904`、`versionName 0.9.4`、`targetSdkVersion 36`、应用名「鹦鹉打卡」。保留 `鹦鹉打卡-v0.9.3.apk` 作为回退包，`鹦鹉打卡-v0.9.2.apk` 已清理。
- Android 16（API 36）Pixel 7 模拟器实测：v0.9.3 覆盖升级到 v0.9.4 后原有任务 `Drinkwater`、临时待办、日程表与 1 条专注记录保留，设置底部显示「鹦鹉打卡 v0.9.4」；设置 → 外观开启极简模式后，极简开关说明、5 个分组摘要（跟随系统 / 每日提醒已开 / 通用 Android / 管理 / 未备份）、后台适配 3 步指引、底部「数据仅保存在本机」均隐去，展开「后台运行与系统适配」仍保留当前系统、4 项状态与 3 个跳转按钮；首页隐藏日期、今日进度、专注分钟、数据回顾、待办计数与创建日期、任务行副标题；日程「此刻节奏」只留当前状态大字，时间轴条目隐藏备注、时长胶囊与「进行中」文字徽标；番茄钟任务选择隐藏「每个任务都可以开始番茄钟」、准备态隐藏时长引导与底部两条提示；倒数日空态只留图标与主标题；数据回顾任务排行隐藏「近 7 天 XX% · 连续 X 天」副标题；关闭极简模式后以上辅助文案、副标题与分组摘要完整恢复。
- **番茄钟到点结算实测**（工程沿用最小 5 分钟专注时长，按 5 分钟真实时长验证）：授予免打扰权限后开始 Drinkwater 5 分钟专注并立刻按 Home 切到桌面，系统免打扰切至 `mInterruptionFilter=2`（优先），常驻通知 `pomodoro_ongoing_v2` 与前台服务正常运行，`dumpsys alarm` 同时可见 `setAlarmClock` 主闹钟（结束时刻、`POMODORO_FINISH_SERVICE`、`startForegroundService`）与 `end_at + 1500ms` 的 `POMODORO_FINISH` 备份广播两条排程。结束时刻 `end_at=1797665383391`：设备时钟 `1797665383182`（结束前 209ms）仍为倒计时常驻通知且免打扰为优先；`1797665383574`（结束后 183ms）旧倒计时通知已消失，由同通知 ID 的低优先级静默「专注结算中」前台占位通知接管（无 Chronometer、不会出现负计时），同时系统免打扰已恢复为 `mInterruptionFilter=1`；`1797665384064`（结束后 673ms）弹出高优先级完成通知 `pomodoro_done_v3`（importance=4、category=alarm），正文「「💰 Drinkwater」专注 5 分钟完成，记得去打卡」，「专注结算中」占位通知在约 1 秒内撤下，前台服务随后安全退出且未触发 `ForegroundServiceDidNotStartInTimeException` / `FATAL EXCEPTION`；专注记录于 `completedAt=1797665383444`（到点后 53ms）写入 `focus_sessions`，记录由 1 条 5 分钟变为 2 条共 10 分钟，任务详情显示「累计专注 2 次 · 共 10 分钟」。

## v0.9.3 更新

### 番茄钟：后台实时计时与到点提醒修复

- **移除长时间 WakeLock，仅前台运行 250ms ticker**：`PomodoroManager` 删除常驻 WakeLock 字段与调用，新增 `hostInForeground` 状态、`onHostResume()` / `onHostPause()` 与 `TICK_MILLIS = 250L`；`MainActivity.onPause()` 通知 `PomodoroManager.onHostPause()`，退到后台即停止 UI 刷新协程，回到前台再恢复，后台计时完全交给系统结束闹钟与前台服务原生倒计时通知，降低耗电且不再依赖长锁保活。
- **通知栏原生 Chronometer 倒计时**：运行态常驻通知改用 `setWhen(endAtMillis)` + `setShowWhen(true)` + `setUsesChronometer(true)` + `setChronometerCountDown(true)`，由系统每秒渲染剩余时间，正文「保持专注，结束后记得去打卡」；暂停态关闭 Chronometer（`setShowWhen(false)` + `setUsesChronometer(false)`），正文显示「`剩余时间` · 已暂停，点「继续」接着专注」。
- **通知渠道升级到 v2 / v3**：常驻渠道 `pomodoro_ongoing_v2`（`IMPORTANCE_DEFAULT`、静音无震动、无角标、锁屏 `PUBLIC`），完成渠道 `pomodoro_done_v3`（`IMPORTANCE_HIGH`、`bypassDnd`、锁屏 `PUBLIC`、震动 + 默认通知音 `USAGE_ALARM` / `SONIFICATION`）；启动时清理旧的 `pomodoro_ongoing`、`pomodoro_done`、`pomodoro_done_v2`，避免旧渠道的低优先级或静音设置拖累提醒。
- **到点广播 5 秒短锁保障完成通知**：`PomodoroActionReceiver` 的 `ACTION_FINISH` 仅申请 5 秒有界 `PARTIAL_WAKE_LOCK`（标签 `daka:pomodoro:finish`、`setReferenceCounted(false)`、可空容错），`goAsync` 协程等待 1500ms 覆盖「退出免打扰 → 发完成通知」窗口后释放并 `finish()`；`AndroidManifest` 新增 `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` 并更新 `WAKE_LOCK` 注释。
- **完成通知发送时机与去重**：`finishInternal` 记录 `wasDndApplied`，仅本次确实改过系统免打扰时才执行 `restoreDndInternal(forceTurnOffOnFinish = true)` 并延迟 400ms（`FINISH_NOTIFY_DELAY_MS`）发送完成通知，否则立即发送；完成通知使用 `PRIORITY_MAX`、`PUBLIC`、`CATEGORY_ALARM`、`DEFAULT_ALL`。`OngoingNotifyKey` 与 `PomodoroState.toNotifyKey()` 提为顶层 `internal`，`PomodoroService` 仅在通知 key 真正变化时刷新常驻通知（运行态按 `endAtMillis`、暂停态按剩余秒数），避免无意义重复通知；`DakaApplication.recordFocusSession` 改用 `getActiveTask` 忽略回收站任务。

### 全品牌国产系统保活适配 `OemKeepAlive`

- **品牌识别与分系统 3 步指引**：新增 `system/OemKeepAlive.kt`，大小写不敏感综合 `MANUFACTURER` 与 `BRAND` 识别 OPPO（含 OnePlus / Realme）、vivo（含 iQOO）、小米（含 Redmi / POCO）、华为 / 荣耀（含 HIHONOR）、三星与通用 Android；`guideFor` 为每个品牌给出系统名与 3 条中文操作指引（后台电池无限制、自启动 / 后台行为、悬浮与锁屏通知）。
- **4 项系统状态检测与安全跳转**：检测电池优化白名单、通知总开关与运行时权限、精确闹钟、免打扰权限，全部 `runCatching` 容错；提供 `openBatteryOptimization`、`openAutoStartSettings`、`openAppNotificationSettings`、`openExactAlarmSettings`、`openAppDetails`，通过 `launchFirst` 依次尝试厂商组件并回退系统设置页；`AndroidManifest` 增加 `<queries>` 声明 13 个厂商包名与 `APPLICATION_DETAILS_SETTINGS` intent，兼容 Android 11+ 包可见性。
- **设置页「后台运行与系统适配」分组**：默认折叠，展开后显示当前系统名、电池无限制 / 通知权限 / 精确闹钟 / 免打扰权限 4 行状态，以及「电池无限制」「自启动与后台」「通知与横幅」3 个一键跳转按钮和带编号的本机专属 3 步设置指引。
- **番茄钟准备态与保活向导**：准备态底部给出条件提示「切出应用计时可能被系统限制 · 去适配」，点击打开「后台保活向导」对话框，展示当前系统、4 项状态、「电池无限制」「自启动与后台」「通知与横幅」「精确闹钟」4 个跳转按钮、本机 3 步建议与「知道了」关闭按钮。

### 设置页 5 大主分组默认全折叠

- 新增 `ui/CollapseRules.kt` 的 `SettingsSectionRules`：设置页拆为「外观」「提醒与反馈」「后台运行与系统适配」「任务」「数据」5 个统一折叠分组（18dp 圆角、0.7dp 发丝描边、0 阴影卡片），`DEFAULT_EXPANDED = emptySet()` 初始全部折叠；各组独立展开 / 收起，互不影响。
- 折叠标题行右侧使用可旋转 `ChevronIcon`（`Controls.kt` 新增 `rotation` 重载，展开时旋转 90°），收起时仍显示一行摘要（如「跟随系统」「每日提醒已开」「通用 Android」「管理」「未备份」），减少设置页首屏长度同时保留关键信息；设置页与 `BackupManager` 的兜底版本同步为 `0.9.3`。

### 首页临时待办标题去小鹦鹉与折叠箭头

- 首页「临时待办」标题行去掉左侧 `TempTodoIcon`，标题文字直接左对齐（渐变卡片行与空态中的小鹦鹉保留），右侧保留未完成计数并新增折叠箭头。
- 整行 `clip(RoundedCornerShape(10.dp))` 可点击折叠 / 展开，箭头随 `animateFloatAsState` 在 0°（展开向下）与 90°（收起向右）间平滑旋转；展开状态由 `rememberSaveable` 保存，默认展开。
- 收起时隐藏待办卡片但保留下方分隔线条件；「清理已完成」仅在展开且存在已完成项时显示，使用独立点击区域不误触折叠，清理后列表保持原展开状态。

### 四个编辑面板未保存改动的防误关确认

- 新增 `ui/EditorDirtyRules.kt`：为任务、临时待办、日程、倒数日四类编辑面板提供表单快照与纯逻辑脏状态判定（`isTaskDirty`、`isTempTodoDirty`、`isScheduleItemDirty`、`isCountdownDirty`）；新建时名称 / 标题非空或任一字段偏离默认即脏，编辑时任一字段偏离初始快照即脏、改回原值恢复不脏；任务到期天数使用 `TaskExpiry.durationDays`（含首尾），倒数日默认值考虑 `today` 与 `defaultColorIndex`。
- 新增可复用 `ui/components/UnsavedChangesDialog.kt`：标题「是否保留…？」，正文「当前编辑的内容尚未保存，退出后将不会保留。」，右侧主按钮「继续编辑」、左侧次按钮「不保留」，点遮罩或系统返回同样视为继续编辑。
- 四个面板统一接入：`TaskEditorDialog`（「是否保留任务？」）、`TempTodoEditorDialog`（「是否保留待办？」）、`ScheduleScreen` 的 `ScheduleItemEditorSheet`（「是否保留日程？」）、`CountdownScreen` 的 `CountdownEditorSheet`（「是否保留倒数日？」）。空白未改动时返回直接关闭；有未保存改动时，点返回、拖拽下拉或点遮罩都会弹出确认，拖拽被拒绝后通过 `LaunchedEffect(showKeepConfirm)` 把面板弹回展开态；选「继续编辑」保留当前输入，选「不保留」放弃并关闭。

### 版本与兼容性

- **版本**：`versionCode 903` / `versionName 0.9.3`（`SettingsScreen` 与 `BackupManager` 兜底版本同步），未升级 AGP / Kotlin / Compose / compileSdk。
- 数据库保持 **Room v9**（`MIGRATION_8_9` 不变），备份格式保持 **`BackupCodec.SCHEMA_VERSION = 8`** 不变，可直接覆盖安装 v0.9.2 并保留全部数据。

### 校验

- `:app:testDebugUnitTest`、`:app:lintDebug`、`:app:assembleDebug` 全部通过；Lint **0 errors / 20 warnings / 0 hints**（与 v0.9.2 基线一致，Warning 未增加）。
- 18 个套件共 **174 项** JVM 单元测试全部通过（0 失败 0 错误）：新增 `V93LogicTest` 13 项，覆盖 6 类品牌识别与子品牌 / 未知厂商回退、各品牌 3 步指引非空且包含关键步骤、设置 5 分组默认全折叠与独立展开 / 收起、临时待办默认展开、四类编辑面板新建 / 编辑 / 单字段改动 / 改回原值判定、通知渠道 ID 为 `pomodoro_ongoing_v2` / `pomodoro_done_v3`、`OngoingNotifyKey` 运行态不随剩余秒数变化且只在结束时间 / 任务变化时变化、暂停态携带剩余秒数、`BackupCodec.SCHEMA_VERSION == 8`。
- APK **14,789,387 字节**，根目录 `鹦鹉打卡-v0.9.3.apk`，SHA-256 `15A2B21A351534A90D40CF032C05727288C3C8740255A59D6CFF1D9551D4953F`；`aapt2 dump badging` 确认包名 `com.example.dakadaka`、`versionCode 903`、`versionName 0.9.3`、`targetSdkVersion 36`、应用名「鹦鹉打卡」。保留 `鹦鹉打卡-v0.9.2.apk` 作为回退包，`鹦鹉打卡-v0.9.1.apk` 已清理。
- Android 16（API 36）Pixel 7 模拟器实测：v0.9.2 覆盖升级到 v0.9.3 后原有任务 `Drinkwater` 保留；设置页初始 5 个分组全部折叠并显示摘要，底部版本为「鹦鹉打卡 v0.9.3」，展开「后台运行与系统适配」显示「当前系统：通用 Android」、4 项状态、3 个跳转按钮与 3 步指引，同时展开「外观」时两组互不影响；首页临时待办标题行无小鹦鹉、保留计数与折叠箭头，折叠 / 展开箭头方向与卡片显隐正确，「清理已完成」只清除已完成项并保留未完成项与展开状态；空白临时待办面板返回直接关闭，输入内容后临时待办与任务面板均弹出「是否保留待办？」「是否保留任务？」，「继续编辑」保留输入、「不保留」成功放弃；番茄钟准备态条件提示可打开「后台保活向导」对话框；5 分钟专注按 Home 切后台后常驻通知保持（渠道 `pomodoro_ongoing_v2`，`showChronometer=true`、`chronometerCountDown=true`、`when=结束时间`、正文「保持专注，结束后记得去打卡」），通知栏原生倒计时从 04:27 跳到 04:24，前台服务持续运行；约 5 分钟到点后常驻通知与前台服务自动移除，完成通知（渠道 `pomodoro_done_v3`、`importance=4`、`category=alarm`、`PUBLIC`）显示「专注完成」「「Drinkwater」专注 5 分钟完成，记得去打卡」与「去打卡」动作，点击后打开 Drinkwater 任务详情并显示「累计专注 1 次 · 共 5 分钟」；日程编辑面板修改标题后返回弹出「是否保留日程？」，「继续编辑」保留输入、「不保留」放弃且原日程未改动；倒数日新建面板输入标题后返回弹出「是否保留倒数日？」，「不保留」返回空态未创建。

## v0.9.2 更新

### 新增「回收站」：软删除、恢复与三种永久删除

- **数据层（Room v8 → v9）**：`TaskEntity` / `HabitTask` 新增可空 `deletedAt: Long?`（`null` 为正常任务，非 `null` 为删除时间戳）；`DakaDatabase` 升级到 `version = 9` 并新增 `MIGRATION_8_9`（`ALTER TABLE tasks ADD COLUMN deletedAt INTEGER`），导出 `schemas/.../9.json`，`MigrationTest` 升级为 **v1 → v9** 全链路迁移并验证 `deletedAt` 可空且旧任务默认 `NULL`。
- **全面隔离回收站任务**：`TaskDao` 的正常查询（`observeTasks`、`getAllTasksWithCheckIns`、`getAllTasks`、`countTasks`、`maxSortOrder`）全部加上 `WHERE deletedAt IS NULL`，首页、统计、番茄钟、提醒排程、每日汇总、已暂停 / 已归档页与桌面小组件天然忽略回收站任务；`FocusDao.observeAll()` 只统计正常任务专注记录，新增 `getAllIncludingTrashed()` 供备份导出完整保留。
- **回收站专用 DAO 与防误删**：`observeTrashedTasks()`（按 `deletedAt DESC, id ASC`）、`getTrashedTasksWithCheckIns()`、`softDeleteTask(s)`、`restoreFromTrash(id/ids)`、`permanentlyDeleteTrashedTask(s)`（SQL 带 `AND deletedAt IS NOT NULL` 防误删保护，依赖外键自动级联清理 `check_ins` 与 `focus_sessions`）、`permanentlyDeleteAllTrashed()`，以及供后台提醒、通知打卡与小组件打卡校验的 `getActiveTask(id)`。
- **防回弹规则 `TrashRules`**：按 `deletedAt` 降序、`删除于 12月19日 14:50` 时间格式化、多选集合辅助（切换 / 全选 / 取消全选 / 清理失效 ID）；若回收站任务的到期动作是 `ExpireAction.DELETE` 且 `endDate` 已早于今天，恢复时自动清空已过期的 `endDate` 并把 `expireAction` 改为 `ARCHIVE`，避免恢复后又被 `cleanupExpired` 扫回回收站。
- **全站删除入口统一改为移入回收站**：首页左滑（Snackbar「已将「xxx」移入回收站」+「撤销」直接原样恢复）、任务编辑弹窗「移入回收站？」确认、已暂停 / 已归档页删除、到期自动清理 `cleanupExpired` 批量 `softDeleteTasks`；删除同时停止运行中的番茄钟并取消任务提醒闹钟与通知。
- **回收站页面 `TrashScreen` 与设置入口**：设置 → 任务分区「已暂停 / 已归档」下方新增「回收站（N）· 管理」/「回收站 · 查看」，无任务也可点进查看空态；`MainActivity` 新增二级路由 `Screen.Trash`（不显示底部悬浮导航）。
  - 普通模式：返回箭头 +「回收站」，非空时右上角「选择」与红色「清空」；卡片展示 `TaskGlyph`、任务名、`删除于 … · 累计 X 天`，底部「永久删除」（`DakaError`）与「恢复」（`DakaGreenDark`），恢复后提示「已恢复「xxx」」。
  - 多选模式：点「选择」或长按任意卡片进入，顶栏左「取消」、中「已选 N 项」、右「全选 / 取消全选」，系统返回键优先退出多选；卡片左侧 `DakaGreen` 实心对勾 / `DakaCheckBorder` 描边空圈；底部固定「恢复所选」与「永久删除所选」栏（`DakaCard` + 0.7dp 分隔线 + `navigationBarsPadding()`）。
  - 三种永久删除均带严谨二次确认：单独「永久删除任务？」、多选「永久删除所选任务？」、清空「清空回收站？」，文案明确 X 天打卡与专注记录将彻底删除且无法恢复；空态为柔和圆底 `TrashIcon` 线条垃圾桶 +「回收站是空的」+ 说明文案。
- **备份与回滚（`BackupCodec.SCHEMA_VERSION = 8`）**：根对象新增独立 `trashedTasks` 数组（复用任务序列化并附带 `deletedAt` 毫秒时间戳，绝不混入 `tasks`），正常 / 回收站共用 ID 去重且正常任务优先，缺失或非法 `deletedAt` 的脏数据丢弃；读取 `schemaVersion 1..7` 旧备份时 `trashedTasks` 缺省为空列表，100% 向前兼容；`BackupManager` 导出、导入预览「包含内容 · X 个回收站任务」、覆盖恢复、回滚快照与撤销恢复全部纳入回收站任务与专注记录。

### 修复与打磨

- **修复手机重启后日程闹钟不重新注册**：`ScheduleReminderRules.alarmsToSchedule(previous, desired)` 无条件返回 `desired` 全部条目，`ReminderScheduler.syncScheduleAlarms` 移除 `if (previous[id] != trigger)` 判断，重启后即使 SharedPreferences 时间戳未变也一定向系统 `AlarmManager` 重新注册。
- **修复时间轴「未开始」空心圆环被灰色竖线穿透**：`ScheduleScreen` 的 `ScheduleTimelineRow` 在绘制 `UPCOMING` 描边圆环前，先用页面背景色 `DakaBg` 绘制同半径实心圆底，空心节点干净利落。
- **版本**：`versionCode 902` / `versionName 0.9.2`（`SettingsScreen` 与 `BackupManager` 兜底版本同步），未升级 AGP / Kotlin / Compose / compileSdk。

### 校验

- `:app:testDebugUnitTest`、`:app:lintDebug`、`:app:assembleDebug` 全部通过；Lint **0 errors / 20 warnings / 0 hints**（Warning 数未增加）。
- 17 个套件共 **161 项** JVM 单元测试全部通过（0 失败 0 错误）：新增 `V92LogicTest` 10 项，覆盖 `TrashRules` 排序 / 时间格式 / 多选集合 / 过期 DELETE 恢复防回弹、真实 SQLite 下软删除与单独 / 选择 / 全部永久删除的隔离与级联语义、`BackupCodec` schema 8 的 `trashedTasks` 往返 / ID 冲突去重 / 脏数据清洗 / schema 1..7 旧备份兼容，以及同时间戳重启场景 `alarmsToSchedule` 不跳过注册；既有测试同步到 schemaVersion 8 / Room v9。
- APK **14,545,278 字节**，根目录 `鹦鹉打卡-v0.9.2.apk`，SHA-256 `6DBBBB13D802223B43A7435CB5523975422624A091F54F8B359B8DF9A619A73B`；`aapt2 dump badging` 确认包名 `com.example.dakadaka`、`versionCode 902`、`versionName 0.9.2`、`targetSdkVersion 36`、应用名「鹦鹉打卡」。保留 `鹦鹉打卡-v0.9.1.apk` 作为回退包，`鹦鹉打卡-v0.9.0.apk` 已清理。
- Android 16（API 36）Pixel 7 模拟器实测：v0.9.1 覆盖升级到 v0.9.2 后原有任务与日程表数据保留；首页左滑弹出「已将「…」移入回收站」+「撤销」；任务编辑弹窗显示「移入回收站？」完整说明与按钮文案；设置页实时显示「回收站（N）· 管理」，清空后变为「回收站 · 查看」；回收站普通模式展示图标 / 删除时间 / 累计天数 / 恢复 / 永久删除，恢复后提示「已恢复「…」」并回到首页，空态显示线条垃圾桶与说明；长按进入多选后顶栏「取消 / 已选 N 项 / 全选 / 取消全选」与底部「恢复所选 / 永久删除所选」正常，系统返回键优先退出多选；单独永久删除、多选永久删除、清空回收站三种二次确认文案与执行结果均正确，正常任务不受影响；日程时间轴 22:00「未开始」空心圆环不再被竖线穿透；设置页版本显示 v0.9.2。

## v0.9.1 更新

### 去掉鹦鹉圆钮，三连击直出 6-Tab 悬浮胶囊导航

- **删除中间圆钮与两段式展开**：移除 `DockMenuButton`、`dockExpanded` 展开逻辑与全屏压暗点击层，底部只保留「完全隐藏 ↔ 6-Tab 悬浮胶囊栏（`FloatingPillDock`）」两种状态，显示期间页面可自由滑动、不阻塞触摸。
- **三连击直出 6 个 Tab**：在 6 个一级页面以及从首页概览卡进入的二级「数据回顾」页左上角标题连续点击 3 下（1.5 秒窗口）直接弹出导航栏；顺序为 **今天 · 日程 · 专注 · 倒数日 · 回顾 · 设置**，360dp 窄屏单行等分不换行、不截断；新增手绘线条 `ScheduleTabIcon`。
- **收回规则**：弹出后 10 秒无操作自动收回；通过胶囊切换 Tab 后停留 5 秒自动收回；系统返回键优先收起导航栏；从首页概览卡进入二级数据回顾页时不再自动弹出。
- **常驻开关与文案正式化**：设置 → 外观开关改名「常驻底部导航栏」，副标题说明三连击与番茄钟沉浸规则（复用 DataStore `dock_always_visible`）；第 1 下提示「再点 2 次打开导航」、第 2 下「再点 1 次打开导航」、第 3 下无文字直接弹出；首次首页引导「连点左上角标题 3 次可打开底部导航」；提示胶囊全部纯文字、不再渲染小鹦鹉图标；番茄钟计时中点击标题提示「专注计时中，暂停或结束后可切换页面」。

### 新增「日程表」页面（多表切换 + 此刻节奏 + 垂直时间轴 + 到点提醒）

- **顶栏与多表切换**：标题「日程」与首页 30sp 同款对齐，右上角绿色「＋添加」胶囊；无表时展示空态（创建日程表 / 生成工作日示例）；有表时横向胶囊切换，长按支持重命名、复制一份、删除此表（二次确认），末尾「新建表」。
- **此刻节奏卡与时间轴**：每分钟自动刷新当前时段——显示当前生效表、进行中条目（时间范围 + 标题）或「当前空闲」以及下一项预告；时间轴左侧等宽时间列、中间极细连接线与状态圆点（已过淡灰点 / 即将到来空心环 / 当前实心主题色点 + 外环），当前卡片带主题色描边与「进行中」徽标，已过条目柔和变淡，显示时长标签、备注与提醒铃铛。
- **条目编辑面板**：标题必填、系统 24 小时制开始 / 结束时间选择（结束必须严格晚于开始，行内报错）、12 色 `HabitPalette`、可折叠备注、「到点提醒」开关（Android 13+ 开启时请求通知权限）、左滑删除 + Snackbar 撤销、编辑模式底部删除此条。
- **到点提醒与数据层**：仅当前生效日程表中开启提醒的合法条目到点发送本地通知，支持今日 / 次日下一分钟排程，开机、时间 / 时区变化与备份恢复后自动重排；Room 从 **v7 升级到 v8**（新增 `schedule_plans` / `schedule_items`，外键级联删除，导出 `8.json`），`MigrationTest` 覆盖 v1→v8 全链路；备份格式升级到 **schemaVersion 7**，完整保留并兼容 schemaVersion 1～6 旧备份。

### 修复与打磨

- **番茄钟计时态任务图标**：顶部改用 `TaskGlyph` 渲染，修复新版 `icon:` 预设任务在计时页显示字符串的问题；计时中标题仍可点击并给出沉浸提示。
- **快捷方式保存丢预设图标**：保存自定义快捷方式时统一走 `TaskIconCatalog.sanitizeForStorage(...) ?: DEFAULT_ICON`，不再丢失 24 个预设手绘图标。
- **临时待办通知权限时机**：Android 13+ 的 `POST_NOTIFICATIONS` 权限请求从保存按钮移到选择提醒时间后的回调，仅在未完成待办设置时间时请求。
- **Lint 清零 hint**：`ScheduleScreen` 的颜色索引改用 `mutableIntStateOf`，Lint 最终 `0 errors / 20 warnings / 0 hints`。
- **版本**：`versionCode 901` / `versionName 0.9.1`（设置页与备份兜底版本同步），未升级 AGP / Kotlin / Compose / compileSdk。

### 校验

- `:app:testDebugUnitTest`、`:app:lintDebug`、`:app:assembleDebug` 全部通过；Lint `0 errors` / 20 warnings / 0 hints。
- 16 个套件共 151 项 JVM 单元测试全部通过（0 失败 0 错误）：新增 `V91LogicTest` 18 项，覆盖三连击直出导航 / 1.5 秒窗口 / 正式文案、6 根 Tab、日程校验 / 清洗 / 排序 / 当前时段边界 / 生效表回退、到点提醒排程与数据清洗、备份 schema 7 与旧备份兼容；`MigrationTest` 升级为 v1→v8 全链路并验证日程表外键级联删除与索引。
- APK 14,618,794 字节，根目录 `鹦鹉打卡-v0.9.1.apk`，SHA-256 `716D5770FC2BABE7BBB5FCBAD8651775EE648795CA805BC1EFAAEB2E8D6A5672`；`aapt2 dump badging` 确认包名 `com.example.dakadaka`、`versionCode 901`、`versionName 0.9.1`、`targetSdkVersion 36`、应用名「鹦鹉打卡」。保留 `鹦鹉打卡-v0.9.0.apk` 作为回退包，`鹦鹉打卡-v0.8.2.apk` 已清理。
- Android 16（API 36）Pixel 7 模拟器实测：v0.9.0 覆盖升级到 v0.9.1 数据保留；6-Tab 胶囊在 360dp 宽度完整单行；常驻开关关闭后胶囊隐藏；设备端快速三连击标题依次出现「再点 2 次 / 再点 1 次打开导航」，第 3 下无提示直接弹出胶囊；等待 11 秒自动收回；切换 Tab 后胶囊短暂停留再收回；日程页空态、生成工作日示例、多表胶囊、此刻节奏卡、时间轴当前高亮、编辑面板与系统时间选择器均正常；番茄钟准备态 / 计时态番茄红主题、任务图标正确渲染、计时中胶囊隐藏且点击标题提示「专注计时中，暂停或结束后可切换页面」；设置页底部显示「鹦鹉打卡 v0.9.1」。

## v0.9.0 更新

### 全站统一 24 个手绘线条图标与番茄红语义

- **24 个预设图标全部改为应用内手绘线条矢量图**：新增 `TaskIconCatalog` 统一目录（ID 形如 `icon:sprout`、`icon:money`）与 24 个 `res/drawable/ic_habit_*.xml`，覆盖钱袋、硬币、钞票、涨势图、书本、笔、跑步、哑铃、莲花、水滴、餐碗、月亮、电脑、靶心、调色盘、扫帚、苹果、咖啡、药丸、音符、相机、嫩芽、睡眠、大脑；不再依赖系统彩色 Emoji，浅色 / 深色主题与选中态统一着色，线条粗细与圆润端点一致。
- **统一渲染组件 `TaskGlyph`**：首页任务卡、临时待办栏、新建 / 编辑面板 24 图标网格、自定义图标预览、快捷方式管理、任务详情、倒数日、数据回顾与桌面小组件统一经由 `TaskGlyph` 渲染；`EmojiText` 识别全部 24 个预设 ID 且不截断，任务标题格式化不泄露 `icon:` 前缀。自定义 Emoji 入口保留；历史任务与快捷方式中已保存的旧 Emoji（如 💰、💧）原样兼容显示，不强制迁移、不截断历史数据。
- **备份与快捷方式保留预设 ID**：备份编解码保留 `icon:` 预设 ID，快速快捷方式、自定义模板、本地备份导入导出和回滚快照均保持稳定；畸形 ID 回退默认图标。番茄钟恢复会话的默认图标改为 `TaskIconCatalog.DEFAULT_ICON`（旧持久化会话里已存的 🍅 原值保留），底部导航「专注」Tab 选中态沿用番茄红（`DakaTomatoDark` / `DakaTomatoSoft`），与番茄钟页面番茄红主题贯通。

### 临时待办闭环

- **点击即可编辑**：点击首页任意一条临时待办进入编辑面板，保留原 id、创建日期、完成状态与排序位置，可修改内容、提醒时间与备注；标题改为「编辑临时待办」，底部提供「删除临时待办」。
- **完成、清理与撤销**：完成后留在原栏划线变淡并可再点取消；栏头出现「清理已完成」，点击一次清理全部已完成临时待办并弹出带「撤销」的 Snackbar，撤销按原 id、完成状态与顺序完整恢复；左滑删除与撤销保持可用。Snackbar 在圆钮 / 5-Tab 展开时自动上移避让（首页与设置页），不再被底部鹦鹉圆钮遮挡。
- **一次性本地提醒**：新建或编辑临时待办可设置提醒时间（HH:mm），到点发送一次本地通知（标题为待办内容，正文「临时待办到点提醒，记得处理」），通知栏提供「标记完成」按钮可直接完成并取消后续提醒；不参与每日重置、打卡统计、连续天数、时段筛选、排序模式、番茄钟、每日汇总与桌面小组件。
- **一次性与边界规则**：提醒严格只触发一次并记录 `temp_todo_fired`；已触发的不重复重排，编辑时间会清除已触发标记后重新排程；删除、完成、关闭提醒总开关或进入免打扰时段都会取消 / 忽略本次通知；修改提醒时间会先撤销旧闹钟；备份恢复、回滚与撤销删除会清理旧闹钟并同步重排；开机与系统时间 / 时区变化后只恢复仍处于未来且待办存在、未完成、总开关开启的提醒。
- 新增 `TempTodoEditorDialog.kt` 与 `TempTodoRules.applyEdit / completedTodos`、`CheckInRepository.updateTempTodo / deleteTempTodos`、`TempTodoReminderRules`、`TempTodoReminderReceiver`、`TempTodoDoneActionReceiver`，Manifest 注册两个非导出接收器；`ReminderScheduler` 扩展 `rescheduleTempTodo / syncTempTodoAlarms / resyncTempTodoAlarms / restoreTempTodoAlarms / consumeTempTodoAlarm / forgetTempTodoFired / cancelTempTodo` 等一次性提醒排程能力。

### 召唤导航微调

- **首次进入首页引导**：首次进入首页且未开启常驻圆钮时，0.5 秒后在底部轻提示 3.2 秒「连点左上角标题 3 次可召唤鹦鹉导航」，并在 `daka_ui_hints` 写入 `summon_hint_shown` 只展示一次。
- **新增设置项「常驻鹦鹉导航钮」**：设置 → 外观新增开关（DataStore `dock_always_visible`，默认关闭）；关闭时保持三连击召唤，开启后底部居中常驻 46dp 黑白鹦鹉圆钮，点一下展开 5-Tab 胶囊，番茄钟计时期间仍自动沉浸隐藏；设置页提供清晰副标题说明。
- **召唤提示统一为纯文字 + 黑白鹦鹉头**：第 1 下「再点 2 次召唤鹦鹉」、第 2 下「再点 1 次召唤鹦鹉」，第 3 下「鹦鹉来啦」，已在场时「鹦鹉已经在啦」；提示胶囊在文案左侧渲染 16dp 黑白 `ParrotHeadIcon`，不再使用 🦜 Emoji；常驻开启时点标题也提示「鹦鹉已经在啦」并刷新提示。
- **二级回顾转场与返回更顺**：新增 `NavigationDockRules.ScreenTransitionStyle`（TAB_FADE / PUSH / POP）与 `transitionStyle(...)`，首页概览卡进入二级数据回顾使用推入动画、返回使用反向滑出，其它根 Tab 间保持淡入淡出；系统返回键与页面返回箭头统一走 `pop()`；从二级回顾返回首页时自动收回先前为回顾自动召唤的圆钮（常驻模式除外）；在二级回顾重复点「回顾」Tab 仅收回胶囊停留原页；进入二级回顾时普通模式下自动召唤圆钮并沿用 10 秒自动收回，常驻模式仅收起展开态。
- 保留 5-Tab 切换后停留 5 秒再收回、三连击 1.5 秒连击窗口、10 秒无操作自动收回等既有规则；`DockSummonRules` 抽离 `AUTO_HIDE_MS / SWITCH_LINGER_MS / GUIDE_VISIBLE_MS / isDockVisible / shouldAutoHide` 纯逻辑。

### 备份防丢

- **带日期默认文件名**：导出备份默认文件名改为 `鹦鹉打卡-yyyy-MM-dd.json`（`BackupReminderRules.defaultExportFileName`）。
- **记录上次备份时间**：DataStore 新增 `last_backup_at_millis`（`AppSettings.lastBackupAtMillis`），每次成功导出后写入；设置页数据分区展示「上次备份：yyyy-MM-dd HH:mm」或「尚未导出过备份」。
- **温和提醒不打扰**：从未备份且已有至少 3 条数据（任务数 + 打卡记录数 + 临时待办数 + 倒数日数）时提示「还没导出过备份。换手机或重装前建议导出一次，数据更安心。」；已备份且距上次超过 14 天（严格大于 14 天）提示「距上次备份已超过 14 天，建议再导出一份，避免数据丢失。」；不弹窗、不阻塞，仅作为设置页内的一条低对比度文案。
- 新增 `BackupReminderRules` 纯逻辑（阈值、数据量判断、日期格式化、默认文件名）。

### 工程清理与兼容性

- 删除冗余启动图标 `res/mipmap-anydpi/ic_launcher.xml` 与 `ic_launcher_round.xml`，统一保留 `ic_launcher_parrot*`；全项目清理 `Uri.parse` → `.toUri()`、`edit().apply()` → `prefs.edit {}`、`Bitmap.createBitmap` → `androidx.core.graphics.createBitmap`，补齐小组件布局中文文案到 `strings.xml`。
- `gradle/libs.versions.toml` 新增测试依赖 `org.json:json:20231013` 与 `org.xerial:sqlite-jdbc:3.41.2.2`（仅 `testImplementation`，不进入 APK 运行时）；Lint 警告从 61 条降至 21 条（剩版本建议、widget 布局属性、方向锁定与 1 条测试依赖未走 catalog 等刻意保留项）。
- 版本号 `versionCode 900` / `versionName 0.9.0`（`SettingsScreen` 与 `BackupManager` 兜底版本同步）；数据库保持 **Room v7**、备份保持 **schemaVersion 6** 完全不变，兼容 `schemaVersion 1..6` 旧备份；未升级 AGP / Kotlin / Compose / compileSdk，未新增网络权限或运行时第三方依赖，可直接覆盖安装并保留全部数据。

### 校验

- `:app:testDebugUnitTest`、`:app:lintDebug`、`:app:assembleDebug` 全部通过；Lint `0 errors` / 21 warnings / 1 hint。
- 15 个套件共 133 项 JVM 单元测试全部通过（0 失败 0 错误）；新增 `V90LogicTest`（18 项）覆盖 24 预设 ID 识别与旧 Emoji 兼容、畸形回退、标题不泄露前缀、`EmojiText` 不截断、快捷方式与备份保留预设、临时待办编辑身份保留、批量清理 / 撤销、一次性提醒今日未来 / 明日 / 跨月 / 映射消费 / 取消判定 / 开机恢复、常驻与三连击自动收回、引导文案与 key、二级回顾转场全部分支、默认导出文件名、14 天边界与数据量门槛、时间格式化。
- APK 14,499,237 字节，根目录 `鹦鹉打卡-v0.9.0.apk`，SHA-256 `0F420D4EE6EC5CD5E39EF44174C97DEE671A433DB6C886F4325D36FB84B8B14B`；`aapt2 dump badging` 确认包名 `com.example.dakadaka`、`versionCode 900`、`versionName 0.9.0`、`targetSdkVersion 36`、应用名「鹦鹉打卡」。保留 `鹦鹉打卡-v0.8.2.apk` 作为回退包，旧版 v0.6.x～v0.8.1 安装包已清理。
- Android 16（API 36）Pixel 7 模拟器实测：首页首次引导胶囊正常出现；新建任务样式面板 24 个手绘线条图标全部正常渲染；三连击标题显示黑白鹦鹉头 +「鹦鹉来啦」提示与底部黑白鹦鹉圆钮；设置页「常驻鹦鹉导航钮」开启后 6 秒圆钮仍驻留，设置页数据分区显示「尚未导出过备份」与版本 v0.9.0；点击已有临时待办进入「编辑临时待办」并设置 11:12 提醒后，到点收到一次性通知（标题「Makeparcel」、正文「临时待办到点提醒，记得处理」、动作「标记完成」），点击「标记完成」后待办变为划线完成态；点击「清理已完成」弹出完整可见的撤销条且上移避开圆钮。

## v0.8.2 更新

- **数据回顾改为二级页，进入即自动召唤鹦鹉**：首页顶部概览卡（文案改为「今日进度」，进度条下新增右对齐的「数据回顾 ›」提示）点击后不再切走底部主 Tab，而是把数据回顾压入返回栈：左上角带返回箭头，按返回箭头或系统返回键都能回到首页；同时底部居中位置自动弹出收起态的鹦鹉圆钮（无需连点标题），并沿用原规则——10 秒无操作自动收回。自动收回后仍可在左上角「数据回顾」标题上连点 3 下重新召唤（每下仍有「再点 n 次召唤鹦鹉」提示，1.5 秒连击窗口与切换后 5 秒停留规则不变）。从 5-Tab 胶囊点击「回顾」进入的根 Tab 保持原样：30sp 大标题、无返回箭头、不自动弹出圆钮。
- **二级页导航边界更严谨**：`NavigationDockRules.isDockCapable(screen, stackDepth)` 明确区分根 Tab 与二级页——栈深 ≤ 1 按根 Tab 规则判断；栈深 > 1 时仅数据回顾（`Screen.Stats`）允许临时召唤，任务详情、带 `taskId` 的番茄钟、已暂停 / 已归档等其余二级页仍不显示导航。
- **鹦鹉图标更简单可爱**：
  - 召唤圆钮的 `ParrotHeadIcon` 从实心剪影改为单色描边小鸟头：圆润头部轮廓 + 一笔卷呆毛 + 实心向下轻钩的弯喙 + 带高光的圆点眼；浅色主题近黑、深色主题近白，保留干净的黑白观感。
  - 临时待办的 `TempTodoIcon` 从带树枝的剪影改为侧身圆胖线稿：头身一体圆润轮廓 + 头顶小卷羽 + 向下轻钩的实心小喙 + 圆点眼 + 一笔翅膀弧 + 两只小脚，去掉树枝与复杂装饰，在标题栏与渐变卡片上小尺寸也更清楚。
- **番茄钟改为番茄红主题**：`Theme.kt` 新增 `tomato / onTomato / tomatoDark / tomatoSoft / tomatoTrack` 色组（浅色主色 `#C94E43`、深色 `#E07A6E`，并配套柔和底、描边轨道与高对比文字色），番茄钟页面全部换装：计时表盘圆环（准备态与计时中为饱和番茄红弧线、刻度与端点；暂停态保留同色系但降低饱和度，不再变灰）、中心状态文字、时长选择胶囊、主按钮「开始专注 / 暂停 / 继续专注 / 去打卡」、免打扰提示条与「去开启」、完成面板、自定义输入框聚焦色等。首页顶部「专注中 / 已暂停」横幅与任务详情页「开始番茄钟」入口卡同步使用番茄红配色。
- **兼容性**：版本号 `versionCode 802` / `versionName 0.8.2`，数据库保持 Room v7、备份格式保持 `schemaVersion 6` 不变；可直接覆盖 v0.8.1 安装并保留全部数据，无新增第三方依赖或权限。
- **Android 16（API 36）Pixel 7 模拟器实测**：首页概览卡「今日进度 / 数据回顾 ›」点击进入带返回箭头的二级页并自动显示鹦鹉圆钮；等待 12 秒确认自动收回，随后三击「数据回顾」标题确认逐次提示与重新召唤；返回键回到首页正常；番茄钟准备、计时、暂停三态圆环与按钮均为番茄红色系，暂停后横幅与详情入口卡同色；新图标在浅色与深色主题下均清晰可辨。

### 校验

- `:app:testDebugUnitTest`、`:app:lintDebug`、`:app:assembleDebug` 全部通过；Lint `0 errors` / 61 warnings。
- 14 个套件共 115 项 JVM 单元测试全部通过（0 失败 0 错误）；新增 `V82LogicTest`（3 项）覆盖根 Tab 可导航判定、数据回顾二级页可临时召唤、其它二级页不可召唤。
- APK 14,465,516 字节，根目录 `鹦鹉打卡-v0.8.2.apk`，SHA-256 `F43EC352FA70B8778B0E5C5D2D804947603846DC119A31EA07DF6DC7895CA315`；`aapt2 dump badging` 确认包名 `com.example.dakadaka`、`versionCode 802`、`versionName 0.8.2`、`targetSdkVersion 36`、应用名「鹦鹉打卡」。

## v0.8.1 更新

- **临时待办与普通打卡任务用淡线分隔**：首页临时待办栏下方新增一条 0.7dp 的极简淡线，位于临时待办列表与下方时段筛选 / 普通任务之间；只在存在临时待办且下方有普通任务时显示，没有普通任务时不出现多余分隔线。
- **简约鹦鹉线条图标**：`TempTodoIcon` 重画为极简线条风格，仅保留圆头描边的头身轮廓、弯钩小喙、一颗小眼睛与一笔翅膀，去掉树枝、渐变底与复杂剪影；标题栏、新建选择面板、创建面板与待办行统一使用。
- **牡丹小鹦鹉渐变卡片行**：临时待办卡片行改为水平三色渐变，浅色主题为珊瑚红 → 暖黄 → 嫩绿（`#F8D4CA → #F8E5B0 → #CDE9C5`），深色主题为对应的暗红棕 → 暗黄绿 → 深绿；完成后渐变、图标与文字一起变淡，仍保留删除线与取消功能。
- **创建面板输入提示**：临时待办标题输入框的占位提示改为「任务名称」，去掉「例如：取快递、交电费、带钥匙」示例文案。
- **新建任务面板精简**：移除「+ 自定义快捷方式」下方在无快捷方式时显示的整段说明文字，保留「快捷方式」标题与「+ 自定义快捷方式」按钮。
- **兼容性**：版本号 `versionCode 801` / `versionName 0.8.1`，数据库保持 v7、备份格式保持 `schemaVersion 6` 不变；可直接覆盖 v0.8.0 安装并保留全部数据，无新增第三方依赖或权限。
- **已用 Android 16（API 36）Pixel 7 模拟器实测**：创建临时待办、标题占位「任务名称」、红黄绿渐变卡片行、简约线条鹦鹉图标、完成态变淡划线、与普通任务之间的淡线分隔、新建任务面板快捷方式说明已移除，以及浅色 / 深色主题显示均正常。

### 校验

- `:app:testDebugUnitTest`、`:app:lintDebug`、`:app:assembleDebug` 全部通过；Lint `0 errors` / 61 warnings。
- 13 个套件共 112 项 JVM 单元测试全部通过（0 失败 0 错误）。
- APK 14,448,277 字节，根目录 `鹦鹉打卡-v0.8.1.apk`；`aapt2 dump badging` 确认包名 `com.example.dakadaka`、`versionCode 801`、`versionName 0.8.1`、`targetSdkVersion 36`、应用名「鹦鹉打卡」。

## v0.8.0 更新

### 一级页面标题位置彻底对齐

- 上一版把五个一级页标题字号 / 字重统一为 30sp Bold 后，位置仍有偏差：首页「今天」文字距屏幕左缘 **20dp**、顶端距状态栏下沿 **18dp**；其余四页顶栏原本左右内边距 14dp，并在标题前多放了 10dp 占位，文字落在 24dp / 8dp。
- 新增 `RootTitleStartPadding = 20dp` 与 `RootTitleRowTopPadding = 10dp` 统一基准：四个非首页一级页（番茄钟 / 倒数日 / 数据回顾 / 设置）的根 Tab 顶栏改为 start = 20dp、top = 10dp（叠加 `SummonTitle` 自带 8dp 字内上留白正好 18dp），并移除额外的 10dp Spacer；首页复用同一左基准（列表上边距 14dp + 标题字内上留白 4dp = 18dp）。五个一级页大标题的左缘与顶端现在完全一致；带返回箭头的二级页保持原 18sp 顶栏与间距不变。

### 临时待办

- **入口**：首页右上角「＋ 新建」改为选择面板，内含「新建任务」与「临时待办」两个入口；「新建任务」仍进入原任务编辑面板，「临时待办」进入轻量创建面板。桌面快捷方式「新建任务」仍直接打开任务编辑面板。
- **创建面板**：内容输入框是唯一必填项（最多 80 字，最多 3 行）；创建日期自动记录为当天并展示，创建后长期保留；「提醒时间」与「备注」是可选折叠区，默认收起，需要时再展开填写。提醒时间通过系统时间选择器设置（HH:mm），仅作记录与首页展示，**不接入任何通知 / 闹钟 / 免打扰 / 每日汇总**；备注最多 200 字。不提供图标与配色选择。
- **固定图标**：`TempTodoIcon` 用 Canvas 手绘站在树枝上的小鹦鹉，身体与尾羽填充**绿 → 黄 → 红三色渐变**，搭配低饱和三色渐变圆角底；浅色 / 深色主题下都保持辨识度，创建面板、选择面板和首页待办行共用同一图标。
- **首页独立栏位**：位于「今日概览」下方、习惯任务列表上方（时段筛选 / 排序栏之前）；没有临时待办时整栏隐藏。栏头显示小鹦鹉图标、标题与未完成件数（全部完成时显示「全部完成」），新建待办排在最上方。
- **完成与删除**：点右侧圆圈标记完成，完成后留在原栏不移动、不消失，内容显示删除线并变淡，图标柔和降透明度，可随时再点圆圈取消；左滑随时可删除（同样露出红色删除背景）并弹出带「撤销」的 Snackbar，撤销按原 id、完成状态与位置恢复。
- **完全独立于打卡体系**：使用独立 `temp_todos` 表与 `TempTodo` 模型，不参与每日重置、打卡统计、连续天数、时段筛选、排序模式、番茄钟、提醒排程与三个桌面小组件；跨零点只刷新首页日期，不会清空或改动临时待办。独立模型与 DAO 也为后续单独做临时待办桌面小组件预留了清晰边界。

### 数据与备份

- Room 数据库升级到 **v7**：`MIGRATION_6_7` 新增独立 `temp_todos` 表（`id / content / createdDate / reminderTime / note / done / sortOrder`），导出 `app/schemas/com.example.dakadaka.data.local.DakaDatabase/7.json`，旧数据全部保留。
- 备份协议升级为 **`schemaVersion 6`**：根对象新增 `tempTodos`，导出 / 覆盖恢复 / 回滚快照、导入预览的「包含内容」与导出 / 恢复 / 回滚结果提示都纳入临时待办数量；读取 schemaVersion 1～5 旧备份时 `tempTodos` 缺省为空列表。覆盖恢复前自动保存的回滚快照包含当前临时待办，可随时撤销恢复。
- 版本号 `versionCode 800` / `versionName 0.8.0`，`SettingsScreen` 与 `BackupManager` 兜底版本号同步为 `0.8.0`；无新增第三方依赖或权限，可直接覆盖安装且不丢失原有数据。

### 工程与校验

- 新增 `V80LogicTest`（11 项）覆盖临时待办清洗 / 长度上限 / 提醒时间归一 / 按 id 去重、创建日期文案、删除短标题、恢复排序、与任务列表隔离、备份 schema 6 往返与脏数据清洗、schema 5 旧备份兼容；`MigrationTest` 扩展为 v1→v7 全链路迁移并校验 `temp_todos` 表结构与插入。
- 单元测试共 112 项全部通过（13 个套件，0 失败 0 错误）；Lint `0 errors` / 61 warnings；`:app:assembleDebug` 成功，APK 14,402,177 字节，根目录 `鹦鹉打卡-v0.8.0.apk`；`aapt2 dump badging` 确认 `com.example.dakadaka`、`versionCode 800`、`versionName 0.8.0`、`targetSdkVersion 36`、应用名「鹦鹉打卡」。
- 本机没有安卓真机 / 模拟器，以下内容建议安装后在真机确认：五个一级页 30sp 标题在视觉上是否完全齐平；「＋新建」选择面板 → 创建临时待办（必填校验、折叠提醒时间与备注、时间选择器）；首页临时待办栏的位置、空栏隐藏、完成后划线变淡与取消、左滑删除与撤销；从 v0.7.3 覆盖安装后的数据库迁移与旧数据保留；本地备份导出 / 恢复预览中的临时待办条数与回滚。

## v0.7.3 更新

### 切换页面后 5-Tab 导航停留 5 秒再消失

- **切换一级页面不再瞬间收起胶囊**：在展开的 5-Tab 悬浮胶囊里点击任意 Tab 后，胶囊保持展开并跟随切换后的页面选中态，不再立刻消失；5 秒内没有操作自动收回并完全隐藏（不是退回圆钮）。
- **5 秒内可连续切换**：5 秒倒计时内再点任意 Tab（包括当前 Tab）会切换页面并重新计 5 秒；5 秒内触摸新页面同样会重置这 5 秒倒计时。
- **两种自动收回时长分工清晰**：召唤圆钮 / 点圆钮展开 / 点空白或返回键收起等常规召唤阶段仍保持 10 秒无操作自动收回；只有通过 Tab 切换过页面后的停留阶段为 5 秒。`DockSummonRules.autoHideDelayMs(afterTabSwitch)` 统一给出：`afterTabSwitch = true` 返回 5 秒（`SWITCH_LINGER_MS = 5000`），否则返回 10 秒（`AUTO_HIDE_MS = 10000`）。
- **边界保持一致**：切到运行中的番茄钟一级页仍按沉浸规则立即隐藏（不等 5 秒）；推入任务详情 / 已暂停等二级页面仍立即收回并清空连击进度；通过首页概览卡等非胶囊入口切页时，如果导航本来已召唤则保留并按 5 秒收回，没召唤则不会凭空出现。

### 五个一级页面左上角标题统一为首页同款大标题

- 「今天」「番茄钟」「倒数日」「数据回顾」「设置」五个一级页面的左上角标题统一为 **30sp Bold**（与首页「今天」完全一致），替换原先另外四个页面 18sp SemiBold 的小标题；`SummonTitle` 默认字号 / 字重同步改为 30sp Bold。
- 配套调整五个页面顶部栏排版：四个非首页页面的顶部栏在根 Tab 态去掉上下 8dp 外留白，由标题自带的 8dp 隐形点击留白承担，标题视觉起始位置仍为状态栏下方 8dp，触控高度约 52dp；标题变大后「倒数日」页右上角「新建」按钮与 30sp 标题同一行自然居中；返回箭头二级页（如带 taskId 的番茄钟页 / 设置二级页）保持原 18sp 顶栏不变。

### 工程与校验

- `DockSummonRules` 新增 `SWITCH_LINGER_MS = 5_000L` 与 `autoHideDelayMs(afterTabSwitch)`；新增 `V73LogicTest`（4 项）覆盖切换停留 5 秒、常规召唤仍 10 秒、切换后导航保留以及切到番茄钟运行页仍立即沉浸隐藏。
- 版本号 `versionCode 703` / `versionName 0.7.3`，`SettingsScreen` 与 `BackupManager` 兜底版本号同步为 `0.7.3`；Room 数据库仍为 v6、备份仍为 `schemaVersion 5`（不改表结构），无新增第三方依赖或权限，可直接覆盖安装且不丢数据。
- 单元测试共 101 项全部通过（0 失败），Lint `0 errors`（61 个版本建议 / KTX 风格 / 小组件布局类 warning），`:app:assembleDebug` 成功，根目录 `鹦鹉打卡-v0.7.3.apk` 为新版安装包。
- 本机没有安卓真机 / 模拟器，以下内容建议安装后在真机确认：5-Tab 胶囊切换页面后停留 5 秒再消失的节奏与点击空白收起、连续快速切 Tab 的倒计时重置、切到番茄钟运行页仍立即隐藏、五个一级页 30sp Bold 大标题在窄屏下与右上角「新建」按钮的对齐。

## v0.7.2 更新

### 隐藏式圆钮：左上角标题连点 3 下召唤鹦鹉

- **圆钮默认完全隐藏**：底部导航圆钮不再常驻，首页 / 专注 / 倒数日 / 回顾 / 设置五个一级页面平时保持干净无遮挡；列表底部额外留白同步从 66dp 收缩回 0，页面可视空间更完整。
- **左上角标题三连击召唤**：在五个一级页面的左上角标题文字（「今天」「番茄钟」「倒数日」「数据回顾」「设置」）上连续点击 3 下，圆钮会在底部居中原位置弹出；相邻两次点击需在 1.5 秒内完成，超时自动从第 1 下重新计数；标题点击无涟漪、不改变原有视觉位置与顶栏高度。
- **每次点击都有底部轻提示**：第 1 下底部提示「再点 2 次召唤鹦鹉」，第 2 下「再点 1 次召唤鹦鹉」，第 3 下弹出圆钮并轻确认震动、提示「🦜 鹦鹉来啦」；提示为底部居中的轻量小胶囊（不拦截触摸），1.4 秒后自动淡出；圆钮出现后提示会自动抬到圆钮 / 胶囊上方，避免遮挡。圆钮已在场时再点标题，会刷新倒计时并提示「🦜 鹦鹉已经在啦」。
- **召唤后 10 秒无操作自动收回**：任意触摸、点圆钮展开 / 收起胶囊、点空白或按返回键收起胶囊都会重新计时；连续 10 秒没有任何操作，圆钮（若处于展开态则连同胶囊）自动收回并完全隐藏；点击任意 Tab 切换页面立即隐藏并回到无圆钮状态。离开一级页面或进入番茄钟运行沉浸态会自动收回；番茄钟倒计时运行中点击标题保持沉浸不召唤，并提示「专注进行中，暂停或结束后再召唤鹦鹉」。
- **黑白小鹦鹉头圆钮**：`46dp` 圆钮内图标由 Bento 网格换成手绘 `ParrotHeadIcon` 单色剪影——圆润头部 + 头顶冠羽 + 弯钩喙，眼睛留白；浅色模式近黑、深色模式近白，保持干净的黑白小鹦鹉头观感。
- **首页「＋新建」移到右上角**：从右下角悬浮按钮移到「今天」标题同一行的右上角，保持绿色圆角胶囊样式（`＋ 新建`）；排序模式时柔和淡出隐藏，退出排序恢复；不再需要为底部圆钮让位，首页列表底部留白从 96dp 改为 24dp + 当前导航留白。

### 工程与校验

- 新增 `DockSummonRules` 纯逻辑（三连击计数 / 1.5 秒窗口 / 提示文案 / 10 秒自动收回常量 / 默认隐藏判定）与 `V72LogicTest`（10 项），并在 `Controls.kt` 新增 `ParrotHeadIcon` 与无涟漪可点击标题 `SummonTitle`。
- 版本号 `versionCode 702` / `versionName 0.7.2`，`SettingsScreen` 与 `BackupManager` 兜底版本号同步为 `0.7.2`；Room 数据库仍为 v6、备份仍为 `schemaVersion 5`（不改表结构），无新增第三方依赖或权限，可直接覆盖安装且不丢数据。
- 单元测试共 97 项全部通过（0 失败），Lint `0 errors`（61 个版本建议 / KTX 风格 / 小组件布局类 warning），`:app:assembleDebug` 成功，根目录 `鹦鹉打卡-v0.7.2.apk` 为新版安装包。
- 本机没有安卓真机 / 模拟器，以下内容建议安装后在真机确认：五个一级页左上角标题三连击手感与提示位置、黑白小鹦鹉头圆钮观感、10 秒无操作自动收回（含胶囊展开中自动收回）、首页右上角「＋ 新建」与标题的视觉对齐、番茄钟运行中不可召唤。

## v0.7.1 更新

### 可收纳 5-Tab 灵动胶囊导航

- **设置纳入一级 Tab**：底部导航升级为「今天 · 专注 · 倒数日 · 回顾 · 设置」五个一级页面；设置页处于一级 Tab 栈根时隐藏左上角返回箭头、标题自然对齐，底部内容加上底部导航避让留白；从设置进入「已暂停 / 已归档」仍作为二级页推入，保留返回箭头与 18dp 水平推入 / 返回转场。
- **默认收起为极简圆钮**：底部只悬浮一枚 `46dp × 46dp` 纯白微边框圆形触发钮（`0.8dp` 发丝描边、0 阴影、语义「打开导航菜单」），中心是新增的 `2×2` Bento 圆角网格图标 `DockMenuIcon`；收起态底部安全留白从 88dp 收缩到 66dp，页面可视空间更通透。
- **点击原地展开 5-Tab 胶囊**：宽度 `fillMaxWidth` 并限制最大 `400dp`、左右 16dp 留白，`26dp` 大圆角 + 发丝描边 + 0 阴影，`spring` + 淡入缩放展开；五个 Tab 严格 `weight(1f)` 等分，图标 20dp、文案 10.5sp 单行不换行，360dp 窄屏也不拥挤；选中项带 `DakaGreenSoft` 柔和底 + `DakaGreenDark` 图标与加粗文字。
- **零负担自动收起**：展开时覆盖一层极轻（4% 压暗）无水波纹全屏点击层，点任意空白处立刻收起；点击任意 Tab（包括当前已选 Tab）立即切换并收回圆钮；展开时按系统返回键优先收起底栏而不是退出 App；离开一级 Tab 或进入番茄钟沉浸态自动重置为收起。
- **修复后台番茄钟导致导航消失**：沉浸隐藏改为仅在「当前停留在番茄钟页面且正在倒计时运行」时生效；番茄钟在后台计时时，首页 / 倒数日 / 回顾 / 设置页仍可随时唤出导航切换页面。
- **首页顶栏极致纯净**：移除右上角设置图标，只保留左侧「今天」大标题 + 日期星期副标题；「+ 新建」胶囊回到右下角常规贴近底边的位置，与居中 46dp 圆钮处于同一底线、左右错开，不再被顶高悬空；5-Tab 胶囊展开时「+ 新建」柔和淡出避让，收起后立刻淡入。

### 体验微修

- **首页时段筛选自动兜底**：没有任何晨间 / 晚间任务时自动清空旧筛选条件；排序态或无时段任务时有效筛选一律回到「全部」，杜绝筛选条消失却仍把列表滤空的边界状态。
- **小组件配置页深浅色修复**：状态栏 / 导航栏图标深浅跟随 App 实际主题（含手动锁定深色 / 浅色）；页面根布局显式铺设主题背景色并加上底部导航栏 padding；无数据时的取消按钮改为「取消添加」并真正接入取消逻辑。
- **倒数日小组件徽章改真圆角胶囊**：新增 `widget_badge_bg.xml` 圆角胶囊背景与浅 / 深色默认底色；Android 12+ 通过 `setColorStateList` 动态着色保持圆角，Android 8～11 优雅使用默认圆角底色；修复此前 `setBackgroundColor` 把圆角刷成直角的问题。
- **详情页请假也能顺手写随笔**：今日已请假时直接露出「今日随笔」快捷入口，未填写时提示「记一句今日请假原因或随笔…」。

### 工程与校验

- 新增 `NavigationDockRules` 纯逻辑（5-Tab 根路由判定、番茄钟沉浸隐藏判定、首页时段筛选兜底）与 `V71LogicTest`（7 项）。
- 版本号 `versionCode 701` / `versionName 0.7.1`，`SettingsScreen` 与 `BackupManager` 兜底版本号同步为 `0.7.1`；Room 数据库仍为 v6、备份仍为 `schemaVersion 5`（不改表结构），无新增第三方依赖或权限，可直接覆盖安装且不丢数据。
- 单元测试共 87 项全部通过（0 失败），Lint `0 errors`（61 个版本建议 / KTX 风格 / 小组件布局类 warning），`:app:assembleDebug` 成功，根目录 `鹦鹉打卡-v0.7.1.apk` 为新版安装包。
- 本机没有安卓真机 / 模拟器，以下内容建议安装后在真机确认：圆钮 ↔ 5-Tab 胶囊展开 / 收起动画、点空白与返回键收起、首页「+ 新建」与居中圆钮的底部对齐、设置作为一级 Tab 的返回与底部留白、小组件配置页深浅色状态栏图标、倒数日小组件徽章在 Android 12+ 与 8～11 上的圆角效果。

## v0.7.0 更新

### 请假 / 跳过今天（防断签）

- 三种入口都能把某一天设为「请假」：首页长按任务面板、任务详情页「今日请假」胶囊、月历单日记录弹窗（支持今天与历史有效日期补标 / 取消）。
- 请假日不算今日待办、不响单任务提醒、不进晚间未完成汇总、不出现在今日待办小组件；把今天设为请假时会立即收起已弹出的单任务通知与已完成条件的每日汇总。
- **不断签也不虚增**：累计天数只计真正完成的天数；`每天` 任务请假日桥接跳过，`指定星期` 任务命中计划星期时视同休息日桥接，`每周 N 次` 把当周配额折算为 `min(配额, 当周有效天数 − 请假天数)`，整周全部请假直接豁免桥接。
- **请假与打卡严格互斥**：当天已请假时单击首页 / 详情页圆圈会先取消请假回到待打卡（保留随笔）；之后正常打卡、月历单击或通知栏 / 小组件打卡都会自动清除请假标记；无随笔且无次数的空请假记录取消时直接删除。
- 数据回顾完成率的分母与区间目标天数同步剔除请假日；后台闹钟的轻量任务映射补齐完整打卡记录，确保到点能识别「今日已请假」并静默跳过。
- 请假规则抽成 `CheckInSkipRules` 纯逻辑，仓库写入与单元测试共用同一套决策。

### 时段分组筛选

- 任务新增「所属时段」：随时（默认）/ 晨间 / 晚间，在新建 / 编辑面板的属性摘要卡中选择。
- 首页仅当至少有一个活跃任务设为晨间或晚间时，才在概览卡下方显示「全部 · 晨间 · 晚间 · 随时」筛选胶囊；任务卡副标题前柔和显示时段标签；全部任务都是「随时」时不出现筛选栏。

### 两个 2×2 桌面小组件

- **倒数日（2×2）**：顶部重复徽章、标题（最多两行）、「还有 / 已过」大号数字（颜色取该倒数日主题强调色）、「就是今天」状态与目标日期；点击打开 App 并直接进入倒数日页。
- **习惯月度格子（2×2）**：顶部 `图标 + 任务名` 与 `连续 X 天`，下方用 `Canvas` 离屏绘制 GitHub 风格月历格子——已完成实心主题色圆角块、请假空心主题色圆圈、今天细描边、过去未打卡柔和底格、未来 / 范围外极淡底格，并带「一二三四五六日」微字表头；点击直接进入该任务详情。
- 两个小组件都带极简 Compose 配置页，可绑定某个倒数日 / 活跃任务；绑定保存在 `daka_widget_bindings` 并已纳入系统备份规则；未绑定或目标被删时自动回退到排序最靠前的即将到来倒数日 / 第一个活跃任务，完全没有数据时显示空状态。
- 统一由 `WidgetUpdater.refreshAll` 刷新：应用启动、后台打卡收尾、任务与倒数日变化、跨零点、备份恢复 / 回滚、开机与时间时区变化都会同步刷新三个桌面小组件。

### 全应用 UI 升级（雾灰底 · 微描边 Bento · 等宽数字）

- **主题与组件**：浅色模式改为温润雾灰底 `#F3F4F1` + 纯白卡片 + 发丝描边，深色模式 `#0E100E` / `#171A16`；新增零阴影微描边容器 `DakaSurfaceCard` 与 `tnum` 等宽数字样式（大号展示数字带紧凑字距），应用到首页进度、详情统计、统计完成率、倒数日数字与番茄钟倒计时。
- **悬浮胶囊底栏与转场**：底部悬浮胶囊导航承载「今天 · 专注 · 倒数日 · 回顾」四个一级模块，仅一级页显示且番茄钟计时运行态自动收起，进入详情 / 设置等二级页隐藏；一级 Tab 之间 160ms 交叉淡入淡出，推入二级页从右微滑入淡入并带 18dp 位移，返回反向滑出。
- **首页**：顶栏精简为标题 + 日期 + 唯一设置按钮；顶部「今日概览 Bento 卡」显示大号等宽进度与进度条、今日专注时长或最近倒数日提示，点击切到回顾页；任务卡独立成微描边卡片，下方自动收纳「已完成与免签 · N」折叠分组（柔和降对比度）；长按任务弹出极简快捷面板（今日请假 / 取消请假、开始番茄专注、编辑任务、调整列表顺序，手势冲突不再打架）；「+ 新建」胶囊避让底栏。
- **新建 / 编辑任务面板渐进式收纳**：顶部 52dp 样式头像与名称并排，点头像展开 24 图标 + 自定义 Emoji + 12 套配色面板；其余属性收进一张摘要卡（所属时段、打卡频率、每日目标、每日提醒、任务有效期、暂停任务），同一时间只展开一项；快捷方式管理符号改为 `✎`。
- **任务详情**：顶部新增今日请假快捷胶囊；统计区改为 3 列 Bento 卡（当前连续 / 累计完成 / 最长连续）+ 专注时长条；月历改为柔光色块（已打卡柔光圆角块 + 主题色加粗数字、请假 1.5dp 空心圆圈、今天细描边、随笔右上角小圆点）；单日记录弹窗新增「当日请假」开关并保留随笔。
- **番茄钟**：准备态与计时态共用同一个带 60 枚极细圆周刻度的表盘圆环，计时弧线末端带柔和圆点；结束结算延迟 300ms 发完成通知期间继续持有 WakeLock，在 `finally` 中释放，新会话开始会先安全取消旧的延迟释放。
- **数据回顾 / 倒数日**：统一换装 `DakaSurfaceCard` 与等宽数字；倒数日按「即将到来在前、已过在后」统一排序；倒数日编辑面板 12 色选择器改为 2×6 等宽网格。

### 数据与备份

- Room 数据库 `v5 → v6`：`MIGRATION_5_6` 为 `tasks` 新增 `timeSlot TEXT NOT NULL DEFAULT 'ANYTIME'`、为 `check_ins` 新增 `skipped INTEGER NOT NULL DEFAULT 0`；同步更新 `TaskDao.updateTask`；已导出 `app/schemas/.../6.json`，未使用破坏性迁移。
- 备份协议 `SCHEMA_VERSION = 5`：任务写出 `timeSlot`，打卡记录写出 `skipped`（仅 `done == false` 时生效），`allRecords()` 保留纯请假记录；完整兼容导入 `schemaVersion 1..4` 旧备份（缺时段默认随时、缺请假标记默认否）。
- 版本号 `versionCode 700` / `versionName 0.7.0`，`SettingsScreen` 与 `BackupManager` 的兜底版本号同步为 `0.7.0`；包名与 Debug 签名不变，可直接覆盖安装且不丢数据。

### 工程与校验

- 新增 `V70LogicTest`（17 项）覆盖时段解析、请假状态机（保留随笔 / 取消删行 / 圆圈取消请假 / 打卡清除标记）、三种频率的请假桥接与周配额折算、待办与完成率分母豁免、备份 schema 5 往返与 v4 旧备份兼容、月度格子矩阵与倒数日排序。
- `MigrationTest` 升级为 v1→v6 全链路迁移并断言新列默认值；既有 V5 / V60 / V61 测试的备份版本号断言改为跟随 `BackupCodec.SCHEMA_VERSION`。
- 单元测试共 80 项全部通过（0 失败），Lint `0 errors`（59 个版本建议 / KTX 风格 / 布局硬编码类 warning），`:app:assembleDebug` 成功，根目录 `鹦鹉打卡-v0.7.0.apk` 为新版安装包。
- 本机没有安卓真机 / 模拟器，以下内容建议安装后在真机确认：两个新桌面小组件在 ColorOS / HyperOS 等国产桌面的实际尺寸与夜间切换刷新、悬浮底栏与推入转场动画、长按任务面板与请假胶囊 / 月历柔光色块交互、番茄钟结束 WakeLock 释放与完成通知。

## v0.6.1 更新

### 番茄钟到点结算彻底修复（真机重点）

- **补齐自动获批的精准闹钟权限**：新增 `USE_EXACT_ALARM`（Android 13+ 计时器场景安装即自动授予，不用再去系统设置手动开精确闹钟）与 `WAKE_LOCK`，`SCHEDULE_EXACT_ALARM` 继续保留兼容 Android 12。
- **到点唤醒改用 `AlarmManager.setAlarmClock`**：Doze 休眠和国产系统省电策略下拥有最高准时唤醒级别，不再被合并延迟；无精确闹钟权限时依次降级到 `setExactAndAllowWhileIdle` → `setAndAllowWhileIdle`。
- **计时期间持有有界 WakeLock**：开始 / 继续 / 进程重建恢复时按「剩余秒数 + 15 秒」申请 `PARTIAL_WAKE_LOCK`，息屏后计时协程不再停走；暂停、放弃、结束立即释放。
- **通知栏不再使用系统 Chronometer**：删掉 `setUsesChronometer` / `setChronometerCountDown`，改为前台服务每秒按剩余秒数静默刷新（低优先级渠道 + `setOnlyAlertOnce`），剩余时间永远封底 `00:00`，不会再跨过零点继续正向计时。
- **修复国产系统免打扰关不掉**：部分系统（ColorOS / HyperOS 等）开启免打扰后 `currentInterruptionFilter` 返回 `NONE` 或 `ALARMS` 而不是 `PRIORITY`，旧逻辑判定失败直接跳过。现在自然结束一律切回「全部放行」，暂停 / 放弃则只在本次会话确实开过免打扰时还原。
- **完成提醒一定送到**：完成通知换到新渠道 `pomodoro_done_v2`（`IMPORTANCE_HIGH` + 绕过勿扰 + 震动），并删除旧渠道；结束时先关免打扰、撤常驻通知、写专注记录并主动震动一次，再延迟 300ms 发完成通知，避开系统退出勿扰的异步尾巴；闹钟广播用 `goAsync()` 留住进程，确保这条通知发得出去。

### 24 个任务图标与 12 套配色

- 任务图标从 12 个扩充到 24 个（4 行 × 6 列），前排放金币、钱袋、钞票、涨势图，方便攒钱 / 理财 / 副业类打卡；修复多行网格间距写死导致只补一行空隙、末行不满 6 个时列宽错位的问题。
- 图标网格下方新增「自定义图标」入口：可用系统输入法输入任意 1 个 Emoji，自动取首个完整字素簇（家庭组合、肤色修饰不会被拆坏）。
- 主题配色从 4 套扩充到 12 套：前 4 套（松绿 / 雾蓝 / 暖沙 / 灰紫）顺序不变，老任务颜色不会变；新增琥珀金、珊瑚红、薄荷青、赤陶橘、靛青蓝、橄榄绿、樱花粉、岩板灰，浅色与深色模式分别调过对比度。
- 颜色选择器改为 2 行 × 6 列等分布局，小屏也不会把第 7～12 个圆点挤出屏幕；备份颜色上限从 5 提升到 11，第 7～12 种颜色不会再在导出恢复时被截断。
- 倒数日也能选这 12 套颜色，新建时默认按已有数量轮换取色。

### 自定义快捷方式（不再内置默认任务）

- 移除写死的「每天喝水 / 阅读 30 分钟 / 早睡早起」，新安装的快捷方式列表为空。
- 新建任务面板的名称输入框下方常驻「快捷方式」胶囊行：单击立刻填好名称、图标、颜色；末尾始终有「+ 自定义快捷方式」。
- 新建快捷方式弹窗会自动预填当前正在编辑的任务名称 / 图标 / 颜色，等于「把刚配好的任务一键存成模板」；长按胶囊（或点右上角「管理」）可修改名称 / 图标 / 颜色或删除。
- 快捷方式保存在 `daka_quick_templates`，已纳入系统备份规则，并随本地备份导出 / 恢复（备份根对象新增可选 `quickTemplates`；旧备份没有该字段时保留手机上现有快捷方式）。

### 细节收尾

- 前台打卡（首页 / 详情页顶部圆圈）达标后立即收起该任务已弹出的提醒通知，今日待办全部达标时同时收起每日汇总。
- 已到期归档的「每周 N 次」任务，截止日所在周也按 `min(配额, 当周有效天数)` 校验后才计入当前连续，避免出现「当前连续 > 最长连续」。
- 备份编码打卡记录改为直接遍历 `allRecords()`，只有 `checkIns` 的旧任务也会写出次数 / 达标 / 随笔，不再依赖记录表是否为空。

### 工程与校验

- 版本号 `versionCode 601` / `versionName 0.6.1`，包名与签名不变，不新增第三方依赖；Room 仍为 v5、备份仍为 `schemaVersion 4`（仅新增可选字段），可直接覆盖安装且不丢数据。
- 新增 `V61LogicTest`（10 项）覆盖 24 图标、颜色越界收敛到 11、备份 0～11 全色往返、Emoji 字素簇清洗、快捷方式 JSON 增删改清洗与上限、备份快捷方式往返与旧备份兼容、`allRecords` 编码、每周配额归档连续天数边界。
- 单元测试共 63 项全部通过，Lint 0 errors（40 个版本建议 / KTX 风格类 warning）。本机没有安卓真机 / 模拟器，番茄钟息屏到点、免打扰关闭、完成通知与震动建议安装后在真机上验证。

## v0.6.0 更新

### 灵活打卡频率：每天 / 指定星期 / 每周 N 次

- 新建 / 编辑任务新增「打卡频率」：**每天**、**指定星期**（周一～周日 7 个圆形按钮多选，至少保留 1 天）、**每周 N 次**（自然周内完成任意 1～6 天即达标）。
- 首页顶部进度只统计今天真正需要打卡的任务；全部任务今天休息或本周配额已打满时显示「今日无待办打卡」。
- 列表中今天不需要打卡的任务仍会展示，副标题柔和标注「周一、三、五 · 今日休息」或「每周 3 次 · 本周已达标」，右侧按钮仍可超额打卡；详情页信息区同步展示频率说明。
- 单任务提醒、每日汇总、桌面小组件与数据回顾全部适配频率：休息日 / 本周已打满时不再响单条提醒、不进汇总、不占小组件待办位；统计完成率分母自动跳过休息日，`DAYS_OF_WEEK` 和 `WEEKLY_QUOTA` 按实际应完成天数折算并封顶 100%。
- 连续天数按频率计算：指定星期会跳过非指定日期的空白、只在指定星期缺卡时中断；每周 N 次按自然周评估，当前周累加已完成天数，已结束的历史周未达 `min(配额, 当周有效天数)` 才中断。

### 单日计次与一句话打卡随笔

- 任务新增「每日目标」：1 / 2 / 3 / 5 / 8 次预设 + 自定义 1～20 次。
- 首页与详情页顶部圆圈按计次推进：未满每次 +1（圆环进度 + `当前/目标` 小字），刚好打满切为实心主题色 + 白勾，已达标再点重置归零；修改每日目标只重算今天的达标状态，历史记录不受影响。
- 通知栏「立即打卡」与桌面小组件每次只 +1，未达标不收起该任务通知；只有今日达标时才收起单任务通知、全部今日待办达标才收起汇总。小组件对计次任务显示 `名称 (当前/目标)`。
- 详情页新增今日随笔快捷条与月历长按「单日记录弹窗」：可写 / 改 / 清空最多 80 字的一句话随笔；计次任务可在弹窗里用 `− / +` 微调当天次数；有随笔的日期在圆点区显示双点标记。
- 月历下方新增「打卡足迹」：按日期倒序展示非空随笔，默认最近 10 条，可展开全部，点击任意一条可直接编辑；取消打卡时若当天有随笔会保留随笔。

### 番茄钟专注记录与统计联动

- 番茄钟**自然完成**时写入一条专注记录（日期、时长、完成时间），中途放弃或暂停不记录；任务已删除时安全跳过。
- 任务详情「连续打卡」区域下方显示该任务「🍅 累计专注 X 次 · 共 Y」（满 60 分钟显示 `X 小时 Y 分钟`）。
- 数据回顾页在完成率下方新增专注统计：近 7 天 / 近 30 天专注次数与总时长，期间无记录时柔和提示「近 N 天暂无番茄钟专注记录」。

### 备份 schemaVersion 4 与数据库 v5

- 本地备份升级为 `schemaVersion = 4`：任务新增写出 `frequencyType`、`frequencyValue`、`dailyTarget` 与 `checkInRecords`（每天的次数 / 达标 / 随笔），同时保留 `checkIns`；根对象新增 `focusSessions`。
- 100% 向下兼容导入 schemaVersion 1 / 2 / 3 旧备份：缺频率字段默认每天、每日 1 次；缺 `checkInRecords` 时从 `checkIns` 自动补齐 1 次已达标记录；缺 `focusSessions` 视为空。
- 恢复与回滚快照都包含专注记录，并在同一事务里替换任务、打卡记录、倒数日与专注记录；导入时过滤 `taskId` 不存在的孤儿专注记录；导入预览与导出 / 恢复 / 回滚提示在有专注记录时追加「X 条专注记录」。
- Room 数据库升级到 v5，新增 `MIGRATION_4_5`：任务表新增 `frequencyType` / `frequencyValue` / `dailyTarget`，打卡记录表新增 `count` / `done` / `note`，新增 `focus_sessions` 表（外键级联删除，按 `taskId`、`date` 建索引）；导出 `5.json` 并保留 `4.json`，旧数据全部保留。

### 细节修复与通知图标

- `MainActivity.push()` 防重入：连点不会把同一个页面重复压入返回栈。
- 已到期 / 归档任务在详情页的连续打卡基准日对齐到截止日，不会因过期空转显示 0 天。
- 单任务提醒重排直接由已查出的 `TaskEntity` 构造轻量任务，不再全表扫描打卡记录。
- **通知彩色大图升级**：由新鹦鹉 LOGO 生成透明底 `ic_notification_large.png`（mdpi～xxxhdpi 五档），任务提醒、每日汇总、测试提醒、番茄钟常驻与完成通知统一设置新小图标、品牌绿与彩色 LargeIcon。
- 新增 `ic_launcher_parrot` / `ic_launcher_parrot_round` 资源并切换 Manifest 与快捷方式图标（保留旧资源文件），用于击穿部分系统对桌面 / 通知应用图标的旧缓存；若系统仍显示旧图标，可重启手机或卸载重装刷新系统缓存。

### 工程与校验

- 版本号 `versionCode 600` / `versionName 0.6.0`，包名与签名不变，不新增第三方依赖，可直接覆盖安装并保留数据。
- 新增 `V60LogicTest`（14 项）覆盖频率判断、跨周配额清零、连续天数、统计分母与折算、计次推进 / 达标 / 重置、随笔清洗、专注时长格式化、备份 v4 往返与 v1/v2/v3 兼容；更新 `MigrationTest` 验证 v1→v2→v3→v4→v5 全链路迁移；更新 `V5LogicTest` 的 schemaVersion 断言。
- 单元测试共 53 项全部通过，Lint 0 errors（39 个版本 / KTX 建议类 warning）。本机无安卓真机 / 模拟器，通知栏图标刷新、月历长按弹窗、计次圆环动画等真机交互建议安装后实际体验确认。

## v0.5.2 更新

### 提醒与番茄钟可靠性

- **修复多任务提醒串扰**：任务提醒到点后，不再把全部任务一起重排，只重排当前触发的那一条任务（下一次提醒从「当前时间 + 1 分钟」起算），同一分钟内其他任务的提醒不再被吞掉或重复响；任务被暂停 / 过期 / 删除时单独取消它的提醒。
- **番茄钟后台更可靠**：结束时间改由 AlarmManager 精准闹钟兜底（无精确闹钟权限时退回 `setAndAllowWhileIdle`），进程被回收或省电策略限制时到点仍能触发结束；移除 `WAKE_LOCK` 权限。
- **常驻通知倒计时改由系统渲染**：运行中通知使用系统原生倒计时（`setUsesChronometer` + `setChronometerCountDown`），不再每秒远程刷新通知；只在开始 / 暂停 / 继续 / 结束等状态变化时更新通知。暂停状态改为显示静态剩余时间。
- **暂停即恢复免打扰**：暂停番茄钟会立即恢复原免打扰状态并取消结束闹钟，继续时重新申请免打扰并重排结束闹钟；暂停状态下回到计时页不会误开免打扰；兼容旧版本暂停时残留的免打扰状态。
- **设备重启后恢复番茄钟**：开机广播除重排提醒外，还会恢复仍处于计时中的番茄钟会话并重新拉起前台服务与结束闹钟。

### 后台打卡收尾统一

- 通知栏打卡、桌面小组件打卡统一走 `DakaApplication.completeTodayFromBackground(taskId)`：先记录打卡，再取消对应任务通知，检查是否还有未完成的活跃任务、全部完成时取消每日汇总，最后刷新桌面小组件；每一处通知 / 小组件调用都有异常保护。
- 后台打卡与首页切换打卡都补充了暂停任务拦截，已暂停任务不会再被记录打卡。

### 排序、暂停与有效期边界

- **修复上移 / 下移排序打乱暂停任务的问题**：新增 `TaskOrdering` 纯逻辑，排序只在「进行中」任务（未暂停且未过期）之间相邻交换，暂停 / 已归档任务留在原位不阻塞；首页任务行增加 `animateItem()` 位移动画。
- **暂停 / 过期任务可正常浏览详情**：已暂停或已归档任务也能从「已暂停 / 已归档」页和「数据回顾」排行点击进入详情页；详情页不再强制返回首页，只有进入时任务处于进行中、又在编辑面板中新设为暂停并保存时才自动返回首页。
- **详情页状态与只读月历**：顶部状态区分「已暂停 / 已到期 / 今日已打卡 / 今日待打卡」；暂停或已过期任务不显示番茄钟入口，月历只读不可点（已打卡日期仍保留主题色高亮与圆点），已暂停且过期的任务显示「已于 X 到期」而不是「已自动归档」。
- 自动清理到期任务时，已暂停任务即使过了截止日也不会被自动删除，统一在「已暂停 / 已归档」页显示「恢复为永久」。
- **详情页顶部一键打卡**：进行中的任务在详情页顶部信息栏最右侧新增圆形打卡按钮，可直接完成 / 取消今日打卡。
- **左滑删除临界震动**：首页任务左滑首次越过删除阈值时触发一次轻触觉反馈，滑回或松手回弹后重置。

### 备份恢复与工程

- **备份恢复改为事务并固定顺序**：任务与倒数日的恢复放进 Room `withTransaction`，要么全部成功要么全部回滚；新增 `RestoreOrdering` 在恢复时按 `sortOrder → 日期 → id` 重新编排顺序，避免乱序备份导致列表顺序错乱。
- **备份规则补齐**：`backup_rules.xml` 与 `data_extraction_rules.xml` 补充纳入了 DataStore 设置与番茄钟偏好文件。
- **轻量自研页面路由栈**：`MainActivity` 改用 `Screen` 密封接口 + `rememberSaveable` 保存的返回栈（首页 / 任务详情 / 番茄钟 / 倒数日 / 数据回顾 / 设置 / 已暂停），统一处理系统返回键，支持旋转与进程重建后恢复页面栈；页面切换带淡入淡出动画；快捷方式与通知跳转仍会重置到正确的页面结构。
- **Schema 导出与测试**：开启 Room `exportSchema`，导出 `app/schemas/com.example.dakadaka.data.local.DakaDatabase/4.json`；新增 `V52LogicTest` 5 项，覆盖单任务提醒重排、提醒条件过滤、排序跳过暂停 / 归档任务、暂停过期不自动删除、乱序备份按 `sortOrder` 排序。
- 版本号 `versionCode 502` / `versionName 0.5.2`；数据库仍为 v4、备份格式仍为 schemaVersion 3，不新增任何第三方依赖，可直接覆盖安装且不丢失数据。

## v0.5.1 更新

- **倒数日文案更干净**：去掉新建倒数日里「例如 考研、生日、纪念日」的示例占位（输入框改为「输入标题」），空列表说明也去掉举例，只保留功能描述。
- **番茄钟时长档位调整**：固定档位改为 15 / 30 / 60 / 90 / 120 分钟 + 自定义，共 6 个选项；新安装默认 15 分钟（之前版本保存过的时长仍会保留，不在固定档位时显示在「自定义」档）。
- **首页右上角新增番茄钟入口**：在倒数日和设置图标之间新增手绘番茄图标；有正在进行的番茄钟时点击直接回到计时页，没有时会先让你选择要专注的任务（从进行中的任务里选一个再进入时长设置）。首页上正在计时的提示条照旧保留。
- **通知图标换成新 LOGO**：把通知小图标从旧的对勾换成新鹦鹉 LOGO 的白色剪影（按 mdpi～xxxhdpi 五个密度输出透明底 PNG），测试提醒、任务提醒、每日汇总、番茄钟常驻和完成通知都会使用新图标；旧矢量对勾图标已删除。注：ColorOS 15 等系统会把通知图标强制替换为彩色应用图标，此时通知里显示的是系统缓存的应用图标，若仍看到旧图标需要重启手机或卸载重装刷新系统图标缓存。
- 版本号 `versionCode 501` / `versionName 0.5.1`，只改界面文案、番茄钟档位、入口和通知图标，数据库、备份格式和已有数据不变，可直接覆盖安装且不丢失数据。

## v0.5.0 更新

### 番茄钟

- 每个任务都可以开启番茄钟：在任务详情页点「开始番茄钟」，或在首页顶部番茄钟提示条回到计时页；专注时长可在 5–120 分钟内自行设置（默认 25 分钟，预设 15 / 25 / 45 / 60）。0.5.1 起固定档位调整为 15 / 30 / 60 / 90 / 120 + 自定义。
- 开始专注时如果已获得「勿扰权限」，自动把手机切到免打扰模式；未授权时仍可正常计时，但会在计时页显示「免打扰未开启」提示条，并在开始前弹窗引导去系统设置开启。
- 结束或放弃专注时，先恢复原来的勿扰状态，再发送完成通知；结束不会自动帮任务打卡，只在通知和完成面板里提供「去打卡」入口。
- 计时通过前台服务运行，带常驻通知（显示剩余时间，可直接暂停 / 继续 / 结束）；设备重启或进程被回收后，如果会话仍在计时中会自动恢复并结算。

### 任务有效期

- 新建 / 编辑任务时可设置「任务有效期」：永久有效，或 3 天 / 7 天 / 14 天 / 30 天及 1–365 天自定义。
- 天数按自然日从创建当天算第 1 天（例如 12 月 18 日创建的 3 天任务，12 月 20 日当天仍可打卡，12 月 21 日起到期）。
- 到期后可选择「归档」（从首页、提醒和小组件隐藏，统计保留到截止日，可在设置「已暂停 / 已归档」中查看或恢复为永久任务）或「删除」（自动删除任务和全部打卡记录）。
- 提醒、每日汇总、通知栏打卡、桌面小组件和统计都已适配有效期：过期任务不会再响提醒、不能补卡；任务详情页会显示「有效期至 … · 还剩 N 天」。

### 倒数日

- 首页右上角新增倒数日入口：可自由创建纪念日、考试倒计时、生日等事件，标题最多 20 字。
- 支持固定日期，或按每周 / 每月 / 每年重复；固定日期显示「还有 N 天 / 已过 N 天 / 就是今天」，重复事件显示下一次的倒计时以及「上次已过 N 天」。
- 每月 31 号遇到小月自动落到当月最后一天（不漂移，下个月仍回到 31 号）；每年 2 月 29 日平年按 2 月 28 日算。
- 倒数日随本地备份一起导出 / 恢复（备份格式升级为 schemaVersion 3，仍兼容 v1 / v2 旧备份）。

### 升级说明

- `versionCode` 升到 `500`，包名和签名不变，可直接覆盖安装并保留原有数据；数据库升级到 v4，新增 `countdowns` 表以及任务的 `endDate`、`expireAction` 两列（旧任务默认为永久有效）。
- 新增权限：勿扰权限（`ACCESS_NOTIFICATION_POLICY`）、前台服务（`FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_SPECIAL_USE`）和唤醒锁（`WAKE_LOCK`，已在 v0.5.2 移除），用于番茄钟后台计时与自动免打扰。

## v0.4.3 更新

- **更换应用图标**：采用新的鹦鹉对勾圆环 LOGO（白底、绿色圆环 + 渐变对勾 + 鹦鹉）。按 Android 自适应图标规范重新制作：前景图按 mdpi～xxxhdpi 五个密度输出，背景纯白，图案位于安全区内；同时生成单色剪影图层，支持 Android 13+ 主题图标（桌面图标跟随系统壁纸配色时不会变成白块）。
- **应用名称改为「鹦鹉打卡」**：桌面图标名称、桌面小组件名称、设置页底部版本信息、备份文件名同步更新为「鹦鹉打卡」（备份文件名示例：`鹦鹉打卡-备份-2026-12-18-143000.json`）。
- 包名、签名和 `applicationId` 保持 `com.example.dakadaka` 不变，`versionCode` 升到 `403`；数据库和备份格式不变，可直接覆盖安装并保留原有数据。

## v0.4.2 修复

- **修复左滑删除偶尔卡住**：0.4.1 在拖动时每次位移都 `launch` 一个 `snapTo` 协程，松手时删除动画可能被还没跑完的 `snapTo` 取消，或者因为把 `draggable.enabled` 设为 `false` 导致手势节点的协程被取消，于是任务行停在滑出位置、删除动作没有执行。0.4.2 改为：
  - 拖动位移同步更新 `offsetX`，不再每个拖动事件启动协程，消除竞态；
  - 达到删除阈值后，把滑出动画放到当前行的 `rememberCoroutineScope` 中执行，且删除动画期间不改变 `draggable` 的 `enabled`，保证动画一定跑完并触发删除；
  - 用普通标记位防止删除动画期间重复触发手势，不引起额外重组。
- **修复删除背景过窄、没有铺满**：先前删除背景用 `fillMaxSize()` 在 `LazyColumn` 的无限高度约束下只包住「删除」两个字的高度，看起来是一条窄红条。现在红色删除背景用 `matchParentSize()` 铺满整行高度，滑出时整块红底与任务卡片等高、完整填充；滑出宽度从 96dp 调到 104dp，「删除」文字居中在露出的区域内，滑出删除时整体渐隐，不会闪出一整条红底再消失。
- 版本号 `versionCode 402` / `versionName 0.4.2`，只改交互与视觉，数据库、备份格式和已有数据不变。

## v0.4.1 修复

- **修复左滑删除闪退**：首页左滑删除不再使用 Material3 `SwipeToDismissBox` 的 `onDismiss` 回调组合，改为行内自研的横向拖动手势（`draggable` + `Animatable`）：左滑露出红色「删除」背景，超过阈值或快速左滑松手后滑出并删除；删除后行状态随列表项销毁，点「撤销」恢复时从正常位置开始，不会再崩溃或卡在滑出状态。
- **修复触觉反馈消失**：`Haptics.kt` 改用系统 `Vibrator` / `VibratorManager` 直接播放短促的 `VibrationEffect`（打卡、确认、轻点、拒绝各有不同波形），不再依赖 Compose `HapticFeedbackType` 在不同系统版本上可能无声的映射；Manifest 补充 `android.permission.VIBRATE`。设置页打开「触觉反馈」开关时会立即震一下确认，关闭时也会震一下。
- **加固删除流程**：删除任务时取消通知/稍后提醒、以及桌面小组件刷新都加上异常保护，避免个别系统环境下因通知或小组件异常导致闪退。

## v0.4.0 更新内容

### 提醒更实用

- 设置页新增「发送测试提醒」：点一下立即发一条测试通知，确认通知权限、渠道和提醒样式是否正常（测试提醒不受免打扰时段限制）
- 通知栏新增「稍后 10 分钟」按钮：任务提醒和每日汇总提醒都可以推迟 10 分钟再响
- 每条任务可自定义提醒文案（最多 60 字）：开启每日提醒后可选填，通知标题优先显示自定义文案

### 任务管理

- 任务暂停 / 归档：编辑任务时打开「暂停任务」，首页不再显示、也不响提醒，历史打卡记录保留
- 设置页新增「已暂停任务」入口：可查看已暂停任务（含累计打卡天数），一键恢复或删除
- 首页只展示进行中的任务；任务详情页在任务被暂停后自动返回首页

### 数据回顾

- 首页进度区可点击进入独立「数据回顾」页
- 支持切换近 7 天 / 近 30 天：显示总体完成率、完成次数 / 应完成次数、7 列日历热力图
- 任务排行：按打卡天数降序展示每个任务的累计打卡、当前连续和完成率（已暂停任务不计入统计）

### 打卡更顺手

- 桌面长按应用图标新增静态快捷方式「新建任务」，直接打开新建面板
- 新增桌面小组件「今日打卡」：显示今日进度和最多 2 条待打卡任务，每行右侧点「○」可直接打卡，点空白区域打开 App

### 提醒细节

- 新增「每日汇总」提醒：设置汇总时间（默认 21:00），到点把今天还没打卡的任务汇总成一条通知，最多列出前 3 项
- 新增「免打扰时段」：默认 22:00 ～ 07:00，支持跨午夜；时段内任务提醒和每日汇总不响，测试提醒不受限
- 打卡完成后自动取消对应任务通知；当天全部完成后自动取消汇总通知
- 每日汇总也支持「稍后 10 分钟」；重启、修改时间/时区后任务与汇总闹钟一起重排

### 工程质量

- 单元测试重新回到工程 `app/src/test`，共 20 项：备份编解码与旧格式兼容、提醒时间与免打扰、提醒触发时间、统计计算、数据库 v1→v2→v3 迁移（用内存 SQLite 真实执行迁移 SQL）
- 修复 Windows 中文项目路径下 Gradle 单元测试 worker 报 `ClassNotFoundException` 的问题：`app/build.gradle.kts` 增加一个仅用于单元测试的暂存任务，把测试类路径复制到 ASCII 临时目录再运行
- 补齐 `.gitignore`（忽略构建目录、`.gradle`、`local.properties`、APK、日志等）
- 数据库升级到 v3，新增 `MIGRATION_2_3`（新增 `reminderMessage`、`paused` 两列，旧任务默认未暂停）；备份格式升级为 schemaVersion 2，仍兼容导入 schemaVersion 1 旧备份

### 细节打磨

- 大字体 / 小屏复查：提醒文案、汇总、免打扰等设置项支持换行不挤压
- 无障碍：返回、排序箭头、主题分段、时间 chip、颜色圆点等触控区域统一到 48dp；补充图标与热力图语义描述
- 深色模式：小组件新增深色配色资源，主界面沿用原有深色主题

## 已有能力（v0.3.x 及更早）

- 创建每日打卡任务：自定义名称（最多 20 字）、图标、主题颜色
- 首页一键打卡：点任务右侧小圆圈完成 / 取消今天的打卡
- 打卡天数记录：每个任务显示连续天数，详情页展示连续 / 累计 / 最长连续
- 任务详情：月历打卡记录，支持「创建日期 ～ 今天」之间补卡或取消
- 编辑 / 删除任务、左滑删除 + 撤销、长按进入排序模式、触觉反馈与位移动画（排序时暂停 / 归档任务保持在原处）
- 每日定时提醒、通知栏直接打卡、Android 13+ 通知权限与 Android 12+ 精确闹钟兜底
- 本地导出 / 导入 JSON 备份，覆盖前自动保存回滚快照
- 离线 Room 数据库 + DataStore 设置，v1.0 SharedPreferences 旧数据自动迁移，跨零点自动刷新

