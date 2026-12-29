package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.calendar.SolarHijriCalendar
import com.example.core.format.PersianFormatter
import com.example.data.local.entity.TaskEntity
import com.example.data.repository.ProductivityRepository
import com.example.data.repository.SubtaskItem
import com.example.domain.model.PriorityLevel
import com.example.domain.model.RecurrenceFrequency
import com.example.domain.model.SpaceType
import com.example.domain.model.TaskStatus
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SemanticStatusChip
import com.example.ui.components.SolarHijriDatePickerDialog
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.viewmodel.HamedNoteUiState
import com.example.ui.viewmodel.MainViewModel
import java.util.UUID

enum class TaskFilterView(val labelFa: String) {
    ALL("همه"),
    TODAY("امروز"),
    TOMORROW("فردا"),
    UPCOMING("پیش‌رو"),
    OVERDUE("عقب‌افتاده"),
    COMPLETED("انجام‌شده"),
    IMPORTANT("مهم"),
    NO_DATE("بدون سررسید"),
    PERSONAL("شخصی"),
    BUSINESS("مغازه"),
    TRASH("سطل زباله")
}

@Composable
fun TasksScreen(
    state: HamedNoteUiState,
    viewModel: MainViewModel,
    showNewTaskDialogExternal: Boolean,
    onDismissExternalDialog: () -> Unit,
    modifier: Modifier = Modifier
) {
    var activeFilter by remember { mutableStateOf(TaskFilterView.ALL) }
    var searchQuery by remember { mutableStateOf("") }
    var editingTask by remember { mutableStateOf<TaskEntity?>(null) }
    var showTaskDialog by remember { mutableStateOf(false) }

    LaunchedEffect(showNewTaskDialogExternal) {
        if (showNewTaskDialogExternal) {
            editingTask = null
            showTaskDialog = true
            onDismissExternalDialog()
        }
    }

    val now = System.currentTimeMillis()
    val startToday = SolarHijriCalendar.startOfDayMillis(now)
    val endToday = SolarHijriCalendar.endOfDayMillis(now)
    val startTomorrow = SolarHijriCalendar.addDays(startToday, 1)
    val endTomorrow = SolarHijriCalendar.addDays(endToday, 1)
    val weekAgo = SolarHijriCalendar.addDays(startToday, -7)

    // Productivity statistics
    val completedTodayCount = state.completionHistory.count { it.completedAt in startToday..endToday }
    val completedWeekCount = state.completionHistory.count { it.completedAt >= weekAgo }

    val filteredTasks = remember(state.tasks, state.trashedTasks, activeFilter, searchQuery, startToday, endToday) {
        val base = if (activeFilter == TaskFilterView.TRASH) {
            state.trashedTasks
        } else {
            state.tasks.filter { task ->
                when (activeFilter) {
                    TaskFilterView.ALL -> task.status != TaskStatus.COMPLETED.name
                    TaskFilterView.TODAY -> task.dueAt != null && task.dueAt in startToday..endToday
                    TaskFilterView.TOMORROW -> task.dueAt != null && task.dueAt in startTomorrow..endTomorrow
                    TaskFilterView.UPCOMING -> task.dueAt != null && task.dueAt > endToday && task.status != TaskStatus.COMPLETED.name
                    TaskFilterView.OVERDUE -> task.dueAt != null && task.dueAt < startToday && task.status != TaskStatus.COMPLETED.name && task.status != TaskStatus.CANCELLED.name
                    TaskFilterView.COMPLETED -> task.status == TaskStatus.COMPLETED.name
                    TaskFilterView.IMPORTANT -> task.priority == PriorityLevel.HIGH.name || task.priority == PriorityLevel.URGENT.name
                    TaskFilterView.NO_DATE -> task.dueAt == null && task.status != TaskStatus.COMPLETED.name
                    TaskFilterView.PERSONAL -> task.spaceType == SpaceType.PERSONAL.name
                    TaskFilterView.BUSINESS -> task.spaceType == SpaceType.BUSINESS.name
                    TaskFilterView.TRASH -> true
                }
            }
        }
        base.filter {
            searchQuery.isBlank() ||
                PersianFormatter.containsNormalized(it.title, searchQuery) ||
                PersianFormatter.containsNormalized(it.description, searchQuery) ||
                PersianFormatter.containsNormalized(it.category, searchQuery)
        }
    }

    Column(modifier = modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(10.dp))

        // Daily & Weekly Stats banner
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Text(
                    "تکمیل امروز: ${formatTaskNum(completedTodayCount, state.prefs.usePersianDigits)}",
                    style = MaterialTheme.typography.labelLarge
                )
                Text(
                    "هفته اخیر: ${formatTaskNum(completedWeekCount, state.prefs.usePersianDigits)}",
                    style = MaterialTheme.typography.labelLarge
                )
                FilledTonalButton(
                    onClick = { editingTask = null; showTaskDialog = true },
                    modifier = Modifier.testTag("add_task_inline_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("کار جدید")
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("جستجو در کارها...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(8.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState())
        ) {
            TaskFilterView.entries.forEach { view ->
                FilterChip(
                    selected = activeFilter == view,
                    onClick = { activeFilter = view },
                    label = { Text(view.labelFa) }
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        if (filteredTasks.isEmpty()) {
            EmptyStateCard(
                icon = Icons.Default.CheckCircleOutline,
                title = "کاری در این نما وجود ندارد",
                subtitle = "کارهای شخصی و مغازه، زیرکارها و یادآورهای تکرارشونده خود را اینجا مدیریت کنید.",
                actionLabel = "افزودن کار جدید",
                onAction = { editingTask = null; showTaskDialog = true }
            )
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 90.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filteredTasks, key = { it.id }) { task ->
                    TaskCardItem(
                        task = task,
                        state = state,
                        isTrash = activeFilter == TaskFilterView.TRASH,
                        onToggleComplete = { done -> viewModel.toggleTaskCompleted(task.id, done) },
                        onEdit = { editingTask = task; showTaskDialog = true },
                        onPostponeTomorrow = { viewModel.postponeTaskDays(task.id, 1) },
                        onDuplicate = { viewModel.duplicateTask(task.id) },
                        onMoveUp = {
                            val idx = filteredTasks.indexOf(task)
                            if (idx > 0) {
                                val prev = filteredTasks[idx - 1]
                                viewModel.saveTask(task.copy(sortOrder = prev.sortOrder - 1))
                            }
                        },
                        onRestore = { viewModel.restoreTask(task.id) },
                        onDelete = {
                            if (activeFilter == TaskFilterView.TRASH) viewModel.permanentlyDeleteTask(task.id)
                            else viewModel.trashTask(task.id)
                        }
                    )
                }
            }
        }
    }

    if (showTaskDialog) {
        TaskEditorDialog(
            existing = editingTask,
            state = state,
            onSave = { task ->
                viewModel.saveTask(task)
                showTaskDialog = false
            },
            onDismiss = { showTaskDialog = false }
        )
    }
}

@Composable
private fun TaskCardItem(
    task: TaskEntity,
    state: HamedNoteUiState,
    isTrash: Boolean,
    onToggleComplete: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onPostponeTomorrow: () -> Unit,
    onDuplicate: () -> Unit,
    onMoveUp: () -> Unit,
    onRestore: () -> Unit,
    onDelete: () -> Unit
) {
    val semantic = LocalSemanticColors.current
    val isDone = task.status == TaskStatus.COMPLETED.name
    val isOverdue = task.dueAt != null &&
        task.dueAt < SolarHijriCalendar.startOfDayMillis(System.currentTimeMillis()) &&
        !isDone && task.status != TaskStatus.CANCELLED.name
    val subtasks = remember(task.subtasksJson) { ProductivityRepository.parseSubtasks(task.subtasksJson) }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, if (isOverdue) semantic.expense.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth().clickable(enabled = !isTrash, onClick = onEdit)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!isTrash) {
                    Checkbox(
                        checked = isDone,
                        onCheckedChange = onToggleComplete,
                        modifier = Modifier.testTag("task_checkbox_${task.id}")
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        task.title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None
                        ),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (task.description.isNotBlank()) {
                        Text(
                            task.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2
                        )
                    }
                }
                val spaceLabel = if (task.spaceType == SpaceType.BUSINESS.name) "مغازه" else "شخصی"
                AssistChip(onClick = {}, label = { Text(spaceLabel, style = MaterialTheme.typography.labelSmall) })
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 6.dp)
            ) {
                val statusEnum = runCatching { TaskStatus.valueOf(task.status) }.getOrDefault(TaskStatus.NOT_STARTED)
                SemanticStatusChip(
                    label = if (isOverdue) "عقب‌افتاده" else statusEnum.labelFa,
                    icon = if (isDone) Icons.Default.CheckCircle else Icons.Default.Schedule,
                    color = when {
                        isDone -> semantic.income
                        isOverdue -> semantic.expense
                        else -> semantic.warning
                    },
                    backgroundColor = when {
                        isDone -> semantic.incomeBg
                        isOverdue -> semantic.expenseBg
                        else -> semantic.warningBg
                    }
                )
                task.dueAt?.let { due ->
                    Text(
                        SolarHijriCalendar.formatShortDate(due, state.prefs.calendarSystem, state.prefs.usePersianDigits),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isOverdue) semantic.expense else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (task.recurrenceRule != RecurrenceFrequency.NONE.name) {
                    Icon(Icons.Default.Repeat, contentDescription = "تکرارشونده", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                }
            }

            if (subtasks.isNotEmpty()) {
                val doneSub = subtasks.count { it.done }
                Text(
                    "زیرکارها: ${formatTaskNum(doneSub, state.prefs.usePersianDigits)} از ${formatTaskNum(subtasks.size, state.prefs.usePersianDigits)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            Row(
                horizontalArrangement = Arrangement.End,
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
            ) {
                if (isTrash) {
                    TextButton(onClick = onRestore) { Text("بازیابی") }
                    TextButton(onClick = onDelete) { Text("حذف دائم", color = semantic.expense) }
                } else {
                    TextButton(onClick = onPostponeTomorrow) { Text("به تعویق فردا") }
                    IconButton(onClick = onMoveUp, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Default.ArrowUpward, contentDescription = "بالا", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onDuplicate, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Default.ContentCopy, contentDescription = "کاپی", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = "حذف", modifier = Modifier.size(18.dp), tint = semantic.expense)
                    }
                }
            }
        }
    }
}

