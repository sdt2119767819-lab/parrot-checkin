package com.example.dakadaka.ui.schedule

import android.Manifest
import android.app.TimePickerDialog
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.dakadaka.data.ReminderTime
import com.example.dakadaka.data.ScheduleItem
import com.example.dakadaka.data.ScheduleItemInput
import com.example.dakadaka.data.SchedulePlan
import com.example.dakadaka.data.ScheduleRules
import com.example.dakadaka.data.ScheduleTimelineEntry
import com.example.dakadaka.data.ScheduleTimelineState
import com.example.dakadaka.data.ScheduleTimelineStatus
import com.example.dakadaka.ui.EditorDirtyRules
import com.example.dakadaka.ui.components.DakaSurfaceCard
import com.example.dakadaka.ui.components.HeaderCreateButton
import com.example.dakadaka.ui.components.LocalBottomDockInset
import com.example.dakadaka.ui.components.LocalMinimalMode
import com.example.dakadaka.ui.components.PlusIcon
import com.example.dakadaka.ui.components.RootTitleRowTopPadding
import com.example.dakadaka.ui.components.RootTitleStartPadding
import com.example.dakadaka.ui.components.ScheduleTabIcon
import com.example.dakadaka.ui.components.SummonTitle
import com.example.dakadaka.ui.components.UnsavedChangesDialog
import com.example.dakadaka.ui.components.rememberDakaHaptic
import com.example.dakadaka.ui.theme.DakaBg
import com.example.dakadaka.ui.theme.DakaCard
import com.example.dakadaka.ui.theme.DakaError
import com.example.dakadaka.ui.theme.DakaFaint
import com.example.dakadaka.ui.theme.DakaFieldBg
import com.example.dakadaka.ui.theme.DakaBlue
import com.example.dakadaka.ui.theme.DakaBlueDark
import com.example.dakadaka.ui.theme.DakaBlueSoft
import com.example.dakadaka.ui.theme.DakaLine
import com.example.dakadaka.ui.theme.DakaOnBlue
import com.example.dakadaka.ui.theme.DakaSubText
import com.example.dakadaka.ui.theme.DakaTabularNumbers
import com.example.dakadaka.ui.theme.DakaText
import com.example.dakadaka.ui.theme.HabitPalette
import com.example.dakadaka.ui.theme.HabitColor
import com.example.dakadaka.ui.theme.habitColorAt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalTime
import kotlin.math.roundToInt

