package com.shortblocker.app.data

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.shortblocker.app.BuildConfig

class UpdateCheckWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val status = UpdateChecker.checkForUpdate(BuildConfig.VERSION_CODE)
        val preferences = BlockerPreferences(applicationContext)
        val updateToNotify = UpdateNotificationManager.shouldNotifyUpdate(
            status = status,
            currentVersionCode = BuildConfig.VERSION_CODE,
            lastNotifiedVersionCode = preferences.getLastNotifiedUpdateVersionCode()
        )

        if (updateToNotify != null) {
            val posted = UpdateNotificationManager.notifyUpdateAvailableIfAllowed(
                context = applicationContext,
                update = updateToNotify
            )
            if (posted) {
                preferences.setLastNotifiedUpdateVersionCode(updateToNotify.versionCode)
            }
        }

        return Result.success()
    }
}
