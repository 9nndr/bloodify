# Bloodify for Android

**التحميل:** [Bloodify-1.1.1.apk](https://github.com/9nndr/bloodify/releases/download/v1.1.1/Bloodify-1.1.1.apk) — نسخة release موقّعة، تُثبَّت فوق نفسها في التحديثات القادمة.

- البناء والتوقيع يتمّان على GitHub Actions عبر `.github/workflows/build.yml`، ومفتاح التوقيع محفوظ في أسرار المستودع (Secrets) وليس في الملفات.
- كل دفعة إلى `main` تبني نسخة جديدة وتنشرها في Releases.

**ملاحظة مهمة:** بعد تسجيل الدخول بقى الهوم والمكتبة بيجيبوا قوائم Spotify الحقيقية بصورها وعدد أغانيها، وفتح أي قائمة بيجيب أغانيها الحقيقية. التشغيل الصوتي لسه للملفات المحلية فقط: Spotify ما بيسمحش ببث كامل والتطبيق مش بيستخدم الـ 30 ثانية preview، فالمشغّل بيقول السبب بالعربي بدل ما يشغّل حاجة وهمية.

---

# Bloodify for Android (نسخة مبنية من الصفر)

هذه نسخة **جديدة بالكامل من الصفر** للأندرويد بلغة **Kotlin + Jetpack Compose + Media3**، وليست Fork أو تعديلاً على كود Bloodify الأصلي للماك.

## المميزات
- تصميم جديد كلياً بطابع **Obsidian Crimson Editorial** وخطوط **Instrument Serif + Geist**.
- شاشة رئيسية (Home) بشبكة Bento وقوائم **Made for you** وتحية ديناميكية حسب الوقت.
- مكتبة كاملة: Playlists، Folders متداخلة، Liked Songs، Albums، Artists، Podcasts، On This Device، تثبيت (Pin)، فرز، إنشاء/حذف/تعديل مع **Undo / Redo**.
- تفاصيل قائمة التشغيل: **بحث داخل القائمة** + **فرز حسب الأعمدة** (Title / Artist / Album / Added / Duration) + **Song Radio** + قائمة إجراءات لكل أغنية.
- مشغل عائم + شاشة **Now Playing** كاملة بـ 3 تبويبات: **Player / Synced Lyrics (اضغط على السطر للانتقال إليه) / Queue (إعادة ترتيب وحذف)**.
- **Equalizer 10-Band** مع **جميع الـ 12 Preset الأصلية** ومنحنى استجابة حي.
- **Visualizer** بملء الشاشة (60fps) يدعم **الأنماط الخمسة** (`Melt`, `Blocks`, `Light Show`, `Minimal`, `Tunnel`) ويتفاعل مع الصوت عبر FFT، مع دعم استيراد ملفات `.wgsl`.
- **Command Palette (`⌘K`)** للوصول الفوري لكل الأوامر والقوائم والأغاني.
- دعم الملفات المحلية: `MP3, AAC, ALAC/M4A, FLAC, WAV, OGG/Vorbis, AIFF` عبر MediaStore واختيار مجلدات SAF.
- تسجيل دخول **Spotify OAuth 2.0 PKCE** عبر Chrome Custom Tabs (`bloodify://callback`) + شرح خيار **Spotify Soloist**.
- خدمة خلفية **Media3 MediaSessionService** لأزرار القفل والإشعارات وسماعات الرأس.
- جميع المكتبات (Compose, Media3, OkHttp, Coil, DataStore, Serialization) تُحمَّل تلقائياً **وقت التجميع على GitHub Actions** للحفاظ على حجم ملف ZIP صغيراً جداً.

## طريقة البناء على GitHub Actions
1. ارفع محتويات هذا المشروع إلى مستودع جديد على GitHub (تأكد أن مجلد `.github/workflows/android-build.yml` مرفوع).
2. افتح تبويب **Actions** في المستودع.
3. سيبدأ Workflow باسم **Build Bloodify Android APK** تلقائياً، أو اضغط **Run workflow** (ويمكنك إدخال `SPOTIFY_CLIENT_ID` اختيارياً).
4. بعد اكتمال البناء، حمّل ملف `Bloodify-Android-Debug-APK` من قسم **Artifacts**.