/**
 * v0.9.1 日程表页面：
 * - 多套日程表横向切换（长按胶囊重命名 / 复制 / 删除），同一时间仅一张生效；
 * - 顶部「此刻节奏」每分钟自动刷新；
 * - 极简垂直时间轴，当前时段高亮，点击编辑，左滑删除并支持 Snackbar 撤销；
 * - 左上角 30sp Bold 标题与首页完全对齐，支持三连击打开底部导航。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleScreen(
    plans: List<SchedulePlan>,
    onAddPlan: (String) -> Unit,
    onCreateSamplePlan: () -> Unit = {},
    onRenamePlan: (String, String) -> Unit,
    onDuplicatePlan: (String) -> Unit,
    onDeletePlan: (String) -> Unit,
    onSetActivePlan: (String) -> Unit,
    onAddItem: (String, ScheduleItemInput) -> Unit,
    onUpdateItem: (String, ScheduleItemInput) -> Unit,
    onDeleteItem: (ScheduleItem) -> Unit,
    onRestoreItem: (ScheduleItem) -> Unit,
    onSummonDock: () -> Unit
) {
    val haptic = rememberDakaHaptic()
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val dockInset = LocalBottomDockInset.current

    val activePlan = remember(plans) { ScheduleRules.activePlan(plans) }

    // 此刻节奏：每跨过一分钟自动刷新一次；离开页面时 LaunchedEffect 自动取消
    var now by remember { mutableStateOf(LocalTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            val delayMs = 60_000L - (System.currentTimeMillis() % 60_000L) + 50L
            delay(delayMs)
            now = LocalTime.now()
        }
    }
    val timeline = remember(activePlan?.id, activePlan?.items, now) {
        ScheduleRules.resolveTimelineStatus(activePlan?.items.orEmpty(), now)
    }

    var showPlanDialog by remember { mutableStateOf(false) }
    var menuTarget by remember { mutableStateOf<SchedulePlan?>(null) }
    var renameTarget by remember { mutableStateOf<SchedulePlan?>(null) }
    var deleteTarget by remember { mutableStateOf<SchedulePlan?>(null) }
    var showItemEditor by remember { mutableStateOf(false) }
    var editorPlanId by remember { mutableStateOf<String?>(null) }
    var editingItem by remember { mutableStateOf<ScheduleItem?>(null) }

    fun openAddItem() {
        val planId = activePlan?.id ?: return
        haptic.tick()
        editorPlanId = planId
        editingItem = null
        showItemEditor = true
    }

    fun deleteItemWithUndo(item: ScheduleItem) {
        scope.launch {
            onDeleteItem(item)
            val result = snackbarHostState.showSnackbar(
                message = "已删除「${item.title}」",
                actionLabel = "撤销",
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                haptic.confirm()
                onRestoreItem(item)
            }
        }
    }

    if (showPlanDialog) {
        ScheduleNameDialog(
            title = "新建日程表",
            initialName = "",
            confirmLabel = "创建",
            onDismiss = { showPlanDialog = false },
            onConfirm = { name ->
                onAddPlan(name)
                showPlanDialog = false
            }
        )
    }
    menuTarget?.let { plan ->
        SchedulePlanActionsDialog(
            plan = plan,
            onDismiss = { menuTarget = null },
            onRename = {
                menuTarget = null
                renameTarget = plan
            },
            onDuplicate = {
                menuTarget = null
                haptic.confirm()
                onDuplicatePlan(plan.id)
            },
            onDelete = {
                menuTarget = null
                deleteTarget = plan
            }
        )
    }
    renameTarget?.let { plan ->
        ScheduleNameDialog(
            title = "重命名日程表",
            initialName = plan.name,
            confirmLabel = "保存",
            onDismiss = { renameTarget = null },
            onConfirm = { name ->
                onRenamePlan(plan.id, name)
                renameTarget = null
            }
        )
    }
    deleteTarget?.let { plan ->
        ScheduleDeletePlanDialog(
            plan = plan,
            onDismiss = { deleteTarget = null },
            onConfirm = {
                haptic.confirm()
                onDeletePlan(plan.id)
                deleteTarget = null
            }
        )
    }

    if (showItemEditor && editorPlanId != null) {
        val targetPlanId = editorPlanId ?: ""
        val editing = editingItem
        ScheduleItemEditorSheet(
            initial = editing,
            planName = plans.firstOrNull { it.id == targetPlanId }?.name,
            onDismiss = {
                showItemEditor = false
                editingItem = null
                editorPlanId = null
            },
            onSave = { input ->
                if (editing == null) onAddItem(targetPlanId, input) else onUpdateItem(editing.id, input)
                showItemEditor = false
                editingItem = null
                editorPlanId = null
            },
            onDelete = editing?.let { item ->
                {
                    showItemEditor = false
                    editingItem = null
                    editorPlanId = null
                    deleteItemWithUndo(item)
                }
            }
        )
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = DakaBg,
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = dockInset)
            ) { data ->
                Snackbar(
                    snackbarData = data,
                    shape = RoundedCornerShape(14.dp),
                    containerColor = MaterialTheme.colorScheme.inverseSurface,
                    contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                    actionColor = MaterialTheme.colorScheme.inversePrimary
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // 顶栏：标题位置 / 字号与首页完全对齐，右侧「+ 添加」胶囊
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = RootTitleStartPadding,
                        end = 20.dp,
                        top = RootTitleRowTopPadding
                    ),
                verticalAlignment = Alignment.Top
            ) {
                SummonTitle(
                    text = "日程",
                    onClick = onSummonDock,
                    modifier = Modifier.weight(1f)
                )
                HeaderCreateButton(
                    label = "添加",
                    containerColor = DakaBlue,
                    contentColor = DakaOnBlue,
                    contentDescription = "添加日程",
                    onClick = {
                        if (plans.isEmpty()) {
                            haptic.tick()
                            showPlanDialog = true
                        } else {
                            openAddItem()
                        }
                    },
                    modifier = Modifier.padding(top = 8.dp)
                )
            }

            if (plans.isEmpty() || activePlan == null) {
                EmptyNoPlansState(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    onCreatePlan = {
                        haptic.tick()
                        showPlanDialog = true
                    },
                    onCreateSample = {
                        haptic.tick()
                        onCreateSamplePlan()
                    }
                )
            } else {
                PlanChipsRow(
                    plans = plans,
                    activePlanId = activePlan.id,
                    onSelect = { id ->
                        if (id != activePlan.id) {
                            haptic.tick()
                            onSetActivePlan(id)
                        }
                    },
                    onLongPress = { plan ->
                        haptic.tick()
                        menuTarget = plan
                    },
                    onCreateNew = {
                        haptic.tick()
                        showPlanDialog = true
                    }
                )
                RhythmCard(
                    plan = activePlan,
                    timeline = timeline,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, top = 12.dp)
                )
                if (activePlan.items.isEmpty()) {
                    EmptyCurrentPlanState(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(top = 6.dp),
                        contentPadding = PaddingValues(
                            start = 20.dp,
                            end = 20.dp,
                            top = 6.dp,
                            bottom = 24.dp + dockInset
                        )
                    ) {
                        itemsIndexed(
                            items = timeline.entries,
                            key = { _, entry -> entry.item.id }
                        ) { index, entry ->
                            ScheduleTimelineRow(
                                entry = entry,
                                isFirst = index == 0,
                                isLast = index == timeline.entries.lastIndex,
                                onClick = {
                                    haptic.tick()
                                    editorPlanId = activePlan.id
                                    editingItem = entry.item
                                    showItemEditor = true
                                },
                                onDelete = { deleteItemWithUndo(entry.item) }
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 横向多表切换胶囊：选中绿 soft / dark 加粗，长按弹重命名 / 复制 / 删除菜单，末尾「+ 新建表」。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PlanChipsRow(
    plans: List<SchedulePlan>,
    activePlanId: String,
    onSelect: (String) -> Unit,
    onLongPress: (SchedulePlan) -> Unit,
    onCreateNew: () -> Unit
) {
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(plans, key = { it.id }) { plan ->
            val selected = plan.id == activePlanId
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (selected) DakaBlueSoft else DakaCard)
                    .border(
                        width = if (selected) 1.dp else 0.8.dp,
                        color = if (selected) DakaBlueDark.copy(alpha = 0.36f) else DakaLine,
                        shape = RoundedCornerShape(20.dp)
                    )
                    .combinedClickable(
                        onClick = { onSelect(plan.id) },
                        onLongClick = { onLongPress(plan) }
                    )
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Text(
                    text = plan.name,
                    fontSize = 13.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (selected) DakaBlueDark else DakaSubText,
                    maxLines = 1
                )
            }
        }
        item(key = "new_plan") {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(DakaCard.copy(alpha = 0.55f))
                    .border(0.8.dp, DakaLine, RoundedCornerShape(20.dp))
                    .clickable(onClick = onCreateNew)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PlusIcon(
                        modifier = Modifier.size(12.dp),
                        color = DakaSubText,
                        strokeWidth = 1.8.dp
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "新建表",
                        fontSize = 13.sp,
                        color = DakaSubText,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/** 顶部「此刻节奏」卡：展示当前表名、此刻状态与下一项预告，数字统一等宽。 */
