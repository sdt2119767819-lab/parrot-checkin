package com.example.dakadaka.ui.components

import android.Manifest
import android.app.TimePickerDialog
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.dakadaka.data.DateText
import com.example.dakadaka.data.ReminderTime
import com.example.dakadaka.data.TempTodo
import com.example.dakadaka.data.TempTodoInput
import com.example.dakadaka.data.TempTodoRules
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

/** 创建面板中可折叠的可选设置行。 */
private enum class TempEditorSection { REMINDER, NOTE }

/**
 * v0.9.0 临时待办面板（新建 / 编辑）：
 * - 只需填写内容（必填）；创建日期自动记录为当天（编辑时保留原创建日期）；
 * - 提醒时间与备注默认折叠，有需要再展开填写；
 * - 提醒时间接入一次性本地通知，到点提醒一次后自动失效。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TempTodoEditorDialog(
    onDismiss: () -> Unit,
    onSave: (TempTodoInput) -> Unit,
    initial: TempTodo? = null,
    onDelete: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val haptic = rememberDakaHaptic()
    val today = remember { DateText.today() }
    val createdDate = remember(initial?.createdDate) {
        initial?.createdDate?.let { DateText.parse(it) } ?: today
    }

    var content by remember(initial?.id) { mutableStateOf(initial?.content.orEmpty()) }
    var contentError by remember { mutableStateOf(false) }
    var reminderTime by remember(initial?.id) { mutableStateOf(initial?.reminderTime) }
    var note by remember(initial?.id) { mutableStateOf(initial?.note.orEmpty()) }
    var expandedSection by remember { mutableStateOf<TempEditorSection?>(null) }

    // v0.9.3：未保存改动拦截——下滑/点外部/返回键时先确认「是否保留待办？」
    var showKeepConfirm by remember { mutableStateOf(false) }
    val currentForm = EditorDirtyRules.TempTodoForm(
        content = content,
        reminderTime = reminderTime,
        note = note
    )
    val hasUnsavedChanges = EditorDirtyRules.isTempTodoDirty(initial, currentForm)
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

    // 与新建任务相同的 Android 13+ 通知权限请求逻辑
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }

    fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    fun openTimePicker() {
        val current = ReminderTime.parse(reminderTime)
        TimePickerDialog(
            context,
            { _, hour, minute ->
                reminderTime = ReminderTime.format(hour, minute)
                haptic.tick()
                // v0.9.1：选完提醒时间立即请求通知权限，此时弹窗仍在前台
                if (initial?.done != true) requestNotificationPermissionIfNeeded()
            },
            current?.hour ?: 9,
            current?.minute ?: 0,
            true
        ).show()
    }

    if (showKeepConfirm) {
        UnsavedChangesDialog(
            title = "是否保留待办？",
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                TempTodoIcon(modifier = Modifier.size(44.dp))
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (initial == null) "新建临时待办" else "编辑临时待办",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = DakaText
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (initial == null) "随手记下容易忘记的小事" else "修改内容、提醒时间或备注",
                        fontSize = 12.sp,
                        color = DakaSubText
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = content,
                onValueChange = { input ->
                    content = input.take(TempTodoRules.MAX_CONTENT_LENGTH)
                    if (contentError && content.isNotBlank()) contentError = false
                },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("任务名称", color = DakaFaint, fontSize = 15.sp) },
                minLines = 2,
                maxLines = 3,
                isError = contentError,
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
                supportingText = if (contentError || content.isNotEmpty()) {
                    {
                        if (contentError) {
                            Text("请输入待办内容", color = DakaError, fontSize = 12.sp)
                        } else {
                            Text(
                                text = "${content.length}/${TempTodoRules.MAX_CONTENT_LENGTH}",
                                modifier = Modifier.fillMaxWidth(),
                                color = DakaFaint,
                                fontSize = 11.sp,
                                textAlign = TextAlign.End
                            )
                        }
                    }
                } else {
                    null
                }
            )

            // 创建日期：自动记录为当天，不参与每日重置
            DakaSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "创建日期",
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = DakaText
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (initial == null) "自动记录为今天，长期保留" else "保留原始创建日期，长期保留",
                            fontSize = 11.5.sp,
                            color = DakaSubText
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = DateText.full(createdDate),
                        fontSize = 12.5.sp,
                        color = DakaSubText,
                        maxLines = 1
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // 可选设置：提醒时间 / 备注，默认都折叠
            DakaSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 2.dp)
                ) {
                    TempEditorAttributeRow(
                        title = "提醒时间",
                        summary = reminderTime ?: "不设置",
                        expanded = expandedSection == TempEditorSection.REMINDER,
                        onToggle = {
                            haptic.tick()
                            expandedSection = if (expandedSection == TempEditorSection.REMINDER) {
                                null
                            } else {
                                TempEditorSection.REMINDER
                            }
                        }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TempOptionChip(
                                label = reminderTime ?: "选择时间",
                                selected = reminderTime != null,
                                onClick = {
                                    haptic.tick()
                                    openTimePicker()
                                }
                            )
                            if (reminderTime != null) {
                                TempOptionChip(
                                    label = "清除",
                                    selected = false,
                                    onClick = {
                                        reminderTime = null
                                        haptic.tick()
                                    }
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "到点会发送一次本地通知，完成后自动取消；不参与每日重置",
                            fontSize = 12.sp,
                            color = DakaSubText,
                            lineHeight = 18.sp
                        )
                    }

                    TempEditorDivider()

                    val noteSummary = note.trim().let { clean ->
                        if (clean.isEmpty()) "不填写" else if (clean.length > 12) clean.take(12) + "…" else clean
                    }
                    TempEditorAttributeRow(
                        title = "备注",
                        summary = noteSummary,
                        expanded = expandedSection == TempEditorSection.NOTE,
                        onToggle = {
                            haptic.tick()
                            expandedSection = if (expandedSection == TempEditorSection.NOTE) {
                                null
                            } else {
                                TempEditorSection.NOTE
                            }
                        }
                    ) {
                        OutlinedTextField(
                            value = note,
                            onValueChange = { input ->
                                note = input.take(TempTodoRules.MAX_NOTE_LENGTH)
                            },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text("补充一点细节（可选）", color = DakaFaint, fontSize = 14.sp) },
                            minLines = 2,
                            maxLines = 4,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = DakaGreen,
                                unfocusedBorderColor = DakaLine,
                                cursorColor = DakaGreen,
                                focusedContainerColor = DakaCard,
                                unfocusedContainerColor = DakaCard
                            ),
                            supportingText = {
                                Text(
                                    text = "${note.length}/${TempTodoRules.MAX_NOTE_LENGTH}",
                                    modifier = Modifier.fillMaxWidth(),
                                    color = DakaFaint,
                                    fontSize = 11.sp,
                                    textAlign = TextAlign.End
                                )
                            }
                        )
                    }
                }
            }

            Spacer(Modifier.height(22.dp))
            Button(
                onClick = {
                    val cleanContent = TempTodoRules.normalizeContent(content)
                    if (cleanContent == null) {
                        contentError = true
                        haptic.reject()
                    } else {
                        focusManager.clearFocus()
                        haptic.confirm()
                        val normalizedReminder = TempTodoRules.normalizeReminderTime(reminderTime)
                        onSave(
                            TempTodoInput(
                                content = cleanContent,
                                reminderTime = normalizedReminder,
                                note = TempTodoRules.normalizeNote(note)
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
                    text = if (initial == null) "创建待办" else "保存修改",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (initial != null && onDelete != null) {
                Spacer(Modifier.height(4.dp))
                TextButton(
                    onClick = {
                        haptic.tick()
                        onDelete()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "删除临时待办",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = DakaError
                    )
                }
            }
        }
    }
}

/** 可选设置行：左侧标题 + 右侧当前值摘要 + 箭头，点击展开 / 收起。 */
@Composable
private fun TempEditorAttributeRow(
    title: String,
    summary: String,
    expanded: Boolean,
    onToggle: () -> Unit,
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
                overflow = TextOverflow.Ellipsis
            )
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
private fun TempEditorDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(0.7.dp)
            .background(DakaLine.copy(alpha = 0.8f))
    )
}

@Composable
private fun TempOptionChip(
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