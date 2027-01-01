package com.lagradost.nicehttp

import com.google.gson.Gson
import okhttp3.FormBody
import okhttp3.Headers
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

interface ResponseParser {
    fun <T> parse(text: String, kClass: Class<T>): T
}

open class NiceResponse(val okhttpResponse: Response) {
    val code: Int get() = okhttpResponse.code
    val url: String get() = okhttpResponse.request.url.toString()
    val text: String by lazy { runCatching { okhttpResponse.body?.string().orEmpty() }.getOrDefault("") }
    val document: Document by lazy { Jsoup.parse(text, url) }
    val headers: Headers get() = okhttpResponse.headers
    val isSuccessful: Boolean get() = okhttpResponse.isSuccessful

    inline fun <reified T> parsed(): T = Gson().fromJson(text, T::class.java)
    inline fun <reified T> parsedSafe(): T? = runCatching { Gson().fromJson(text, T::class.java) }.getOrNull()
}

open class Requests(
    val baseClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()
) {
    suspend fun get(
        url: String,
        headers: Map<String, String> = emptyMap(),
        referer: String? = null,
        params: Map<String, String> = emptyMap(),
        verify: Boolean = true
    ): NiceResponse {
        val fullUrl = if (params.isEmpty()) url else {
            val sep = if (url.contains('?')) "&" else "?"
            url + sep + params.entries.joinToString("&") {
                "${URLEncoder.encode(it.key, "UTF-8")}=${URLEncoder.encode(it.value, "UTF-8")}"
            }
        }
        val rb = Request.Builder().url(fullUrl)
            .header("User-Agent", headers["User-Agent"] ?: "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/126.0 Mobile Safari/537.36")
        if (!referer.isNullOrBlank()) rb.header("Referer", referer)
        headers.forEach { (k, v) -> rb.header(k, v) }
        return NiceResponse(baseClient.newCall(rb.build()).execute())
    }

    suspend fun post(
        url: String,
        headers: Map<String, String> = emptyMap(),
        referer: String? = null,
        data: Map<String, String> = emptyMap()
    ): NiceResponse {
        val form = FormBody.Builder().apply {
            data.forEach { (k, v) -> add(k, v) }
        }.build()
        val rb = Request.Builder().url(url).post(form)
            .header("User-Agent", headers["User-Agent"] ?: "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/126.0 Mobile Safari/537.36")
        if (!referer.isNullOrBlank()) rb.header("Referer", referer)
        headers.forEach { (k, v) -> rb.header(k, v) }
        return NiceResponse(baseClient.newCall(rb.build()).execute())
    }
}
