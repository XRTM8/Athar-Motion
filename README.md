# UPSCALE Studio (Android)

تطبيق أندرويد لتحسين وتجهيز الفيديو محلياً باللغتين العربية والإنجليزية، مبني بالكامل بـ **Kotlin + Jetpack Compose + Media3 + OpenGL ES**. لا تُرفع ملفاتك إلى أي خادم.

> أُرشف إصدار سطح المكتب السابق (Rust / Tauri `0.3.0`) في الفرع `legacy-tauri` والوسم `archive/tauri-v0.3`.

## ما يقدمه الاستوديو (v1.2.0)

- **محرك ترقية OpenGL ES متعدد المراحل (100% تطابق بين المعاينة والتصدير):**
  - **Pass 1 (`CleanupGlEffect`):** إزالة آثار الضغط (`Deblock`) وتنظيف الضوضاء الواعي بالحواف (`Bilateral Denoise`) عند دقة المصدر قبل أي تكبير.
  - **Pass 2 (`BicubicScaleGlEffect` + `Presentation`):** خوارزمية **16-tap Catmull-Rom Bicubic** مع منع الهالات (`Anti-Ringing Clamp`) لرفع الدقة، وترتيب ذكي للتصغير (`4K ← 1080p`) قبل حدة `CAS`.
  - **Pass 3 (`UpscaleGlEffect`):** حدة `CAS`، تثبيت الأسود النقي (`Black-Anchor`)، **حبيبات الفيلم العضوية (`Film Grain`)**، **التوهّج البصري (`Optical Glow / Halation`)**، و**مانع تدرج الألوان (`Anti-Banding Dithering`)**.
- **محرك الصوت الاحترافي (مدمج من `XRTM8/Audio`):**
  - `85Hz` High-Pass لإزالة الهدير + `ClarityEnhancer` (`Biquad` De-Harsh `6.2 kHz` وAir Presence `12 kHz`) + موازن `-14 LUFS` ومحدّد قمم ناعم + رسم **موجة الصوت (`Waveform`)** على شريط القص الزمني.
- **تجربة استوديو مبسطة (`Canvas-First` على نمط `XRTM8/Athar-Studio`):**
  - استبدال تكدس الأشرطة بدرج واحد (`StudioConsoleDrawer`)، وسحب مقابض القص مباشرة على مصغّرات الفيديو وموجة الصوت، والضغط المزدوج على السلايدر لإعادة الضبط.
- **بنية التوزيع المزدوجة (`github` vs `playstore`) + `ProfileInstaller`:**
  - فصل صلاحية التحديث الذاتي في نكهة `github` فقط لإبقاء `playstore` متوافقاً مع سياسات Google Play.
- **خدمة تصدير ودُفعات مرنة في الخلفية (`ExportForegroundService`):**
  - معالجة طابور الدُفعات بالكامل في الخدمة الخلفية حتى عند تصغير التطبيق، مع `WakeLock`، ودعم مهلة Android 15 (`onTimeout`)، وحفظ الطابور والجلسة، وعرض الأخطاء المترجمة وخيار إعادة المحاولة.
- **تحديث تلقائي موثّق (`AppUpdater`):**
  - فحص هادئ لإصدارات GitHub مع إجبار التحقق من بصمة SHA-256 ومعرّف الحزمة (`com.xrtm8.upscale`) والشهادة الدائمة.

## البناء والتوقيع

المتطلبات: JDK 17 وAndroid SDK (API 36).

```powershell
./gradlew testGithubDebugUnitTest lintGithubDebug assembleGithubRelease
```

لتوقيع حزمتَي الإصدار (`arm64-v8a` و`universal`) والتحقق من الشهادة الدائمة (`com.xrtm8.upscale`، `versionCode = 1002000`):

```powershell
.\scripts\sign-release.ps1
```

## الترخيص

GPL-3.0 وفق [LICENSE](LICENSE).
