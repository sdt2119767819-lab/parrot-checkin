package com.example.dakadaka.ui.countdown

import android.app.DatePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.dakadaka.data.CountdownDisplay
import com.example.dakadaka.data.CountdownEvent
import com.example.dakadaka.data.CountdownMath
import com.example.dakadaka.data.CountdownOrdering
import com.example.dakadaka.data.CountdownRepeat
import com.example.dakadaka.data.DateText
import com.example.dakadaka.ui.EditorDirtyRules
import com.example.dakadaka.ui.components.BackArrowIcon
import com.example.dakadaka.ui.components.CountdownIcon
import com.example.dakadaka.ui.components.DakaSurfaceCard
import com.example.dakadaka.ui.components.HeaderCreateButton
import com.example.dakadaka.ui.components.RootTitleRowTopPadding
import com.example.dakadaka.ui.components.RootTitleStartPadding
import com.example.dakadaka.ui.components.LocalBottomDockInset
import com.example.dakadaka.ui.components.LocalMinimalMode
import com.example.dakadaka.ui.components.SummonTitle
import com.example.dakadaka.ui.components.UnsavedChangesDialog
import com.example.dakadaka.ui.components.rememberDakaHaptic
import com.example.dakadaka.ui.theme.DakaBg
import com.example.dakadaka.ui.theme.DakaCard
import com.example.dakadaka.ui.theme.DakaDisplayNumbers
import com.example.dakadaka.ui.theme.DakaError
import com.example.dakadaka.ui.theme.DakaFaint
import com.example.dakadaka.ui.theme.DakaFieldBg
import com.example.dakadaka.ui.theme.DakaAmber
import com.example.dakadaka.ui.theme.DakaAmberDark
import com.example.dakadaka.ui.theme.DakaAmberSoft
import com.example.dakadaka.ui.theme.DakaLine
import com.example.dakadaka.ui.theme.DakaOnAmber
import com.example.dakadaka.ui.theme.DakaSubText
import com.example.dakadaka.ui.theme.DakaText
import com.example.dakadaka.ui.theme.HabitPalette
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** 倒数日页面：固定日期 + 每周 / 每月 / 每年重复的重要日子。 */
@Composable
fun CountdownScreen(
    countdowns: List<CountdownEvent>,
    today: LocalDate,
    onBack: () -> Unit,
    onAdd: (title: String, anchorDate: LocalDate, repeat: CountdownRepeat, colorIndex: Int) -> Unit,
    onUpdate: (id: String, title: String, anchorDate: LocalDate, repeat: CountdownRepeat, colorIndex: Int) -> Unit,
    onDelete: (id: String) -> Unit,
    showBack: Boolean = true,
    onSummonDock: () -> Unit = {}
) {
    val haptic = rememberDakaHaptic()
    val dockInset = LocalBottomDockInset.current
    var showEditor by remember { mutableStateOf(false) }
    var editingEvent by remember { mutableStateOf<CountdownEvent?>(null) }

    // 排序规则与倒数日小组件共用 CountdownOrdering：未来在前、已过在后，各自按距离升序
    val sorted = remember(countdowns, today) {
        CountdownOrdering.sorted(countdowns, today)
    }

    if (showEditor) {
        CountdownEditorSheet(
            initial = editingEvent,
            today = today,
            defaultColorIndex = countdowns.size % 12,
            onDismiss = { showEditor = false },
            onSave = { title, anchorDate, repeat, color ->
                val current = editingEvent
                if (current == null) {
                    onAdd(title, anchorDate, repeat, color)
                } else {
                    onUpdate(current.id, title, anchorDate, repeat, color)
                }
                showEditor = false
            },
            onDelete = {
                editingEvent?.let { onDelete(it.id) }
                showEditor = false
            }
        )
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = DakaBg,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(
                        start = if (showBack) 14.dp else RootTitleStartPadding,
                        end = if (showBack) 14.dp else 20.dp,
                        top = if (showBack) 8.dp else RootTitleRowTopPadding,
                        bottom = if (showBack) 8.dp else 0.dp
                    ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showBack) {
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
                }
                if (showBack) {
                    Text(
                        text = "倒数日",
                        modifier = Modifier.weight(1f),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = DakaText
                    )
                } else {
                    Box(modifier = Modifier.weight(1f)) {
                        SummonTitle(
                            text = "倒数日",
                            onClick = onSummonDock
                        )
                    }
                }
                HeaderCreateButton(
                    label = "新建",
                    containerColor = DakaAmber,
                    contentColor = DakaOnAmber,
                    contentDescription = "新建倒数日",
                    onClick = {
                        haptic.tick()
                        editingEvent = null
                        showEditor = true
                    }
                )
            }
        }
    ) { innerPadding ->
        if (sorted.isEmpty()) {
            // v0.9.0：空态与番茄钟空态统一：居中柔和圆底线条图标 + 标题 + 两行说明
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 32.dp)
                    .padding(top = 56.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(DakaAmberSoft),
                    contentAlignment = Alignment.Center
                ) {
                    CountdownIcon(
                        modifier = Modifier.size(32.dp),
                        color = DakaAmberDark,
                        strokeWidth = 2.dp
                    )
                }
                Spacer(Modifier.height(18.dp))
                Text(
                    text = "还没有倒数日",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = DakaText
                )
                if (!LocalMinimalMode.current) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "记录期待的日子，支持固定日期，\n也可以按每周、每月、每年重复。",
                        fontSize = 13.sp,
                        color = DakaSubText,
                        lineHeight = 20.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
            return@Scaffold
        }
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 40.dp + dockInset),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(sorted, key = { it.first.id }) { (event, display) ->
                CountdownCard(
                    event = event,
                    display = display,
                    today = today,
                    onClick = {
                        haptic.tick()
                        editingEvent = event
                        showEditor = true
                    }
                )
            }
        }
    }
}

