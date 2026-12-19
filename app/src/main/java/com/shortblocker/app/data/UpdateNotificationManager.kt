package com.shortblocker.app.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.shortblocker.app.MainActivity
import com.shortblocker.app.R
import java.util.Locale
import java.util.concurrent.TimeUnit

object UpdateNotificationManager {

    const val CHANNEL_ID = "short_blocker_updates"
    const val NOTIFICATION_ID = 1001
    const val WORK_NAME = "short_blocker_periodic_update_check"
    const val REPEAT_INTERVAL_HOURS = 6L

    fun shouldNotifyUpdate(
        status: UpdateStatus,
        currentVersionCode: Int,
        lastNotifiedVersionCode: Int
    ): UpdateStatus.UpdateAvailable? {
        if (status !is UpdateStatus.UpdateAvailable) return null
        if (status.versionCode <= 0) return null
        if (status.versionCode <= currentVersionCode) return null
        if (status.versionCode <= lastNotifiedVersionCode) return null
        return status
    }

    fun schedulePeriodicCheck(context: Context) {
        runCatching {
            val appContext = context.applicationContext ?: context
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = PeriodicWorkRequestBuilder<UpdateCheckWorker>(
                REPEAT_INTERVAL_HOURS,
                TimeUnit.HOURS
            )
                .setConstraints(constraints)
                .build()

            WorkManager.getInstance(appContext).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return true
        }
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun ensureNotificationChannel(context: Context) {
        val localized = createLocalizedContext(context)
        val channel = NotificationChannel(
            CHANNEL_ID,
            localized.getString(R.string.notification_channel_updates_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = localized.getString(R.string.notification_channel_updates_description)
            setShowBadge(false)
        }
        val manager = context.getSystemService(NotificationManager::class.java)
        manager?.createNotificationChannel(channel)
    }

    fun notifyUpdateAvailableIfAllowed(
        context: Context,
        update: UpdateStatus.UpdateAvailable
    ): Boolean {
        if (!hasNotificationPermission(context)) {
            return false
        }

        ensureNotificationChannel(context)
        val localized = createLocalizedContext(context)

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(localized, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_short_blocker)
            .setContentTitle(localized.getString(R.string.notification_update_title))
            .setContentText(
                localized.getString(
                    R.string.notification_update_body_format,
                    update.versionName
                )
            )
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(contentIntent)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    private fun createLocalizedContext(context: Context): Context {
        val overrideLang = BlockerPreferences(context).getLanguageOverride()
        if (overrideLang != BlockerPreferences.LANG_FR && overrideLang != BlockerPreferences.LANG_EN) {
            return context
        }
        val locale = Locale.forLanguageTag(overrideLang)
        val config = Configuration(context.resources.configuration)
        config.setLocale(locale)
        return context.createConfigurationContext(config)
    }
}
