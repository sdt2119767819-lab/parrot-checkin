package com.example.dakadaka.ui.components

import android.Manifest
import android.app.TimePickerDialog
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.dakadaka.data.DateText
import com.example.dakadaka.data.EmojiText
import com.example.dakadaka.data.ExpireAction
import com.example.dakadaka.data.FrequencyType
import com.example.dakadaka.data.HabitTask
import com.example.dakadaka.data.QuickTemplate
import com.example.dakadaka.data.QuickTemplateCodec
import com.example.dakadaka.data.QuickTemplateStore
import com.example.dakadaka.data.ReminderTime
import com.example.dakadaka.data.TaskEditInput
import com.example.dakadaka.data.TaskIconCatalog
import com.example.dakadaka.data.TaskExpiry
import com.example.dakadaka.data.TaskFrequency
import com.example.dakadaka.data.TimeSlot
import com.example.dakadaka.ui.EditorDirtyRules
import com.example.dakadaka.ui.theme.DakaCard
import com.example.dakadaka.ui.theme.DakaError
import com.example.dakadaka.ui.theme.DakaFaint
import com.example.dakadaka.ui.theme.DakaFieldBg
import com.example.dakadaka.ui.theme.DakaGreen
import com.example.dakadaka.ui.theme.DakaGreenDark
import com.example.dakadaka.ui.theme.DakaGreenSoft
import com.example.dakadaka.ui.theme.DakaLine
import com.example.dakadaka.ui.theme.DakaOnGreen
import com.example.dakadaka.ui.theme.DakaSubText
import com.example.dakadaka.ui.theme.DakaText
import com.example.dakadaka.ui.theme.HabitPalette
import com.example.dakadaka.ui.theme.habitColorAt

/** 24 个精选高频图标（4 行 × 6 列），前 3 个是攒钱 / 赚钱场景常用的金币、钱袋与钞票。 */
val TaskEmojis = listOf(
    "💰", "🪙", "💵", "📈", "📚", "✍️",
    "🏃", "💪", "🧘", "💧", "🥗", "🌙",
    "💻", "🎯", "🎨", "🧹", "🍎", "🍵",
    "💊", "🎸", "📷", "🌱", "🛏️", "🧠"
)

/** 图标网格每行个数。 */
private const val EMOJI_COLUMNS = 6

/** 预设的有限任务天数。 */
private val DurationPresets = listOf(3, 7, 14, 30)

/** 每日目标次数的预设档位。 */
private val DailyTargetPresets = listOf(1, 2, 3, 5, 8)

/** 指定星期的 7 个圆形按钮文案（周一～周日）。 */
private val WeekdayLabels = listOf("一", "二", "三", "四", "五", "六", "日")

/** 属性摘要卡中可展开的设置行：同一时间最多只展开一行。 */
private enum class EditorSection { SLOT, FREQUENCY, TARGET, REMINDER, EXPIRY }

