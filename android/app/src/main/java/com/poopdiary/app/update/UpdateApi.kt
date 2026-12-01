package com.poopdiary.app.update

import android.content.Context
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/** 服务端返回的一条待更新版本 */
data class UpdateInfo(
    val versionName: String,
    val versionCode: Int,
    val changelog: String,
    val fileSize: Long,
    val sha256: String,
    val downloadUrl: String,
    val forceUpdate: Boolean
)

data class AppVersion(val code: Int, val name: String)

/**
 * 更新接口。全部走 HttpURLConnection，不引额外网络库。
 * 文档：https://apps.01iot.top/docs
 */
object UpdateApi {

    private const val BASE = "https://apps.01iot.top"
    private const val TIMEOUT = 10_000

    fun currentVersion(ctx: Context): AppVersion {
        val pi = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pi.longVersionCode.toInt()
        } else {
            @Suppress("DEPRECATION")
            pi.versionCode
        }
        return AppVersion(code, pi.versionName ?: "1.0.0")
    }

    /** 启动时静默调用；有更新返回 UpdateInfo，否则 null（网络异常也返回 null，不打扰用户） */
    suspend fun check(ctx: Context): UpdateInfo? = withContext(Dispatchers.IO) {
        val current = currentVersion(ctx)
        val url = URL("$BASE/api/update/check?packageName=${ctx.packageName}&versionCode=${current.code}")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = TIMEOUT
            readTimeout = TIMEOUT
        }
        try {
            if (conn.responseCode != 200) return@withContext null
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val root = JSONObject(body)
            if (!root.optBoolean("hasUpdate")) return@withContext null
            val l = root.optJSONObject("latest") ?: return@withContext null
            UpdateInfo(
                versionName = l.optString("versionName", "1.0.1"),
                versionCode = l.optInt("versionCode", current.code + 1),
                changelog = l.optString("changelog", ""),
                fileSize = l.optLong("fileSize", 0L),
                sha256 = l.optString("sha256", ""),
                downloadUrl = l.optString("downloadUrl", ""),
                forceUpdate = root.optBoolean("forceUpdate") ||
                    current.code < root.optInt("minSupportedVersionCode", 0)
            )
        } catch (_: Exception) {
            null
        } finally {
            conn.disconnect()
        }
    }

    /** 下载并用 sha256 校验，校验不过直接丢弃 */
    suspend fun download(
        ctx: Context,
        info: UpdateInfo,
        onProgress: (Int) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val out = File(ctx.cacheDir, "update-${info.versionCode}.apk")
            if (out.exists()) out.delete()

            val conn = (URL(info.downloadUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = TIMEOUT
                readTimeout = 30_000
            }
            try {
                if (conn.responseCode != 200) error("下载失败 HTTP ${conn.responseCode}")
                val total = conn.contentLength.toLong().takeIf { it > 0 } ?: info.fileSize
                var read = 0L
                conn.inputStream.use { input ->
                    out.outputStream().use { output ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            val n = input.read(buf)
                            if (n <= 0) break
                            output.write(buf, 0, n)
                            read += n
                            if (total > 0) {
                                onProgress(((read * 100) / total).toInt().coerceIn(0, 100))
                            }
                        }
                    }
                }
            } finally {
                conn.disconnect()
            }

            if (info.sha256.isNotBlank()) {
                val digest = MessageDigest.getInstance("SHA-256")
                out.inputStream().use { s ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = s.read(buf)
                        if (n <= 0) break
                        digest.update(buf, 0, n)
                    }
                }
                val hex = digest.digest().joinToString("") { "%02x".format(it) }
                if (!hex.equals(info.sha256, ignoreCase = true)) {
                    out.delete()
                    error("安装包校验失败，请重试")
                }
            }
            out
        }
    }

    /**
     * 安装/更新上报。每台设备每个版本只报一次，用于后台统计设备与更新分布。
     */
    suspend fun reportInstall(ctx: Context, versionCode: Int, isUpdate: Boolean) =
        withContext(Dispatchers.IO) {
            runCatching {
                val payload = JSONObject().apply {
                    put("packageName", ctx.packageName)
                    put("versionCode", versionCode)
                    put("installType", if (isUpdate) "update" else "install")
                    put("deviceModel", Build.MODEL ?: "unknown")
                    put("osVersion", "Android ${Build.VERSION.RELEASE}")
                }
                val conn = (URL("$BASE/api/analytics/install").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    doOutput = true
                    connectTimeout = TIMEOUT
                    readTimeout = TIMEOUT
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                }
                try {
                    conn.outputStream.use { it.write(payload.toString().toByteArray()) }
                    conn.responseCode
                } finally {
                    conn.disconnect()
                }
            }
        }

    fun formatSize(bytes: Long): String = when {
        bytes <= 0 -> ""
        bytes < 1024 * 1024 -> "${bytes / 1024} KB"
        else -> String.format(java.util.Locale.US, "%.1f MB", bytes / 1024f / 1024f)
    }
}
