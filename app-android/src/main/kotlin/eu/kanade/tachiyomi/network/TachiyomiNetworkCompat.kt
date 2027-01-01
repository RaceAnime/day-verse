package eu.kanade.tachiyomi.network

import okhttp3.CacheControl
import okhttp3.Headers
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.Response
import java.util.concurrent.TimeUnit

class NetworkHelper {
    val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    val cloudflareClient: OkHttpClient get() = client
}

private val defaultCache = CacheControl.Builder().maxAge(10, TimeUnit.MINUTES).build()

@JvmOverloads
fun GET(url: String, headers: Headers = Headers.Builder().build(), cache: CacheControl = defaultCache): Request =
    Request.Builder().url(url).headers(headers).cacheControl(cache).build()

@JvmOverloads
fun POST(
    url: String,
    headers: Headers = Headers.Builder().build(),
    body: RequestBody,
    cache: CacheControl = defaultCache
): Request = Request.Builder().url(url).headers(headers).post(body).cacheControl(cache).build()

fun okhttp3.Call.awaitSuccess(): Response = execute()
fun okhttp3.Call.await(): Response = execute()
