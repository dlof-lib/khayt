# خيط (الإصدار 1.0)

## Firebase (مشروع key-40779)
1. Authentication: فعّل Email/Password.
2. Firestore Database: أنشئ قاعدة البيانات.
3. Rules: الصق محتوى firestore.rules ثم Publish.

## بناء APK عبر GitHub
1. أنشئ مستودعاً خاصاً وارفع khayt.zip كما هو.
2. أنشئ الملف .github/workflows/build.yml (انسخه من داخل هذا الأرشيف).
3. من Actions نزّل khayt-apk (أندرويد 10 فأحدث).

## المسؤول
أنشئ في Firestore مجموعة admins، ومستنداً معرّفه User UID الخاص بك.

## الملفات
- app/src/main/java: الشاشات (MainActivity, ImageActivity, Art, Ui, Gz, LinkPreview)
- app/src/main/cpp: تمويه الخلفية (C++)
- rust/: البحث العربي (Rust)
- app/google-services.json: إعدادات Firebase
- app/debug.keystore: مفتاح للتجربة فقط، لا للنشر في المتجر
