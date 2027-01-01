package keiyoushi.utils

import android.content.Context
import android.content.SharedPreferences
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import uy.kohesive.injekt.InjektAppHolder

val jsonInstance: Json = Json {
    ignoreUnknownKeys = true
    isLenient = true
    explicitNulls = false
}

inline fun <reified T> String.parseAs(json: Json = jsonInstance): T =
    json.decodeFromString(this)

inline fun <reified T> Response.parseAs(json: Json = jsonInstance): T =
    use { it.body?.string().orEmpty().parseAs(json) }

inline fun <reified T> T.toJsonString(json: Json = jsonInstance): String =
    json.encodeToString(this)

inline fun <reified T> T.toJsonRequestBody(json: Json = jsonInstance): RequestBody =
    toJsonString(json).toRequestBody("application/json; charset=utf-8".toMediaType())

fun getPreferences(sourceId: Long = 0L): SharedPreferences {
    val ctx = InjektAppHolder.appContext as? Context
        ?: error("Android context unavailable for extension preferences")
    return ctx.getSharedPreferences("source_$sourceId", Context.MODE_PRIVATE)
}
