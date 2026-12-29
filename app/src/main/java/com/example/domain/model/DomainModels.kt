package com.example.domain.model

enum class SpaceType(val labelFa: String) {
    PERSONAL("حساب‌های شخصی"),
    BUSINESS("حساب‌های مغازه")
}

enum class AccountType(val labelFa: String) {
    PERSONAL_CASH("پول نقد شخصی"),
    BUSINESS_CASH("صندوق مغازه"),
    BANK("حساب بانکی"),
    WALLET("کیف پول"),
    SAVINGS("پس‌انداز"),
    CAPITAL("حساب سرمایه"),
    OTHER("حساب‌های دیگر")
}

enum class TransactionType(
    val labelFa: String,
    val isOperatingIncome: Boolean,
    val isOperatingExpense: Boolean
) {
    INCOME("درآمد", true, false),
    EXPENSE("مصرف / هزینه", false, true),
    DAILY_SUMMARY_INCOME("درآمد تجمیعی روزانه", true, false),
    TRANSFER_OUT("انتقال خروجی", false, false),
    TRANSFER_IN("انتقال ورودی", false, false),
    CAPITAL_CONTRIBUTION("افزایش سرمایه", false, false),
    CAPITAL_WITHDRAWAL("کاهش سرمایه", false, false),
    OWNER_WITHDRAWAL("برداشت شخصی از مغازه", false, false),
    DEBT_BORROWED("دریافت قرض / بدهی جدید", false, false),
    DEBT_REPAYMENT("پرداخت اصل بدهی", false, false),
    DEBT_INTEREST_EXPENSE("پرداخت کارمزد / سود وام", false, true),
    RECEIVABLE_LENT("پرداخت طلب به دیگران", false, false),
    RECEIVABLE_COLLECTION("دریافت طلب از دیگران", false, false),
    SAVINGS_ALLOCATION("انتقال به پس‌انداز", false, false),
    REFUND_INCOME("بازگشت وجه هزینه", false, false),
    REFUND_EXPENSE("استرداد درآمد", false, false),
    OPENING_BALANCE("موجودی اولیه", false, false),
    BALANCE_ADJUSTMENT("تعدیل موجودی", false, false),
    ASSET_PURCHASE("خرید دارایی و تجهیزات", false, false);

    fun cashImpactSign(): Int = when (this) {
        INCOME,
        DAILY_SUMMARY_INCOME,
        TRANSFER_IN,
        CAPITAL_CONTRIBUTION,
        DEBT_BORROWED,
        RECEIVABLE_COLLECTION,
        REFUND_INCOME,
        OPENING_BALANCE -> +1

        EXPENSE,
        TRANSFER_OUT,
        CAPITAL_WITHDRAWAL,
        OWNER_WITHDRAWAL,
        DEBT_REPAYMENT,
        DEBT_INTEREST_EXPENSE,
        RECEIVABLE_LENT,
        SAVINGS_ALLOCATION,
        REFUND_EXPENSE,
        ASSET_PURCHASE -> -1

        BALANCE_ADJUSTMENT -> +1 // amountMinor can be signed for adjustment
    }
}

enum class CategoryKind(val labelFa: String) {
    INCOME("درآمد"),
    EXPENSE("هزینه"),
    ASSET("دارایی")
}

enum class PaymentMethod(val labelFa: String) {
    CASH("نقد"),
    BANK_TRANSFER("حواله بانکی"),
    CARD("کارت"),
    MOBILE_MONEY("کیف پول موبایل"),
    CREDIT("نسیه")
}

enum class TaskStatus(val labelFa: String) {
    NOT_STARTED("انجام نشده"),
    IN_PROGRESS("در حال انجام"),
    COMPLETED("انجام شده"),
    POSTPONED("به تعویق افتاده"),
    CANCELLED("لغو شده")
}

enum class PriorityLevel(val labelFa: String, val weight: Int) {
    LOW("کم", 1),
    MEDIUM("متوسط", 2),
    HIGH("زیاد", 3),
    URGENT("فوری", 4)
}

enum class RecurrenceFrequency(val labelFa: String) {
    NONE("بدون تکرار"),
    DAILY("روزانه"),
    WEEKLY("هفتگی"),
    MONTHLY("ماهانه"),
    YEARLY("سالانه"),
    CUSTOM_DAYS("سفارشی (هر چند روز)")
}

enum class DebtDirection(val labelFa: String) {
    DEBT_OWED_BY_ME("بدهی من به دیگران"),
    RECEIVABLE_OWED_TO_ME("طلب من از دیگران")
}

enum class DebtStatus(val labelFa: String) {
    UNPAID("پرداخت نشده"),
    PARTIAL("پرداخت قسمتی"),
    SETTLED("تسویه شده"),
    OVERDUE("سررسید گذشته")
}

enum class ContactRole(val labelFa: String) {
    CUSTOMER("مشتری"),
    SUPPLIER("تأمین‌کننده"),
    FRIEND("دوست"),
    FAMILY("خانواده"),
    CREDITOR("طلبکار"),
    DEBTOR("بدهکار"),
    PARTNER("شریک کاری")
}

enum class BudgetPeriod(val labelFa: String) {
    DAILY("روزانه"),
    WEEKLY("هفتگی"),
    MONTHLY("ماهانه"),
    YEARLY("سالانه"),
    CUSTOM("دوره سفارشی")
}

enum class AppThemeMode(val labelFa: String) {
    SYSTEM("هماهنگ با سیستم"),
    LIGHT("روشن"),
    DARK("تاریک")
}

enum class AccentPalette(val labelFa: String, val primaryHex: Long, val secondaryHex: Long) {
    DEEP_TEAL("فیروزه‌ای کلاسیک", 0xFF0B4E61, 0xFF1F7A6B),
    EMERALD("زمردی", 0xFF156B45, 0xFF2D8A61),
    ROYAL_BLUE("لاجوردی", 0xFF1D4E89, 0xFF3A7CA5),
    WARM_AMBER("کهربایی گرم", 0xFF8C4A1C, 0xFFC87D32)
}

enum class LedgerNature {
    ASSET,
    LIABILITY,
    EQUITY,
    REVENUE,
    EXPENSE
}
