package com.example.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.calendar.CalendarSystem
import com.example.core.format.CurrencyCode
import com.example.domain.model.AccentPalette
import com.example.domain.model.AppThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "hamed_note_prefs")

data class UserPreferences(
    val onboardingCompleted: Boolean = false,
    val userName: String = "حامد",
    val businessName: String = "مغازه و خدمات من",
    val defaultCurrency: String = CurrencyCode.AFN.code,
    val calendarSystem: CalendarSystem = CalendarSystem.AFGHAN_SOLAR_HIJRI,
    val usePersianDigits: Boolean = true,
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val accentPalette: AccentPalette = AccentPalette.DEEP_TEAL,
    val fontScaleMultiplier: Float = 1.0f,
    val hideFinancialAmounts: Boolean = false,
    val defaultAccountId: String = "acc_personal_cash",
    val defaultExpenseCategoryId: String = "cat_p_food",
    val weekStartSaturday: Boolean = true,
    val appLockEnabled: Boolean = false,
    val biometricEnabled: Boolean = false,
    val lockTimeoutSeconds: Int = 60,
    val preventScreenshots: Boolean = false,
    val privateNotifications: Boolean = false,
    val notificationsEnabled: Boolean = true,
    val dailyClosingReminderEnabled: Boolean = true,
    val autoBackupDays: Int = 7,
    val backupRetentionCount: Int = 5,
    val enableInventoryModule: Boolean = true,
    val enableAssetsModule: Boolean = true,
    val enableInvoicesModule: Boolean = true,
    val enableMultiBusiness: Boolean = false,
    val demoModeActive: Boolean = false,
    val dashboardOrderCsv: String = "PRODUCTIVITY,PERSONAL_FINANCE,BUSINESS_FINANCE,RECENT_NOTES,DEBTS_SUMMARY",
    val hiddenDashboardSectionsCsv: String = "",
    val pinHash: String = "",
    val pinSalt: String = ""
)

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val USER_NAME = stringPreferencesKey("user_name")
        val BUSINESS_NAME = stringPreferencesKey("business_name")
        val DEFAULT_CURRENCY = stringPreferencesKey("default_currency")
        val CALENDAR_SYSTEM = stringPreferencesKey("calendar_system")
        val USE_PERSIAN_DIGITS = booleanPreferencesKey("use_persian_digits")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_PALETTE = stringPreferencesKey("accent_palette")
        val FONT_SCALE = floatPreferencesKey("font_scale")
        val HIDE_AMOUNTS = booleanPreferencesKey("hide_amounts")
        val DEFAULT_ACCOUNT_ID = stringPreferencesKey("default_account_id")
        val DEFAULT_EXPENSE_CAT_ID = stringPreferencesKey("default_expense_cat_id")
        val WEEK_START_SATURDAY = booleanPreferencesKey("week_start_saturday")
        val APP_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        val LOCK_TIMEOUT_SEC = intPreferencesKey("lock_timeout_sec")
        val PREVENT_SCREENSHOTS = booleanPreferencesKey("prevent_screenshots")
        val PRIVATE_NOTIFICATIONS = booleanPreferencesKey("private_notifications")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val DAILY_CLOSING_REMINDER = booleanPreferencesKey("daily_closing_reminder")
        val AUTO_BACKUP_DAYS = intPreferencesKey("auto_backup_days")
        val BACKUP_RETENTION = intPreferencesKey("backup_retention")
        val ENABLE_INVENTORY = booleanPreferencesKey("enable_inventory")
        val ENABLE_ASSETS = booleanPreferencesKey("enable_assets")
        val ENABLE_INVOICES = booleanPreferencesKey("enable_invoices")
        val ENABLE_MULTI_BUSINESS = booleanPreferencesKey("enable_multi_business")
        val DEMO_MODE_ACTIVE = booleanPreferencesKey("demo_mode_active")
        val DASHBOARD_ORDER = stringPreferencesKey("dashboard_order")
        val HIDDEN_DASHBOARD = stringPreferencesKey("hidden_dashboard")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val PIN_SALT = stringPreferencesKey("pin_salt")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        UserPreferences(
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            userName = prefs[Keys.USER_NAME] ?: "کاربر گرامی",
            businessName = prefs[Keys.BUSINESS_NAME] ?: "کسب‌وکار من",
            defaultCurrency = prefs[Keys.DEFAULT_CURRENCY] ?: CurrencyCode.AFN.code,
            calendarSystem = prefs[Keys.CALENDAR_SYSTEM]?.let {
                runCatching { CalendarSystem.valueOf(it) }.getOrNull()
            } ?: CalendarSystem.AFGHAN_SOLAR_HIJRI,
            usePersianDigits = prefs[Keys.USE_PERSIAN_DIGITS] ?: true,
            themeMode = prefs[Keys.THEME_MODE]?.let {
                runCatching { AppThemeMode.valueOf(it) }.getOrNull()
            } ?: AppThemeMode.SYSTEM,
            accentPalette = prefs[Keys.ACCENT_PALETTE]?.let {
                runCatching { AccentPalette.valueOf(it) }.getOrNull()
            } ?: AccentPalette.DEEP_TEAL,
            fontScaleMultiplier = prefs[Keys.FONT_SCALE] ?: 1.0f,
            hideFinancialAmounts = prefs[Keys.HIDE_AMOUNTS] ?: false,
            defaultAccountId = prefs[Keys.DEFAULT_ACCOUNT_ID] ?: "acc_personal_cash",
            defaultExpenseCategoryId = prefs[Keys.DEFAULT_EXPENSE_CAT_ID] ?: "cat_p_food",
            weekStartSaturday = prefs[Keys.WEEK_START_SATURDAY] ?: true,
            appLockEnabled = prefs[Keys.APP_LOCK_ENABLED] ?: false,
            biometricEnabled = prefs[Keys.BIOMETRIC_ENABLED] ?: false,
            lockTimeoutSeconds = prefs[Keys.LOCK_TIMEOUT_SEC] ?: 60,
            preventScreenshots = prefs[Keys.PREVENT_SCREENSHOTS] ?: false,
            privateNotifications = prefs[Keys.PRIVATE_NOTIFICATIONS] ?: false,
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            dailyClosingReminderEnabled = prefs[Keys.DAILY_CLOSING_REMINDER] ?: true,
            autoBackupDays = prefs[Keys.AUTO_BACKUP_DAYS] ?: 7,
            backupRetentionCount = prefs[Keys.BACKUP_RETENTION] ?: 5,
            enableInventoryModule = prefs[Keys.ENABLE_INVENTORY] ?: true,
            enableAssetsModule = prefs[Keys.ENABLE_ASSETS] ?: true,
            enableInvoicesModule = prefs[Keys.ENABLE_INVOICES] ?: true,
            enableMultiBusiness = prefs[Keys.ENABLE_MULTI_BUSINESS] ?: false,
            demoModeActive = prefs[Keys.DEMO_MODE_ACTIVE] ?: false,
            dashboardOrderCsv = prefs[Keys.DASHBOARD_ORDER]
                ?: "PRODUCTIVITY,PERSONAL_FINANCE,BUSINESS_FINANCE,RECENT_NOTES,DEBTS_SUMMARY",
            hiddenDashboardSectionsCsv = prefs[Keys.HIDDEN_DASHBOARD] ?: "",
            pinHash = prefs[Keys.PIN_HASH] ?: "",
            pinSalt = prefs[Keys.PIN_SALT] ?: ""
        )
    }

    suspend fun update(transform: (MutablePreferences) -> Unit) {
        context.dataStore.edit { transform(it) }
    }

    suspend fun setOnboardingCompleted(
        userName: String,
        businessName: String,
        currency: String,
        calendar: CalendarSystem
    ) {
        context.dataStore.edit {
            it[Keys.ONBOARDING_COMPLETED] = true
            it[Keys.USER_NAME] = userName.ifBlank { "کاربر گرامی" }
            it[Keys.BUSINESS_NAME] = businessName.ifBlank { "کسب‌وکار من" }
            it[Keys.DEFAULT_CURRENCY] = currency
            it[Keys.CALENDAR_SYSTEM] = calendar.name
        }
    }

    suspend fun toggleHideAmounts(hide: Boolean) = update { it[Keys.HIDE_AMOUNTS] = hide }
    suspend fun setCalendarSystem(system: CalendarSystem) = update { it[Keys.CALENDAR_SYSTEM] = system.name }
    suspend fun setUsePersianDigits(persian: Boolean) = update { it[Keys.USE_PERSIAN_DIGITS] = persian }
    suspend fun setThemeMode(mode: AppThemeMode) = update { it[Keys.THEME_MODE] = mode.name }
    suspend fun setAccentPalette(palette: AccentPalette) = update { it[Keys.ACCENT_PALETTE] = palette.name }
    suspend fun setFontScale(scale: Float) = update { it[Keys.FONT_SCALE] = scale }
    suspend fun setCurrency(code: String) = update { it[Keys.DEFAULT_CURRENCY] = code }
    suspend fun setProfile(userName: String, businessName: String) = update {
        it[Keys.USER_NAME] = userName
        it[Keys.BUSINESS_NAME] = businessName
    }
    suspend fun setPinCredentials(hash: String, salt: String, enabled: Boolean) = update {
        it[Keys.PIN_HASH] = hash
        it[Keys.PIN_SALT] = salt
        it[Keys.APP_LOCK_ENABLED] = enabled
    }
    suspend fun setBiometricEnabled(enabled: Boolean) = update { it[Keys.BIOMETRIC_ENABLED] = enabled }
    suspend fun setLockTimeout(seconds: Int) = update { it[Keys.LOCK_TIMEOUT_SEC] = seconds }
    suspend fun setPreventScreenshots(prevent: Boolean) = update { it[Keys.PREVENT_SCREENSHOTS] = prevent }
    suspend fun setPrivateNotifications(private: Boolean) = update { it[Keys.PRIVATE_NOTIFICATIONS] = private }
    suspend fun setNotificationsEnabled(enabled: Boolean) = update { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
    suspend fun setDailyClosingReminder(enabled: Boolean) = update { it[Keys.DAILY_CLOSING_REMINDER] = enabled }
    suspend fun setDashboardLayout(orderCsv: String, hiddenCsv: String) = update {
        it[Keys.DASHBOARD_ORDER] = orderCsv
        it[Keys.HIDDEN_DASHBOARD] = hiddenCsv
    }
    suspend fun setModuleVisibility(inventory: Boolean, assets: Boolean, invoices: Boolean, multiBiz: Boolean) = update {
        it[Keys.ENABLE_INVENTORY] = inventory
        it[Keys.ENABLE_ASSETS] = assets
        it[Keys.ENABLE_INVOICES] = invoices
        it[Keys.ENABLE_MULTI_BUSINESS] = multiBiz
    }
    suspend fun setBackupPolicy(autoDays: Int, retention: Int) = update {
        it[Keys.AUTO_BACKUP_DAYS] = autoDays
        it[Keys.BACKUP_RETENTION] = retention
    }
    suspend fun setDefaultAccountAndCategory(accountId: String, categoryId: String) = update {
        it[Keys.DEFAULT_ACCOUNT_ID] = accountId
        it[Keys.DEFAULT_EXPENSE_CAT_ID] = categoryId
    }
    suspend fun clearAll() {
        context.dataStore.edit { it.clear() }
    }
}
