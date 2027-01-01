package eu.kanade.tachiyomi.network

import android.content.Context
import okhttp3.CacheControl
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.Headers
import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

class SimpleMemoryCookieJar : CookieJar {
    private val store = ConcurrentHashMap<String, MutableList<Cookie>>()
    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        val list = store.computeIfAbsent(url.host) { mutableListOf() }
        synchronized(list) {
            cookies.forEach { c ->
                list.removeAll { it.name == c.name && it.path == c.path }
                list.add(c)
            }
        }
    }
    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val list = store[url.host] ?: return emptyList()
        return synchronized(list) { list.toList() }
    }
}

class NetworkHelper(val context: Context? = null) {
    val cookieJar: CookieJar = SimpleMemoryCookieJar()

    val client: OkHttpClient = OkHttpClient.Builder()
        .cookieJar(cookieJar)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    val cloudflareClient: OkHttpClient get() = client

    fun defaultUserAgentProvider(): String =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
}

private val defaultCache = CacheControl.Builder().maxAge(10, TimeUnit.MINUTES).build()

@JvmOverloads
fun GET(url: String, headers: Headers = Headers.Builder().build(), cache: CacheControl = defaultCache): Request =
    Request.Builder().url(url).headers(headers).cacheControl(cache).build()

@JvmOverloads
fun GET(url: HttpUrl, headers: Headers = Headers.Builder().build(), cache: CacheControl = defaultCache): Request =
    Request.Builder().url(url).headers(headers).cacheControl(cache).build()

@JvmOverloads
fun POST(
    url: String,
    headers: Headers = Headers.Builder().build(),
    body: RequestBody,
    cache: CacheControl = defaultCache
): Request = Request.Builder().url(url).headers(headers).post(body).cacheControl(cache).build()

@JvmOverloads
fun POST(
    url: HttpUrl,
    headers: Headers = Headers.Builder().build(),
    body: RequestBody,
    cache: CacheControl = defaultCache
): Request = Request.Builder().url(url).headers(headers).post(body).cacheControl(cache).build()

fun okhttp3.Call.awaitSuccess(): Response {
    val resp = execute()
    if (!resp.isSuccessful) {
        resp.close()
        throw IOException("HTTP error ${resp.code}")
    }
    return resp
}

fun okhttp3.Call.await(): Response = execute()

fun OkHttpClient.Builder.rateLimit(
    permits: Int,
    period: Long = 1,
    unit: TimeUnit = TimeUnit.SECONDS
): OkHttpClient.Builder = addInterceptor(RateLimitInterceptor(permits, period, unit))

class RateLimitInterceptor(
    private val permits: Int = 5,
    private val period: Long = 1,
    private val unit: TimeUnit = TimeUnit.SECONDS
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response = chain.proceed(chain.request())
}
