# Hamed Note (حامد نوت)

اپلیکیشن اندروید کاملاً آفلاین، امن و فارسی (سازگار با تقویم هجری شمسی افغانستان و واحد پول افغانی) برای مدیریت یکپارچه **یادداشت‌ها**، **کارهای روزانه**، **حسابداری شخصی** و **حسابداری مغازه**.

## معماری و فناوری انتخاب‌شده (Technology Stack)

- **زبان و رابط کاربری:** Kotlin + Jetpack Compose + Material Design 3 با پشتیبانی کامل از راست‌به‌چپ (RTL) و فونت محلی `Vazirmatn`.
- **پایگاه‌داده محلی:** Room (SQLite) با ۲۳ جدول نرمال‌شده، کلیدهای خارجی (`PRAGMA foreign_keys=ON`)، تراکنش‌های اتمیک (`withTransaction`) و پشتیبانی از مهاجرت غیرمخرب (`Migration`).
- **دقت مالی:** استفاده از مقیاس صحیح (`Long` در واحد صدم — minor units) و `BigDecimal` برای محاسبات ارزی (بدون هیچ‌گونه خطای ممیز شناور `Double`/`Float`).
- **معماری:** MVVM + Repository Pattern (`AccountingRepository`, `ProductivityRepository`, `MainViewModel`, `SettingsDataStore`).
- **حریم خصوصی و آفلاین بودن:** بدون هیچ‌گونه مجوز `INTERNET`، بدون ردیاب یا سرویس ابری؛ رمزگذاری پشتیبان‌ها با `AES-256-GCM` و `PBKDF2WithHmacSHA256`؛ قفل برنامه با پین و بیومتریک.
- **خروجی و گزارش‌گیری آفلاین:** تولید مستقیم PDF فارسی راست‌به‌چپ (`PdfDocument`)، اکسل استاندارد OOXML (`.xlsx`)، CSV (با UTF-8 BOM) و JSON.

## مستندات تکمیلی

- `docs/DATABASE_SCHEMA.md` — مستندات کامل جداول پایگاه‌داده و روابط دفتر کل
- `docs/SECURITY_AND_PERMISSIONS.md` — جزئیات امنیت، رمزگذاری و مجوزهای اندروید
- `docs/USER_GUIDE_FA.md` — راهنمای کامل استفاده به زبان فارسی
- `docs/WINDOWS_BUILD_GUIDE.md` — راهنمای ساخت APK و AAB در ویندوز
- `CHANGELOG.md` — تاریخچه تغییرات پروژه
