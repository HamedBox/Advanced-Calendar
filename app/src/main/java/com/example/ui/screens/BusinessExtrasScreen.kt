package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.calendar.SolarHijriCalendar
import com.example.core.format.PersianFormatter
import com.example.data.local.entity.BusinessAssetEntity
import com.example.data.local.entity.InventoryItemEntity
import com.example.data.local.entity.InvoiceEntity
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MoneyText
import com.example.ui.components.SemanticStatusChip
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.viewmodel.HamedNoteUiState
import com.example.ui.viewmodel.MainViewModel
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BusinessExtrasScreen(
    state: HamedNoteUiState,
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val prefs = state.prefs
    val semantic = LocalSemanticColors.current
    var tabIndex by remember { mutableIntStateOf(0) }
    var showAddDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("ماژول‌های پیشرفته مغازه") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "بازگشت")
                    }
                },
                actions = {
                    IconButton(onClick = { showAddDialog = true }) {
                        Icon(Icons.Default.Add, contentDescription = "افزودن")
                    }
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp)) {
            TabRow(selectedTabIndex = tabIndex) {
                Tab(selected = tabIndex == 0, onClick = { tabIndex = 0 }, text = { Text("موجودی کالا") })
                Tab(selected = tabIndex == 1, onClick = { tabIndex = 1 }, text = { Text("دارایی‌های مغازه") })
                Tab(selected = tabIndex == 2, onClick = { tabIndex = 2 }, text = { Text("فاکتورها") })
            }
            Spacer(Modifier.height(10.dp))

            when (tabIndex) {
                0 -> {
                    val totalValuation = state.inventoryItems.sumOf { it.purchaseCostMinor * it.quantity }
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        item {
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                                    Text("ارزش کل موجودی انبار:", style = MaterialTheme.typography.titleSmall)
                                    MoneyText(totalValuation, prefs.defaultCurrency, prefs)
                                }
                            }
                        }
                        if (state.inventoryItems.isEmpty()) {
                            item {
                                EmptyStateCard(Icons.Default.Inventory2, "کالایی ثبت نشده", "کاغذ، تونر، لوازم عکاسی یا اجناس فروشگاهی خود را ثبت کنید.")
                            }
                        }
                        items(state.inventoryItems, key = { it.id }) { item ->
                            val lowStock = item.quantity <= item.lowStockThreshold
                            Card(border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))) {
                                Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                        Text(item.name, style = MaterialTheme.typography.titleMedium)
                                        if (lowStock) {
                                            SemanticStatusChip("کمبود موجودی", Icons.Default.WarningAmber, semantic.warning, semantic.warningBg)
                                        }
                                    }
                                    Text("تعداد: ${PersianFormatter.toPersianDigits(item.quantity.toString())} ${item.unitName} | خرید: ${PersianFormatter.formatMoney(item.purchaseCostMinor, prefs.defaultCurrency, prefs.usePersianDigits)}")
                                    Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                                        TextButton(onClick = { viewModel.saveInventoryItem(item.copy(quantity = item.quantity + 1)) }) { Text("+۱ ورودی") }
                                        TextButton(onClick = { if (item.quantity > 0) viewModel.saveInventoryItem(item.copy(quantity = item.quantity - 1)) }) { Text("-۱ مصرف/فروش") }
                                    }
                                }
                            }
                        }
                    }
                }
                1 -> {
                    if (state.businessAssets.isEmpty()) {
                        EmptyStateCard(Icons.Default.Computer, "دارایی ثابتی ثبت نشده", "کمپیوتر، پرینتر، کمره و تجهیزات مغازه را مدیریت کنید.")
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(state.businessAssets, key = { it.id }) { asset ->
                                Card(border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))) {
                                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                                        Text("${asset.name} (${asset.category})", style = MaterialTheme.typography.titleMedium)
                                        Text("قیمت خرید: ${PersianFormatter.formatMoney(asset.purchasePriceMinor, prefs.defaultCurrency, prefs.usePersianDigits)}")
                                        Text("ارزش تخمینی فعلی: ${PersianFormatter.formatMoney(asset.estimatedValueMinor, prefs.defaultCurrency, prefs.usePersianDigits)}")
                                    }
                                }
                            }
                        }
                    }
                }
                else -> {
                    if (state.invoices.isEmpty()) {
                        EmptyStateCard(Icons.Default.Receipt, "فاکتوری ثبت نشده", "فاکتورهای مشتریان را با شماره و وضعیت پرداخت ثبت کنید.")
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(state.invoices, key = { it.id }) { inv ->
                                Card(border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))) {
                                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                                        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                            Text("فاکتور #${inv.invoiceNumber} — ${inv.customerName}", style = MaterialTheme.typography.titleSmall)
                                            MoneyText(inv.totalMinor, prefs.defaultCurrency, prefs)
                                        }
                                        Text("تاریخ: ${SolarHijriCalendar.formatShortDate(inv.issuedAt, prefs.calendarSystem, prefs.usePersianDigits)} • وضعیت: ${inv.status}")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        when (tabIndex) {
            0 -> {
                var name by remember { mutableStateOf("") }
                var qty by remember { mutableStateOf("10") }
                var cost by remember { mutableStateOf("") }
                var sale by remember { mutableStateOf("") }
                AlertDialog(
                    onDismissRequest = { showAddDialog = false },
                    title = { Text("کالای جدید") },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("نام کالا") })
                            OutlinedTextField(value = qty, onValueChange = { qty = it }, label = { Text("تعداد موجودی") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                            OutlinedTextField(value = cost, onValueChange = { cost = it }, label = { Text("قیمت خرید واحد") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                            OutlinedTextField(value = sale, onValueChange = { sale = it }, label = { Text("قیمت فروش واحد") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                        }
                    },
                    confirmButton = {
                        Button(onClick = {
                            val c = PersianFormatter.parseAmountToMinor(cost) ?: 0L
                            val s = PersianFormatter.parseAmountToMinor(sale) ?: c
                            val q = qty.toIntOrNull() ?: 0
                            if (name.isNotBlank()) {
                                viewModel.saveInventoryItem(InventoryItemEntity(UUID.randomUUID().toString(), "space_business", name.trim(), quantity = q, purchaseCostMinor = c, salePriceMinor = s))
                                showAddDialog = false
                            }
                        }) { Text("ذخیره") }
                    },
                    dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("لغو") } }
                )
            }
            1 -> {
                var name by remember { mutableStateOf("") }
                var cat by remember { mutableStateOf("تجهیزات") }
                var price by remember { mutableStateOf("") }
                AlertDialog(
                    onDismissRequest = { showAddDialog = false },
                    title = { Text("ثبت دارایی مغازه") },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("نام وسیله (مثلاً پرینتر)") })
                            OutlinedTextField(value = cat, onValueChange = { cat = it }, label = { Text("دسته‌بندی") })
                            OutlinedTextField(value = price, onValueChange = { price = it }, label = { Text("قیمت خرید") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                        }
                    },
                    confirmButton = {
                        Button(onClick = {
                            val p = PersianFormatter.parseAmountToMinor(price) ?: 0L
                            if (name.isNotBlank()) {
                                viewModel.saveBusinessAsset(BusinessAssetEntity(UUID.randomUUID().toString(), "space_business", name.trim(), cat, p, p, System.currentTimeMillis()))
                                showAddDialog = false
                            }
                        }) { Text("ذخیره") }
                    },
                    dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("لغو") } }
                )
            }
            else -> {
                var customer by remember { mutableStateOf("") }
                var itemDesc by remember { mutableStateOf("") }
                var totalText by remember { mutableStateOf("") }
                AlertDialog(
                    onDismissRequest = { showAddDialog = false },
                    title = { Text("صدور فاکتور جدید") },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = customer, onValueChange = { customer = it }, label = { Text("نام مشتری") })
                            OutlinedTextField(value = itemDesc, onValueChange = { itemDesc = it }, label = { Text("شرح کالا / خدمات") })
                            OutlinedTextField(value = totalText, onValueChange = { totalText = it }, label = { Text("جمع کل") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                        }
                    },
                    confirmButton = {
                        Button(onClick = {
                            val tot = PersianFormatter.parseAmountToMinor(totalText) ?: 0L
                            if (customer.isNotBlank() && tot > 0L) {
                                viewModel.saveInvoice(
                                    InvoiceEntity(
                                        id = UUID.randomUUID().toString(),
                                        spaceId = "space_business",
                                        invoiceNumber = (1000 + state.invoices.size + 1).toString(),
                                        customerName = customer.trim(),
                                        itemsJson = itemDesc,
                                        subtotalMinor = tot,
                                        totalMinor = tot,
                                        issuedAt = System.currentTimeMillis()
                                    )
                                )
                                showAddDialog = false
                            }
                        }) { Text("صدور فاکتور") }
                    },
                    dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("لغو") } }
                )
            }
        }
    }
}
