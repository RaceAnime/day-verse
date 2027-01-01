package com.raceanime.dayverse.core.net

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess

data class HttpResponseData(
    val status: Int,
    val body: String,
    val ok: Boolean,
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
                header("User-Agent", "DayVerse/1.0")
                cookieJar[host]?.takeIf { it.isNotBlank() }?.let { header("Cookie", it) }
                headers.forEach { (k, v) -> header(k, v) }
            }
            HttpResponseData(resp.status.value, resp.bodyAsText(), resp.status.isSuccess())
        } catch (e: Exception) {
            HttpResponseData(0, "", false, e.message ?: "Network error")
        }
    }

    suspend fun postJson(url: String, jsonBody: String, headers: Map<String, String> = emptyMap()): HttpResponseData {
        return try {
            val resp = client.post(url) {
                header("User-Agent", "DayVerse/1.0")
                contentType(ContentType.Application.Json)
                headers.forEach { (k, v) -> header(k, v) }
                setBody(jsonBody)
            }
            HttpResponseData(resp.status.value, resp.bodyAsText(), resp.status.isSuccess())
        } catch (e: Exception) {
            HttpResponseData(0, "", false, e.message ?: "Network error")
        }
    }
}