@Composable
private fun RhythmCard(
    plan: SchedulePlan,
    timeline: ScheduleTimelineState,
    modifier: Modifier = Modifier
) {
    val minimal = LocalMinimalMode.current
    DakaSurfaceCard(modifier = modifier, cornerRadius = 18.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            if (!minimal) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "此刻节奏",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = DakaSubText
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = plan.name,
                        fontSize = 12.sp,
                        color = DakaSubText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(6.dp))
            }
            val current = timeline.current
            if (current != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(DakaBlue)
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        text = "进行中 · ${ScheduleRules.formatTimeRange(current)} ${current.title}",
                        style = DakaTabularNumbers.copy(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = DakaText
                        ),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                Text(
                    text = "当前空闲",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = DakaText
                )
            }
            if (!minimal) {
                Spacer(Modifier.height(4.dp))
                val next = timeline.nextUpcoming
                val nextText = when {
                    next != null -> "下一项 · ${next.startTime} ${next.title}"
                    plan.items.isNotEmpty() -> "今日安排已结束"
                    else -> "还没有安排"
                }
                Text(
                    text = nextText,
                    style = DakaTabularNumbers.copy(
                        fontSize = 13.sp,
                        color = DakaSubText
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** 垂直时间轴的一行：左侧等宽时间列 + 中间极细连接线与圆点 + 右侧可左滑删除的条目卡。 */
@Composable
private fun ScheduleTimelineRow(
    entry: ScheduleTimelineEntry,
    isFirst: Boolean,
    isLast: Boolean,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val item = entry.item
    val status = entry.status
    val minimal = LocalMinimalMode.current
    val palette = habitColorAt(item.colorIndex)
    val isPast = status == ScheduleTimelineStatus.PAST
    val lineColor = DakaLine
    val faintColor = DakaFaint
    val upcomingRingColor = DakaSubText
    val bgColor = DakaBg
    val currentDotColor = DakaBlue
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
    ) {
        // 左侧时间列：主开始时间；有结束时间时下方淡色小字
        Column(
            modifier = Modifier
                .width(50.dp)
                .padding(top = 11.dp)
        ) {
            Text(
                text = item.startTime,
                style = DakaTabularNumbers.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isPast) DakaFaint else DakaText
                ),
                maxLines = 1,
                softWrap = false
            )
            if (!minimal && !item.endTime.isNullOrBlank()) {
                Spacer(Modifier.height(1.dp))
                Text(
                    text = item.endTime,
                    style = DakaTabularNumbers.copy(
                        fontSize = 10.sp,
                        color = DakaFaint
                    ),
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
        // 中间时间轴：1.2dp 极细连接线 + 状态圆点
        Box(
            modifier = Modifier
                .width(26.dp)
                .fillMaxHeight()
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val centerX = size.width / 2f
                val dotY = 21.dp.toPx()
                drawLine(
                    color = lineColor,
                    start = Offset(centerX, if (isFirst) dotY else 0f),
                    end = Offset(centerX, if (isLast) dotY else size.height),
                    strokeWidth = 1.2.dp.toPx(),
                    cap = StrokeCap.Round
                )
                when (status) {
                    ScheduleTimelineStatus.PAST -> drawCircle(
                        color = faintColor.copy(alpha = 0.65f),
                        radius = 2.2.dp.toPx(),
                        center = Offset(centerX, dotY)
                    )
                    ScheduleTimelineStatus.UPCOMING -> {
                        // v0.9.2：先用页面背景色铺同心实心圆底，遮住穿透而过的竖线，再画空心描边圆环
                        drawCircle(
                            color = bgColor,
                            radius = 3.4.dp.toPx(),
                            center = Offset(centerX, dotY)
                        )
                        drawCircle(
                            color = upcomingRingColor,
                            radius = 3.4.dp.toPx(),
                            center = Offset(centerX, dotY),
                            style = Stroke(width = 1.4.dp.toPx())
                        )
                    }
                    ScheduleTimelineStatus.CURRENT -> {
                        // 实心主题色点 + 柔和浅色外环
                        drawCircle(
                            color = currentDotColor.copy(alpha = 0.16f),
                            radius = 7.5.dp.toPx(),
                            center = Offset(centerX, dotY)
                        )
                        drawCircle(
                            color = currentDotColor,
                            radius = 3.6.dp.toPx(),
                            center = Offset(centerX, dotY)
                        )
                    }
                }
            }
        }
        // 右侧卡片：左滑删除，点击编辑
        Box(
            modifier = Modifier
                .weight(1f)
                .padding(bottom = 10.dp)
        ) {
            ScheduleSwipeToDeleteRow(
                rowKey = item.id,
                onDelete = onDelete
            ) {
                ScheduleItemCard(
                    item = item,
                    status = status,
                    palette = palette,
                    onClick = onClick
                )
            }
        }
    }
}

@Composable
private fun ScheduleItemCard(
    item: ScheduleItem,
    status: ScheduleTimelineStatus,
    palette: HabitColor,
    onClick: () -> Unit
) {
    val isPast = status == ScheduleTimelineStatus.PAST
    val isCurrent = status == ScheduleTimelineStatus.CURRENT
    val minimal = LocalMinimalMode.current
    DakaSurfaceCard(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (isPast) 0.56f else 1f),
        cornerRadius = 16.dp,
        onClick = onClick,
        borderWidth = if (isCurrent) 1.2.dp else 0.7.dp,
        borderColor = if (isCurrent) DakaBlue else DakaLine.copy(alpha = 0.85f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isCurrent && !minimal) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(DakaBlueSoft)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "进行中",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = DakaBlueDark,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    text = item.title,
                    modifier = Modifier.weight(1f),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = DakaText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val duration = ScheduleRules.formatDuration(item)
                if (!minimal && duration != null) {
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.soft)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = duration,
                            style = DakaTabularNumbers.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                                color = palette.accent
                            ),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
            val hasNote = !minimal && !item.note.isNullOrBlank()
            if (hasNote || item.remindEnabled) {
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (hasNote) {
                        Text(
                            text = item.note.orEmpty(),
                            modifier = Modifier.weight(1f),
                            fontSize = 12.sp,
                            color = DakaSubText,
                            lineHeight = 17.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                    if (item.remindEnabled) {
                        Spacer(Modifier.width(8.dp))
                        ScheduleReminderMark(
                            modifier = Modifier.size(13.dp),
                            color = if (isPast) DakaFaint else DakaSubText
                        )
                    }
                }
            }
        }
    }
}

