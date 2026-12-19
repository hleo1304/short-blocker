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
        val apkUrl: String = UpdateChecker.LATEST_APK_URL,
        val changelog: String? = null
    ) : UpdateStatus
    data object Unknown : UpdateStatus
}

data class RemoteVersionInfo(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String? = null,
    val changelog: String? = null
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
    private val CHANGELOG_REGEX = Regex(""""changelog"\s*:\s*"((?:\\.|[^"\\])*)"""")

    suspend fun checkForUpdate(
        currentVersionCode: Int,
        url: String = VERSION_JSON_URL
    ): UpdateStatus = evaluateUpdate(currentVersionCode, fetchVersionInfo(url))

    suspend fun fetchVersionInfo(
        url: String = VERSION_JSON_URL
    ): RemoteVersionInfo? = withContext(Dispatchers.IO) {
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
                return@withContext null
            }

            val body = connection.inputStream.bufferedReader().use { it.readText() }
            parseVersionJson(body)
        } catch (_: Exception) {
            null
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
            val rawChangelog = if (json.isNull("changelog")) null else json.optString("changelog", "")
            val changelog = sanitizeChangelog(rawChangelog)
            if (versionCode <= 0 || versionName.isEmpty()) return null
            RemoteVersionInfo(
                versionCode = versionCode,
                versionName = versionName,
                apkUrl = apkUrl,
                changelog = changelog
            )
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
        val rawChangelog = CHANGELOG_REGEX.find(trimmed)?.groupValues?.get(1)?.let(::unescapeJsonString)
        val changelog = sanitizeChangelog(rawChangelog)
        if (versionCode <= 0 || versionName.isEmpty()) return null
        return RemoteVersionInfo(
            versionCode = versionCode,
            versionName = versionName,
            apkUrl = apkUrl,
            changelog = changelog
        )
    }

    private fun sanitizeChangelog(raw: String?): String? =
        raw?.trim()?.takeIf { it.isNotEmpty() }

    private fun unescapeJsonString(raw: String): String {
        if (!raw.contains('\\')) return raw
        val out = StringBuilder(raw.length)
        var i = 0
        while (i < raw.length) {
            val c = raw[i]
            if (c == '\\' && i + 1 < raw.length) {
                when (val next = raw[i + 1]) {
                    'n' -> out.append('\n')
                    'r' -> out.append('\r')
                    't' -> out.append('\t')
                    '"' -> out.append('"')
                    '\\' -> out.append('\\')
                    '/' -> out.append('/')
                    else -> out.append(next)
                }
                i += 2
            } else {
                out.append(c)
                i++
            }
        }
        return out.toString()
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
                apkUrl = remote.apkUrl ?: LATEST_APK_URL,
                changelog = remote.changelog
            )
        } else {
            UpdateStatus.UpToDate
        }
    }
}