@Composable
private fun CountdownCard(
    event: CountdownEvent,
    display: CountdownDisplay,
    today: LocalDate,
    onClick: () -> Unit
) {
    val minimal = LocalMinimalMode.current
    val anchor = remember(event.anchorDate) { DateText.parse(event.anchorDate) ?: today }
    val isRepeating = event.repeat != CountdownRepeat.NONE
    val isPastFixed = !isRepeating && display.primaryDays < 0
    val isToday = display.primaryDays == 0L

    val subtitle = when {
        !isRepeating -> DateText.full(anchor)
        display.previousDays != null -> "${repeatLabel(event.repeat)} · 上次已过 ${display.previousDays} 天"
        else -> "${repeatLabel(event.repeat)} · 始于 ${DateText.full(anchor)}"
    }

    DakaSurfaceCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(DakaAmberSoft),
                contentAlignment = Alignment.Center
            ) {
                CountdownIcon(
                    modifier = Modifier.size(20.dp),
                    color = DakaAmberDark,
                    strokeWidth = 1.8.dp
                )
            }
            Spacer(Modifier.width(13.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = event.title,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (isPastFixed) DakaSubText else DakaText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (!minimal) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = subtitle,
                        fontSize = 12.sp,
                        color = DakaSubText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (isRepeating && display.primaryDays > 0) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "下次 ${DateText.full(display.primaryDate)}",
                            fontSize = 12.sp,
                            color = DakaFaint
                        )
                    }
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(horizontalAlignment = Alignment.End) {
                if (isToday) {
                    Text(
                        text = "就是今天",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = DakaAmberDark
                    )
                } else {
                    Text(
                        text = if (display.primaryDays > 0) "还有" else "已过",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = DakaSubText
                    )
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = kotlin.math.abs(display.primaryDays).toString(),
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold,
                            color = when {
                                isPastFixed -> DakaSubText
                                else -> DakaAmber
                            },
                            style = DakaDisplayNumbers
                        )
                        Spacer(Modifier.width(2.dp))
                        Text(
                            text = "天",
                            modifier = Modifier.padding(bottom = 4.dp),
                            fontSize = 12.sp,
                            color = DakaSubText
                        )
                    }
                }
            }
        }
    }
}

