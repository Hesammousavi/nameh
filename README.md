<div dir="rtl" align="right">

# نامه (Nameh)

برنامه‌ی پیامک متن‌باز و بدون اینترنت برای اندروید، ساخته‌شده برای کاربران ایرانی.

پیامک‌های بانک، کد تأیید، تبلیغات و گفتگوهای شخصی همه در یک صندوق می‌آیند و پیدا کردن چیزی در آن سخت می‌شود. نامه پیام‌ها را روی خود گوشی دسته‌بندی می‌کند تا هر چیزی جای خودش باشد.

## امکانات

- **تب‌های دسته‌بندی:** شخصی، خدماتی، تبلیغاتی و همه. هر تب شمارنده‌ی پیام خوانده‌نشده‌ی خودش را دارد.
- **تب‌های خودتان:** تب بسازید، نام بدهید، ترتیب را عوض کنید و هر گفتگو را به هر تبی ببرید. تب‌های آماده را می‌شود حذف کرد و بعداً از «افزودن تب» برگرداند.
- **کارت کد تأیید:** کد یک‌بارمصرف از میان متن بیرون کشیده می‌شود و با یک لمس کپی می‌شود.
- **اعلان بی‌صدا برای تبلیغات:** تبلیغات دیگر گوشی را به صدا درنمی‌آورند.
- **جابه‌جایی بین تب‌ها با کشیدن** انگشت به چپ و راست.
- **فارسی و راست‌به‌چپ:** رابط فارسی، فونت فارسی و ارقام فارسی.
- **مسدودسازی، پشتیبان‌گیری و جستجو:** مسدود کردن شماره و کلمه، خروجی و ورودی پیام‌ها و جستجوی سریع.
- **قفل صفحه‌ی خصوصی:** تعیین کنید روی صفحه‌ی قفل فرستنده، متن یا هیچ‌چیز نمایش داده شود.

## حریم خصوصی

- برنامه **اجازه‌ی اینترنت ندارد**. پیام‌ها هیچ‌جا فرستاده نمی‌شوند و دسته‌بندی کاملاً روی گوشی انجام می‌شود.
- تبلیغ ندارد و ردیابی نمی‌کند.
- کد کامل برنامه باز است و هر کسی می‌تواند آن را بررسی کند.

## ساخت از روی کد

نیاز به Android Studio و JDK 17 یا بالاتر.

```
./gradlew :app:assembleFossDebug
```

فایل APK در `app/build/outputs/apk/foss/debug/` ساخته می‌شود. برای اجرای تست‌ها و بررسی کیفیت کد:

```
./gradlew :app:testFossDebugUnitTest :app:detekt
```

## مشارکت

خطا، پیشنهاد و پیام‌های نمونه (با حذف اطلاعات شخصی) را در بخش Issues بنویسید. راهنمای مشارکت در [CONTRIBUTING.md](CONTRIBUTING.md) است.

## مجوز و منبع

نامه تحت مجوز GPLv3 منتشر شده است ([LICENSE](LICENSE)).
این پروژه بر پایه‌ی [Fossify Messages](https://github.com/FossifyOrg/Messages) ساخته شده است. از تیم Fossify سپاسگزاریم.

</div>

---

# Nameh

An open-source, offline SMS app for Android, built for Iranian users.

Bank texts, verification codes, ads and personal chats all land in one inbox. Nameh sorts them on the device itself, so everything has its place.

**Features:** Personal / Services / Promotions / All tabs with unread counts, your own tabs, one-tap copy for verification codes, silent notifications for promotions, swipe between tabs, full Persian and right-to-left support, blocking, backup and search.

**Privacy:** no internet permission, no ads, no tracking. Nothing leaves the phone.

Build: `./gradlew :app:assembleFossDebug`. Licensed under GPLv3. Based on [Fossify Messages](https://github.com/FossifyOrg/Messages).
