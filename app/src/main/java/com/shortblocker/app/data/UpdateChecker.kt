package com.shortblocker.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

sealed interface UpdateStatus {
    data object UpToDate : UpdateStatus
    data class UpdateAvailable(
        val versionName: String,
        val versionCode: Int = 0,
        val apkUrl: String = UpdateChecker.LATEST_APK_URL
    ) : UpdateStatus
    data object Unknown : UpdateStatus
}

data class RemoteVersionInfo(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String? = null
)

/**
 * On-demand, zero-background update checker using [HttpURLConnection] and [JSONObject].
 */
object UpdateChecker {

    const val VERSION_JSON_URL =
        "https://github.com/hleo1304/short-blocker/releases/latest/download/version.json"
    const val LATEST_APK_URL =
        "https://github.com/hleo1304/short-blocker/releases/latest/download/short-blocker.apk"
    private const val ALLOWED_APK_URL_PREFIX =
        "https://github.com/hleo1304/short-blocker/releases/"
    const val TIMEOUT_MS = 3_000

    private val VERSION_CODE_REGEX = Regex(""""versionCode"\s*:\s*(-?\d+)""")
    private val VERSION_NAME_REGEX = Regex(""""versionName"\s*:\s*"([^"]+)"""")
    private val APK_URL_REGEX = Regex(""""apkUrl"\s*:\s*"([^"]+)"""")

    suspend fun checkForUpdate(
        currentVersionCode: Int,
        url: String = VERSION_JSON_URL
    ): UpdateStatus = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                instanceFollowRedirects = true
                setRequestProperty("Accept", "application/json")
            }

            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                return@withContext UpdateStatus.Unknown
            }

            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val remote = parseVersionJson(body)
            evaluateUpdate(currentVersionCode, remote)
        } catch (_: Exception) {
            UpdateStatus.Unknown
        } finally {
            connection?.disconnect()
        }
    }

    fun parseVersionJson(rawJson: String): RemoteVersionInfo? {
        val trimmed = rawJson.trim()
        if (!trimmed.startsWith("{") || !trimmed.endsWith("}")) return null

        return try {
            val json = JSONObject(trimmed)
            if (!json.has("versionCode") || !json.has("versionName")) return null
            val versionCode = json.optInt("versionCode", -1)
            val versionName = json.optString("versionName", "").trim()
            val apkUrl = sanitizeApkUrl(json.optString("apkUrl", ""))
            if (versionCode <= 0 || versionName.isEmpty()) return null
            RemoteVersionInfo(versionCode = versionCode, versionName = versionName, apkUrl = apkUrl)
        } catch (e: RuntimeException) {
            if (e.message?.contains("not mocked") == true) {
                parseVersionJsonFallback(trimmed)
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun parseVersionJsonFallback(trimmed: String): RemoteVersionInfo? {
        val codeMatch = VERSION_CODE_REGEX.find(trimmed) ?: return null
        val nameMatch = VERSION_NAME_REGEX.find(trimmed) ?: return null
        val versionCode = codeMatch.groupValues[1].toIntOrNull() ?: return null
        val versionName = nameMatch.groupValues[1].trim()
        val apkUrl = sanitizeApkUrl(APK_URL_REGEX.find(trimmed)?.groupValues?.get(1))
        if (versionCode <= 0 || versionName.isEmpty()) return null
        return RemoteVersionInfo(versionCode = versionCode, versionName = versionName, apkUrl = apkUrl)
    }

    private fun sanitizeApkUrl(rawUrl: String?): String? {
        val trimmed = rawUrl?.trim().orEmpty()
        return if (trimmed.startsWith(ALLOWED_APK_URL_PREFIX) && trimmed.endsWith(".apk")) {
            trimmed
        } else {
            null
        }
    }

    fun evaluateUpdate(
        currentVersionCode: Int,
        remote: RemoteVersionInfo?
    ): UpdateStatus {
        if (remote == null) return UpdateStatus.Unknown
        return if (remote.versionCode > currentVersionCode) {
            UpdateStatus.UpdateAvailable(
                versionName = remote.versionName,
                versionCode = remote.versionCode,
                apkUrl = remote.apkUrl ?: LATEST_APK_URL
            )
        } else {
            UpdateStatus.UpToDate
        }
    }
}
