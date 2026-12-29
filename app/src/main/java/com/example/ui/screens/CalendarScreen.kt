package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.core.calendar.CalendarSystem
import com.example.core.calendar.SimpleDate
import com.example.core.calendar.SolarHijriCalendar
import com.example.core.format.PersianFormatter
import com.example.domain.model.DebtStatus
import com.example.domain.model.TaskStatus
import com.example.domain.model.TransactionType
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.viewmodel.HamedNoteUiState

enum class CalendarViewMode(val labelFa: String) {
    MONTHLY("ماهانه"),
    WEEKLY("هفتگی"),
    DAILY("روزانه"),
    AGENDA("رویدادهای پیش‌رو")
}

@Composable
fun CalendarScreen(
    state: HamedNoteUiState,
    onChangeCalendarSystem: (CalendarSystem) -> Unit,
    onQuickAddTask: (Long) -> Unit,
    onQuickAddTx: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val prefs = state.prefs
    val semantic = LocalSemanticColors.current
    var viewMode by remember { mutableStateOf(CalendarViewMode.MONTHLY) }
    var selectedMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val selectedDate = remember(selectedMillis, prefs.calendarSystem) {
        SolarHijriCalendar.epochMillisToDate(selectedMillis, prefs.calendarSystem)
    }

    val dayStart = SolarHijriCalendar.startOfDayMillis(selectedMillis)
    val dayEnd = SolarHijriCalendar.endOfDayMillis(selectedMillis)
    val selectedEpochDay = SolarHijriCalendar.epochDay(selectedMillis)

    // Records on selected day
    val dayNotes = state.notes.filter {
        (it.scheduledDate != null && it.scheduledDate in dayStart..dayEnd) ||
            (it.reminderAt != null && it.reminderAt in dayStart..dayEnd)
    }
    val dayTasks = state.tasks.filter {
        it.dueAt != null && it.dueAt in dayStart..dayEnd
    }
    val dayTx = state.transactions.filter {
        !it.isDraft && !it.isReversed && it.occurredAt in dayStart..dayEnd
    }
    val dayDebts = state.debts.filter {
        it.status != DebtStatus.SETTLED.name && it.dueAt != null && it.dueAt in dayStart..dayEnd
    }
    val dayClosings = state.dailyClosings.filter { it.closingDateEpochDay == selectedEpochDay }

    Column(modifier = modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(10.dp))

        // Calendar system switcher
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            CalendarSystem.entries.forEach { sys ->
                FilterChip(
                    selected = prefs.calendarSystem == sys,
                    onClick = { onChangeCalendarSystem(sys) },
                    label = {
                        Text(
                            when (sys) {
                                CalendarSystem.AFGHAN_SOLAR_HIJRI -> "شمسی افغانی"
                                CalendarSystem.IRANIAN_SOLAR_HIJRI -> "شمسی ایرانی"
                                CalendarSystem.GREGORIAN -> "میلادی"
                            }
                        )
                    }
                )
            }
        }

        // View mode switcher
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            CalendarViewMode.entries.forEach { mode ->
                FilterChip(
                    selected = viewMode == mode,
                    onClick = { viewMode = mode },
                    label = { Text(mode.labelFa) }
                )
            }
        }

        // Month Header
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    IconButton(onClick = {
                        selectedMillis = SolarHijriCalendar.addMonths(selectedMillis, -1, prefs.calendarSystem)
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "ماه قبل")
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        val monthName = SolarHijriCalendar.getMonthName(selectedDate.month, prefs.calendarSystem)
                        val yearStr = if (prefs.usePersianDigits) PersianFormatter.toPersianDigits(selectedDate.year.toString()) else selectedDate.year.toString()
                        Text("$monthName $yearStr", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            SolarHijriCalendar.formatFullDate(selectedMillis, prefs.calendarSystem, prefs.usePersianDigits),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = {
                        selectedMillis = SolarHijriCalendar.addMonths(selectedMillis, 1, prefs.calendarSystem)
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "ماه بعد")
                    }
                }

                if (viewMode == CalendarViewMode.MONTHLY) {
                    Spacer(Modifier.height(6.dp))
                    // Weekday headers
                    Row(modifier = Modifier.fillMaxWidth()) {
                        listOf("ش", "ی", "د", "س", "چ", "پ", "ج").forEach { w ->
                            Text(
                                w,
                                style = MaterialTheme.typography.labelSmall,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    val firstDayMillis = SolarHijriCalendar.dateToEpochMillis(
                        SimpleDate(selectedDate.year, selectedDate.month, 1),
                        prefs.calendarSystem
                    )
                    val startOffset = SolarHijriCalendar.getWeekDayIndexSaturdayFirst(firstDayMillis)
                    val monthLen = SolarHijriCalendar.getMonthLength(selectedDate.year, selectedDate.month, prefs.calendarSystem)
                    val cells = List(startOffset) { null } + (1..monthLen).toList()

                    cells.chunked(7).forEach { week ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
                        ) {
                            week.forEach { day ->
                                if (day == null) {
                                    Spacer(Modifier.weight(1f))
                                } else {
                                    val cellMillis = SolarHijriCalendar.dateToEpochMillis(
                                        SimpleDate(selectedDate.year, selectedDate.month, day),
                                        prefs.calendarSystem
                                    )
                                    val cStart = SolarHijriCalendar.startOfDayMillis(cellMillis)
                                    val cEnd = SolarHijriCalendar.endOfDayMillis(cellMillis)
                                    val hasEvents = state.tasks.any { it.dueAt in cStart..cEnd } ||
                                        state.transactions.any { !it.isDraft && !it.isReversed && it.occurredAt in cStart..cEnd } ||
                                        state.debts.any { it.dueAt in cStart..cEnd }
                                    val isSel = day == selectedDate.day

                                    Surface(
                                        color = if (isSel) MaterialTheme.colorScheme.primary
                                        else if (hasEvents) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(36.dp)
                                            .clickable { selectedMillis = cellMillis }
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                if (prefs.usePersianDigits) PersianFormatter.toPersianDigits(day.toString()) else day.toString(),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (isSel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }
                            repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                } else if (viewMode == CalendarViewMode.WEEKLY) {
                    Spacer(Modifier.height(8.dp))
                    val offset = SolarHijriCalendar.getWeekDayIndexSaturdayFirst(selectedMillis)
                    val weekStart = SolarHijriCalendar.addDays(SolarHijriCalendar.startOfDayMillis(selectedMillis), -offset)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                        (0..6).forEach { i ->
                            val dMillis = SolarHijriCalendar.addDays(weekStart, i)
                            val d = SolarHijriCalendar.epochMillisToDate(dMillis, prefs.calendarSystem)
                            val isSel = SolarHijriCalendar.epochDay(dMillis) == selectedEpochDay
                            Surface(
                                color = if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f).clickable { selectedMillis = dMillis }
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                ) {
                                    Text(
                                        SolarHijriCalendar.weekDaysFa[i].take(1),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isSel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        if (prefs.usePersianDigits) PersianFormatter.toPersianDigits(d.day.toString()) else d.day.toString(),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (isSel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            FilledTonalButton(onClick = { onQuickAddTask(selectedMillis) }, modifier = Modifier.weight(1f)) {
                Icon(Icons.Default.AddTask, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("کار در این تاریخ")
            }
            FilledTonalButton(onClick = { onQuickAddTx(selectedMillis) }, modifier = Modifier.weight(1f)) {
                Icon(Icons.Default.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("تراکنش در این تاریخ")
            }
        }

        Spacer(Modifier.height(10.dp))

        if (viewMode == CalendarViewMode.AGENDA) {
            val upcomingTasks = state.tasks.filter { it.dueAt != null && it.status != TaskStatus.COMPLETED.name }.sortedBy { it.dueAt }
            val upcomingDebts = state.debts.filter { it.dueAt != null && it.status != DebtStatus.SETTLED.name }.sortedBy { it.dueAt }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 90.dp)) {
                if (upcomingTasks.isEmpty() && upcomingDebts.isEmpty()) {
                    item {
                        EmptyStateCard(Icons.Default.Event, "رویداد پیش‌رویی ثبت نشده است", "کارها و سررسید بدهی‌ها در اینجا نمایش داده می‌شوند.")
                    }
                }
                items(upcomingTasks) { t ->
                    Card {
                        Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("کار: ${t.title}", modifier = Modifier.weight(1f))
                            Text(SolarHijriCalendar.formatShortDate(t.dueAt!!, prefs.calendarSystem, prefs.usePersianDigits))
                        }
                    }
                }
                items(upcomingDebts) { d ->
                    Card {
                        Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("سررسید: ${d.personName}", color = semantic.expense, modifier = Modifier.weight(1f))
                            Text(SolarHijriCalendar.formatShortDate(d.dueAt!!, prefs.calendarSystem, prefs.usePersianDigits))
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 90.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                if (dayTasks.isEmpty() && dayTx.isEmpty() && dayNotes.isEmpty() && dayDebts.isEmpty() && dayClosings.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Default.EventAvailable,
                            title = "رویدادی در این روز ثبت نشده",
                            subtitle = "می‌توانید از دکمه‌های بالا کار یا تراکنش جدید در این تاریخ ثبت کنید."
                        )
                    }
                }
                items(dayTasks) { t ->
                    Card(border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))) {
                        Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.TaskAlt, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("${t.title} (${TaskStatus.valueOf(t.status).labelFa})")
                        }
                    }
                }
                items(dayTx) { tx ->
                    val typeEnum = TransactionType.valueOf(tx.type)
                    Card(border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().padding(12.dp)
                        ) {
                            Text("${tx.title} • ${typeEnum.labelFa}", modifier = Modifier.weight(1f))
                            Text(
                                PersianFormatter.formatMoney(tx.amountMinor, tx.currency, prefs.usePersianDigits, prefs.hideFinancialAmounts),
                                color = if (typeEnum.isOperatingIncome) semantic.income else if (typeEnum.isOperatingExpense) semantic.expense else semantic.transfer,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                items(dayNotes) { n ->
                    Card {
                        Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Description, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("یادداشت: ${n.title.ifBlank { "بدون عنوان" }}")
                        }
                    }
                }
                items(dayDebts) { d ->
                    Card {
                        Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.AccountBalance, contentDescription = null, tint = semantic.expense)
                            Spacer(Modifier.width(8.dp))
                            Text("سررسید ${d.personName}: ${PersianFormatter.formatMoney(d.originalAmountMinor - d.paidAmountMinor, d.currency, prefs.usePersianDigits, prefs.hideFinancialAmounts)}")
                        }
                    }
                }
                items(dayClosings) { c ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                        Text(
                            "بستن حساب روزانه ثبت شده • نتیجه عملیات: ${PersianFormatter.formatMoney(c.operatingResultMinor, prefs.defaultCurrency, prefs.usePersianDigits, prefs.hideFinancialAmounts)}",
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
        }
    }
}