/** 极简线条提醒标识（小铃铛轮廓），不引入 emoji 或图标库。 */
@Composable
private fun ScheduleReminderMark(
    modifier: Modifier = Modifier,
    color: Color = DakaSubText
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = 1.4.dp.toPx()
        val path = Path().apply {
            moveTo(w * 0.18f, h * 0.68f)
            cubicTo(w * 0.30f, h * 0.62f, w * 0.24f, h * 0.36f, w * 0.50f, h * 0.24f)
            cubicTo(w * 0.76f, h * 0.36f, w * 0.70f, h * 0.62f, w * 0.82f, h * 0.68f)
            lineTo(w * 0.18f, h * 0.68f)
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        drawLine(
            color = color,
            start = Offset(w * 0.50f, h * 0.12f),
            end = Offset(w * 0.50f, h * 0.24f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
        drawCircle(
            color = color,
            radius = w * 0.075f,
            center = Offset(w * 0.50f, h * 0.83f)
        )
    }
}

/** 日程条目左滑删除容器：与首页临时待办一致的手感，滑出后触发删除并支持撤销。 */
@Composable
private fun ScheduleSwipeToDeleteRow(
    rowKey: String,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val haptic = rememberDakaHaptic()
    var offsetX by remember(rowKey) { mutableFloatStateOf(0f) }
    var widthPx by remember(rowKey) { mutableFloatStateOf(0f) }
    val deleting = remember(rowKey) { booleanArrayOf(false) }
    val thresholdCrossed = remember(rowKey) { booleanArrayOf(false) }

    val maxRevealPx = with(density) { 104.dp.toPx() }
    val deleteThresholdPx = with(density) { 68.dp.toPx() }
    val flingVelocityPx = with(density) { 900.dp.toPx() }
    val showRedBg = offsetX < -1f

    val dragState = rememberDraggableState { delta ->
        if (!deleting[0]) {
            val next = (offsetX + delta).coerceIn(-maxRevealPx, 0f)
            if (!thresholdCrossed[0] && next <= -deleteThresholdPx) {
                thresholdCrossed[0] = true
                haptic.tick()
            } else if (thresholdCrossed[0] && next > -deleteThresholdPx) {
                thresholdCrossed[0] = false
            }
            offsetX = next
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (showRedBg) DakaError else Color.Transparent)
            .graphicsLayer {
                val fade = if (widthPx > maxRevealPx && offsetX < -maxRevealPx) {
                    ((offsetX + widthPx) / (widthPx - maxRevealPx)).coerceIn(0f, 1f)
                } else {
                    1f
                }
                alpha = fade
            }
            .onSizeChanged { widthPx = it.width.toFloat() }
    ) {
        if (showRedBg) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .padding(horizontal = 22.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Text(
                    text = "删除",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(offsetX.roundToInt(), 0) }
                .draggable(
                    state = dragState,
                    orientation = Orientation.Horizontal,
                    enabled = !deleting[0],
                    onDragStopped = { velocity ->
                        if (!deleting[0]) {
                            val shouldDelete = offsetX <= -deleteThresholdPx ||
                                velocity <= -flingVelocityPx
                            if (shouldDelete) {
                                deleting[0] = true
                                val target = if (widthPx > 0f) -widthPx else -maxRevealPx * 4f
                                scope.launch {
                                    animate(
                                        initialValue = offsetX,
                                        targetValue = target,
                                        animationSpec = tween(durationMillis = 140)
                                    ) { value, _ -> offsetX = value }
                                    onDelete()
                                }
                            } else {
                                thresholdCrossed[0] = false
                                animate(
                                    initialValue = offsetX,
                                    targetValue = 0f,
                                    initialVelocity = velocity,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessMedium
                                    )
                                ) { value, _ -> offsetX = value }
                            }
                        }
                    }
                )
        ) {
            content()
        }
    }
}

@Composable
private fun EmptyNoPlansState(
    modifier: Modifier = Modifier,
    onCreatePlan: () -> Unit,
    onCreateSample: () -> Unit
) {
    Column(
        modifier = modifier.padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(DakaBlueSoft),
            contentAlignment = Alignment.Center
        ) {
            ScheduleTabIcon(
                modifier = Modifier.size(28.dp),
                color = DakaBlueDark
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = "还没有日程表",
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            color = DakaText
        )
        if (!LocalMinimalMode.current) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = "规划每天的时间节奏，可创建工作日、周末等多套作息随时切换",
                fontSize = 13.sp,
                color = DakaSubText,
                textAlign = TextAlign.Center,
                lineHeight = 20.sp,
                modifier = Modifier.widthIn(max = 280.dp)
            )
        }
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = onCreatePlan,
            modifier = Modifier
                .widthIn(min = 170.dp)
                .height(46.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = DakaBlue,
                contentColor = DakaOnBlue
            ),
            elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
            contentPadding = PaddingValues(horizontal = 22.dp, vertical = 10.dp)
        ) {
            Text(
                text = "创建日程表",
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        TextButton(onClick = onCreateSample) {
            Text(
                text = "生成工作日示例",
                fontSize = 13.sp,
                color = DakaSubText
            )
        }
    }
}

