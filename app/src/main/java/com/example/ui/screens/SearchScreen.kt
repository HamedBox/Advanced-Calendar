package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.calendar.SolarHijriCalendar
import com.example.core.format.PersianFormatter
import com.example.domain.model.TransactionType
import com.example.ui.components.EmptyStateCard
import com.example.ui.viewmodel.HamedNoteUiState

enum class GlobalSearchScope(val labelFa: String) {
    ALL("همه"),
    NOTES("یادداشت‌ها"),
    TASKS("کارها"),
    TRANSACTIONS("تراکنش‌ها"),
    CONTACTS("اشخاص"),
    DEBTS("بدهی‌ها و طلب‌ها")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    state: HamedNoteUiState,
    onBack: () -> Unit,
    onOpenNote: (String) -> Unit
) {
    val prefs = state.prefs
    var query by remember { mutableStateOf("") }
    var scope by remember { mutableStateOf(GlobalSearchScope.ALL) }
    var spaceFilter by remember { mutableStateOf<String?>(null) }

    val matchingNotes = remember(query, scope, state.notes) {
        if (scope != GlobalSearchScope.ALL && scope != GlobalSearchScope.NOTES) emptyList()
        else state.notes.filter {
            !it.isLocked && (query.isBlank() ||
                PersianFormatter.containsNormalized(it.title, query) ||
                PersianFormatter.containsNormalized(it.content, query) ||
                PersianFormatter.containsNormalized(it.tagsCsv, query))
        }
    }

    val matchingTasks = remember(query, scope, state.tasks) {
        if (scope != GlobalSearchScope.ALL && scope != GlobalSearchScope.TASKS) emptyList()
        else state.tasks.filter {
            query.isBlank() ||
                PersianFormatter.containsNormalized(it.title, query) ||
                PersianFormatter.containsNormalized(it.description, query) ||
                PersianFormatter.containsNormalized(it.category, query)
        }
    }

    val accountMap = state.accounts.associateBy { it.id }
    val catMap = state.categories.associateBy { it.id }

    val matchingTx = remember(query, scope, spaceFilter, state.transactions) {
        if (scope != GlobalSearchScope.ALL && scope != GlobalSearchScope.TRANSACTIONS) emptyList()
        else state.transactions.filter { tx ->
            (spaceFilter == null || tx.spaceId == spaceFilter) &&
                (query.isBlank() ||
                    PersianFormatter.containsNormalized(tx.title, query) ||
                    PersianFormatter.containsNormalized(tx.description, query) ||
                    PersianFormatter.containsNormalized(accountMap[tx.accountId]?.name.orEmpty(), query) ||
                    PersianFormatter.containsNormalized(catMap[tx.categoryId]?.name.orEmpty(), query))
        }
    }

    val matchingContacts = remember(query, scope, state.contacts) {
        if (scope != GlobalSearchScope.ALL && scope != GlobalSearchScope.CONTACTS) emptyList()
        else state.contacts.filter {
            query.isBlank() ||
                PersianFormatter.containsNormalized(it.name, query) ||
                PersianFormatter.containsNormalized(it.phone, query)
        }
    }

    val matchingDebts = remember(query, scope, spaceFilter, state.debts) {
        if (scope != GlobalSearchScope.ALL && scope != GlobalSearchScope.DEBTS) emptyList()
        else state.debts.filter {
            (spaceFilter == null || it.spaceId == spaceFilter) &&
                (query.isBlank() ||
                    PersianFormatter.containsNormalized(it.personName, query) ||
                    PersianFormatter.containsNormalized(it.description, query))
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("جستجوی سراسری") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "بازگشت")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("جستجو در تمام بخش‌ها (فارسی، عربی، ارقام)...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("global_search_input")
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                GlobalSearchScope.entries.forEach { s ->
                    FilterChip(selected = scope == s, onClick = { scope = s }, label = { Text(s.labelFa) })
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = spaceFilter == null, onClick = { spaceFilter = null }, label = { Text("همه فضاها") })
                FilterChip(selected = spaceFilter == "space_personal", onClick = { spaceFilter = "space_personal" }, label = { Text("شخصی") })
                FilterChip(selected = spaceFilter == "space_business", onClick = { spaceFilter = "space_business" }, label = { Text("مغازه") })
            }
            Spacer(Modifier.height(8.dp))

            val totalHits = matchingNotes.size + matchingTasks.size + matchingTx.size + matchingContacts.size + matchingDebts.size
            if (totalHits == 0) {
                EmptyStateCard(Icons.Default.SearchOff, "نتیجه‌ای یافت نشد", "عبارت دیگری را امتحان کنید یا فیلترها را تغییر دهید.")
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                    if (matchingNotes.isNotEmpty()) {
                        item { Text("یادداشت‌ها (${matchingNotes.size})", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary) }
                        items(matchingNotes.take(15)) { n ->
                            Card(modifier = Modifier.fillMaxWidth().clickable { onOpenNote(n.id) }) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(n.title.ifBlank { "بدون عنوان" }, style = MaterialTheme.typography.titleSmall)
                                    if (n.content.isNotBlank()) Text(n.content, maxLines = 1, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                    if (matchingTasks.isNotEmpty()) {
                        item { Text("کارها (${matchingTasks.size})", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary) }
                        items(matchingTasks.take(15)) { t ->
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.TaskAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(t.title, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                    if (matchingTx.isNotEmpty()) {
                        item { Text("تراکنش‌ها (${matchingTx.size})", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary) }
                        items(matchingTx.take(20)) { tx ->
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth().padding(12.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(tx.title, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "${TransactionType.valueOf(tx.type).labelFa} • ${SolarHijriCalendar.formatShortDate(tx.occurredAt, prefs.calendarSystem, prefs.usePersianDigits)}",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                    Text(PersianFormatter.formatMoney(tx.amountMinor, tx.currency, prefs.usePersianDigits, prefs.hideFinancialAmounts))
                                }
                            }
                        }
                    }
                    if (matchingContacts.isNotEmpty()) {
                        item { Text("اشخاص (${matchingContacts.size})", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary) }
                        items(matchingContacts.take(15)) { c ->
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Row(modifier = Modifier.padding(12.dp)) {
                                    Text("${c.name} ${if (c.phone.isNotBlank()) "• ${c.phone}" else ""}")
                                }
                            }
                        }
                    }
                    if (matchingDebts.isNotEmpty()) {
                        item { Text("بدهی‌ها و طلب‌ها (${matchingDebts.size})", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary) }
                        items(matchingDebts.take(15)) { d ->
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                                    Text(d.personName)
                                    Text(PersianFormatter.formatMoney(d.originalAmountMinor - d.paidAmountMinor, d.currency, prefs.usePersianDigits, prefs.hideFinancialAmounts))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
