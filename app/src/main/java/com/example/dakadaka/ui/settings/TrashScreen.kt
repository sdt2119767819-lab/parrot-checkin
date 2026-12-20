package com.example.dakadaka.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.dakadaka.data.HabitTask
import com.example.dakadaka.data.TrashRules
import com.example.dakadaka.ui.components.BackArrowIcon
import com.example.dakadaka.ui.components.DakaSurfaceCard
import com.example.dakadaka.ui.components.LocalMinimalMode
import com.example.dakadaka.ui.components.TaskGlyph
import com.example.dakadaka.ui.components.TrashIcon
import com.example.dakadaka.ui.components.rememberDakaHaptic
import com.example.dakadaka.ui.theme.DakaBg
import com.example.dakadaka.ui.theme.DakaCard
import com.example.dakadaka.ui.theme.DakaCheckBorder
import com.example.dakadaka.ui.theme.DakaError
import com.example.dakadaka.ui.theme.DakaFieldBg
import com.example.dakadaka.ui.theme.DakaFaint
import com.example.dakadaka.ui.theme.DakaSky
import com.example.dakadaka.ui.theme.DakaSkyDark
import com.example.dakadaka.ui.theme.DakaLine
import com.example.dakadaka.ui.theme.DakaOnSky
import com.example.dakadaka.ui.theme.DakaSubText
import com.example.dakadaka.ui.theme.DakaText
import com.example.dakadaka.ui.theme.habitColorAt
import kotlinx.coroutines.launch

/**
 * v0.9.2 回收站页面：
 * - 普通模式：单条恢复 / 单条永久删除，右上角「选择」与「清空」；
 * - 多选模式：长按或点「选择」进入，底部固定「恢复所选 / 永久删除所选」，系统返回键优先退出多选；
 * - 三种永久删除均需二次确认；空状态使用柔和圆底线条垃圾桶图标。
 */