@Composable
private fun EmptyCurrentPlanState(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(DakaBlueSoft.copy(alpha = 0.85f)),
            contentAlignment = Alignment.Center
        ) {
            ScheduleTabIcon(
                modifier = Modifier.size(21.dp),
                color = DakaBlueDark
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = "这张日程表还是空的，点右上角添加第一条安排",
            fontSize = 13.sp,
            color = DakaSubText,
            textAlign = TextAlign.Center,
            lineHeight = 20.sp
        )
    }
}

/** 新建 / 重命名日程表的通用输入弹窗。 */
@Composable
private fun ScheduleNameDialog(
    title: String,
    initialName: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val haptic = rememberDakaHaptic()
    var name by remember(initialName) { mutableStateOf(initialName) }
    var error by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(22.dp),
        containerColor = DakaCard,
        title = {
            Text(
                text = title,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = DakaText
            )
        },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { input ->
                    if (input.length <= ScheduleRules.MAX_PLAN_NAME_LENGTH) {
                        name = input
                        if (error && input.isNotBlank()) error = false
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text("日程表名称", color = DakaFaint, fontSize = 14.sp) },
                isError = error,
                shape = RoundedCornerShape(14.dp),
                colors = scheduleFieldColors(),
                supportingText = if (error) {
                    { Text("请输入日程表名称", color = DakaError, fontSize = 12.sp) }
                } else if (name.isNotEmpty()) {
                    {
                        Text(
                            text = "${name.length}/${ScheduleRules.MAX_PLAN_NAME_LENGTH}",
                            modifier = Modifier.fillMaxWidth(),
                            color = DakaFaint,
                            fontSize = 11.sp,
                            textAlign = TextAlign.End
                        )
                    }
                } else {
                    null
                }
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val clean = ScheduleRules.normalizePlanName(name)
                    if (clean == null) {
                        error = true
                        haptic.reject()
                    } else {
                        haptic.confirm()
                        onConfirm(clean)
                    }
                }
            ) {
                Text(
                    text = confirmLabel,
                    color = DakaBlueDark,
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消", color = DakaSubText)
            }
        }
    )
}

