package com.raceanime.dayverse.core.net

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import io.ktor.client.statement.request
import io.ktor.http.ContentType
import io.ktor.http.contentLength
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.utils.io.readAvailable
import java.io.File
import java.io.FileOutputStream

data class HttpResponseData(
    val status: Int,
    val body: String,
    val ok: Boolean,
    val finalUrl: String = "",
    val contentType: String = "",
    val error: String? = null
)

data class HttpDownloadResult(
    val ok: Boolean,
    val status: Int = 0,
    val finalUrl: String = "",
    val contentType: String = "",
    val bytesWritten: Long = 0L,
    val error: String? = null
)

expect fun createPlatformHttpClient(): HttpClient

class HttpGateway(
    private val client: HttpClient = createPlatformHttpClient()
) {
    private val cookieJar = mutableMapOf<String, String>()

    fun setCookies(host: String, cookieHeader: String) {
        cookieJar[host.lowercase()] = cookieHeader
    }

    fun getCookies(host: String): String = cookieJar[host.lowercase()].orEmpty()

    suspend fun getText(url: String, headers: Map<String, String> = emptyMap()): HttpResponseData {
        return try {
            val host = url.substringAfter("://", "").substringBefore('/').lowercase()
            val resp = client.get(url) {
                header("User-Agent", headers["User-Agent"] ?: "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36")
                header("Accept", "application/json, text/plain, */*")
                cookieJar[host]?.takeIf { it.isNotBlank() }?.let { header("Cookie", it) }
                headers.forEach { (k, v) -> if (!k.equals("User-Agent", true)) header(k, v) }
            }
            val finalUrl = runCatching { resp.request.url.toString() }.getOrDefault(url)
            val ct = resp.headers["Content-Type"].orEmpty()
            val body = resp.bodyAsText()
            HttpResponseData(
                status = resp.status.value,
                body = body,
                ok = resp.status.isSuccess(),
                finalUrl = finalUrl,
                contentType = ct,
                error = if (!resp.status.isSuccess()) "HTTP ${resp.status.value} (${resp.status.description}) from $finalUrl" else null
            )
        } catch (e: Exception) {
            val msg = "${e::class.simpleName}: ${e.message ?: "Network error"}"
            HttpResponseData(0, "", false, finalUrl = url, contentType = "", error = msg)
        }
    }

    suspend fun getBytes(url: String, headers: Map<String, String> = emptyMap(), maxBytes: Int = 12 * 1024 * 1024): ByteArray? {
        return runCatching {
            val host = url.substringAfter("://", "").substringBefore('/').lowercase()
            val resp = client.get(url) {
                header("User-Agent", headers["User-Agent"] ?: "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36")
                header("Accept", "image/*,*/*;q=0.8")
                cookieJar[host]?.takeIf { it.isNotBlank() }?.let { header("Cookie", it) }
                headers.forEach { (k, v) -> if (!k.equals("User-Agent", true)) header(k, v) }
            }
            if (!resp.status.isSuccess()) return@runCatching null
            val channel = resp.bodyAsChannel()
            val out = java.io.ByteArrayOutputStream()
            val buf = ByteArray(16 * 1024)
            while (!channel.isClosedForRead) {
                val n = channel.readAvailable(buf, 0, buf.size)
                if (n <= 0) break
                if (out.size() + n > maxBytes) return@runCatching null
                out.write(buf, 0, n)
            }
            out.toByteArray()
        }.getOrNull()
    }

    /**
     * Streams a real remote file (`.apk`, `.cs3`, `.jar`, `.js`, `.json`) to [destFile] atomically,
     * reporting byte progress and enforcing [maxBytes]. Deletes partial temp files on any failure.
     */
    suspend fun downloadToFile(
        url: String,
        destFile: File,
        maxBytes: Long = 80L * 1024 * 1024,
        headers: Map<String, String> = emptyMap(),
        onProgress: ((downloaded: Long, total: Long) -> Unit)? = null
    ): HttpDownloadResult {
        val tmp = File(destFile.parentFile ?: File("."), "${destFile.name}.part")
        return try {
            destFile.parentFile?.mkdirs()
            val resp = client.get(url) {
                header("User-Agent", "DayVerse/1.1 (Android; Multi-Engine)")
                headers.forEach { (k, v) -> header(k, v) }
            }
            val finalUrl = runCatching { resp.request.url.toString() }.getOrDefault(url)
            val ct = resp.headers["Content-Type"].orEmpty()
            if (!resp.status.isSuccess()) {
                return HttpDownloadResult(
                    ok = false,
                    status = resp.status.value,
                    finalUrl = finalUrl,
                    contentType = ct,
                    error = "HTTP ${resp.status.value} (${resp.status.description}) downloading $finalUrl"
                )
            }
            val total = resp.contentLength() ?: -1L
            if (total > maxBytes) {
                return HttpDownloadResult(
                    ok = false,
                    status = resp.status.value,
                    finalUrl = finalUrl,
                    contentType = ct,
                    error = "Package too large (${total / (1024 * 1024)} MB > ${maxBytes / (1024 * 1024)} MB limit)"
                )
            }
            val channel = resp.bodyAsChannel()
            val buf = ByteArray(16 * 1024)
            var written = 0L
            FileOutputStream(tmp).use { out ->
                while (!channel.isClosedForRead) {
                    val read = channel.readAvailable(buf, 0, buf.size)
                    if (read <= 0) break
                    written += read
                    if (written > maxBytes) {
                        error("Download exceeded ${maxBytes / (1024 * 1024)} MB limit")
                    }
                    out.write(buf, 0, read)
                    onProgress?.invoke(written, total)
                }
                out.flush()
            }
            if (written <= 0L) {
                tmp.delete()
                return HttpDownloadResult(
                    ok = false,
                    status = resp.status.value,
                    finalUrl = finalUrl,
                    contentType = ct,
                    error = "Server returned an empty file (0 bytes)"
                )
            }
            if (destFile.exists()) destFile.delete()
            if (!tmp.renameTo(destFile)) {
                tmp.copyTo(destFile, overwrite = true)
                tmp.delete()
            }
            HttpDownloadResult(
                ok = true,
                status = resp.status.value,
                finalUrl = finalUrl,
                contentType = ct,
                bytesWritten = written
            )
        } catch (e: Exception) {
            tmp.delete()
            HttpDownloadResult(
                ok = false,
                finalUrl = url,
                error = "${e::class.simpleName}: ${e.message ?: "Download failed"}"
            )
        }
    }

    suspend fun postJson(url: String, jsonBody: String, headers: Map<String, String> = emptyMap()): HttpResponseData {
        return try {
            val resp = client.post(url) {
                header("User-Agent", "DayVerse/1.1")
                contentType(ContentType.Application.Json)
                headers.forEach { (k, v) -> header(k, v) }
                setBody(jsonBody)
            }
            val finalUrl = runCatching { resp.request.url.toString() }.getOrDefault(url)
            HttpResponseData(
                status = resp.status.value,
                body = resp.bodyAsText(),
                ok = resp.status.isSuccess(),
                finalUrl = finalUrl,
                contentType = resp.headers["Content-Type"].orEmpty()
            )
        } catch (e: Exception) {
            HttpResponseData(0, "", false, finalUrl = url, error = "${e::class.simpleName}: ${e.message ?: "Network error"}")
        }
    }
}