@Composable
fun TaskEditorDialog(
    existing: TaskEntity?,
    state: HamedNoteUiState,
    onSave: (TaskEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var description by remember { mutableStateOf(existing?.description ?: "") }
    var category by remember { mutableStateOf(existing?.category ?: "عمومی") }
    var spaceType by remember { mutableStateOf(runCatching { SpaceType.valueOf(existing?.spaceType ?: "PERSONAL") }.getOrDefault(SpaceType.PERSONAL)) }
    var priority by remember { mutableStateOf(runCatching { PriorityLevel.valueOf(existing?.priority ?: "MEDIUM") }.getOrDefault(PriorityLevel.MEDIUM)) }
    var status by remember { mutableStateOf(runCatching { TaskStatus.valueOf(existing?.status ?: "NOT_STARTED") }.getOrDefault(TaskStatus.NOT_STARTED)) }
    var recurrence by remember { mutableStateOf(runCatching { RecurrenceFrequency.valueOf(existing?.recurrenceRule ?: "NONE") }.getOrDefault(RecurrenceFrequency.NONE)) }
    var dueAt by remember { mutableStateOf(existing?.dueAt ?: System.currentTimeMillis()) }
    var hasDueDate by remember { mutableStateOf(existing == null || existing.dueAt != null) }
    var dueTimeText by remember { mutableStateOf(existing?.dueTimeText ?: "") }
    var setReminder by remember { mutableStateOf(existing?.reminderAt != null) }
    var subtasks by remember { mutableStateOf(ProductivityRepository.parseSubtasks(existing?.subtasksJson ?: "[]")) }
    var newSubtaskTitle by remember { mutableStateOf("") }
    var showDatePicker by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "کار جدید" else "ویرایش کار") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; errorMsg = null },
                    label = { Text("عنوان کار") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("task_title_input")
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("توضیحات") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = spaceType == SpaceType.PERSONAL,
                        onClick = { spaceType = SpaceType.PERSONAL },
                        label = { Text("شخصی") }
                    )
                    FilterChip(
                        selected = spaceType == SpaceType.BUSINESS,
                        onClick = { spaceType = SpaceType.BUSINESS },
                        label = { Text("مغازه") }
                    )
                }

                Text("وضعیت:", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    TaskStatus.entries.forEach { st ->
                        FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st.labelFa) })
                    }
                }

                Text("اولویت:", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    PriorityLevel.entries.forEach { p ->
                        FilterChip(selected = priority == p, onClick = { priority = p }, label = { Text(p.labelFa) })
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = hasDueDate, onCheckedChange = { hasDueDate = it })
                    Text("دارای تاریخ سررسید")
                }
                if (hasDueDate) {
                    OutlinedButton(onClick = { showDatePicker = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(SolarHijriCalendar.formatFullDate(dueAt ?: System.currentTimeMillis(), state.prefs.calendarSystem, state.prefs.usePersianDigits))
                    }
                    OutlinedTextField(
                        value = dueTimeText,
                        onValueChange = { dueTimeText = it },
                        label = { Text("ساعت (مثلاً ۱۶:۰۰)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = setReminder, onCheckedChange = { setReminder = it })
                        Text("ارسال یادآور آفلاین در سررسید")
                    }
                }

                Text("تکرار:", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf(RecurrenceFrequency.NONE, RecurrenceFrequency.DAILY, RecurrenceFrequency.WEEKLY, RecurrenceFrequency.MONTHLY, RecurrenceFrequency.YEARLY).forEach { r ->
                        FilterChip(selected = recurrence == r, onClick = { recurrence = r }, label = { Text(r.labelFa) })
                    }
                }

                Text("زیرکارها:", style = MaterialTheme.typography.labelMedium)
                subtasks.forEachIndexed { idx, sub ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = sub.done, onCheckedChange = { c ->
                            subtasks = subtasks.toMutableList().also { it[idx] = sub.copy(done = c) }
                        })
                        Text(sub.title, modifier = Modifier.weight(1f))
                        IconButton(onClick = { subtasks = subtasks.toMutableList().also { it.removeAt(idx) } }) {
                            Icon(Icons.Default.Close, contentDescription = "حذف زیرکار", modifier = Modifier.size(16.dp))
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = newSubtaskTitle,
                        onValueChange = { newSubtaskTitle = it },
                        placeholder = { Text("زیرکار جدید...") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = {
                        if (newSubtaskTitle.isNotBlank()) {
                            subtasks = subtasks + SubtaskItem(title = newSubtaskTitle.trim())
                            newSubtaskTitle = ""
                        }
                    }) { Text("افزودن") }
                }

                errorMsg?.let { Text(it, color = LocalSemanticColors.current.expense) }
            }
        },
        confirmButton = {
            Button(onClick = {
                if (title.isBlank()) {
                    errorMsg = "لطفاً عنوان کار را بنویسید"
                    return@Button
                }
                val finalDue = if (hasDueDate) dueAt else null
                val reminder = if (setReminder && finalDue != null) finalDue else null
                val now = System.currentTimeMillis()
                onSave(
                    TaskEntity(
                        id = existing?.id ?: UUID.randomUUID().toString(),
                        title = title.trim(),
                        description = description.trim(),
                        category = category,
                        spaceType = spaceType.name,
                        dueAt = finalDue,
                        dueTimeText = dueTimeText.trim(),
                        priority = priority.name,
                        status = status.name,
                        completedAt = if (status == TaskStatus.COMPLETED) (existing?.completedAt ?: now) else null,
                        reminderAt = reminder,
                        recurrenceRule = recurrence.name,
                        sortOrder = existing?.sortOrder ?: 0,
                        subtasksJson = ProductivityRepository.serializeSubtasks(subtasks),
                        createdAt = existing?.createdAt ?: now,
                        updatedAt = now
                    )
                )
            }, modifier = Modifier.testTag("save_task_button")) { Text("ذخیره") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("انصراف") }
        }
    )

    if (showDatePicker) {
        SolarHijriDatePickerDialog(
            initialMillis = dueAt ?: System.currentTimeMillis(),
            calendarSystem = state.prefs.calendarSystem,
            usePersianDigits = state.prefs.usePersianDigits,
            onDateSelected = { dueAt = it; showDatePicker = false },
            onDismiss = { showDatePicker = false }
        )
    }
}

private fun formatTaskNum(n: Int, persian: Boolean): String =
    if (persian) PersianFormatter.toPersianDigits(n.toString()) else n.toString()