@Composable
fun TrashScreen(
    tasks: List<HabitTask>,
    onBack: () -> Unit,
    onRestoreTask: (String) -> Unit,
    onRestoreTasks: (List<String>) -> Unit,
    onPermanentlyDeleteTask: (String) -> Unit,
    onPermanentlyDeleteTasks: (List<String>) -> Unit,
    onPermanentlyDeleteAll: () -> Unit
) {
    val haptic = rememberDakaHaptic()
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var selectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(setOf<String>()) }
    var pendingDeleteSingle by remember { mutableStateOf<HabitTask?>(null) }
    var showDeleteSelectedConfirm by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }

    val sortedTasks = TrashRules.sortByDeletedAtDesc(tasks)
    val allIds = sortedTasks.map { it.id }

    // 任务被恢复或永久删除后自动清理失效选中项；列表清空时退出多选
    LaunchedEffect(tasks) {
        selectedIds = TrashRules.sanitizeSelection(selectedIds, allIds)
        if (tasks.isEmpty()) {
            selectionMode = false
            selectedIds = TrashRules.deselectAll()
        }
    }

    // 多选模式下系统返回键只退出多选，不离开回收站页面
    BackHandler(enabled = selectionMode) {
        haptic.tick()
        selectionMode = false
        selectedIds = TrashRules.deselectAll()
    }

    fun exitSelection() {
        selectionMode = false
        selectedIds = TrashRules.deselectAll()
    }

    pendingDeleteSingle?.let { task ->
        AlertDialog(
            onDismissRequest = { pendingDeleteSingle = null },
            shape = RoundedCornerShape(20.dp),
            containerColor = DakaCard,
            title = {
                Text(
                    text = "永久删除任务？",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = DakaText
                )
            },
            text = {
                Text(
                    text = "「${task.name}」及其 ${task.checkIns.size} 天打卡记录和专注记录将被彻底删除，无法恢复。",
                    fontSize = 14.sp,
                    color = DakaSubText,
                    lineHeight = 21.sp
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDeleteSingle = null
                        haptic.confirm()
                        onPermanentlyDeleteTask(task.id)
                    }
                ) {
                    Text("永久删除", color = DakaError, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteSingle = null }) {
                    Text("取消", color = DakaSubText)
                }
            }
        )
    }

    if (showDeleteSelectedConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteSelectedConfirm = false },
            shape = RoundedCornerShape(20.dp),
            containerColor = DakaCard,
            title = {
                Text(
                    text = "永久删除所选任务？",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = DakaText
                )
            },
            text = {
                Text(
                    text = "已选中的 ${selectedIds.size} 个任务及其全部打卡与专注记录将被彻底删除，无法恢复。",
                    fontSize = 14.sp,
                    color = DakaSubText,
                    lineHeight = 21.sp
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val targets = selectedIds.toList()
                        showDeleteSelectedConfirm = false
                        haptic.confirm()
                        exitSelection()
                        onPermanentlyDeleteTasks(targets)
                    }
                ) {
                    Text("永久删除", color = DakaError, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteSelectedConfirm = false }) {
                    Text("取消", color = DakaSubText)
                }
            }
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            shape = RoundedCornerShape(20.dp),
            containerColor = DakaCard,
            title = {
                Text(
                    text = "清空回收站？",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = DakaText
                )
            },
            text = {
                Text(
                    text = "回收站中的全部 ${sortedTasks.size} 个任务及其打卡与专注记录将被彻底删除，无法恢复。",
                    fontSize = 14.sp,
                    color = DakaSubText,
                    lineHeight = 21.sp
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearConfirm = false
                        haptic.confirm()
                        exitSelection()
                        onPermanentlyDeleteAll()
                    }
                ) {
                    Text("清空", color = DakaError, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text("取消", color = DakaSubText)
                }
            }
        )
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = DakaBg,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    containerColor = DakaText,
                    contentColor = DakaBg,
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(
                        text = data.visuals.message,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        },
        topBar = {
            if (selectionMode) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .heightIn(min = 64.dp)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = {
                            haptic.tick()
                            exitSelection()
                        }
                    ) {
                        Text(
                            text = "取消",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = DakaSubText
                        )
                    }
                    Text(
                        text = "已选 ${selectedIds.size} 项",
                        modifier = Modifier.weight(1f),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = DakaText,
                        textAlign = TextAlign.Center
                    )
                    val allSelected = TrashRules.isAllSelected(selectedIds, allIds)
                    TextButton(
                        onClick = {
                            haptic.tick()
                            selectedIds = if (allSelected) {
                                TrashRules.deselectAll()
                            } else {
                                TrashRules.selectAll(allIds)
                            }
                        }
                    ) {
                        Text(
                            text = if (allSelected) "取消全选" else "全选",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = DakaSkyDark
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable {
                                haptic.tick()
                                onBack()
                            }
                            .semantics { contentDescription = "返回" },
                        contentAlignment = Alignment.Center
                    ) {
                        BackArrowIcon(modifier = Modifier.size(22.dp))
                    }
                    Spacer(Modifier.width(2.dp))
                    Text(
                        text = "回收站",
                        modifier = Modifier.weight(1f),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = DakaText
                    )
                    if (sortedTasks.isNotEmpty()) {
                        TextButton(
                            onClick = {
                                haptic.tick()
                                selectionMode = true
                                selectedIds = TrashRules.deselectAll()
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = "选择",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = DakaSkyDark
                            )
                        }
                        TextButton(
                            onClick = {
                                haptic.tick()
                                showClearConfirm = true
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = "清空",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = DakaError
                            )
                        }
                    }
                }
            }
        },
        bottomBar = {
            if (selectionMode) {
                TrashSelectionBottomBar(
                    hasSelection = selectedIds.isNotEmpty(),
                    onRestoreSelected = {
                        val targets = selectedIds.toList()
                        val count = targets.size
                        haptic.confirm()
                        exitSelection()
                        onRestoreTasks(targets)
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                message = if (count == 1) "已恢复 1 个任务" else "已恢复 $count 个任务"
                            )
                        }
                    },
                    onDeleteSelected = {
                        haptic.tick()
                        showDeleteSelectedConfirm = true
                    }
                )
            }
        }
    ) { innerPadding ->
        if (sortedTasks.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 36.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(92.dp)
                            .clip(CircleShape)
                            .background(DakaFieldBg),
                        contentAlignment = Alignment.Center
                    ) {
                        TrashIcon(
                            modifier = Modifier.size(40.dp),
                            color = DakaSubText.copy(alpha = 0.62f)
                        )
                    }
                    Spacer(Modifier.height(18.dp))
                    Text(
                        text = "回收站是空的",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = DakaText
                    )
                    if (!LocalMinimalMode.current) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "删除的任务会暂时保留在这里，可随时恢复或彻底清理",
                            fontSize = 13.sp,
                            color = DakaSubText,
                            lineHeight = 20.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp)
            ) {
                items(sortedTasks, key = { it.id }) { task ->
                    TrashTaskCard(
                        task = task,
                        selectionMode = selectionMode,
                        selected = task.id in selectedIds,
                        onToggleSelect = {
                            haptic.tick()
                            selectedIds = TrashRules.toggleSelection(selectedIds, task.id)
                        },
                        onLongPress = {
                            haptic.confirm()
                            if (!selectionMode) {
                                selectionMode = true
                                selectedIds = TrashRules.selectAll(listOf(task.id))
                            } else {
                                selectedIds = TrashRules.toggleSelection(selectedIds, task.id)
                            }
                        },
                        onRestore = {
                            haptic.confirm()
                            onRestoreTask(task.id)
                            scope.launch {
                                snackbarHostState.showSnackbar(message = "已恢复「${task.name}」")
                            }
                        },
                        onRequestPermanentDelete = {
                            haptic.tick()
                            pendingDeleteSingle = task
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TrashTaskCard(
    task: HabitTask,
    selectionMode: Boolean,
    selected: Boolean,
    onToggleSelect: () -> Unit,
    onLongPress: () -> Unit,
    onRestore: () -> Unit,
    onRequestPermanentDelete: () -> Unit
) {
    val palette = habitColorAt(task.colorIndex)
    val interactionSource = remember { MutableInteractionSource() }
    DakaSurfaceCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = { if (selectionMode) onToggleSelect() },
                onLongClick = onLongPress
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (selectionMode) {
                    SelectionCheckCircle(selected = selected)
                    Spacer(Modifier.width(12.dp))
                }
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.soft),
                    contentAlignment = Alignment.Center
                ) {
                    TaskGlyph(
                        icon = task.emoji,
                        tint = palette.accent,
                        size = 22.dp
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = task.name,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        color = DakaText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!LocalMinimalMode.current) {
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = TrashRules.statusLine(task),
                            fontSize = 12.sp,
                            color = DakaSubText
                        )
                    }
                }
            }
            if (!selectionMode) {
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onRequestPermanentDelete,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "永久删除",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = DakaError
                        )
                    }
                    TextButton(
                        onClick = onRestore,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "恢复",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = DakaSkyDark
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectionCheckCircle(selected: Boolean) {
    // 主题色 getter 为 @Composable，需在 Canvas 外先捕获
    val checkColor = DakaOnSky
    Box(
        modifier = Modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(if (selected) DakaSky else Color.Transparent)
            .then(
                if (selected) {
                    Modifier
                } else {
                    Modifier.border(1.5.dp, DakaCheckBorder, CircleShape)
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            androidx.compose.foundation.Canvas(modifier = Modifier.size(12.dp)) {
                val stroke = 2.dp.toPx()
                val path = Path().apply {
                    moveTo(size.width * 0.12f, size.height * 0.52f)
                    lineTo(size.width * 0.40f, size.height * 0.78f)
                    lineTo(size.width * 0.90f, size.height * 0.22f)
                }
                drawPath(
                    path = path,
                    color = checkColor,
                    style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
        }
    }
}

@Composable
private fun TrashSelectionBottomBar(
    hasSelection: Boolean,
    onRestoreSelected: () -> Unit,
    onDeleteSelected: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(DakaCard)
            .navigationBarsPadding()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(0.7.dp)
                .background(DakaLine)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = onRestoreSelected,
                enabled = hasSelection,
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = "恢复所选",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (hasSelection) DakaSkyDark else DakaFaint
                )
            }
            TextButton(
                onClick = onDeleteSelected,
                enabled = hasSelection,
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = "永久删除所选",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (hasSelection) DakaError else DakaFaint
                )
            }
        }
    }
}