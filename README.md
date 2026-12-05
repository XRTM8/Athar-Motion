# UPSCALE Studio (Android)

تطبيق أندرويد لتحسين وتجهيز الفيديو محلياً باللغتين العربية والإنجليزية، مبني بالكامل بـ **Kotlin + Jetpack Compose + Media3 + OpenGL ES**. لا تُرفع ملفاتك إلى أي خادم.

> أُرشف إصدار سطح المكتب السابق (Rust / Tauri `0.3.0`) في الفرع `legacy-tauri` والوسم `archive/tauri-v0.3`.

## ما يقدمه الاستوديو (v1.1.1)

- **محرك ترقية OpenGL ES متعدد المراحل (100% تطابق بين المعاينة والتصدير):**
  - **Pass 1 (`CleanupGlEffect`):** إزالة آثار الضغط (`Deblock`) وتنظيف الضوضاء الواعي بالحواف (`Bilateral Denoise`) عند دقة المصدر قبل أي تكبير.
  - **Pass 2 (`BicubicScaleGlEffect`):** خوارزمية **16-tap Catmull-Rom Bicubic** مع منع الهالات (`Anti-Ringing Clamp`) لرفع الدقة بحواف ناعمة وحادة بدلاً من التنعيم الخطي التقليدي.
  - **Pass 3 (`UpscaleGlEffect`):** تعزيز التفاصيل (`CAS`) عند الدقة المستهدفة، مع تصحيح الإضاءة والدفء والتباين واستعادة الظلال وحيوية الألوان المحمية للبشرة، بالإضافة إلى **مانع تدرج الألوان (`Triangular Anti-Banding Dithering`)** لتفادي تكسر التدرجات بعد ضغط إنستغرام وتيك توك.
- **محرك الصوت الاحترافي (`AudioEnhancerProcessor`):**
  - توازن وموازنة صوت السوشيال ميديا (`-14 LUFS` تقريبياً) عبر ضاغط ومحدّد قمم ناعم (`Soft-Knee Limiter`) وبوابة ضوضاء للهمس الخافت.
- **لوحات استوديو غير حاجبة للمعاينة (Non-Blocking Docked Panels):**
  - تعديل جميع الفلاتر والألوان والقص الزمني (`Trim`) والتدوير (`Rotate 90°`) أثناء مشاهدة الفيديو كاملاً دون تعتيم.
  - مقارنة فورية بالضغط المطول (`Hold-to-Compare`) أو خط المقارنة المنزلق (`Split-Screen`) المتطابق مع إحداثيات OpenGL.
- **خدمة تصدير ودُفعات مرنة في الخلفية (`ExportForegroundService`):**
  - معالجة طابور الدُفعات بالكامل في الخدمة الخلفية حتى عند تصغير التطبيق، مع `WakeLock`، ودعم مهلة Android 15 (`onTimeout`)، وحفظ الطابور والجلسة، وعرض الأخطاء المترجمة وخيار إعادة المحاولة.
- **تحديث تلقائي موثّق (`AppUpdater`):**
  - فحص هادئ لإصدارات GitHub مع إجبار التحقق من بصمة SHA-256 ومعرّف الحزمة (`com.xrtm8.upscale`) والشهادة الدائمة.

## البناء والتوقيع

المتطلبات: JDK 17 وAndroid SDK (API 36).

```powershell
./gradlew testDebugUnitTest lintDebug assembleRelease
```

لتوقيع حزمتَي الإصدار (`arm64-v8a` و`universal`) والتحقق من الشهادة الدائمة (`com.xrtm8.upscale`، `versionCode = 1001001`):

```powershell
.\scripts\sign-release.ps1
```

## الترخيص

GPL-3.0 وفق [LICENSE](LICENSE).
