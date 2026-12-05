package com.xrtm8.upscale

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import com.xrtm8.upscale.data.PreferencesStore
import com.xrtm8.upscale.engine.ExportRepository
import com.xrtm8.upscale.model.AppLanguage

class UpscaleApp : Application() {
    override fun onCreate() {
        super.onCreate()
        syncNotificationChannel(this, PreferencesStore(this).loadLanguage())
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
