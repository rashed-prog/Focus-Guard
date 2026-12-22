# Focus Guard

اپلیکیشن شخصی، آفلاین و Native اندروید برای کنترل آگاهانه استفاده از گوشی.

- معماری، تصمیم‌ها، تأخیر تشخیص و وضعیت واقعی: [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)
- برنامه تست (خودکار + چک‌لیست ۱۷ مرحله‌ای روی گوشی): [docs/TEST_PLAN.md](docs/TEST_PLAN.md)
- طرح کنترل وب‌سایت (پیاده‌نشده): [docs/WEB_BLOCKING.md](docs/WEB_BLOCKING.md)

## نسخه‌ها

minSdk 26 · targetSdk/compileSdk 35 · Kotlin 2.0.20 · AGP 8.6.1 · Gradle 8.9 · Java 17 · Compose BOM 2024.09.03 · Room 2.6.1

## Gradle Wrapper (ناقص است)

این بسته **gradle-wrapper.properties** را دارد، اما این سه فایل را **ندارد** چون در محیطی که پروژه نوشته شد Gradle و شبکه نبود و جعل نمی‌شوند:

- `gradlew`
- `gradlew.bat`
- `gradle/wrapper/gradle-wrapper.jar`

تکمیل (یکی از دو راه):

1. با Gradle نصب‌شده: `sh tools/bootstrap-wrapper.sh` (همان `gradle wrapper --gradle-version 8.9`)
2. یا پروژه را در Android Studio (Koala 2024.1.2 یا جدیدتر) باز کن و با Gradle خود Android Studio Sync بگیر.

## Build و تست

```
./gradlew clean
./gradlew assembleDebug
./gradlew testDebugUnitTest
./gradlew connectedDebugAndroidTest     # نیاز به گوشی/شبیه‌ساز متصل
```

خروجی APK آزمایشی (بعد از build موفق): `app/build/outputs/apk/debug/app-debug.apk`
نصب روی گوشی: `adb install -r app/build/outputs/apk/debug/app-debug.apk`

⚠ تا زمانی که این دستورات روی ماشین شما اجرا نشده‌اند، هیچ‌کدام از «Build موفق»، «تست موفق» و «APK آماده» ادعا نمی‌شود.

## ساخت APK بدون نصب چیزی روی کامپیوتر (GitHub Actions)

۱. یک مخزن خصوصی در GitHub بساز و محتوای همین پوشه را در آن آپلود/Push کن (پوشه `.github` هم باشد).
۲. تب **Actions** ← «Build debug APK» ← **Run workflow**.
۳. بعد از چند دقیقه، پایین صفحه همان اجرا در بخش **Artifacts** فایل `focus-guard-debug-apk` را دانلود کن؛ داخل zip فایل `app-debug.apk` است.
۴. روی گوشی نصب کن (اجازه «نصب از منبع ناشناس» را برای مرورگر/فایل‌منیجر بده).

⚠ این فایل هنوز هیچ‌بار اجرا نشده؛ اگر مرحله Build قرمز شد، متن خطای آن مرحله را بفرست تا اصلاح کنم. نتیجه تست‌های واحد در Artifact دوم (`unit-test-reports`) است.
