# 鹦鹉打卡

干净简约、离线优先、无广告无追踪的 Android 习惯打卡与专注日程应用。当前版本 **v1.0.0**。

## 核心功能

按 6 个一级 Tab 组织日常：

- **今天**：一键打卡、每日 / 指定星期 / 每周 N 次习惯、单日计次与打卡随笔、请假防断签、补卡与取消、暂停 / 归档、有效期管理、临时待办、时段筛选与长按排序；右上角新建入口在标准模式为实心胶囊、极简模式为纯「＋」圆形按钮。
- **日程**：支持多套日程表横向切换、新建 / 重命名 / 复制 / 删除，同一时刻仅一张生效；提供「此刻节奏」、垂直时间轴、当前时段高亮、到点提醒、左滑删除与撤销。
- **专注**：番茄钟支持预设与 1～180 分钟自定义时长、系统原生倒计时通知、后台到点四重结算、免打扰、完成通知与完成面板，并记录专注历史联动回顾页。
- **倒数日**：支持固定日期与每周 / 每月 / 每年重复、2×6 调色网格、卡片图标与剩余天数强调，可一键新建或编辑。
- **回顾**：近 7 / 30 天完成率概览、每日完成热力图、任务排行与进度条，可点击进入任务详情。
- **设置**：主题（浅色 / 深色 / 跟随系统）、触觉反馈、极简模式、提醒与每日汇总、免打扰时段、权限引导、后台运行与系统适配、暂停任务、回收站、离线备份与导入恢复。

更多亮点：

- **3 款桌面小组件**：今日打卡、倒数日 2×2、习惯月度格子 2×2，支持独立配置页与深浅色配色。
- **全站极简模式**：隐藏副标题、说明、辅助信息与部分装饰元素，三个一级页面的新建 / 添加按钮统一收敛为 40dp 纯「＋」圆形按钮。
- **离线备份与一键回滚**：本地导出 / 导入 JSON（`schemaVersion 8`，兼容旧版本备份），覆盖恢复前自动保存回滚快照，误操作可撤销。
- **国产系统后台适配**：覆盖 vivo / 小米 / OPPO / 华为荣耀 / 三星 / 通用 Android，检测电池优化、通知权限、声音与震动、精确闹钟、免打扰与后台耗电 / 自启动，并提供一键权限引导与分品牌设置路径。
- **6 色极简视觉体系**：今天松绿、日程深海蓝、专注番茄红、倒数日琥珀黄、回顾暮鸢紫、设置冰川淡蓝；零阴影、细描边、手绘线条图标与等宽数字。

## 技术栈与架构概览

| 项目 | 说明 |
| --- | --- |
| 语言 | Kotlin 2.2.10 |
| UI | Jetpack Compose（Material 3） |
| 架构 | 单 Activity + Compose；Repository 接口 → Room 实现 → ViewModel（StateFlow + UiState）→ UI；轻量可保存路由栈 |
| 数据库 | Room 2.8.5 + KSP，数据库版本 **v9**，已开启 schema 导出（`app/schemas/`） |
| 本地设置 | DataStore Preferences 1.2.1 |
| 提醒与后台 | AlarmManager + BroadcastReceiver + 前台服务 + 系统原生倒计时通知 + 开机重排 |
| 桌面组件 | RemoteViews 小组件（今日打卡 / 倒数日 2×2 / 习惯月度格子 2×2） |
| 单元测试 | JUnit 纯 JVM 逻辑测试（`app/src/test`），覆盖提醒、备份、统计、迁移、主题映射与后台适配规则 |
| 构建环境 | AGP 9.2.1 / Gradle 9.4.1 / compileSdk 36 / minSdk 26 / targetSdk 36 |

## 本地构建、测试与 Lint

前置要求：Android Studio（含内置 JDK 与 Android SDK），并确保 `local.properties` 指向本机 SDK（该文件不纳入 Git）。

在项目根目录执行：

```powershell
# 一键运行单元测试、Debug 构建与 Lint
.\gradlew.bat testDebugUnitTest assembleDebug lintDebug --console=plain --no-daemon

# 或分别执行
.\gradlew.bat testDebugUnitTest --console=plain --no-daemon
.\gradlew.bat assembleDebug --console=plain --no-daemon
.\gradlew.bat lintDebug --console=plain --no-daemon
```

如未配置环境变量，可在当前 PowerShell 会话中指定 Android Studio 内置 JDK 与 Gradle 缓存目录：

```powershell
$env:JAVA_HOME = '<Android Studio 安装目录>\jbr'
$env:GRADLE_USER_HOME = '<自定义 Gradle 缓存目录>'
```

- Debug APK 输出：`app/build/outputs/apk/debug/app-debug.apk`
- 单元测试报告：`app/build/reports/tests/testDebugUnitTest/index.html`
- Lint 报告：`app/build/reports/lint-results-debug.html`

**Windows 中文路径单测适配说明**：工作区路径包含中文时，Gradle 单元测试 worker 读取含中文的类路径可能触发 `ClassNotFoundException`。项目已在 `app/build.gradle.kts` 中注册 `stageUnitTestClasspath` 同步任务，将单元测试所需的 classes / resources / jar 先复制到 ASCII 暂存目录（优先 `GRADLE_USER_HOME/tmp/daka-unit-test-stage`），并过滤非 ASCII classpath 项后再交给 `testDebugUnitTest`；同时 `gradle.properties` 已配置 `android.overridePathCheck=true` 与 `android.disallowKotlinSourceSets=false`。因此无需移动或重命名中文项目目录即可直接运行单元测试。

## 更新日志

完整版本历史与迁移说明见 [CHANGELOG.md](CHANGELOG.md)。