package com.shortblocker.app

import com.shortblocker.app.data.BlockerPreferences
import com.shortblocker.app.data.StatsStore
import com.shortblocker.app.data.StatsStoreEditor
import com.shortblocker.app.data.UpdateNotificationManager
import com.shortblocker.app.data.UpdateStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateNotificationTest {

    private class InMemoryStore : StatsStore {
        private val data = LinkedHashMap<String, Any>()

        override fun getInt(key: String, defaultValue: Int): Int =
            (data[key] as? Int) ?: defaultValue

        override fun getLong(key: String, defaultValue: Long): Long =
            (data[key] as? Long) ?: defaultValue

        override fun getString(key: String, defaultValue: String?): String? =
            (data[key] as? String) ?: defaultValue

        override fun allKeys(): Set<String> = data.keys.toSet()

        override fun edit(block: StatsStoreEditor.() -> Unit) {
            val editor = object : StatsStoreEditor {
                override fun putInt(key: String, value: Int) {
                    data[key] = value
                }

                override fun putLong(key: String, value: Long) {
                    data[key] = value
                }

                override fun putString(key: String, value: String) {
                    data[key] = value
                }

                override fun remove(key: String) {
                    data.remove(key)
                }

                override fun clear() {
                    data.clear()
                }
            }
            editor.block()
        }
    }

    @Test
    fun shouldNotifyUpdate_allowsNewerUnnotifiedVersionOnce() {
        val update = UpdateStatus.UpdateAvailable(versionName = "1.0.25", versionCode = 25)

        val decision = UpdateNotificationManager.shouldNotifyUpdate(
            status = update,
            currentVersionCode = 24,
            lastNotifiedVersionCode = 0
        )
        assertEquals(update, decision)

        val duplicate = UpdateNotificationManager.shouldNotifyUpdate(
            status = update,
            currentVersionCode = 24,
            lastNotifiedVersionCode = 25
        )
        assertNull(duplicate)

        val olderNotified = UpdateNotificationManager.shouldNotifyUpdate(
            status = update,
            currentVersionCode = 24,
            lastNotifiedVersionCode = 26
        )
        assertNull(olderNotified)
    }

    @Test
    fun shouldNotifyUpdate_blocksWhenAlreadyInstalledOrNonAvailableStatus() {
        val sameAsInstalled = UpdateStatus.UpdateAvailable(versionName = "1.0.24", versionCode = 24)
        assertNull(
            UpdateNotificationManager.shouldNotifyUpdate(
                status = sameAsInstalled,
                currentVersionCode = 24,
                lastNotifiedVersionCode = 0
            )
        )

        val invalidCode = UpdateStatus.UpdateAvailable(versionName = "1.0.25", versionCode = 0)
        assertNull(
            UpdateNotificationManager.shouldNotifyUpdate(
                status = invalidCode,
                currentVersionCode = 24,
                lastNotifiedVersionCode = 0
            )
        )

        assertNull(
            UpdateNotificationManager.shouldNotifyUpdate(
                status = UpdateStatus.UpToDate,
                currentVersionCode = 24,
                lastNotifiedVersionCode = 0
            )
        )
        assertNull(
            UpdateNotificationManager.shouldNotifyUpdate(
                status = UpdateStatus.Unknown,
                currentVersionCode = 24,
                lastNotifiedVersionCode = 0
            )
        )
    }

    @Test
    fun shouldNotifyUpdate_notifiesAgainWhenNewerReleaseArrives() {
        val v25 = UpdateStatus.UpdateAvailable(versionName = "1.0.25", versionCode = 25)
        val v26 = UpdateStatus.UpdateAvailable(versionName = "1.0.26", versionCode = 26)

        assertNull(
            UpdateNotificationManager.shouldNotifyUpdate(
                status = v25,
                currentVersionCode = 24,
                lastNotifiedVersionCode = 25
            )
        )
        assertEquals(
            v26,
            UpdateNotificationManager.shouldNotifyUpdate(
                status = v26,
                currentVersionCode = 24,
                lastNotifiedVersionCode = 25
            )
        )
    }

    @Test
    fun blockerPreferences_persistsNotificationDeduplicationAndPermissionPromptFlag() {
        val store = InMemoryStore()
        val prefs = BlockerPreferences(store)

        assertEquals(0, prefs.getLastNotifiedUpdateVersionCode())
        assertFalse(prefs.hasRequestedNotificationPermission())

        prefs.setLastNotifiedUpdateVersionCode(25)
        prefs.setNotificationPermissionRequested(true)

        val reloaded = BlockerPreferences(store)
        assertEquals(25, reloaded.getLastNotifiedUpdateVersionCode())
        assertTrue(reloaded.hasRequestedNotificationPermission())

        // Zero or negative values are ignored
        reloaded.setLastNotifiedUpdateVersionCode(0)
        reloaded.setLastNotifiedUpdateVersionCode(-4)
        assertEquals(25, reloaded.getLastNotifiedUpdateVersionCode())
    }
}