/** 新建 / 编辑打卡任务的底部面板。initial 为 null 表示新建。 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TaskEditorDialog(
    initial: HabitTask?,
    onDismiss: () -> Unit,
    onSave: (TaskEditInput) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }
    val palette = HabitPalette
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var emoji by remember { mutableStateOf(initial?.emoji ?: TaskIconCatalog.DEFAULT_ICON) }
    var colorIndex by remember {
        mutableIntStateOf(((initial?.colorIndex ?: 0).coerceAtLeast(0)) % palette.size)
    }
    var reminderTime by remember { mutableStateOf(initial?.reminderTime) }
    var reminderMessage by remember { mutableStateOf(initial?.reminderMessage.orEmpty()) }
    var paused by remember { mutableStateOf(initial?.paused ?: false) }
    val createdDate = remember(initial?.createdDate) {
        initial?.createdDate?.let { DateText.parse(it) } ?: DateText.today()
    }
    var durationDays by remember {
        mutableStateOf(
            initial?.endDate?.let { end ->
                DateText.parse(end)?.let { TaskExpiry.durationDays(createdDate, it) }
            }
        )
    }
    var expireAction by remember { mutableStateOf(initial?.expireAction ?: ExpireAction.ARCHIVE) }
    var frequencyType by remember { mutableStateOf(initial?.frequencyType ?: FrequencyType.DAILY) }
    var weekMask by remember {
        mutableIntStateOf(
            if (initial?.frequencyType == FrequencyType.DAYS_OF_WEEK) {
                TaskFrequency.sanitizeValue(FrequencyType.DAYS_OF_WEEK, initial.frequencyValue)
            } else {
                TaskFrequency.ALL_DAYS_MASK
            }
        )
    }
    var weeklyQuota by remember {
        mutableIntStateOf(
            if (initial?.frequencyType == FrequencyType.WEEKLY_QUOTA) {
                TaskFrequency.sanitizeValue(FrequencyType.WEEKLY_QUOTA, initial.frequencyValue)
            } else {
                3
            }
        )
    }
    var dailyTarget by remember {
        mutableIntStateOf((initial?.dailyTarget ?: 1).coerceIn(1, TaskFrequency.MAX_DAILY_TARGET))
    }
    var showCustomDays by remember { mutableStateOf(false) }
    var customDaysText by remember { mutableStateOf("") }
    var customDaysError by remember { mutableStateOf(false) }
    var showCustomTarget by remember { mutableStateOf(false) }
    var customTargetText by remember { mutableStateOf("") }
    var customTargetError by remember { mutableStateOf(false) }
    var nameError by remember { mutableStateOf(false) }
    var showStyle by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    // v0.7.0：所属时段（默认「随时」）与属性摘要卡当前展开的行
    var timeSlot by remember { mutableStateOf(initial?.timeSlot ?: TimeSlot.ANYTIME) }
    var expandedRow by remember { mutableStateOf<EditorSection?>(null) }

    // 自定义快捷方式：直接在面板里读写本地存储，保存后立刻反映到胶囊行
    val quickStore = remember(context) { QuickTemplateStore(context) }
    var quickTemplates by remember { mutableStateOf(quickStore.load()) }
    var quickManageMode by remember { mutableStateOf(false) }
    var showQuickEditor by remember { mutableStateOf(false) }
    var editingQuick by remember { mutableStateOf<QuickTemplate?>(null) }
    var showCustomEmoji by remember { mutableStateOf(false) }
    var customEmojiText by remember { mutableStateOf("") }
    var customEmojiError by remember { mutableStateOf(false) }
    // v0.9.0：新版预设线条图标不算自定义；老版本 Emoji 保持原值显示为自定义状态，方便一键切换
    val customEmojiSelected = !TaskIconCatalog.isPresetIcon(emoji)

    val focusManager = LocalFocusManager.current
    val haptic = rememberDakaHaptic()
    val previewColor = habitColorAt(colorIndex)
    // v0.9.3：未保存改动拦截——下滑/点外部/返回键时先确认「是否保留任务？」
    var showKeepConfirm by remember { mutableStateOf(false) }
    val currentForm = EditorDirtyRules.TaskForm(
        name = name,
        emoji = emoji,
        colorIndex = colorIndex,
        reminderTime = reminderTime,
        reminderMessage = reminderMessage,
        paused = paused,
        durationDays = durationDays,
        expireAction = expireAction,
        frequencyType = frequencyType,
        weekMask = weekMask,
        weeklyQuota = weeklyQuota,
        dailyTarget = dailyTarget,
        timeSlot = timeSlot
    )
    val hasUnsavedChanges = EditorDirtyRules.isTaskDirty(initial, currentForm)
    val latestDirty by rememberUpdatedState(hasUnsavedChanges)
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { target ->
            if (target == SheetValue.Hidden && latestDirty) {
                showKeepConfirm = true
                false
            } else {
                true
            }
        }
    )

    LaunchedEffect(showKeepConfirm) {
        if (showKeepConfirm) runCatching { sheetState.expand() }
    }

    fun openTimePicker() {
        val current = ReminderTime.parse(reminderTime)
        TimePickerDialog(
            context,
            { _, hour, minute ->
                reminderTime = ReminderTime.format(hour, minute)
                haptic.tick()
            },
            current?.hour ?: 20,
            current?.minute ?: 0,
            true
        ).show()
    }

    fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    if (showDeleteConfirm && initial != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            shape = RoundedCornerShape(20.dp),
            containerColor = DakaCard,
            title = {
                Text(
                    text = "移入回收站？",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = DakaText
                )
            },
            text = {
                Text(
                    text = "「${initial.name}」将移入回收站，不再显示与提醒，但会保留全部打卡记录；可在「设置 → 回收站」中恢复或永久删除。",
                    fontSize = 14.sp,
                    color = DakaSubText,
                    lineHeight = 21.sp
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        haptic.confirm()
                        onDismiss()
                        onDelete?.invoke()
                    }
                ) {
                    Text("移入回收站", color = DakaError, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("取消", color = DakaSubText)
                }
            }
        )
    }

    if (showCustomDays) {
        AlertDialog(
            onDismissRequest = { showCustomDays = false },
            shape = RoundedCornerShape(20.dp),
            containerColor = DakaCard,
            title = {
                Text(
                    text = "自定义有效期",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = DakaText
                )
            },
            text = {
                Column {
                    Text(
                        text = "从创建当天算第 1 天，输入 1～${TaskExpiry.MAX_DAYS} 天",
                        fontSize = 13.sp,
                        color = DakaSubText
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = customDaysText,
                        onValueChange = { input ->
                            val digits = input.filter { it.isDigit() }.take(3)
                            customDaysText = digits
                            customDaysError = false
                        },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("例如 10", color = DakaFaint, fontSize = 14.sp) },
                        singleLine = true,
                        isError = customDaysError,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = DakaGreen,
                            unfocusedBorderColor = DakaLine,
                            cursorColor = DakaGreen,
                            focusedContainerColor = DakaCard,
                            unfocusedContainerColor = DakaCard,
                            errorBorderColor = DakaError,
                            errorCursorColor = DakaError
                        ),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                        supportingText = if (customDaysError) {
                            { Text("请输入 1～${TaskExpiry.MAX_DAYS} 之间的天数", color = DakaError, fontSize = 12.sp) }
                        } else {
                            null
                        }
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val days = customDaysText.toIntOrNull()
                        if (days != null && days in TaskExpiry.MIN_DAYS..TaskExpiry.MAX_DAYS) {
                            durationDays = days
                            showCustomDays = false
                            haptic.confirm()
                        } else {
                            customDaysError = true
                            haptic.reject()
                        }
                    }
                ) {
                    Text("确定", color = DakaGreenDark, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomDays = false }) {
                    Text("取消", color = DakaSubText)
                }
            }
        )
    }

    if (showCustomTarget) {
        AlertDialog(
            onDismissRequest = { showCustomTarget = false },
            shape = RoundedCornerShape(20.dp),
            containerColor = DakaCard,
            title = {
                Text(
                    text = "自定义每日目标",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = DakaText
                )
            },
            text = {
                Column {
                    Text(
                        text = "一天内需要完成几次才算达标，输入 1～${TaskFrequency.MAX_DAILY_TARGET} 次",
                        fontSize = 13.sp,
                        color = DakaSubText
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = customTargetText,
                        onValueChange = { input ->
                            val digits = input.filter { it.isDigit() }.take(2)
                            customTargetText = digits
                            customTargetError = false
                        },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("例如 4", color = DakaFaint, fontSize = 14.sp) },
                        singleLine = true,
                        isError = customTargetError,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = DakaGreen,
                            unfocusedBorderColor = DakaLine,
                            cursorColor = DakaGreen,
                            focusedContainerColor = DakaCard,
                            unfocusedContainerColor = DakaCard,
                            errorBorderColor = DakaError,
                            errorCursorColor = DakaError
                        ),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                        supportingText = if (customTargetError) {
                            {
                                Text(
                                    "请输入 1～${TaskFrequency.MAX_DAILY_TARGET} 之间的次数",
                                    color = DakaError,
                                    fontSize = 12.sp
                                )
                            }
                        } else {
                            null
                        }
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val target = customTargetText.toIntOrNull()
                        if (target != null && target in 1..TaskFrequency.MAX_DAILY_TARGET) {
                            dailyTarget = target
                            showCustomTarget = false
                            haptic.confirm()
                        } else {
                            customTargetError = true
                            haptic.reject()
                        }
                    }
                ) {
                    Text("确定", color = DakaGreenDark, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomTarget = false }) {
                    Text("取消", color = DakaSubText)
                }
            }
        )
    }

    if (showCustomEmoji) {
        AlertDialog(
            onDismissRequest = { showCustomEmoji = false },
            shape = RoundedCornerShape(20.dp),
            containerColor = DakaCard,
            title = {
                Text(
                    text = "自定义图标",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = DakaText
                )
            },
            text = {
                Column {
                    Text(
                        text = "用系统输入法输入任意 1 个表情作为任务图标",
                        fontSize = 13.sp,
                        color = DakaSubText
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = customEmojiText,
                        onValueChange = { input ->
                            customEmojiText = input.take(EmojiText.MAX_LENGTH)
                            customEmojiError = false
                        },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("例如 🪙", color = DakaFaint, fontSize = 14.sp) },
                        singleLine = true,
                        isError = customEmojiError,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = DakaGreen,
                            unfocusedBorderColor = DakaLine,
                            cursorColor = DakaGreen,
                            focusedContainerColor = DakaCard,
                            unfocusedContainerColor = DakaCard,
                            errorBorderColor = DakaError,
                            errorCursorColor = DakaError
                        ),
                        supportingText = if (customEmojiError) {
                            { Text("请输入 1 个表情", color = DakaError, fontSize = 12.sp) }
                        } else {
                            null
                        }
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val cleaned = EmojiText.sanitize(customEmojiText)
                        if (cleaned == null) {
                            customEmojiError = true
                            haptic.reject()
                        } else {
                            emoji = cleaned
                            customEmojiText = ""
                            showCustomEmoji = false
                            haptic.confirm()
                        }
                    }
                ) {
                    Text("使用", color = DakaGreenDark, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomEmoji = false }) {
                    Text("取消", color = DakaSubText)
                }
            }
        )
    }

    if (showQuickEditor) {
        val editing = editingQuick
        QuickTemplateEditorDialog(
            initial = editing,
            draftName = name,
            draftEmoji = emoji,
            draftColorIndex = colorIndex,
            onDismiss = { showQuickEditor = false },
            onSave = { quickName, quickEmoji, quickColor ->
                quickTemplates = if (editing == null) {
                    quickStore.add(quickName, quickEmoji, quickColor)
                } else {
                    quickStore.update(
                        editing.copy(name = quickName, emoji = quickEmoji, colorIndex = quickColor)
                    )
                }
                showQuickEditor = false
            },
            onDelete = editing?.let { target ->
                {
                    quickTemplates = quickStore.delete(target.id)
                    showQuickEditor = false
                }
            }
        )
    }

    if (showKeepConfirm) {
        UnsavedChangesDialog(
            title = "是否保留任务？",
            onKeepEditing = { showKeepConfirm = false },
            onDiscard = {
                showKeepConfirm = false
                onDismiss()
            }
        )
    }

    ModalBottomSheet(
        onDismissRequest = {
            if (hasUnsavedChanges) showKeepConfirm = true else onDismiss()
        },
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
        containerColor = DakaCard,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 6.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(DakaLine)
            )
        }
    ) {
Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = if (initial == null) "新建任务" else "编辑任务",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = DakaText
            )
            Spacer(Modifier.height(14.dp))

            // 顶部：52dp 大样式头像（点击展开 / 收起图标与颜色）+ 名称输入并排
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(previewColor.soft)
                        .border(
                            width = if (showStyle) 1.5.dp else 0.dp,
                            color = if (showStyle) previewColor.accent else Color.Transparent,
                            shape = RoundedCornerShape(16.dp)
                        )
                        .clickable {
                            haptic.tick()
                            showStyle = !showStyle
                        }
                        .semantics {
                            contentDescription = "任务图标 ${TaskIconCatalog.accessibilityLabel(emoji)}，点击${if (showStyle) "收起" else "展开"}图标与颜色"
                        },
                    contentAlignment = Alignment.Center
                ) {
                    TaskGlyph(icon = emoji, tint = previewColor.accent, size = 26.dp)
                }
                Spacer(Modifier.width(12.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { input ->
                        if (input.length <= 20) {
                            name = input
                            if (nameError && input.isNotBlank()) nameError = false
                        }
                    },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("任务名称", color = DakaFaint, fontSize = 15.sp) },
                    singleLine = true,
                    isError = nameError,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = DakaGreen,
                        unfocusedBorderColor = DakaLine,
                        cursorColor = DakaGreen,
                        focusedContainerColor = DakaCard,
                        unfocusedContainerColor = DakaCard,
                        errorBorderColor = DakaError,
                        errorCursorColor = DakaError
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                    supportingText = if (nameError) {
                        { Text("请输入任务名称", color = DakaError, fontSize = 12.sp) }
                    } else {
                        null
                    }
                )
            }

            // 样式面板：点击头像展开，24 图标 + 自定义 Emoji + 12 色
            AnimatedVisibility(visible = showStyle) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(DakaFieldBg)
                        .padding(14.dp)
                ) {
                    Text(
                        text = "图标",
                        fontSize = 12.sp,
                        color = DakaSubText
                    )
                    Spacer(Modifier.height(8.dp))
                    EmojiPickerGrid(
                        selected = emoji,
                        accent = previewColor.accent,
                        onSelect = { item ->
                            emoji = item
                            haptic.tick()
                        }
                    )
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        onClick = {
                            customEmojiText = if (customEmojiSelected) emoji else ""
                            customEmojiError = false
                            haptic.tick()
                            showCustomEmoji = true
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = DakaCard
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "自定义图标",
                                modifier = Modifier.weight(1f),
                                fontSize = 13.sp,
                                color = DakaText
                            )
                            Text(
                                text = if (customEmojiSelected) "$emoji · 点击修改" else "自定义 Emoji",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = DakaGreenDark
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "颜色",
                        fontSize = 12.sp,
                        color = DakaSubText
                    )
                    Spacer(Modifier.height(8.dp))
                    ColorPickerGrid(
                        selectedIndex = colorIndex,
                        onSelect = { index ->
                            colorIndex = index
                            haptic.tick()
                        }
                    )
                }
            }

            if (initial == null) {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "快捷方式",
                        modifier = Modifier.weight(1f),
                        fontSize = 12.sp,
                        color = DakaSubText
                    )
                    if (quickTemplates.isNotEmpty()) {
                        TextButton(
                            onClick = {
                                haptic.tick()
                                quickManageMode = !quickManageMode
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = if (quickManageMode) "完成" else "管理",
                                fontSize = 12.sp,
                                color = DakaGreenDark
                            )
                        }
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    quickTemplates.forEach { template ->
                        QuickTemplateChip(
                            template = template,
                            manageMode = quickManageMode,
                            onClick = {
                                if (quickManageMode) {
                                    editingQuick = template
                                    showQuickEditor = true
                                } else {
                                    // 一键填充：名称 / 图标 / 颜色一起带进当前新建表单
                                    name = template.name
                                    emoji = template.emoji
                                    colorIndex = template.colorIndex.coerceIn(0, palette.lastIndex)
                                    nameError = false
                                    haptic.tick()
                                }
                            },
                            onLongClick = {
                                editingQuick = template
                                showQuickEditor = true
                            }
                        )
                    }
                    if (quickTemplates.size < QuickTemplateCodec.MAX_TEMPLATES) {
                        AddQuickTemplateChip(
                            onClick = {
                                haptic.tick()
                                editingQuick = null
                                showQuickEditor = true
                            }
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            // 属性摘要卡：6 行一览，点击任意一行才展开对应设置，同时最多展开一行
            val switchColors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = DakaGreen,
                uncheckedThumbColor = DakaFaint,
                uncheckedTrackColor = DakaFieldBg,
                uncheckedBorderColor = DakaLine
            )
            val frequencySummary = when (frequencyType) {
                FrequencyType.DAILY -> "每天"
                FrequencyType.DAYS_OF_WEEK -> TaskFrequency.daysOfWeekLabel(weekMask)
                FrequencyType.WEEKLY_QUOTA -> "每周 $weeklyQuota 次"
            }
            val durationSummary = durationDays?.let { days ->
                "$days 天 · ${if (expireAction == ExpireAction.ARCHIVE) "归档" else "删除"}"
            } ?: "永久有效"

            DakaSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 2.dp)
                ) {
                    // 1. 所属时段
                    EditorAttributeRow(
                        title = "所属时段",
                        summary = timeSlot.label,
                        expanded = expandedRow == EditorSection.SLOT,
                        onToggle = {
                            haptic.tick()
                            expandedRow = if (expandedRow == EditorSection.SLOT) null else EditorSection.SLOT
                        }
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TimeSlot.entries.forEach { slot ->
                                OptionChip(
                                    label = slot.label,
                                    selected = timeSlot == slot,
                                    onClick = {
                                        timeSlot = slot
                                        haptic.tick()
                                    }
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "晨间 / 晚间任务会归到首页对应时段筛选；随时表示不限时段",
                            fontSize = 12.sp,
                            color = DakaSubText,
                            lineHeight = 18.sp
                        )
                    }

                    EditorAttributeDivider()

                    // 2. 打卡频率
                    EditorAttributeRow(
                        title = "打卡频率",
                        summary = frequencySummary,
                        expanded = expandedRow == EditorSection.FREQUENCY,
                        onToggle = {
                            haptic.tick()
                            expandedRow = if (expandedRow == EditorSection.FREQUENCY) null else EditorSection.FREQUENCY
                        }
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OptionChip(
                                label = "每天",
                                selected = frequencyType == FrequencyType.DAILY,
                                onClick = {
                                    frequencyType = FrequencyType.DAILY
                                    haptic.tick()
                                }
                            )
                            OptionChip(
                                label = "指定星期",
                                selected = frequencyType == FrequencyType.DAYS_OF_WEEK,
                                onClick = {
                                    frequencyType = FrequencyType.DAYS_OF_WEEK
                                    haptic.tick()
                                }
                            )
                            OptionChip(
                                label = "每周 N 次",
                                selected = frequencyType == FrequencyType.WEEKLY_QUOTA,
                                onClick = {
                                    frequencyType = FrequencyType.WEEKLY_QUOTA
                                    haptic.tick()
                                }
                            )
                        }
                        if (frequencyType == FrequencyType.DAYS_OF_WEEK) {
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                WeekdayLabels.forEachIndexed { index, label ->
                                    val selected = (weekMask and (1 shl index)) != 0
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(42.dp)
                                            .clip(CircleShape)
                                            .background(if (selected) DakaGreen else DakaFieldBg)
                                            .border(
                                                width = 1.2.dp,
                                                color = if (selected) DakaGreen else DakaLine,
                                                shape = CircleShape
                                            )
                                            .clickable {
                                                val bit = 1 shl index
                                                if (selected) {
                                                    if ((weekMask and bit.inv()) == 0) {
                                                        // 至少保留一天
                                                        haptic.reject()
                                                    } else {
                                                        weekMask = weekMask and bit.inv()
                                                        haptic.tick()
                                                    }
                                                } else {
                                                    weekMask = weekMask or bit
                                                    haptic.tick()
                                                }
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = label,
                                            fontSize = 13.sp,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                            color = if (selected) DakaOnGreen else DakaText
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "已选 ${TaskFrequency.daysOfWeekLabel(weekMask)}，未选中的星期不计入待办与完成率",
                                fontSize = 12.sp,
                                color = DakaSubText,
                                lineHeight = 18.sp
                            )
                        }
                        if (frequencyType == FrequencyType.WEEKLY_QUOTA) {
                            Spacer(Modifier.height(10.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                (1..TaskFrequency.MAX_QUOTA).forEach { quota ->
                                    OptionChip(
                                        label = "$quota 次/周",
                                        selected = weeklyQuota == quota,
                                        onClick = {
                                            weeklyQuota = quota
                                            haptic.tick()
                                        }
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "自然周（周一至周日）内完成任意 $weeklyQuota 天即达标，达标后剩余天数自动休息",
                                fontSize = 12.sp,
                                color = DakaSubText,
                                lineHeight = 18.sp
                            )
                        }
                    }

                    EditorAttributeDivider()

                    // 3. 每日目标
                    EditorAttributeRow(
                        title = "每日目标",
                        summary = if (dailyTarget <= 1) "1 次" else "$dailyTarget 次",
                        expanded = expandedRow == EditorSection.TARGET,
                        onToggle = {
                            haptic.tick()
                            expandedRow = if (expandedRow == EditorSection.TARGET) null else EditorSection.TARGET
                        }
                    ) {
                        Text(
                            text = "一天内需要完成几次才算达标",
                            fontSize = 12.sp,
                            color = DakaSubText
                        )
                        Spacer(Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DailyTargetPresets.forEach { target ->
                                OptionChip(
                                    label = "$target 次",
                                    selected = dailyTarget == target,
                                    onClick = {
                                        dailyTarget = target
                                        haptic.tick()
                                    }
                                )
                            }
                            val isCustomTarget = dailyTarget !in DailyTargetPresets
                            OptionChip(
                                label = if (isCustomTarget) "自定义 · $dailyTarget 次" else "自定义",
                                selected = isCustomTarget,
                                onClick = {
                                    haptic.tick()
                                    customTargetText = dailyTarget.takeIf { it !in DailyTargetPresets }?.toString().orEmpty()
                                    customTargetError = false
                                    showCustomTarget = true
                                }
                            )
                        }
                    }

                    EditorAttributeDivider()

                    // 4. 每日提醒（右侧开关直接开关；点击行展开时间与文案）
                    EditorAttributeRow(
                        title = "每日提醒",
                        summary = reminderTime ?: "未开启",
                        expanded = expandedRow == EditorSection.REMINDER && reminderTime != null,
                        onToggle = {
                            haptic.tick()
                            if (reminderTime == null) {
                                reminderTime = "20:00"
                                openTimePicker()
                                expandedRow = EditorSection.REMINDER
                            } else {
                                expandedRow = if (expandedRow == EditorSection.REMINDER) null else EditorSection.REMINDER
                            }
                        },
                        trailing = {
                            Switch(
                                checked = reminderTime != null,
                                onCheckedChange = { checked ->
                                    if (checked) {
                                        reminderTime = "20:00"
                                        haptic.tick()
                                        openTimePicker()
                                        expandedRow = EditorSection.REMINDER
                                    } else {
                                        reminderTime = null
                                        haptic.tick()
                                        if (expandedRow == EditorSection.REMINDER) expandedRow = null
                                    }
                                },
                                colors = switchColors
                            )
                        }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "提醒时间",
                                fontSize = 13.sp,
                                color = DakaSubText
                            )
                            Spacer(Modifier.weight(1f))
                            Text(
                                text = reminderTime.orEmpty(),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        haptic.tick()
                                        openTimePicker()
                                    }
                                    .semantics { contentDescription = "修改提醒时间" }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = DakaGreenDark
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(
                            value = reminderMessage,
                            onValueChange = { input ->
                                if (input.length <= ReminderTime.REMINDER_MESSAGE_MAX_LENGTH) {
                                    reminderMessage = input
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = {
                                Text("提醒文案（可选）", color = DakaFaint, fontSize = 14.sp)
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = DakaGreen,
                                unfocusedBorderColor = DakaLine,
                                cursorColor = DakaGreen,
                                focusedContainerColor = DakaCard,
                                unfocusedContainerColor = DakaCard
                            ),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() })
                        )
                    }

                    EditorAttributeDivider()

                    // 5. 任务有效期
                    EditorAttributeRow(
                        title = "任务有效期",
                        summary = durationSummary,
                        expanded = expandedRow == EditorSection.EXPIRY,
                        onToggle = {
                            haptic.tick()
                            expandedRow = if (expandedRow == EditorSection.EXPIRY) null else EditorSection.EXPIRY
                        }
                    ) {
                        val endPreview = durationDays?.let { TaskExpiry.endDateFor(createdDate, it) }
                        Text(
                            text = if (durationDays == null || endPreview == null) {
                                "永久有效，不会自动结束"
                            } else {
                                "共 ${durationDays} 天 · 截止 ${DateText.full(endPreview)}（当天仍可打卡）"
                            },
                            fontSize = 12.sp,
                            color = DakaSubText,
                            lineHeight = 18.sp
                        )
                        Spacer(Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OptionChip(
                                label = "永久",
                                selected = durationDays == null,
                                onClick = {
                                    durationDays = null
                                    haptic.tick()
                                }
                            )
                            DurationPresets.forEach { days ->
                                OptionChip(
                                    label = "$days 天",
                                    selected = durationDays == days,
                                    onClick = {
                                        durationDays = days
                                        haptic.tick()
                                    }
                                )
                            }
                            val isCustom = durationDays != null && durationDays !in DurationPresets
                            OptionChip(
                                label = if (isCustom) "自定义 · ${durationDays} 天" else "自定义",
                                selected = isCustom,
                                onClick = {
                                    haptic.tick()
                                    customDaysText = durationDays?.toString().orEmpty()
                                    customDaysError = false
                                    showCustomDays = true
                                }
                            )
                        }
                        if (durationDays != null) {
                            Spacer(Modifier.height(14.dp))
                            Text(
                                text = "到期后",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = DakaText
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OptionChip(
                                    label = "归档",
                                    selected = expireAction == ExpireAction.ARCHIVE,
                                    onClick = {
                                        expireAction = ExpireAction.ARCHIVE
                                        haptic.tick()
                                    }
                                )
                                OptionChip(
                                    label = "删除",
                                    selected = expireAction == ExpireAction.DELETE,
                                    onClick = {
                                        expireAction = ExpireAction.DELETE
                                        haptic.tick()
                                    }
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = if (expireAction == ExpireAction.ARCHIVE) {
                                    "保留打卡记录，自动移入已归档列表"
                                } else {
                                    "自动删除任务和全部打卡记录，不可恢复"
                                },
                                fontSize = 12.sp,
                                color = if (expireAction == ExpireAction.DELETE) DakaError else DakaSubText
                            )
                        }
                    }

                    // 6. 编辑时暂停（仅编辑已有任务）
                    if (initial != null) {
                        EditorAttributeDivider()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "暂停任务",
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = DakaText
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = "首页隐藏且不提醒，记录保留",
                                    fontSize = 11.5.sp,
                                    color = DakaSubText
                                )
                            }
                            Switch(
                                checked = paused,
                                onCheckedChange = { checked ->
                                    paused = checked
                                    haptic.tick()
                                },
                                colors = switchColors
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(22.dp))
            Button(
                onClick = {
                    val clean = name.trim()
                    if (clean.isEmpty()) {
                        nameError = true
                        haptic.reject()
                    } else {
                        focusManager.clearFocus()
                        haptic.confirm()
                        if (reminderTime != null && !paused) requestNotificationPermissionIfNeeded()
                        onSave(
                            TaskEditInput(
                                name = clean,
                                emoji = TaskIconCatalog.sanitizeForStorage(emoji) ?: TaskIconCatalog.DEFAULT_ICON,
                                colorIndex = colorIndex,
                                reminderTime = reminderTime,
                                reminderMessage = ReminderTime.normalizeMessage(
                                    reminderMessage.takeIf { reminderTime != null }
                                ),
                                paused = paused,
                                durationDays = durationDays,
                                expireAction = if (durationDays == null) ExpireAction.ARCHIVE else expireAction,
                                frequencyType = frequencyType,
                                frequencyValue = when (frequencyType) {
                                    FrequencyType.DAILY -> TaskFrequency.ALL_DAYS_MASK
                                    FrequencyType.DAYS_OF_WEEK -> weekMask
                                    FrequencyType.WEEKLY_QUOTA -> weeklyQuota
                                },
                                dailyTarget = dailyTarget,
                                timeSlot = timeSlot
                            )
                        )
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = DakaGreen,
                    contentColor = DakaOnGreen
                ),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Text(
                    text = if (initial == null) "创建任务" else "保存",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (initial != null && onDelete != null) {
                Spacer(Modifier.height(6.dp))
                TextButton(
                    onClick = {
                        haptic.tick()
                        showDeleteConfirm = true
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "删除任务",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = DakaError
                    )
                }
            }
        }
    }
}

/** 属性摘要卡中的一行：左侧标题、右侧当前值摘要与箭头（或自定义开关），点击展开 / 收起下方设置。 */
@Composable
private fun EditorAttributeRow(
    title: String,
    summary: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onToggle)
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Medium,
                color = DakaText
            )
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
            Text(
                text = summary,
                fontSize = 12.5.sp,
                color = DakaSubText,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
            if (trailing != null) {
                Spacer(Modifier.width(6.dp))
                trailing()
            } else {
                Spacer(Modifier.width(6.dp))
                ChevronIcon(
                    pointLeft = false,
                    modifier = Modifier
                        .size(16.dp)
                        .rotate(if (expanded) -90f else 90f),
                    color = DakaSubText,
                    strokeWidth = 1.8.dp
                )
            }
        }
        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                content = content
            )
        }
    }
}