/** 长按日程表胶囊后的操作菜单：重命名 / 复制一份 / 删除此表。 */
@Composable
private fun SchedulePlanActionsDialog(
    plan: SchedulePlan,
    onDismiss: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit
) {
    val haptic = rememberDakaHaptic()
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(22.dp),
        containerColor = DakaCard,
        title = {
            Text(
                text = plan.name,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = DakaText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                ScheduleMenuAction(text = "重命名", color = DakaText) {
                    haptic.tick()
                    onRename()
                }
                ScheduleMenuAction(text = "复制一份", color = DakaText) {
                    onDuplicate()
                }
                ScheduleMenuAction(text = "删除此表", color = DakaError) {
                    haptic.tick()
                    onDelete()
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消", color = DakaSubText)
            }
        }
    )
}

@Composable
private fun ScheduleMenuAction(
    text: String,
    color: Color,
    onClick: () -> Unit
) {
    Text(
        text = text,
        fontSize = 15.sp,
        fontWeight = FontWeight.Medium,
        color = color,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 4.dp)
    )
}

@Composable
private fun ScheduleDeletePlanDialog(
    plan: SchedulePlan,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(22.dp),
        containerColor = DakaCard,
        title = {
            Text(
                text = "删除「${plan.name}」？",
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = DakaText
            )
        },
        text = {
            Text(
                text = if (plan.items.isNotEmpty()) {
                    "将连同表内 ${plan.items.size} 条安排一起删除，且无法恢复。"
                } else {
                    "删除后无法恢复。"
                },
                fontSize = 13.sp,
                color = DakaSubText,
                lineHeight = 20.sp
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    text = "删除",
                    color = DakaError,
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消", color = DakaSubText)
            }
        }
    )
}

@Composable
private fun scheduleFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = DakaBlue,
    unfocusedBorderColor = DakaLine,
    cursorColor = DakaBlue,
    focusedContainerColor = DakaCard,
    unfocusedContainerColor = DakaCard,
    errorBorderColor = DakaError,
    errorCursorColor = DakaError
)

