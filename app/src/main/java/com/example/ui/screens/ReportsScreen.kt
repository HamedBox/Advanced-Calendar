package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.core.calendar.SolarHijriCalendar
import com.example.core.format.PersianFormatter
import com.example.data.export.ImportPreviewRow
import com.example.data.local.entity.TransactionEntity
import com.example.domain.model.PaymentMethod
import com.example.domain.model.TransactionType
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MoneyText
import com.example.ui.components.SolarHijriDatePickerDialog
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.viewmodel.HamedNoteUiState
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

enum class ReportRangeOption(val labelFa: String) {
    TODAY("امروز"),
    WEEK("۷ روز اخیر"),
    MONTH("این ماه"),
    YEAR("امسال"),
    CUSTOM("بازه دلخواه")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    state: HamedNoteUiState,
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = state.prefs
    val semantic = LocalSemanticColors.current

    var spaceFilter by remember { mutableStateOf("ALL") } // ALL, space_personal, space_business
    var rangeOption by remember { mutableStateOf(ReportRangeOption.MONTH) }
    var paymentFilter by remember { mutableStateOf<PaymentMethod?>(null) }
    var customStart by remember { mutableLongStateOf(SolarHijriCalendar.startOfMonthMillis(System.currentTimeMillis(), prefs.calendarSystem)) }
    var customEnd by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var pickingStart by remember { mutableStateOf(false) }
    var pickingEnd by remember { mutableStateOf(false) }
    var drillDownTitle by remember { mutableStateOf<String?>(null) }
    var drillDownList by remember { mutableStateOf<List<TransactionEntity>>(emptyList()) }
    var importPreview by remember { mutableStateOf<List<ImportPreviewRow>?>(null) }

    val now = System.currentTimeMillis()
    val (startMillis, endMillis) = when (rangeOption) {
        ReportRangeOption.TODAY -> SolarHijriCalendar.startOfDayMillis(now) to SolarHijriCalendar.endOfDayMillis(now)
        ReportRangeOption.WEEK -> SolarHijriCalendar.addDays(SolarHijriCalendar.startOfDayMillis(now), -6) to SolarHijriCalendar.endOfDayMillis(now)
        ReportRangeOption.MONTH -> SolarHijriCalendar.startOfMonthMillis(now, prefs.calendarSystem) to SolarHijriCalendar.endOfMonthMillis(now, prefs.calendarSystem)
        ReportRangeOption.YEAR -> SolarHijriCalendar.addDays(SolarHijriCalendar.startOfDayMillis(now), -365) to SolarHijriCalendar.endOfDayMillis(now)
        ReportRangeOption.CUSTOM -> SolarHijriCalendar.startOfDayMillis(customStart) to SolarHijriCalendar.endOfDayMillis(customEnd)
    }

    val filteredTx = remember(state.transactions, spaceFilter, startMillis, endMillis, paymentFilter) {
        state.transactions.filter { tx ->
            !tx.isDraft && !tx.isReversed &&
                tx.occurredAt in startMillis..endMillis &&
                (spaceFilter == "ALL" || tx.spaceId == spaceFilter) &&
                (paymentFilter == null || tx.paymentMethod == paymentFilter!!.name)
        }
    }

    val incomeTx = filteredTx.filter { TransactionType.valueOf(it.type).isOperatingIncome }
    val expenseTx = filteredTx.filter { TransactionType.valueOf(it.type).isOperatingExpense }
    val totalIncome = incomeTx.sumOf { it.amountMinor }
    val totalExpense = expenseTx.sumOf { it.amountMinor }
    val netOperating = totalIncome - totalExpense
    val capitalSum = filteredTx.filter { TransactionType.valueOf(it.type) == TransactionType.CAPITAL_CONTRIBUTION }.sumOf { it.amountMinor }
    val ownerDrawSum = filteredTx.filter { TransactionType.valueOf(it.type) == TransactionType.OWNER_WITHDRAWAL }.sumOf { it.amountMinor }

    val catMap = state.categories.associateBy { it.id }
    val accMap = state.accounts.associateBy { it.id }

