package com.xrtm8.atharmotion

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import com.xrtm8.atharmotion.data.PreferencesStore
import com.xrtm8.atharmotion.engine.ExportRepository
import com.xrtm8.atharmotion.model.AppLanguage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class UpscaleApp : Application() {
    override fun onCreate() {
        super.onCreate()
        syncNotificationChannel(this, AppLanguage.AR)
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            val prefs = PreferencesStore(this@UpscaleApp)
            prefs.preload()
            syncNotificationChannel(this@UpscaleApp, prefs.loadLanguage())
        }
    }

    companion object {
        fun syncNotificationChannel(context: Context, language: AppLanguage) {
            val isArabic = language == AppLanguage.AR
            val channel = NotificationChannel(
                ExportRepository.EXPORT_CHANNEL_ID,
                if (isArabic) "تصدير الفيديو" else "Video Export",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = if (isArabic) {
                    "يعرض تقدم تحسين وتصدير الفيديو محلياً."
                } else {
                    "Shows progress while enhancing and exporting videos locally."
                }
                setShowBadge(false)
            }
            context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
        }
    }
}
