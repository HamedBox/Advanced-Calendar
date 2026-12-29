package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Wallet
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.calendar.CalendarSystem
import com.example.core.format.CurrencyCode
import com.example.core.format.PersianFormatter

@Composable
fun OnboardingScreen(
    isBusy: Boolean,
    onComplete: (
        userName: String,
        businessName: String,
        currency: String,
        calendar: CalendarSystem,
        personalOpeningMinor: Long,
        businessOpeningMinor: Long,
        bankName: String,
        bankOpeningMinor: Long,
        pinCode: String,
        loadDemoData: Boolean
    ) -> Unit
) {
    var step by remember { mutableIntStateOf(0) }
    var userName by remember { mutableStateOf("") }
    var businessName by remember { mutableStateOf("") }
    var selectedCurrency by remember { mutableStateOf(CurrencyCode.AFN) }
    var selectedCalendar by remember { mutableStateOf(CalendarSystem.AFGHAN_SOLAR_HIJRI) }
    var personalCashText by remember { mutableStateOf("") }
    var businessCashText by remember { mutableStateOf("") }
    var bankName by remember { mutableStateOf("") }
    var bankBalanceText by remember { mutableStateOf("") }
    var pinCode by remember { mutableStateOf("") }
    var loadDemoData by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_onboarding_hero_1796693172877),
                contentDescription = "تصویر خوشامدگویی حامد نوت",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(175.dp)
                    .clip(RoundedCornerShape(22.dp))
            )

            Text(
                text = "به حامد نوت خوش آمدید",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "دستیار کاملاً آفلاین برای یادداشت‌ها، کارهای روزانه، حسابداری شخصی و مدیریت مالی مغازه.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            LinearProgressIndicator(
                progress = { (step + 1) / 3f },
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50))
            )

            when (step) {
                0 -> {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Text("۱. مشخصات و تنظیمات پایه", style = MaterialTheme.typography.titleMedium)
                            OutlinedTextField(
                                value = userName,
                                onValueChange = { userName = it },
                                label = { Text("نام شما (مثلاً: حامد)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("onboarding_name")
                            )
                            OutlinedTextField(
                                value = businessName,
                                onValueChange = { businessName = it },
                                label = { Text("نام مغازه یا کسب‌وکار (اختیاری)") },
                                leadingIcon = { Icon(Icons.Default.Storefront, contentDescription = null) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text("واحد پول پیش‌فرض:", style = MaterialTheme.typography.labelLarge)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(CurrencyCode.AFN, CurrencyCode.USD, CurrencyCode.IRR).forEach { cur ->
                                    FilterChip(
                                        selected = selectedCurrency == cur,
                                        onClick = { selectedCurrency = cur },
                                        label = { Text(cur.labelFa) }
                                    )
                                }
                            }
                            Text("تقویم پیش‌فرض:", style = MaterialTheme.typography.labelLarge)
                            CalendarSystem.entries.forEach { cal ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    RadioButton(
                                        selected = selectedCalendar == cal,
                                        onClick = { selectedCalendar = cal }
                                    )
                                    Text(cal.displayNameFa, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }
                1 -> {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Text("۲. موجودی اولیه حساب‌ها (قابل رد شدن)", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "موجودی‌های اولیه صرفاً تراز شروع حساب هستند و به عنوان درآمد دوره ثبت نمی‌شوند.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedTextField(
                                value = personalCashText,
                                onValueChange = { personalCashText = it },
                                label = { Text("پول نقد شخصی (${selectedCurrency.symbolFa})") },
                                leadingIcon = { Icon(Icons.Default.Wallet, contentDescription = null) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = businessCashText,
                                onValueChange = { businessCashText = it },
                                label = { Text("موجودی اولیه صندوق مغازه (${selectedCurrency.symbolFa})") },
                                leadingIcon = { Icon(Icons.Default.Storefront, contentDescription = null) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            HorizontalDivider()
                            OutlinedTextField(
                                value = bankName,
                                onValueChange = { bankName = it },
                                label = { Text("نام حساب بانکی (اختیاری)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (bankName.isNotBlank()) {
                                OutlinedTextField(
                                    value = bankBalanceText,
                                    onValueChange = { bankBalanceText = it },
                                    label = { Text("موجودی حساب بانکی") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
                else -> {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Text("۳. امنیت و آماده‌سازی نهایی", style = MaterialTheme.typography.titleMedium)
                            OutlinedTextField(
                                value = pinCode,
                                onValueChange = { if (it.length <= 12) pinCode = it },
                                label = { Text("رمز عبور / پین برنامه (اختیاری، حداقل ۴ رقم)") },
                                leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = loadDemoData, onCheckedChange = { loadDemoData = it })
                                Column {
                                    Text("افزودن یادداشت و کار نمونه برای آشنایی", style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        "هیچ تراکنش مالی ساختگی به حساب‌های واقعی شما اضافه نمی‌شود.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (step > 0) {
                    OutlinedButton(
                        onClick = { step-- },
                        modifier = Modifier.weight(1f).height(50.dp)
                    ) { Text("مرحله قبل") }
                } else {
                    TextButton(
                        onClick = {
                            onComplete(
                                userName, businessName, selectedCurrency.code, selectedCalendar,
                                0L, 0L, "", 0L, "", false
                            )
                        },
                        modifier = Modifier.weight(1f).height(50.dp).testTag("onboarding_skip_button")
                    ) { Text("رد کردن و شروع سریع") }
                }

                Button(
                    enabled = !isBusy,
                    onClick = {
                        if (step < 2) {
                            step++
                        } else {
                            onComplete(
                                userName,
                                businessName,
                                selectedCurrency.code,
                                selectedCalendar,
                                PersianFormatter.parseAmountToMinor(personalCashText) ?: 0L,
                                PersianFormatter.parseAmountToMinor(businessCashText) ?: 0L,
                                bankName,
                                PersianFormatter.parseAmountToMinor(bankBalanceText) ?: 0L,
                                pinCode,
                                loadDemoData
                            )
                        }
                    },
                    modifier = Modifier.weight(1f).height(50.dp).testTag("onboarding_next_button")
                ) {
                    if (step < 2) {
                        Text("ادامه")
                    } else {
                        Icon(Icons.Default.CheckCircle, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("شروع استفاده", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
