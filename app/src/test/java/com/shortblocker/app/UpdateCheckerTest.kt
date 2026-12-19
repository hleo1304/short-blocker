package com.shortblocker.app

import com.shortblocker.app.data.RemoteVersionInfo
import com.shortblocker.app.data.UpdateChecker
import com.shortblocker.app.data.UpdateStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UpdateCheckerTest {

    @Test
    fun parseVersionJson_parsesValidPayload() {
        val raw = """{"versionCode": 42, "versionName": "1.0.42"}"""
        val parsed = UpdateChecker.parseVersionJson(raw)
        assertEquals(RemoteVersionInfo(versionCode = 42, versionName = "1.0.42"), parsed)
    }

    @Test
    fun parseVersionJson_handlesWhitespaceAndExtraFields() {
        val raw = """
            {
              "versionCode": 7,
              "versionName": "1.0.7",
              "notes": "ignored"
            }
        """.trimIndent()
        val parsed = UpdateChecker.parseVersionJson(raw)
        assertEquals(RemoteVersionInfo(versionCode = 7, versionName = "1.0.7"), parsed)
    }

    @Test
    fun parseVersionJson_rejectsInvalidOrIncompletePayloads() {
        assertNull(UpdateChecker.parseVersionJson(""))
        assertNull(UpdateChecker.parseVersionJson("not json"))
        assertNull(UpdateChecker.parseVersionJson("""{"versionCode": 0, "versionName": "1.0.0"}"""))
        assertNull(UpdateChecker.parseVersionJson("""{"versionCode": -3, "versionName": "1.0.0"}"""))
        assertNull(UpdateChecker.parseVersionJson("""{"versionCode": 5, "versionName": "   "}"""))
        assertNull(UpdateChecker.parseVersionJson("""{"versionCode": 5}"""))
        assertNull(UpdateChecker.parseVersionJson("""{"versionName": "1.0.5"}"""))
    }

    @Test
    fun evaluateUpdate_comparesVersionCodesCorrectly() {
        val remote = RemoteVersionInfo(versionCode = 12, versionName = "1.0.12")

        assertEquals(
            UpdateStatus.UpdateAvailable(versionName = "1.0.12", versionCode = 12),
            UpdateChecker.evaluateUpdate(currentVersionCode = 11, remote = remote)
        )
        assertEquals(
            UpdateStatus.UpToDate,
            UpdateChecker.evaluateUpdate(currentVersionCode = 12, remote = remote)
        )
        assertEquals(
            UpdateStatus.UpToDate,
            UpdateChecker.evaluateUpdate(currentVersionCode = 15, remote = remote)
        )
        assertEquals(
            UpdateStatus.Unknown,
            UpdateChecker.evaluateUpdate(currentVersionCode = 12, remote = null)
        )
    }

    @Test
    fun parseVersionJson_parsesOptionalChangelogAndPropagatesIt() {
        val raw = """{"versionCode": 15, "versionName": "1.1.0", "changelog": "- First item\n- \"Second\" item"}"""
        val parsed = UpdateChecker.parseVersionJson(raw)
        assertEquals(
            RemoteVersionInfo(
                versionCode = 15,
                versionName = "1.1.0",
                changelog = "- First item\n- \"Second\" item"
            ),
            parsed
        )

        assertEquals(
            UpdateStatus.UpdateAvailable(
                versionName = "1.1.0",
                versionCode = 15,
                changelog = "- First item\n- \"Second\" item"
            ),
            UpdateChecker.evaluateUpdate(currentVersionCode = 14, remote = parsed)
        )
        assertEquals(
            UpdateStatus.UpToDate,
            UpdateChecker.evaluateUpdate(currentVersionCode = 15, remote = parsed)
        )
    }

    @Test
    fun parseVersionJson_ignoresBlankOrNullChangelog() {
        val blank = """{"versionCode": 15, "versionName": "1.1.0", "changelog": "   "}"""
        val nullVal = """{"versionCode": 15, "versionName": "1.1.0", "changelog": null}"""
        assertNull(UpdateChecker.parseVersionJson(blank)?.changelog)
        assertNull(UpdateChecker.parseVersionJson(nullVal)?.changelog)
    }
}
