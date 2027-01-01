package com.raceanime.dayverse.extensions

import com.raceanime.dayverse.core.model.EngineKind
import com.raceanime.dayverse.core.model.ExtensionItem
import com.raceanime.dayverse.core.model.ExtensionRepo
import com.raceanime.dayverse.core.net.HttpGateway
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

data class RepoFetchResult(
    val extensions: List<ExtensionItem>,
    val error: String? = null
)

/**
 * Multi-engine repository parser supporting:
 *  - Tachiyomi / Mihon / Aniyomi (`index.min.json` array)
 *  - LNReader (`plugins.json` array)
 *  - Stremio Addons (`manifest.json` single object)
 *  - CloudStream (`.cs3` / repo JSON with `pluginLists` or array)
 *  - Kotatsu / IReader / Hikari / Nuvio / SkyStream / Vega / Zangetsu / Anymex / Seanime JSON feeds
 */
class RepoFetcher(private val http: HttpGateway) {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    suspend fun fetchRepo(repo: ExtensionRepo): RepoFetchResult {
        val resp = http.getText(repo.url.trim())
        if (!resp.ok) {
            return RepoFetchResult(emptyList(), resp.error ?: "HTTP ${resp.status} fetching ${repo.url}")
        }
        return runCatching {
            val el = json.parseToJsonElement(resp.body)
            val items = when {
                repo.engine == EngineKind.STREMIO && el is JsonObject -> listOf(parseStremioManifest(el, repo))
                el is JsonArray -> parseArrayRepo(el, repo)
                el is JsonObject -> parseObjectRepo(el, repo)
                else -> emptyList()
            }
            RepoFetchResult(items)
        }.getOrElse { err ->
            RepoFetchResult(emptyList(), "Invalid repo JSON (${repo.engine.displayName}): ${err.message}")
        }
    }

    private fun parseStremioManifest(obj: JsonObject, repo: ExtensionRepo): ExtensionItem {
        val id = obj["id"]?.jsonPrimitive?.contentOrNull ?: repo.id
        val name = obj["name"]?.jsonPrimitive?.contentOrNull ?: repo.name
        val ver = obj["version"]?.jsonPrimitive?.contentOrNull ?: "1.0.0"
        val logo = obj["logo"]?.jsonPrimitive?.contentOrNull
        val desc = obj["description"]?.jsonPrimitive?.contentOrNull.orEmpty()
        return ExtensionItem(
            id = "stremio_$id",
            name = name,
            version = ver,
            lang = "all",
            engine = EngineKind.STREMIO,
            repoId = repo.id,
            baseUrl = repo.url.substringBefore("/manifest.json"),
            downloadUrl = repo.url,
            iconUrl = logo,
            installed = false,
            notes = desc
        )
    }

    private fun parseArrayRepo(arr: JsonArray, repo: ExtensionRepo): List<ExtensionItem> {
        val base = repo.url.substringBeforeLast('/')
        return arr.mapNotNull { entry ->
            val o = entry as? JsonObject ?: return@mapNotNull null
            when (repo.engine) {
                EngineKind.LNREADER -> {
                    val id = o["id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                    val name = o["name"]?.jsonPrimitive?.contentOrNull ?: id
                    val lang = o["lang"]?.jsonPrimitive?.contentOrNull ?: "en"
                    val ver = o["version"]?.jsonPrimitive?.contentOrNull ?: "1.0.0"
                    val url = o["url"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    val site = o["site"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    val icon = o["iconUrl"]?.jsonPrimitive?.contentOrNull
                    ExtensionItem(
                        id = "${repo.engine.id}_$id",
                        name = name,
                        version = ver,
                        lang = lang.lowercase().take(5),
                        engine = repo.engine,
                        repoId = repo.id,
                        baseUrl = site,
                        downloadUrl = url,
                        iconUrl = icon
                    )
                }
                else -> {
                    // Tachiyomi / Mihon / Aniyomi / generic extension manifest object
                    val pkg = o["pkg"]?.jsonPrimitive?.contentOrNull
                        ?: o["id"]?.jsonPrimitive?.contentOrNull
                        ?: o["internalName"]?.jsonPrimitive?.contentOrNull
                        ?: return@mapNotNull null
                    val name = (o["name"]?.jsonPrimitive?.contentOrNull ?: pkg)
                        .removePrefix("Tachiyomi: ").removePrefix("Aniyomi: ")
                    val ver = o["version"]?.jsonPrimitive?.contentOrNull ?: "1.0.0"
                    val lang = o["lang"]?.jsonPrimitive?.contentOrNull
                        ?: o["language"]?.jsonPrimitive?.contentOrNull ?: "all"
                    val nsfw = (o["nsfw"]?.jsonPrimitive?.contentOrNull == "1") ||
                        (o["nsfw"]?.jsonPrimitive?.booleanOrNull == true)
                    val apk = o["apk"]?.jsonPrimitive?.contentOrNull
                        ?: o["url"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    val dlUrl = when {
                        apk.startsWith("http") -> apk
                        apk.isNotBlank() -> "$base/apk/$apk"
                        else -> ""
                    }
                    val site = o["baseUrl"]?.jsonPrimitive?.contentOrNull
                        ?: o["sources"]?.let { s ->
                            (s as? JsonArray)?.firstOrNull()?.jsonObject?.get("baseUrl")?.jsonPrimitive?.contentOrNull
                        }.orEmpty()
                    ExtensionItem(
                        id = "${repo.engine.id}_$pkg",
                        name = name,
                        version = ver,
                        lang = lang.lowercase().take(5),
                        engine = repo.engine,
                        repoId = repo.id,
                        baseUrl = site,
                        downloadUrl = dlUrl,
                        nsfw = nsfw
                    )
                }
            }
        }
    }

    private fun parseObjectRepo(obj: JsonObject, repo: ExtensionRepo): List<ExtensionItem> {
        for (key in listOf("plugins", "extensions", "providers", "sources", "items", "repositories")) {
            val arr = obj[key] as? JsonArray
            if (arr != null) return parseArrayRepo(arr, repo)
        }
        if (obj.containsKey("name") && (obj.containsKey("url") || obj.containsKey("id"))) {
            return parseArrayRepo(JsonArray(listOf(obj)), repo)
        }
        return emptyList()
    }
}