    val expenseByCat = remember(expenseTx, catMap) {
        expenseTx.groupBy { catMap[it.categoryId]?.name ?: "سایر هزینه‌ها" }
            .mapValues { (_, list) -> list.sumOf { it.amountMinor } }
            .entries.sortedByDescending { it.value }
    }

    val csvImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val text = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                }
                importPreview = viewModel.previewCsvImport(text)
            }
        }
    }

    fun shareGeneratedFile(file: File, mime: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "ارسال / ذخیره فایل گزارش"))
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("گزارش‌های مالی و تحلیل‌ها") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "بازگشت")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize().padding(padding)
        ) {
            // Filters
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        FilterChip(selected = spaceFilter == "ALL", onClick = { spaceFilter = "ALL" }, label = { Text("نمای ترکیبی") })
                        state.spaces.forEach { sp ->
                            FilterChip(selected = spaceFilter == sp.id, onClick = { spaceFilter = sp.id }, label = { Text(sp.name) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        ReportRangeOption.entries.forEach { opt ->
                            FilterChip(selected = rangeOption == opt, onClick = { rangeOption = opt }, label = { Text(opt.labelFa) })
                        }
                    }
                    if (rangeOption == ReportRangeOption.CUSTOM) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { pickingStart = true }, modifier = Modifier.weight(1f)) {
                                Text("از: ${SolarHijriCalendar.formatShortDate(customStart, prefs.calendarSystem, prefs.usePersianDigits)}")
                            }
                            OutlinedButton(onClick = { pickingEnd = true }, modifier = Modifier.weight(1f)) {
                                Text("تا: ${SolarHijriCalendar.formatShortDate(customEnd, prefs.calendarSystem, prefs.usePersianDigits)}")
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        FilterChip(selected = paymentFilter == null, onClick = { paymentFilter = null }, label = { Text("همه روش‌ها") })
                        listOf(PaymentMethod.CASH, PaymentMethod.BANK_TRANSFER, PaymentMethod.CARD).forEach { pm ->
                            FilterChip(selected = paymentFilter == pm, onClick = { paymentFilter = pm }, label = { Text(pm.labelFa) })
                        }
                    }
                }
            }

            // Summary KPI Card (tap amounts to drill down into transactions)
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(16.dp)) {
                        Text("خلاصه عملکرد مالی (مبتنی بر جریان نقد)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "انتقال‌های داخلی، سرمایه و برداشت شخصی در درآمد و هزینه عملیاتی محاسبه نمی‌شوند.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Surface(
                                color = semantic.incomeBg,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f).clickable {
                                    drillDownTitle = "جزئیات درآمدها"
                                    drillDownList = incomeTx
                                }
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text("درآمد کل", color = semantic.income, style = MaterialTheme.typography.labelMedium)
                                    MoneyText(totalIncome, prefs.defaultCurrency, prefs, color = semantic.income)
                                }
                            }
                            Surface(
                                color = semantic.expenseBg,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f).clickable {
                                    drillDownTitle = "جزئیات هزینه‌ها"
                                    drillDownList = expenseTx
                                }
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text("هزینه کل", color = semantic.expense, style = MaterialTheme.typography.labelMedium)
                                    MoneyText(totalExpense, prefs.defaultCurrency, prefs, color = semantic.expense)
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text("نتیجه خالص عملیاتی:", style = MaterialTheme.typography.titleSmall)
                            MoneyText(netOperating, prefs.defaultCurrency, prefs, color = if (netOperating >= 0) semantic.income else semantic.expense)
                        }
                        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text("ورودی سرمایه:", style = MaterialTheme.typography.bodySmall)
                            MoneyText(capitalSum, prefs.defaultCurrency, prefs, color = semantic.transfer, style = MaterialTheme.typography.bodySmall)
                        }
                        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text("برداشت شخصی مالک:", style = MaterialTheme.typography.bodySmall)
                            MoneyText(ownerDrawSum, prefs.defaultCurrency, prefs, color = semantic.transfer, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            // Bar Comparison Chart
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("نمودار مقایسه درآمد و مخارج", style = MaterialTheme.typography.titleMedium)
                        val maxVal = maxOf(totalIncome, totalExpense, 1L).toFloat()
                        Row(
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.Bottom,
                            modifier = Modifier.fillMaxWidth().height(130.dp)
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(
                                    modifier = Modifier
                                        .width(54.dp)
                                        .height((100f * (totalIncome / maxVal)).coerceAtLeast(6f).dp)
                                        .clip(RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp))
                                        .background(semantic.income)
                                )
                                Spacer(Modifier.height(4.dp))
                                Text("درآمد", style = MaterialTheme.typography.labelMedium)
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(
                                    modifier = Modifier
                                        .width(54.dp)
                                        .height((100f * (totalExpense / maxVal)).coerceAtLeast(6f).dp)
                                        .clip(RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp))
                                        .background(semantic.expense)
                                )
                                Spacer(Modifier.height(4.dp))
                                Text("هزینه", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }

            // Donut Chart for Expense Breakdown
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("توزیع هزینه‌ها بر اساس دسته‌بندی", style = MaterialTheme.typography.titleMedium)
                        if (expenseByCat.isEmpty()) {
                            EmptyStateCard(Icons.Default.PieChart, "داده‌ای برای نمودار هزینه نیست", "پس از ثبت هزینه‌ها، نمودار سهم دسته‌بندی‌ها نمایش داده می‌شود.")
                        } else {
                            val palette = listOf(
                                Color(0xFF0B4E61), Color(0xFFC62828), Color(0xFFD97706),
                                Color(0xFF1B7A43), Color(0xFF1565C0), Color(0xFF7B1FA2)
                            )
                            val totalExp = expenseByCat.sumOf { it.value }.coerceAtLeast(1L).toFloat()
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                Canvas(modifier = Modifier.size(120.dp)) {
                                    var startAngle = -90f
                                    expenseByCat.take(6).forEachIndexed { idx, entry ->
                                        val sweep = (entry.value / totalExp) * 360f
                                        drawArc(
                                            color = palette[idx % palette.size],
                                            startAngle = startAngle,
                                            sweepAngle = sweep,
                                            useCenter = false,
                                            style = Stroke(width = 26f, cap = StrokeCap.Butt),
                                            size = Size(size.width, size.height)
                                        )
                                        startAngle += sweep
                                    }
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                                    expenseByCat.take(6).forEachIndexed { idx, entry ->
                                        val pct = ((entry.value / totalExp) * 100).toInt()
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(palette[idx % palette.size]))
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                "${entry.key} (${PersianFormatter.toPersianDigits("$pct%")})",
                                                style = MaterialTheme.typography.bodySmall,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Cash Flow Trend Line Chart
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("روند جریان نقدی تراکنش‌های اخیر", style = MaterialTheme.typography.titleMedium)
                        val points = filteredTx.sortedBy { it.occurredAt }.takeLast(10)
                        if (points.size < 2) {
                            Text("برای رسم نمودار روند حداقل ۲ تراکنش در بازه نیاز است.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            var running = 0L
                            val values = points.map {
                                val t = TransactionType.valueOf(it.type)
                                running += it.amountMinor * t.cashImpactSign()
                                running.toFloat()
                            }
                            val minV = values.minOrNull() ?: 0f
                            val maxV = values.maxOrNull() ?: 1f
                            val span = (maxV - minV).coerceAtLeast(1f)
                            val lineColor = MaterialTheme.colorScheme.primary
                            Canvas(modifier = Modifier.fillMaxWidth().height(110.dp)) {
                                val path = Path()
                                values.forEachIndexed { idx, v ->
                                    val x = (idx.toFloat() / (values.size - 1)) * size.width
                                    val y = size.height - (((v - minV) / span) * (size.height - 20f)) - 10f
                                    if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                                    drawCircle(color = lineColor, radius = 6f, center = Offset(x, y))
                                }
                                drawPath(path = path, color = lineColor, style = Stroke(width = 4f))
                            }
                        }
                    }
                }
            }

            // Export & Import Actions
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(16.dp)) {
                        Text("خروجی گرفتن و اشتراک‌گذاری آفلاین", style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = {
                                scope.launch {
                                    val file = viewModel.exportManager.exportFinancialReportPdf(
                                        "گزارش مالی حامد نوت",
                                        prefs.businessName,
                                        rangeOption.labelFa,
                                        filteredTx,
                                        accMap,
                                        catMap,
                                        prefs.calendarSystem,
                                        prefs.usePersianDigits
                                    )
                                    shareGeneratedFile(file, "application/pdf")
                                }
                            }, modifier = Modifier.weight(1f)) { Text("PDF فارسی") }

                            Button(onClick = {
                                scope.launch {
                                    val file = viewModel.exportManager.exportTransactionsXlsx(filteredTx, accMap, catMap, prefs.calendarSystem)
                                    shareGeneratedFile(file, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
                                }
                            }, modifier = Modifier.weight(1f)) { Text("اکسل XLSX") }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = {
                                scope.launch {
                                    val file = viewModel.exportManager.exportTransactionsCsv(filteredTx, accMap, catMap, prefs.calendarSystem)
                                    shareGeneratedFile(file, "text/csv")
                                }
                            }, modifier = Modifier.weight(1f)) { Text("CSV") }

                            OutlinedButton(onClick = {
                                scope.launch {
                                    val file = viewModel.exportManager.exportTransactionsJson(filteredTx, accMap, catMap)
                                    shareGeneratedFile(file, "application/json")
                                }
                            }, modifier = Modifier.weight(1f)) { Text("JSON") }
                        }
                        HorizontalDivider()
                        OutlinedButton(
                            onClick = { csvImportLauncher.launch(arrayOf("text/*", "application/csv")) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.FileUpload, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("وارد کردن تراکنش‌ها از فایل CSV (با پیش‌نمایش)")
                        }
                    }
                }
            }
        }
    }

    if (pickingStart) {
        SolarHijriDatePickerDialog(customStart, prefs.calendarSystem, prefs.usePersianDigits, { customStart = it; pickingStart = false }, { pickingStart = false })
    }
    if (pickingEnd) {
        SolarHijriDatePickerDialog(customEnd, prefs.calendarSystem, prefs.usePersianDigits, { customEnd = it; pickingEnd = false }, { pickingEnd = false })
    }

    drillDownTitle?.let { title ->
        AlertDialog(
            onDismissRequest = { drillDownTitle = null },
            title = { Text(title) },
            text = {
                LazyColumn(modifier = Modifier.heightIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(drillDownList) { tx ->
                        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text(tx.title, modifier = Modifier.weight(1f))
                            Text(PersianFormatter.formatMoney(tx.amountMinor, tx.currency, prefs.usePersianDigits, prefs.hideFinancialAmounts))
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { drillDownTitle = null }) { Text("بستن") } }
        )
    }

    importPreview?.let { rows ->
        var skipDuplicates by remember { mutableStateOf(true) }
        val targetAcc = state.accounts.firstOrNull { !it.isArchived }
        AlertDialog(
            onDismissRequest = { importPreview = null },
            title = { Text("پیش‌نمایش وارد کردن CSV") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("تعداد ردیف‌های شناسایی‌شده: ${rows.size} | موارد تکراری احتمالی: ${rows.count { it.isDuplicate }}")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = skipDuplicates, onCheckedChange = { skipDuplicates = it })
                        Text("رد کردن تراکنش‌های تکراری", style = MaterialTheme.typography.bodySmall)
                    }
                    rows.take(5).forEach { r ->
                        Text("• ${r.title} (${PersianFormatter.formatMoney(r.amountMinor, prefs.defaultCurrency, prefs.usePersianDigits)}) ${if (r.error != null) "⚠ ${r.error}" else ""}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(enabled = targetAcc != null, onClick = {
                    if (targetAcc != null) {
                        viewModel.commitCsvImport(rows, targetAcc.spaceId, targetAcc.id, skipDuplicates)
                    }
                    importPreview = null
                }) { Text("تأیید و وارد کردن") }
            },
            dismissButton = { TextButton(onClick = { importPreview = null }) { Text("لغو") } }
        )
    }
}
