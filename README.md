# UPSCALE Studio (Android)

تطبيق أندرويد لتحسين وتجهيز الفيديو محلياً باللغتين العربية والإنجليزية، مبني بالكامل بـ **Kotlin + Jetpack Compose + Media3 + OpenGL ES**. لا تُرفع ملفاتك إلى أي خادم.

> أُرشف إصدار سطح المكتب السابق (Rust / Tauri `0.3.0`) في الفرع `legacy-tauri` والوسم `archive/tauri-v0.3`.

## ما يقدمه الاستوديو (v2.0.0 — Athar Unified Edition)

- **تطابق بصري ومعماري 100% مع `Athar-Studio`:**
  - شاشة رئيسية متكاملة (`UpscaleHomeScreen`: بطاقة المشروع الجديد + اختيار المقاس السريع + استيراد `.athar` + تحسين الدُفعات + استئناف الجلسة + سجل التصديرات بالمصغّرات).
  - شريط علوي موحّد (`TopStudioBar`) + شريط أدوات بـ 4 تبويبات بسطر واحد (`StudioDock`) + درج تحرير غير حاجب (`StudioConsoleDrawer`) + وضع معاينة صافية (`PreviewReturnButton`) + `StudioSlider` نحيف مع نقطة ارتكاز وضغط مزدوج لإعادة الضبط.
- **تكامل صيغة `.athar` (`AtharProjectBridge`):**
  - استيراد ملفات `.athar` مباشرة لمزامنة المقاس وتدرج الألوان وتركيب طبقة التصميم الشفافة (`overlay.png`) فوق الفيديو عبر Media3 `OverlayEffect`.
- **إضافة ودمج مسار صوتي (`Add & Mix Audio`):**
  - اختيار موسيقى أو تعليق صوتي (`MP3 / M4A / AAC / WAV`)، مع خيار **الاستبدال** أو **الدمج** والتحكم المستقل بمستوى الصوتين في المعاينة الحية والتصدير (`Media3 Composition`).
- **محرك OpenGL ES وDSP الصوت من `XRTM8/Audio`:**
  - تنظيف مسبق ← `16-tap Bicubic` ← حدة `CAS` + تثبيت الأسود النقي + `Film Grain` + `Optical Glow` + مانع تدرج الألوان، مع `ClarityEnhancer` + `Biquad` و`-14 LUFS` وموجة الصوت على شريط القص.
- **خدمة تصدير ودُفعات مرنة في الخلفية (`ExportForegroundService`):**
  - معالجة طابور الدُفعات بالكامل في الخدمة الخلفية حتى عند تصغير التطبيق، مع `WakeLock`، ودعم مهلة Android 15 (`onTimeout`)، وحفظ الطابور والجلسة، وعرض الأخطاء المترجمة وخيار إعادة المحاولة.
- **تحديث تلقائي موثّق (`AppUpdater`):**
  - فحص هادئ لإصدارات GitHub مع إجبار التحقق من بصمة SHA-256 ومعرّف الحزمة (`com.xrtm8.upscale`) والشهادة الدائمة.

## البناء والتوقيع

المتطلبات: JDK 17 وAndroid SDK (API 36).

```powershell
./gradlew testGithubDebugUnitTest lintGithubDebug assembleGithubRelease
```

لتوقيع حزمتَي الإصدار (`arm64-v8a` و`universal`) والتحقق من الشهادة الدائمة (`com.xrtm8.upscale`، `versionCode = 2000000`):

```powershell
.\scripts\sign-release.ps1
```

## الترخيص

GPL-3.0 وفق [LICENSE](LICENSE).
