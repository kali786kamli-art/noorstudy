package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.TodoTaskDoc
import com.example.ui.components.EmeraldCard
import com.example.ui.components.EmeraldTextField
import com.example.ui.components.GoldButton
import com.example.ui.components.HeroEmeraldCard
import com.example.ui.theme.NoorStudyThemeTokens
import com.example.util.HijriCalendar
import com.example.util.IndiaTime
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

enum class TodoFilterMode {
    ALL,
    PENDING,
    DONE
}

private val WEEKDAY_LABELS = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")

private data class StripDateItem(
    val dateKey: String,
    val year: Int,
    val month: Int,
    val dayOfMonth: Int,
    val weekdayShort: String,
    val isFriday: Boolean
)

private const val STRIP_PAST_DAYS = 14
private const val STRIP_FUTURE_DAYS = 30

@Composable
fun PlannerScreen(
    todayDateKey: String,
    hijriDayOffset: Int,
    allTasks: List<TodoTaskDoc>,
    onChangeHijriDayOffset: (Int) -> Unit,
    onSaveTask: (
        existingId: String?,
        dateKey: String,
        title: String,
        category: String,
        priority: String,
        reminderTime: String,
        completed: Boolean
    ) -> Unit,
    onToggleTaskCompleted: (TodoTaskDoc) -> Unit,
    onDeleteTask: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = NoorStudyThemeTokens.colors
    val scope = rememberCoroutineScope()
    val todayParts = remember(todayDateKey) {
        HijriCalendar.parseDateKey(todayDateKey) ?: Triple(2026, 12, 15)
    }

    var selectedDateKey by rememberSaveable { mutableStateOf(todayDateKey) }
    var activeFilter by rememberSaveable { mutableStateOf(TodoFilterMode.ALL) }
    var showTaskDialog by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<TodoTaskDoc?>(null) }

    // Build single horizontal Gregorian + Hijri strip from -14 to +30 days around today
    val stripDates = remember(todayDateKey) {
        val cal = Calendar.getInstance(IndiaTime.TIME_ZONE).apply {
            clear()
            set(Calendar.YEAR, todayParts.first)
            set(Calendar.MONTH, todayParts.second - 1)
            set(Calendar.DAY_OF_MONTH, todayParts.third)
            add(Calendar.DAY_OF_YEAR, -STRIP_PAST_DAYS)
        }
        List(STRIP_PAST_DAYS + STRIP_FUTURE_DAYS + 1) {
            val y = cal.get(Calendar.YEAR)
            val m = cal.get(Calendar.MONTH) + 1
            val d = cal.get(Calendar.DAY_OF_MONTH)
            val dow = cal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY
            val item = StripDateItem(
                dateKey = HijriCalendar.formatDateKey(y, m, d),
                year = y,
                month = m,
                dayOfMonth = d,
                weekdayShort = WEEKDAY_LABELS.getOrElse(dow) { "Day" },
                isFriday = dow == 5
            )
            cal.add(Calendar.DAY_OF_YEAR, 1)
            item
        }
    }

    val stripListState = rememberLazyListState(
        initialFirstVisibleItemIndex = (STRIP_PAST_DAYS - 2).coerceAtLeast(0)
    )

    val selectedParts = remember(selectedDateKey, todayParts) {
        HijriCalendar.parseDateKey(selectedDateKey) ?: todayParts
    }

    val tasksByDate = remember(allTasks) { allTasks.groupBy { it.dateKey } }
    val tasksForSelectedDate = remember(tasksByDate, selectedDateKey) {
        val priorityOrder = mapOf(
            TodoTaskDoc.PRIORITY_HIGH to 0,
            TodoTaskDoc.PRIORITY_MEDIUM to 1,
            TodoTaskDoc.PRIORITY_LOW to 2
        )
        tasksByDate[selectedDateKey].orEmpty().sortedWith(
            compareBy<TodoTaskDoc> { it.completed }
                .thenBy { priorityOrder[it.priority] ?: 1 }
        )
    }

    val totalCount = tasksForSelectedDate.size
    val doneCount = remember(tasksForSelectedDate) { tasksForSelectedDate.count { it.completed } }
    val pendingCount = totalCount - doneCount
    val completionRatio = if (totalCount > 0) doneCount.toFloat() / totalCount.toFloat() else 0f
    val animatedProgress by animateFloatAsState(
        targetValue = completionRatio,
        animationSpec = tween(320),
        label = "todo_progress"
    )

    val filteredTasks = remember(tasksForSelectedDate, activeFilter) {
        when (activeFilter) {
            TodoFilterMode.ALL -> tasksForSelectedDate
            TodoFilterMode.PENDING -> tasksForSelectedDate.filterNot { it.completed }
            TodoFilterMode.DONE -> tasksForSelectedDate.filter { it.completed }
        }
    }

    val selectedHijriText = remember(selectedDateKey, hijriDayOffset) {
        HijriCalendar.fromDateKey(selectedDateKey, hijriDayOffset)
            ?.let { HijriCalendar.formatHijriFullDate(it) }
            .orEmpty()
    }
    val selectedGregorianText = remember(selectedDateKey) {
        HijriCalendar.formatGregorianShortDate(selectedDateKey)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Horizontal Dual Gregorian + Hijri Date Strip Card
        HeroEmeraldCard(contentPadding = PaddingValues(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = HijriCalendar.formatGregorianMonthHeader(selectedParts.first, selectedParts.second),
                        color = colors.textPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("planner_gregorian_header")
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = selectedHijriText.ifBlank {
                            HijriCalendar.formatHijriMonthHeader(
                                year = selectedParts.first,
                                month = selectedParts.second,
                                dayOffset = hijriDayOffset
                            )
                        },
                        color = colors.goldBright,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("planner_hijri_header")
                    )
                }

                if (selectedDateKey != todayDateKey) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.goldBadgeFill)
                            .border(1.dp, colors.goldBadgeBorder, RoundedCornerShape(10.dp))
                            .clickable {
                                selectedDateKey = todayDateKey
                                scope.launch {
                                    stripListState.animateScrollToItem((STRIP_PAST_DAYS - 2).coerceAtLeast(0))
                                }
                            }
                            .padding(horizontal = 11.dp, vertical = 6.dp)
                            .testTag("planner_jump_today"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.planner_today),
                            color = colors.goldBright,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Hijri Moon-Sighting +/- 1 Day Adjust Toggle
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.deepInset)
                    .border(1.dp, colors.insetBorder, RoundedCornerShape(12.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = stringResource(R.string.planner_hijri_adjust),
                    color = colors.textSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
                listOf(-1, 0, 1).forEach { offset ->
                    val isSelected = hijriDayOffset == offset
                    val label = when (offset) {
                        -1 -> "-1d"
                        1 -> "+1d"
                        else -> "0"
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) colors.gold else Color.Transparent)
                            .clickable { onChangeHijriDayOffset(offset) }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag("hijri_offset_$offset"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = if (isSelected) colors.textOnGold else colors.textBody,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Single Horizontal Scrollable Gregorian & Hijri Date Strip
            LazyRow(
                state = stripListState,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("planner_horizontal_date_strip"),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(stripDates, key = { _, item -> item.dateKey }) { _, dateItem ->
                    val hijri = remember(dateItem.dateKey, hijriDayOffset) {
                        HijriCalendar.fromGregorian(
                            dateItem.year,
                            dateItem.month,
                            dateItem.dayOfMonth,
                            hijriDayOffset
                        )
                    }
                    val isToday = dateItem.dateKey == todayDateKey
                    val isSelected = dateItem.dateKey == selectedDateKey
                    val cellTasks = tasksByDate[dateItem.dateKey].orEmpty()
                    val hasPending = cellTasks.any { !it.completed }
                    val hasAllDone = cellTasks.isNotEmpty() && !hasPending

                    HorizontalDualDatePill(
                        weekdayShort = dateItem.weekdayShort,
                        isFriday = dateItem.isFriday,
                        gregorianDay = dateItem.dayOfMonth,
                        hijriLabel = "${hijri.day} ${hijri.shortMonthName}",
                        isToday = isToday,
                        isSelected = isSelected,
                        hasPendingTasks = hasPending,
                        hasAllTasksDone = hasAllDone,
                        onClick = { selectedDateKey = dateItem.dateKey },
                        modifier = Modifier.testTag("calendar_day_${dateItem.dateKey}")
                    )
                }
            }
        }

        // Advanced Digital To-Do List Section (Connected to Selected Date)
        EmeraldCard(contentPadding = PaddingValues(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (selectedDateKey == todayDateKey) {
                            stringResource(R.string.planner_tasks_today_title)
                        } else {
                            stringResource(R.string.planner_tasks_date_title, selectedGregorianText)
                        },
                        color = colors.textPrimary,
                        fontSize = 16.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("planner_todo_title")
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "$selectedGregorianText • $selectedHijriText",
                        color = colors.goldBright,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("planner_selected_dual_date")
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                GoldButton(
                    onClick = {
                        editingTask = null
                        showTaskDialog = true
                    },
                    cornerRadius = 12.dp,
                    minHeight = 40.dp,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("planner_add_task_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.planner_add_task),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Live Daily Completion Progress Bar
            val pct = (completionRatio * 100f).roundToInt()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.deepInset)
                    .border(1.dp, colors.insetBorder, RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.planner_progress_summary, doneCount, totalCount, pct),
                        color = if (totalCount > 0 && doneCount == totalCount) colors.emerald else colors.textPrimary,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.testTag("planner_progress_text")
                    )
                    if (totalCount > 0 && doneCount == totalCount) {
                        Icon(
                            imageVector = Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            tint = colors.emerald,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { animatedProgress },
                    color = if (totalCount > 0 && doneCount == totalCount) colors.emerald else colors.gold,
                    trackColor = colors.cardSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(50))
                        .testTag("planner_progress_bar")
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Filter Chips (All / Pending / Done)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TodoFilterChip(
                    label = stringResource(R.string.planner_filter_all, totalCount),
                    selected = activeFilter == TodoFilterMode.ALL,
                    onClick = { activeFilter = TodoFilterMode.ALL },
                    modifier = Modifier.testTag("todo_filter_all")
                )
                TodoFilterChip(
                    label = stringResource(R.string.planner_filter_pending, pendingCount),
                    selected = activeFilter == TodoFilterMode.PENDING,
                    onClick = { activeFilter = TodoFilterMode.PENDING },
                    modifier = Modifier.testTag("todo_filter_pending")
                )
                TodoFilterChip(
                    label = stringResource(R.string.planner_filter_done, doneCount),
                    selected = activeFilter == TodoFilterMode.DONE,
                    onClick = { activeFilter = TodoFilterMode.DONE },
                    modifier = Modifier.testTag("todo_filter_done")
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (filteredTasks.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.deepInset)
                        .border(1.dp, colors.insetBorder, RoundedCornerShape(14.dp))
                        .padding(horizontal = 16.dp, vertical = 22.dp)
                        .testTag("planner_empty_tasks"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.EventAvailable,
                        contentDescription = null,
                        tint = colors.gold,
                        modifier = Modifier.size(28.dp)
                    )
                    Text(
                        text = if (totalCount == 0) {
                            stringResource(R.string.planner_empty_title)
                        } else {
                            stringResource(R.string.planner_empty_filtered_title)
                        },
                        color = colors.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = stringResource(R.string.planner_empty_subtitle),
                        color = colors.textSecondary,
                        fontSize = 12.5.sp,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    filteredTasks.forEach { task ->
                        TodoTaskRow(
                            task = task,
                            onToggle = { onToggleTaskCompleted(task) },
                            onEdit = {
                                editingTask = task
                                showTaskDialog = true
                            },
                            onDelete = { onDeleteTask(task.id) }
                        )
                    }
                }
            }
        }
    }

    if (showTaskDialog) {
        TodoTaskEditorDialog(
            initialTask = editingTask,
            selectedDateDisplay = selectedGregorianText,
            onDismiss = {
                showTaskDialog = false
                editingTask = null
            },
            onConfirm = { title, category, priority, reminderTime ->
                val target = editingTask
                onSaveTask(
                    target?.id,
                    target?.dateKey ?: selectedDateKey,
                    title,
                    category,
                    priority,
                    reminderTime,
                    target?.completed ?: false
                )
                showTaskDialog = false
                editingTask = null
            }
        )
    }
}

@Composable
private fun HorizontalDualDatePill(
    weekdayShort: String,
    isFriday: Boolean,
    gregorianDay: Int,
    hijriLabel: String,
    isToday: Boolean,
    isSelected: Boolean,
    hasPendingTasks: Boolean,
    hasAllTasksDone: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = NoorStudyThemeTokens.colors
    val shape = RoundedCornerShape(16.dp)
    val bgColor = when {
        isSelected -> colors.gold
        isToday -> colors.checkFill
        else -> colors.deepInset
    }
    val borderColor = when {
        isSelected -> colors.goldBright
        isToday -> colors.emerald
        else -> colors.insetBorder
    }
    val weekdayColor = when {
        isSelected -> colors.textOnGold.copy(alpha = 0.85f)
        isFriday -> colors.emerald
        else -> colors.textMuted
    }
    val gregorianColor = if (isSelected) colors.textOnGold else colors.textPrimary
    val hijriColor = when {
        isSelected -> colors.textOnGold.copy(alpha = 0.9f)
        isToday -> colors.emerald
        else -> colors.goldBright
    }

    Column(
        modifier = modifier
            .width(64.dp)
            .defaultMinSize(minHeight = 76.dp)
            .clip(shape)
            .background(bgColor)
            .border(if (isSelected || isToday) 1.5.dp else 1.dp, borderColor, shape)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = weekdayShort,
            color = weekdayColor,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = gregorianDay.toString(),
            color = gregorianColor,
            fontSize = 17.sp,
            fontWeight = FontWeight.ExtraBold,
            lineHeight = 20.sp
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = hijriLabel,
            color = hijriColor,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.SemiBold,
            lineHeight = 12.sp,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .size(5.dp)
                .clip(CircleShape)
                .background(
                    when {
                        hasPendingTasks -> if (isSelected) colors.textOnGold else colors.amber
                        hasAllTasksDone -> if (isSelected) colors.textOnGold else colors.emerald
                        else -> Color.Transparent
                    }
                )
        )
    }
}

@Composable
private fun TodoFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = NoorStudyThemeTokens.colors
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) colors.gold else colors.buttonSurface)
            .border(
                width = 1.dp,
                color = if (selected) colors.goldBright else colors.buttonBorder,
                shape = RoundedCornerShape(50)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) colors.textOnGold else colors.textBody,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun TodoTaskRow(
    task: TodoTaskDoc,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = NoorStudyThemeTokens.colors
    val checkBg by animateColorAsState(
        targetValue = if (task.completed) colors.emerald else colors.deepInset,
        animationSpec = tween(220),
        label = "todo_check_bg"
    )
    val checkBorder by animateColorAsState(
        targetValue = if (task.completed) colors.emerald else colors.gold,
        animationSpec = tween(220),
        label = "todo_check_border"
    )
    val checkScale by animateFloatAsState(
        targetValue = if (task.completed) 1.06f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "todo_check_scale"
    )

    val (priorityLabel, priorityColor) = when (task.priority) {
        TodoTaskDoc.PRIORITY_HIGH -> stringResource(R.string.priority_high) to colors.danger
        TodoTaskDoc.PRIORITY_LOW -> stringResource(R.string.priority_low) to colors.emerald
        else -> stringResource(R.string.priority_medium) to colors.gold
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (task.completed) colors.deepInset.copy(alpha = 0.72f) else colors.deepInset)
            .border(
                width = 1.dp,
                color = if (task.completed) colors.emerald.copy(alpha = 0.35f) else colors.insetBorder,
                shape = RoundedCornerShape(14.dp)
            )
            .padding(start = 6.dp, top = 8.dp, bottom = 8.dp, end = 4.dp)
            .testTag("todo_item_${task.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 48dp accessible animated checkbox touch target
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .clickable(onClick = onToggle)
                .testTag("todo_checkbox_${task.id}"),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .scale(checkScale)
                    .clip(RoundedCornerShape(7.dp))
                    .background(checkBg)
                    .border(1.8.dp, checkBorder, RoundedCornerShape(7.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (task.completed) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = stringResource(R.string.cd_toggle_task),
                        tint = colors.textOnGold,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 4.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = task.title,
                color = if (task.completed) colors.textMuted else colors.textPrimary,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold,
                textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Subject / Category pill
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.buttonSurface)
                        .border(1.dp, colors.buttonBorder, RoundedCornerShape(8.dp))
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = task.category,
                        color = colors.textBody,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                // Priority pill with colored dot
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(priorityColor.copy(alpha = 0.14f))
                        .border(1.dp, priorityColor.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(priorityColor)
                    )
                    Text(
                        text = priorityLabel,
                        color = priorityColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Optional Time reminder badge
                if (task.reminderTime.isNotBlank()) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.goldBadgeFill)
                            .border(1.dp, colors.goldBadgeBorder, RoundedCornerShape(8.dp))
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AccessTime,
                            contentDescription = null,
                            tint = colors.goldBright,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = task.reminderTime,
                            color = colors.goldBright,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        IconButton(
            onClick = onEdit,
            modifier = Modifier
                .size(38.dp)
                .testTag("todo_edit_${task.id}")
        ) {
            Icon(
                imageVector = Icons.Outlined.Edit,
                contentDescription = stringResource(R.string.cd_edit_task),
                tint = colors.textSecondary,
                modifier = Modifier.size(18.dp)
            )
        }

        IconButton(
            onClick = onDelete,
            modifier = Modifier
                .size(38.dp)
                .testTag("todo_delete_${task.id}")
        ) {
            Icon(
                imageVector = Icons.Outlined.DeleteOutline,
                contentDescription = stringResource(R.string.cd_delete_task),
                tint = colors.danger,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TodoTaskEditorDialog(
    initialTask: TodoTaskDoc?,
    selectedDateDisplay: String,
    onDismiss: () -> Unit,
    onConfirm: (title: String, category: String, priority: String, reminderTime: String) -> Unit
) {
    val colors = NoorStudyThemeTokens.colors
    var title by remember(initialTask) { mutableStateOf(initialTask?.title.orEmpty()) }
    var category by remember(initialTask) {
        mutableStateOf(initialTask?.category?.ifBlank { TodoTaskDoc.DEFAULT_CATEGORY } ?: TodoTaskDoc.DEFAULT_CATEGORY)
    }
    var priority by remember(initialTask) {
        mutableStateOf(initialTask?.priority?.ifBlank { TodoTaskDoc.PRIORITY_MEDIUM } ?: TodoTaskDoc.PRIORITY_MEDIUM)
    }
    var reminderTime by remember(initialTask) { mutableStateOf(initialTask?.reminderTime.orEmpty()) }
    var showTimePicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.cardSurface,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textSecondary,
        title = {
            Column {
                Text(
                    text = if (initialTask == null) {
                        stringResource(R.string.dialog_add_task_title)
                    } else {
                        stringResource(R.string.dialog_edit_task_title)
                    },
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 18.sp
                )
                Text(
                    text = selectedDateDisplay,
                    color = colors.goldBright,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                EmeraldTextField(
                    value = title,
                    onValueChange = { title = it },
                    placeholder = stringResource(R.string.placeholder_task_title),
                    modifier = Modifier.testTag("dialog_task_title_input")
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.label_task_subject),
                        color = colors.textSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TodoTaskDoc.DEFAULT_CATEGORIES.forEach { cat ->
                            val isSelected = category == cat
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSelected) colors.gold else colors.deepInset)
                                    .border(
                                        1.dp,
                                        if (isSelected) colors.goldBright else colors.insetBorder,
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clickable { category = cat }
                                    .padding(horizontal = 11.dp, vertical = 7.dp)
                                    .testTag("dialog_task_cat_$cat")
                            ) {
                                Text(
                                    text = cat,
                                    color = if (isSelected) colors.textOnGold else colors.textPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.label_task_priority),
                        color = colors.textSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val options = listOf(
                            Triple(TodoTaskDoc.PRIORITY_HIGH, stringResource(R.string.priority_high), colors.danger),
                            Triple(TodoTaskDoc.PRIORITY_MEDIUM, stringResource(R.string.priority_medium), colors.gold),
                            Triple(TodoTaskDoc.PRIORITY_LOW, stringResource(R.string.priority_low), colors.emerald)
                        )
                        options.forEach { (key, label, dotColor) ->
                            val isSelected = priority == key
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSelected) dotColor.copy(alpha = 0.22f) else colors.deepInset)
                                    .border(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) dotColor else colors.insetBorder,
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .clickable { priority = key }
                                    .padding(horizontal = 8.dp, vertical = 8.dp)
                                    .testTag("dialog_task_priority_$key"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(dotColor)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = label,
                                    color = if (isSelected) colors.textPrimary else colors.textSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                // Optional Time Reminder selector
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.deepInset)
                        .border(1.dp, colors.insetBorder, RoundedCornerShape(12.dp))
                        .clickable { showTimePicker = true }
                        .defaultMinSize(minHeight = 46.dp)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .testTag("dialog_task_time_button"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AccessTime,
                        contentDescription = null,
                        tint = colors.gold,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = reminderTime.ifBlank { stringResource(R.string.placeholder_task_reminder) },
                        color = if (reminderTime.isBlank()) colors.textMuted else colors.textPrimary,
                        fontSize = 13.5.sp,
                        modifier = Modifier.weight(1f)
                    )
                    if (reminderTime.isNotBlank()) {
                        IconButton(
                            onClick = { reminderTime = "" },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.cd_clear_reminder),
                                tint = colors.textMuted,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (title.isNotBlank()) {
                        onConfirm(title, category, priority, reminderTime)
                    }
                },
                enabled = title.isNotBlank(),
                modifier = Modifier.testTag("dialog_task_save_button")
            ) {
                Text(
                    text = stringResource(R.string.btn_save),
                    color = if (title.isNotBlank()) colors.gold else colors.textMuted,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.action_cancel),
                    color = colors.textSecondary
                )
            }
        }
    )

    if (showTimePicker) {
        val timePickerState = rememberTimePickerState(
            initialHour = 19,
            initialMinute = 0,
            is24Hour = false
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            containerColor = colors.cardSurface,
            titleContentColor = colors.textPrimary,
            title = {
                Text(
                    text = stringResource(R.string.dialog_pick_time_title),
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    TimePicker(state = timePickerState)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val h24 = timePickerState.hour
                        val m = timePickerState.minute
                        val amPm = if (h24 >= 12) "pm" else "am"
                        val h12 = when {
                            h24 == 0 -> 12
                            h24 > 12 -> h24 - 12
                            else -> h24
                        }
                        reminderTime = String.format(Locale.US, "%d:%02d %s", h12, m, amPm)
                        showTimePicker = false
                    }
                ) {
                    Text(
                        text = stringResource(R.string.action_ok),
                        color = colors.gold,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text(
                        text = stringResource(R.string.action_cancel),
                        color = colors.textSecondary
                    )
                }
            }
        )
    }
}

private val MINI_WEEKDAYS = listOf("S", "M", "T", "W", "T", "F", "S")

@Composable
fun DualCalendarScreen(
    todayDateKey: String,
    hijriDayOffset: Int,
    allTasks: List<TodoTaskDoc>,
    primaryEventName: String,
    primaryEventDateIso: String,
    otherEvents: List<CountdownEventUiItem>,
    onChangeHijriDayOffset: (Int) -> Unit,
    onSaveTask: (
        existingId: String?,
        dateKey: String,
        title: String,
        category: String,
        priority: String,
        reminderTime: String,
        completed: Boolean
    ) -> Unit,
    onToggleTaskCompleted: (TodoTaskDoc) -> Unit,
    onDeleteTask: (String) -> Unit,
    onAddEvent: (name: String, dateIsoLocal: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = NoorStudyThemeTokens.colors
    val todayParts = remember(todayDateKey) {
        HijriCalendar.parseDateKey(todayDateKey) ?: Triple(2026, 12, 15)
    }

    var displayYear by rememberSaveable { mutableIntStateOf(todayParts.first) }
    var displayMonth by rememberSaveable { mutableIntStateOf(todayParts.second) }
    var selectedDateKey by rememberSaveable { mutableStateOf(todayDateKey) }
    var showAddTaskDialog by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<TodoTaskDoc?>(null) }
    var showAddEventDialog by remember { mutableStateOf(false) }

    val tasksByDate = remember(allTasks) { allTasks.groupBy { it.dateKey } }

    val eventsByDate = remember(primaryEventName, primaryEventDateIso, otherEvents) {
        val map = LinkedHashMap<String, MutableList<String>>()
        val primaryDateKey = primaryEventDateIso.take(10)
        if (primaryDateKey.length == 10 && primaryEventName.isNotBlank()) {
            map.getOrPut(primaryDateKey) { mutableListOf() }.add(primaryEventName)
        }
        otherEvents.forEach { ev ->
            val key = ev.targetDateIso.take(10)
            if (key.length == 10 && ev.name.isNotBlank()) {
                map.getOrPut(key) { mutableListOf() }.add(ev.name)
            }
        }
        map
    }

    val daysInMonth = remember(displayYear, displayMonth) {
        HijriCalendar.daysInGregorianMonth(displayYear, displayMonth)
    }
    val startOffset = remember(displayYear, displayMonth) {
        HijriCalendar.firstDayOfWeekOffset(displayYear, displayMonth)
    }
    val cellDates = remember(displayYear, displayMonth, daysInMonth, startOffset, hijriDayOffset) {
        val totalSlots = ((startOffset + daysInMonth + 6) / 7) * 7
        List(totalSlots) { index ->
            val day = index - startOffset + 1
            if (day in 1..daysInMonth) {
                val dateKey = HijriCalendar.formatDateKey(displayYear, displayMonth, day)
                val hijri = HijriCalendar.fromGregorian(displayYear, displayMonth, day, hijriDayOffset)
                DualCalCell(day = day, dateKey = dateKey, hijri = hijri)
            } else {
                null
            }
        }
    }

    val selectedGregorianLabel = remember(selectedDateKey) {
        HijriCalendar.formatGregorianShortDate(selectedDateKey)
    }
    val selectedHijriLabel = remember(selectedDateKey, hijriDayOffset) {
        HijriCalendar.fromDateKey(selectedDateKey, hijriDayOffset)
            ?.let { HijriCalendar.formatHijriFullDate(it) }
            .orEmpty()
    }
    val selectedDayTasks = remember(tasksByDate, selectedDateKey) {
        tasksByDate[selectedDateKey].orEmpty()
    }
    val selectedDayEvents = remember(eventsByDate, selectedDateKey) {
        eventsByDate[selectedDateKey].orEmpty()
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        EmeraldCard(contentPadding = PaddingValues(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        if (displayMonth == 1) {
                            displayMonth = 12
                            displayYear -= 1
                        } else {
                            displayMonth -= 1
                        }
                    },
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("dual_cal_prev_month")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = stringResource(R.string.cd_prev_month),
                        tint = colors.textPrimary
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = HijriCalendar.formatGregorianMonthHeader(displayYear, displayMonth),
                        color = colors.textPrimary,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = HijriCalendar.formatHijriMonthHeader(displayYear, displayMonth, hijriDayOffset),
                        color = colors.emerald,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = {
                        if (displayMonth == 12) {
                            displayMonth = 1
                            displayYear += 1
                        } else {
                            displayMonth += 1
                        }
                    },
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("dual_cal_next_month")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = stringResource(R.string.cd_next_month),
                        tint = colors.textPrimary
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.deepInset)
                        .border(1.dp, colors.insetBorder, RoundedCornerShape(10.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = stringResource(R.string.planner_hijri_adjust),
                        color = colors.textSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    listOf(-1 to "-1d", 0 to "0", 1 to "+1d").forEach { (offset, label) ->
                        val active = hijriDayOffset == offset
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(7.dp))
                                .background(if (active) colors.emerald else Color.Transparent)
                                .clickable { onChangeHijriDayOffset(offset) }
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                                .testTag("dual_cal_hijri_offset_$offset")
                        ) {
                            Text(
                                text = label,
                                color = if (active) colors.textOnGold else colors.textBody,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                if (selectedDateKey != todayDateKey ||
                    displayYear != todayParts.first ||
                    displayMonth != todayParts.second
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.goldBadgeFill)
                            .border(1.dp, colors.goldBadgeBorder, RoundedCornerShape(10.dp))
                            .clickable {
                                displayYear = todayParts.first
                                displayMonth = todayParts.second
                                selectedDateKey = todayDateKey
                            }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                            .testTag("dual_cal_today_button")
                    ) {
                        Text(
                            text = stringResource(R.string.planner_today),
                            color = colors.gold,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SideBySideMonthCard(
                title = stringResource(R.string.dual_cal_hijri_title),
                accentColor = colors.emerald,
                isHijriPrimary = true,
                cells = cellDates,
                todayDateKey = todayDateKey,
                selectedDateKey = selectedDateKey,
                tasksByDate = tasksByDate,
                eventsByDate = eventsByDate,
                onSelectDate = { selectedDateKey = it },
                modifier = Modifier
                    .weight(1f)
                    .testTag("dual_cal_hijri_panel")
            )

            SideBySideMonthCard(
                title = stringResource(R.string.dual_cal_gregorian_title),
                accentColor = colors.gold,
                isHijriPrimary = false,
                cells = cellDates,
                todayDateKey = todayDateKey,
                selectedDateKey = selectedDateKey,
                tasksByDate = tasksByDate,
                eventsByDate = eventsByDate,
                onSelectDate = { selectedDateKey = it },
                modifier = Modifier
                    .weight(1f)
                    .testTag("dual_cal_gregorian_panel")
            )
        }

        EmeraldCard(contentPadding = PaddingValues(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.dual_cal_selected_day_label),
                        color = colors.textMuted,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = selectedGregorianLabel,
                        color = colors.textPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    if (selectedHijriLabel.isNotBlank()) {
                        Text(
                            text = selectedHijriLabel,
                            color = colors.emerald,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.buttonSurface)
                            .border(1.dp, colors.buttonBorder, RoundedCornerShape(10.dp))
                            .clickable { showAddEventDialog = true }
                            .defaultMinSize(minHeight = 36.dp)
                            .padding(horizontal = 10.dp, vertical = 7.dp)
                            .testTag("dual_cal_add_event_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.dual_cal_add_event_cta),
                            color = colors.textPrimary,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    GoldButton(
                        onClick = {
                            editingTask = null
                            showAddTaskDialog = true
                        },
                        cornerRadius = 10.dp,
                        minHeight = 36.dp,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 7.dp),
                        modifier = Modifier.testTag("dual_cal_add_task_button")
                    ) {
                        Text(
                            text = stringResource(R.string.dual_cal_add_task_cta),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (selectedDayEvents.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    selectedDayEvents.forEach { evTitle ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.goldBadgeFill)
                                .border(1.dp, colors.goldBadgeBorder, RoundedCornerShape(8.dp))
                                .padding(horizontal = 9.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "${stringResource(R.string.dual_cal_event_badge)}: $evTitle",
                                color = colors.gold,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }

            if (selectedDayTasks.isEmpty() && selectedDayEvents.isEmpty()) {
                Text(
                    text = stringResource(R.string.dual_cal_no_events_on_day),
                    color = colors.textSecondary,
                    fontSize = 12.5.sp
                )
            } else if (selectedDayTasks.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    selectedDayTasks.forEach { task ->
                        TodoTaskRow(
                            task = task,
                            onToggle = { onToggleTaskCompleted(task) },
                            onEdit = {
                                editingTask = task
                                showAddTaskDialog = true
                            },
                            onDelete = { onDeleteTask(task.id) }
                        )
                    }
                }
            }
        }
    }

    if (showAddTaskDialog) {
        TodoTaskEditorDialog(
            initialTask = editingTask,
            selectedDateDisplay = selectedGregorianLabel,
            onDismiss = {
                showAddTaskDialog = false
                editingTask = null
            },
            onConfirm = { title, category, priority, reminderTime ->
                val target = editingTask
                onSaveTask(
                    target?.id,
                    target?.dateKey ?: selectedDateKey,
                    title,
                    category,
                    priority,
                    reminderTime,
                    target?.completed ?: false
                )
                showAddTaskDialog = false
                editingTask = null
            }
        )
    }

    if (showAddEventDialog) {
        com.example.ui.components.CountdownEventDialog(
            title = stringResource(R.string.dialog_add_event_title),
            initialName = "",
            initialDateIso = "${selectedDateKey}T09:00:00",
            onDismiss = { showAddEventDialog = false },
            onConfirm = { name, iso ->
                onAddEvent(name, iso)
                showAddEventDialog = false
            }
        )
    }
}

private data class DualCalCell(
    val day: Int,
    val dateKey: String,
    val hijri: com.example.util.HijriDate
)

@Composable
private fun SideBySideMonthCard(
    title: String,
    accentColor: Color,
    isHijriPrimary: Boolean,
    cells: List<DualCalCell?>,
    todayDateKey: String,
    selectedDateKey: String,
    tasksByDate: Map<String, List<TodoTaskDoc>>,
    eventsByDate: Map<String, List<String>>,
    onSelectDate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = NoorStudyThemeTokens.colors
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = colors.cardSurface,
        border = BorderStroke(1.dp, colors.cardBorder),
        shadowElevation = 1.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.5.dp)
                    .background(accentColor)
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = title,
                    color = accentColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 2.dp)
                )

                Row(modifier = Modifier.fillMaxWidth()) {
                    MINI_WEEKDAYS.forEach { w ->
                        Text(
                            text = w,
                            color = colors.textMuted,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                cells.chunked(7).forEach { week ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        week.forEach { cell ->
                            if (cell == null) {
                                Spacer(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(36.dp)
                                )
                            } else {
                                val isToday = cell.dateKey == todayDateKey
                                val isSelected = cell.dateKey == selectedDateKey
                                val hasItem = !tasksByDate[cell.dateKey].isNullOrEmpty() ||
                                    !eventsByDate[cell.dateKey].isNullOrEmpty()
                                val primaryNum = if (isHijriPrimary) cell.hijri.day else cell.day
                                val subNum = if (isHijriPrimary) cell.day else cell.hijri.day

                                val bg = when {
                                    isSelected -> accentColor
                                    isToday -> accentColor.copy(alpha = 0.14f)
                                    hasItem -> colors.amberSurface.copy(alpha = 0.7f)
                                    else -> Color.Transparent
                                }
                                val primaryTextColor = when {
                                    isSelected -> colors.textOnGold
                                    isToday -> accentColor
                                    else -> colors.textPrimary
                                }
                                val subTextColor = when {
                                    isSelected -> colors.textOnGold.copy(alpha = 0.85f)
                                    else -> colors.textMuted
                                }

                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(36.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(bg)
                                        .then(
                                            if (isToday && !isSelected) {
                                                Modifier.border(
                                                    1.dp,
                                                    accentColor,
                                                    RoundedCornerShape(8.dp)
                                                )
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .clickable { onSelectDate(cell.dateKey) },
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = primaryNum.toString(),
                                        color = primaryTextColor,
                                        fontSize = 11.5.sp,
                                        fontWeight = if (isToday || isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                        lineHeight = 13.sp
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = subNum.toString(),
                                            color = subTextColor,
                                            fontSize = 8.5.sp,
                                            lineHeight = 10.sp
                                        )
                                        if (hasItem) {
                                            Box(
                                                modifier = Modifier
                                                    .size(3.5.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (isSelected) colors.textOnGold else colors.amber
                                                    )
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