@Composable
private fun EditorAttributeDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(0.7.dp)
            .background(DakaLine.copy(alpha = 0.8f))
    )
}

@Composable
private fun OptionChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (selected) DakaGreenSoft else DakaFieldBg,
        border = if (selected) BorderStroke(1.2.dp, DakaGreen) else null
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected) DakaGreenDark else DakaText
            )
        }
    }
}

/** 24 个手绘线条预设图标按 4 行 × 6 列排列；不足 6 个的行补空位，保证列宽与对齐一致。 */
@Composable
private fun EmojiPickerGrid(
    selected: String,
    accent: Color,
    onSelect: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        TaskIconCatalog.allIds.chunked(EMOJI_COLUMNS).forEach { rowIcons ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                rowIcons.forEach { item ->
                    val isSelected = item == selected
                    val itemTint = if (isSelected) accent else DakaText
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(if (isSelected) DakaCard else Color.Transparent)
                            .border(
                                width = if (isSelected) 1.5.dp else 0.dp,
                                color = if (isSelected) accent else Color.Transparent,
                                shape = RoundedCornerShape(11.dp)
                            )
                            .clickable { onSelect(item) }
                            .semantics {
                                contentDescription = "图标 ${TaskIconCatalog.accessibilityLabel(item)}" +
                                    if (isSelected) "，已选中" else ""
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        TaskGlyph(icon = item, tint = itemTint, size = 21.dp)
                    }
                }
                repeat(EMOJI_COLUMNS - rowIcons.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

/** 12 套配色按 2 行 × 6 列排列，用等分布局避免小屏被挤出屏幕。 */
@Composable
private fun ColorPickerGrid(
    selectedIndex: Int,
    onSelect: (Int) -> Unit
) {
    val palette = HabitPalette
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        palette.indices.chunked(EMOJI_COLUMNS).forEach { rowIndices ->
            Row(modifier = Modifier.fillMaxWidth()) {
                rowIndices.forEach { index ->
                    val isSelected = index == selectedIndex
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(CircleShape)
                            .clickable { onSelect(index) }
                            .semantics {
                                contentDescription = "颜色 ${index + 1}" +
                                    if (isSelected) "，已选中" else ""
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(palette[index].accent)
                                .border(
                                    width = 2.dp,
                                    color = if (isSelected) DakaText else Color.Transparent,
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Text(
                                    text = "✓",
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
                repeat(EMOJI_COLUMNS - rowIndices.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

/** 快捷方式胶囊：单击填充，长按（或管理态点击）进入编辑。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun QuickTemplateChip(
    template: QuickTemplate,
    manageMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .height(48.dp)
            .clip(RoundedCornerShape(50))
            .background(DakaFieldBg)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 14.dp)
            .semantics { contentDescription = "快捷方式 ${template.name}" },
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val chipPalette = habitColorAt(template.colorIndex.coerceIn(0, HabitPalette.lastIndex))
            TaskGlyph(icon = template.emoji, tint = chipPalette.accent, size = 15.dp)
            Spacer(Modifier.width(4.dp))
            Text(
                text = template.name,
                fontSize = 12.5.sp,
                color = DakaText
            )
            if (manageMode) {
                Spacer(Modifier.width(6.dp))
                TaskGlyph(icon = "icon:pen", tint = DakaSubText, size = 12.dp)
            }
        }
    }
}

@Composable
private fun AddQuickTemplateChip(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .height(48.dp)
            .clip(RoundedCornerShape(50))
            .border(1.dp, DakaLine, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp)
            .semantics { contentDescription = "新建快捷方式" },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "+ 自定义快捷方式",
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            color = DakaGreenDark
        )
    }
}

/** 新建 / 编辑快捷方式：名称 + 图标 + 颜色；新建时预填当前任务草稿，方便一键存下来。 */
@Composable
private fun QuickTemplateEditorDialog(
    initial: QuickTemplate?,
    draftName: String,
    draftEmoji: String,
    draftColorIndex: Int,
    onDismiss: () -> Unit,
    onSave: (name: String, emoji: String, colorIndex: Int) -> Unit,
    onDelete: (() -> Unit)?
) {
    val haptic = rememberDakaHaptic()
    val palette = HabitPalette
    var quickName by remember(initial) {
        mutableStateOf(initial?.name ?: draftName.take(QuickTemplateCodec.MAX_NAME_LENGTH))
    }
    var quickEmoji by remember(initial) { mutableStateOf(initial?.emoji ?: draftEmoji) }
    var quickColor by remember(initial) {
        mutableIntStateOf((initial?.colorIndex ?: draftColorIndex).coerceIn(0, palette.lastIndex))
    }
    var nameError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(20.dp),
        containerColor = DakaCard,
        title = {
            Text(
                text = if (initial == null) "新建快捷方式" else "编辑快捷方式",
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = DakaText
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(
                    value = quickName,
                    onValueChange = { input ->
                        if (input.length <= QuickTemplateCodec.MAX_NAME_LENGTH) {
                            quickName = input
                            if (nameError && input.isNotBlank()) nameError = false
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("快捷名称", color = DakaFaint, fontSize = 14.sp) },
                    singleLine = true,
                    isError = nameError,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = DakaGreen,
                        unfocusedBorderColor = DakaLine,
                        cursorColor = DakaGreen,
                        focusedContainerColor = DakaCard,
                        unfocusedContainerColor = DakaCard,
                        errorBorderColor = DakaError,
                        errorCursorColor = DakaError
                    ),
                    supportingText = if (nameError) {
                        { Text("请输入快捷名称", color = DakaError, fontSize = 12.sp) }
                    } else {
                        null
                    }
                )
                Spacer(Modifier.height(8.dp))
                Text(text = "图标", fontSize = 12.sp, color = DakaSubText)
                Spacer(Modifier.height(6.dp))
                EmojiPickerGrid(
                    selected = quickEmoji,
                    accent = palette[quickColor].accent,
                    onSelect = { item ->
                        quickEmoji = item
                        haptic.tick()
                    }
                )
                Spacer(Modifier.height(12.dp))
                Text(text = "颜色", fontSize = 12.sp, color = DakaSubText)
                Spacer(Modifier.height(6.dp))
                ColorPickerGrid(
                    selectedIndex = quickColor,
                    onSelect = { index ->
                        quickColor = index
                        haptic.tick()
                    }
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val clean = quickName.trim()
                    if (clean.isEmpty()) {
                        nameError = true
                        haptic.reject()
                    } else {
                        haptic.confirm()
                        onSave(
                            clean.take(QuickTemplateCodec.MAX_NAME_LENGTH),
                            TaskIconCatalog.sanitizeForStorage(quickEmoji) ?: TaskIconCatalog.DEFAULT_ICON,
                            quickColor
                        )
                    }
                }
            ) {
                Text("保存", color = DakaGreenDark, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    TextButton(
                        onClick = {
                            haptic.tick()
                            onDelete()
                        }
                    ) {
                        Text("删除", color = DakaError)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("取消", color = DakaSubText)
                }
            }
        }
    )
}