private fun repeatLabel(repeat: CountdownRepeat): String = when (repeat) {
    CountdownRepeat.NONE -> "不重复"
    CountdownRepeat.WEEKLY -> "每周"
    CountdownRepeat.MONTHLY -> "每月"
    CountdownRepeat.YEARLY -> "每年"
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun CountdownEditorSheet(
    initial: CountdownEvent?,
    today: LocalDate,
    defaultColorIndex: Int,
    onDismiss: () -> Unit,
    onSave: (title: String, anchorDate: LocalDate, repeat: CountdownRepeat, colorIndex: Int) -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val haptic = rememberDakaHaptic()
    val palette = HabitPalette
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var anchorDate by remember {
        mutableStateOf(initial?.anchorDate?.let { DateText.parse(it) } ?: today)
    }
    var repeat by remember { mutableStateOf(initial?.repeat ?: CountdownRepeat.NONE) }
    var colorIndex by remember {
        mutableIntStateOf((initial?.colorIndex ?: defaultColorIndex).coerceIn(0, palette.lastIndex))
    }
    var titleError by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    // v0.9.3：未保存改动拦截——下滑/点外部/返回键时先确认「是否保留倒数日？」
    var showKeepConfirm by remember { mutableStateOf(false) }
    val currentForm = EditorDirtyRules.CountdownForm(
        title = title,
        anchorDate = DateText.key(anchorDate),
        repeat = repeat,
        colorIndex = colorIndex
    )
    val hasUnsavedChanges = EditorDirtyRules.isCountdownDirty(
        initial = initial,
        current = currentForm,
        today = today,
        defaultColorIndex = defaultColorIndex
    )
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

    fun openDatePicker() {
        DatePickerDialog(
            context,
            { _, year, month, dayOfMonth ->
                anchorDate = LocalDate.of(year, month + 1, dayOfMonth)
                haptic.tick()
            },
            anchorDate.year,
            anchorDate.monthValue - 1,
            anchorDate.dayOfMonth
        ).show()
    }

    if (showDeleteConfirm && initial != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            shape = RoundedCornerShape(20.dp),
            containerColor = DakaCard,
            title = {
                Text(
                    text = "删除倒数日？",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = DakaText
                )
            },
            text = {
                Text(
                    text = "「${initial.title}」删除后无法恢复。",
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
                        onDelete()
                    }
                ) {
                    Text("删除", color = DakaError, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("取消", color = DakaSubText)
                }
            }
        )
    }

    if (showKeepConfirm) {
        UnsavedChangesDialog(
            title = "是否保留倒数日？",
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
                text = if (initial == null) "新建倒数日" else "编辑倒数日",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = DakaText
            )
            Spacer(Modifier.height(16.dp))

            OutlinedTextField(
                value = title,
                onValueChange = { input ->
                    if (input.length <= 20) {
                        title = input
                        if (titleError && input.isNotBlank()) titleError = false
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("输入标题", color = DakaFaint, fontSize = 15.sp) },
                singleLine = true,
                isError = titleError,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = DakaAmber,
                    unfocusedBorderColor = DakaLine,
                    cursorColor = DakaAmber,
                    focusedContainerColor = DakaCard,
                    unfocusedContainerColor = DakaCard,
                    errorBorderColor = DakaError,
                    errorCursorColor = DakaError
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                supportingText = if (titleError) {
                    { Text("请输入标题", color = DakaError, fontSize = 12.sp) }
                } else {
                    null
                }
            )

            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                        haptic.tick()
                        openDatePicker()
                    }
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (repeat == CountdownRepeat.NONE) "日期" else "起始日期",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = DakaText
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (repeat == CountdownRepeat.NONE) {
                            "固定日期：显示还有几天或已过几天"
                        } else {
                            "从这一天开始按「${repeatLabel(repeat)}」重复"
                        },
                        fontSize = 12.sp,
                        color = DakaSubText
                    )
                }
                Text(
                    text = DateText.full(anchorDate),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = DakaAmberDark
                )
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = "重复",
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = DakaText
            )
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CountdownRepeat.entries.forEach { option ->
                    CountdownOptionChip(
                        label = repeatLabel(option),
                        selected = repeat == option,
                        onClick = {
                            repeat = option
                            haptic.tick()
                        }
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            Text(
                text = "颜色",
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = DakaText
            )
            Spacer(Modifier.height(8.dp))
            // 12 套配色：2 行 × 6 列等宽网格，整齐不跳行
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                palette.indices.chunked(6).forEach { rowIndices ->
                    Row(modifier = Modifier.fillMaxWidth()) {
                        rowIndices.forEach { index ->
                            val isSelected = index == colorIndex
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        colorIndex = index
                                        haptic.tick()
                                    }
                                    .semantics {
                                        contentDescription = "颜色 ${index + 1}" +
                                            if (isSelected) "，已选中" else ""
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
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
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                        repeat(6 - rowIndices.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }

            val preview = remember(anchorDate, repeat) {
                CountdownMath.compute(
                    CountdownEvent(
                        id = "preview",
                        title = "",
                        anchorDate = DateText.key(anchorDate),
                        repeat = repeat
                    ),
                    today
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = previewText(preview, repeat),
                fontSize = 12.5.sp,
                color = DakaSubText,
                lineHeight = 18.sp
            )

            Spacer(Modifier.height(22.dp))
            Button(
                onClick = {
                    val clean = title.trim()
                    if (clean.isEmpty()) {
                        titleError = true
                        haptic.reject()
                    } else {
                        focusManager.clearFocus()
                        haptic.confirm()
                        onSave(clean, anchorDate, repeat, colorIndex)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = DakaAmber,
                    contentColor = DakaOnAmber
                ),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Text(
                    text = if (initial == null) "创建" else "保存",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (initial != null) {
                Spacer(Modifier.height(6.dp))
                TextButton(
                    onClick = {
                        haptic.tick()
                        showDeleteConfirm = true
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "删除倒数日",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = DakaError
                    )
                }
            }
        }
    }
}

private fun previewText(display: CountdownDisplay, repeat: CountdownRepeat): String {
    if (repeat == CountdownRepeat.NONE) {
        return when {
            display.primaryDays > 0 -> "按今天计算：还有 ${display.primaryDays} 天"
            display.primaryDays < 0 -> "按今天计算：已过 ${-display.primaryDays} 天"
            else -> "按今天计算：就是今天"
        }
    }
    val nextText = when {
        display.primaryDays == 0L -> "下次就是今天"
        else -> "下次还有 ${display.primaryDays} 天（${DateText.full(display.primaryDate)}）"
    }
    val prevText = display.previousDays?.let { " · 上次已过 $it 天" }.orEmpty()
    return nextText + prevText
}

@Composable
private fun CountdownOptionChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (selected) DakaAmberSoft else DakaFieldBg,
        border = if (selected) {
            androidx.compose.foundation.BorderStroke(1.2.dp, DakaAmber)
        } else {
            null
        }
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected) DakaAmberDark else DakaText
            )
        }
    }
}