/**
 * 日程条目编辑面板（新建 / 编辑）：
 * 标题必填、开始时间必填、可选结束时间（严格晚于开始时间）、12 色、可选折叠备注、到点提醒开关。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ScheduleItemEditorSheet(
    initial: ScheduleItem?,
    planName: String?,
    onDismiss: () -> Unit,
    onSave: (ScheduleItemInput) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val haptic = rememberDakaHaptic()
    var title by remember(initial?.id) { mutableStateOf(initial?.title.orEmpty()) }
    var startTime by remember(initial?.id) { mutableStateOf(initial?.startTime.orEmpty()) }
    var endTime by remember(initial?.id) { mutableStateOf(initial?.endTime) }
    var note by remember(initial?.id) { mutableStateOf(initial?.note.orEmpty()) }
    var colorIndex by remember(initial?.id) { mutableIntStateOf(initial?.colorIndex ?: 0) }
    var remindEnabled by remember(initial?.id) { mutableStateOf(initial?.remindEnabled ?: false) }
    var noteExpanded by remember(initial?.id) { mutableStateOf(!initial?.note.isNullOrBlank()) }
    var showErrors by remember(initial?.id) { mutableStateOf(false) }

    // v0.9.3：未保存改动拦截——下滑/点外部/返回键时先确认「是否保留日程？」
    var showKeepConfirm by remember { mutableStateOf(false) }
    val currentForm = EditorDirtyRules.ScheduleForm(
        title = title,
        startTime = startTime,
        endTime = endTime,
        note = note,
        colorIndex = colorIndex,
        remindEnabled = remindEnabled
    )
    val hasUnsavedChanges = EditorDirtyRules.isScheduleItemDirty(initial, currentForm)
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

    fun openStartTimePicker() {
        val current = ScheduleRules.parseTime(startTime)
        TimePickerDialog(
            context,
            { _, hour, minute ->
                startTime = ReminderTime.format(hour, minute)
                haptic.tick()
            },
            current?.hour ?: 9,
            current?.minute ?: 0,
            true
        ).show()
    }

    fun openEndTimePicker() {
        val start = ScheduleRules.parseTime(startTime)
        val current = ScheduleRules.parseTime(endTime)
        val defaultHour = ((start?.hour ?: 8) + 1).coerceAtMost(23)
        val defaultMinute = start?.minute ?: 0
        TimePickerDialog(
            context,
            { _, hour, minute ->
                endTime = ReminderTime.format(hour, minute)
                haptic.tick()
            },
            current?.hour ?: defaultHour,
            current?.minute ?: defaultMinute,
            true
        ).show()
    }

    val currentInput = ScheduleItemInput(
        title = title,
        startTime = startTime,
        endTime = endTime,
        note = note,
        colorIndex = colorIndex,
        remindEnabled = remindEnabled
    )
    val validation = ScheduleRules.validateInput(currentInput)

    if (showKeepConfirm) {
        UnsavedChangesDialog(
            title = "是否保留日程？",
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
                .imePadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = if (initial == null) "添加安排" else "编辑日程",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = DakaText
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (initial == null) {
                        planName?.let { "添加到「$it」" } ?: "安排今天的节奏"
                    } else {
                        "修改标题、时间、颜色或提醒"
                    },
                    fontSize = 12.sp,
                    color = DakaSubText
                )
            }

            Spacer(Modifier.height(16.dp))
            // 标题（必填）
            OutlinedTextField(
                value = title,
                onValueChange = { input ->
                    title = input.take(ScheduleRules.MAX_TITLE_LENGTH)
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text("日程标题", color = DakaFaint, fontSize = 15.sp) },
                isError = showErrors && validation.titleError != null,
                shape = RoundedCornerShape(14.dp),
                colors = scheduleFieldColors(),
                supportingText = if (showErrors && validation.titleError != null) {
                    { Text(validation.titleError, color = DakaError, fontSize = 12.sp) }
                } else if (title.isNotEmpty()) {
                    {
                        Text(
                            text = "${title.length}/${ScheduleRules.MAX_TITLE_LENGTH}",
                            modifier = Modifier.fillMaxWidth(),
                            color = DakaFaint,
                            fontSize = 11.sp,
                            textAlign = TextAlign.End
                        )
                    }
                } else {
                    null
                }
            )

            Spacer(Modifier.height(6.dp))
            // 开始时间（必填，系统 24 小时 TimePickerDialog）
            ScheduleFieldLabel("开始时间")
            Spacer(Modifier.height(6.dp))
            Surface(
                onClick = { openStartTimePicker() },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = DakaCard,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (showErrors && validation.startTimeError != null) DakaError else DakaLine
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = startTime.ifEmpty { "选择开始时间" },
                        modifier = Modifier.weight(1f),
                        style = DakaTabularNumbers.copy(
                            fontSize = 15.sp,
                            fontWeight = if (startTime.isEmpty()) FontWeight.Normal else FontWeight.Medium,
                            color = if (startTime.isEmpty()) DakaFaint else DakaText
                        )
                    )
                    Text(
                        text = if (startTime.isEmpty()) "选择" else "修改",
                        fontSize = 12.sp,
                        color = DakaBlueDark
                    )
                }
            }
            if (showErrors && validation.startTimeError != null) {
                ScheduleFieldError(validation.startTimeError)
            }

            Spacer(Modifier.height(14.dp))
            // 结束时间（可选，严格晚于开始时间）
            ScheduleFieldLabel("结束时间（可选）")
            Spacer(Modifier.height(6.dp))
            if (endTime == null) {
                val startTimeMissing = showErrors && validation.startTimeError != null
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(DakaCard)
                        .border(
                            width = 1.dp,
                            color = if (startTimeMissing) DakaError else DakaLine,
                            shape = RoundedCornerShape(14.dp)
                        )
                        .clickable(onClick = { openEndTimePicker() })
                        .padding(horizontal = 14.dp, vertical = 13.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PlusIcon(
                            modifier = Modifier.size(13.dp),
                            color = DakaBlueDark,
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "添加结束时间",
                            fontSize = 14.sp,
                            color = DakaBlueDark
                        )
                    }
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        onClick = { openEndTimePicker() },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        color = DakaCard,
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (showErrors && validation.endTimeError != null) DakaError else DakaLine
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = endTime.orEmpty(),
                                modifier = Modifier.weight(1f),
                                style = DakaTabularNumbers.copy(
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = DakaText
                                )
                            )
                            Text(
                                text = "修改",
                                fontSize = 12.sp,
                                color = DakaBlueDark
                            )
                        }
                    }
                    Spacer(Modifier.width(6.dp))
                    TextButton(
                        onClick = {
                            endTime = null
                            haptic.tick()
                        }
                    ) {
                        Text("清除", fontSize = 13.sp, color = DakaSubText)
                    }
                }
            }
            if (showErrors && validation.endTimeError != null) {
                ScheduleFieldError(validation.endTimeError)
            }

            Spacer(Modifier.height(14.dp))
            // 12 色 HabitPalette
            ScheduleFieldLabel("颜色")
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                for (row in 0 until 2) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        for (col in 0 until 6) {
                            val index = row * 6 + col
                            val palette = HabitPalette.getOrNull(index) ?: continue
                            val selected = ScheduleRules.normalizeColorIndex(colorIndex) == index
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(palette.soft)
                                    .border(
                                        width = if (selected) 2.dp else 1.dp,
                                        color = if (selected) palette.accent else DakaLine,
                                        shape = CircleShape
                                    )
                                    .clickable {
                                        colorIndex = index
                                        haptic.tick()
                                    }
                                    .semantics { contentDescription = "颜色 ${index + 1}" },
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(if (selected) 12.dp else 10.dp)
                                        .clip(CircleShape)
                                        .background(palette.accent)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            // 备注（可选折叠）
            DakaSurfaceCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 2.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                haptic.tick()
                                noteExpanded = !noteExpanded
                            }
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "备注",
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = DakaText
                            )
                            if (!noteExpanded) {
                                Spacer(Modifier.height(2.dp))
                                val summary = note.trim().let { clean ->
                                    when {
                                        clean.isEmpty() -> "不填写"
                                        clean.length > 16 -> clean.take(16) + "…"
                                        else -> clean
                                    }
                                }
                                Text(
                                    text = summary,
                                    fontSize = 11.5.sp,
                                    color = DakaSubText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Text(
                            text = if (noteExpanded) "收起" else "展开",
                            fontSize = 12.sp,
                            color = DakaSubText
                        )
                    }
                    AnimatedVisibility(visible = noteExpanded) {
                        OutlinedTextField(
                            value = note,
                            onValueChange = { input ->
                                note = input.take(ScheduleRules.MAX_NOTE_LENGTH)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 12.dp),
                            placeholder = { Text("补充一点细节（可选）", color = DakaFaint, fontSize = 14.sp) },
                            minLines = 2,
                            maxLines = 4,
                            shape = RoundedCornerShape(14.dp),
                            colors = scheduleFieldColors(),
                            supportingText = {
                                Text(
                                    text = "${note.length}/${ScheduleRules.MAX_NOTE_LENGTH}",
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

            Spacer(Modifier.height(10.dp))
            // 到点提醒开关（仅当前生效日程表到点发送通知）
            DakaSurfaceCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "到点提醒",
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = DakaText
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "仅当前生效日程表到点发送通知",
                            fontSize = 11.5.sp,
                            color = DakaSubText
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Switch(
                        checked = remindEnabled,
                        onCheckedChange = { checked ->
                            remindEnabled = checked
                            haptic.tick()
                            if (checked) requestNotificationPermissionIfNeeded()
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = DakaOnBlue,
                            checkedTrackColor = DakaBlue,
                            uncheckedThumbColor = DakaFaint,
                            uncheckedTrackColor = DakaFieldBg,
                            uncheckedBorderColor = DakaLine
                        )
                    )
                }
            }

            Spacer(Modifier.height(22.dp))
            Button(
                onClick = {
                    showErrors = true
                    val clean = ScheduleRules.sanitizeInput(currentInput)
                    if (clean == null) {
                        haptic.reject()
                    } else {
                        focusManager.clearFocus()
                        haptic.confirm()
                        onSave(clean)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = DakaBlue,
                    contentColor = DakaOnBlue
                ),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Text(
                    text = if (initial == null) "保存安排" else "保存修改",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            if (onDelete != null) {
                Spacer(Modifier.height(4.dp))
                TextButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                ) {
                    Text(
                        text = "删除此条",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = DakaError
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun ScheduleFieldLabel(text: String) {
    Text(
        text = text,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        color = DakaSubText
    )
}

@Composable
private fun ScheduleFieldError(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(start = 12.dp, top = 4.dp),
        fontSize = 12.sp,
        color = DakaError
    )
}