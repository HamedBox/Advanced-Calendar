# راهنمای ساخت و نصب در ویندوز (Windows Build Guide)

## پیش‌نیازها
1. نصب **JDK 17** یا **JDK 21** (تنظیم `JAVA_HOME`).
2. نصب **Android Studio** یا Android SDK Command-Line Tools (تنظیم `ANDROID_HOME` یا `ANDROID_SDK_ROOT`).

## دستورات ساخت در ویندوز (Command Prompt یا PowerShell)

### ۱. اجرای تست‌های خودکار
```bat
gradlew.bat :app:testDebugUnitTest
```

### ۲. ساخت فایل نصبی Debug APK
```bat
gradlew.bat :app:assembleDebug
```
خروجی در مسیر زیر ایجاد می‌شود:
`app\build\outputs\apk\debug\app-debug.apk`

### ۳. ساخت نسخه نهایی Release APK و App Bundle (AAB)
پیش از ساخت نسخه Release، متغیرهای محیطی کلید امضای خود را تنظیم کنید (کلیدهای خصوصی را در کد منبع قرار ندهید):
```bat
set KEYSTORE_PATH=C:\path\to\your-release-key.jks
set STORE_PASSWORD=your_store_password
set KEY_PASSWORD=your_key_password
gradlew.bat :app:assembleRelease
gradlew.bat :app:bundleRelease
```
خروجی‌ها:
- APK: `app\build\outputs\apk\release\app-release.apk`
- AAB: `app\build\outputs\bundle\release\app-release.aab`

یا می‌توانید اسکریپت `build_windows.bat` را مستقیماً اجرا کنید.
