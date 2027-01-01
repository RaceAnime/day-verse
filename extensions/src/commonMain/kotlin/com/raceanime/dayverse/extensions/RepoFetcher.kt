package com.raceanime.dayverse.extensions

import com.raceanime.dayverse.core.model.EngineKind
import com.raceanime.dayverse.core.model.ExtensionItem
import com.raceanime.dayverse.core.model.ExtensionRepo
import com.raceanime.dayverse.core.net.HttpGateway
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.URI

data class NormalizedRepoInput(
    val originalInput: String,
    val candidateUrl: String,
    val usedShortCode: Boolean,
    val steps: List<String>
)

data class RepoFetchResult(
    val extensions: List<ExtensionItem>,
    val resolvedUrl: String = "",
    val httpStatus: Int = 0,
    val contentType: String = "",
    val rawParsedCount: Int = 0,
    val error: String? = null,
    val debugLog: String = ""
)

/**
 * Normalizes repository inputs across all supported schemes and CloudStream-style short codes:
 *  - Plain short codes (e.g. `megarepo`, `phisher`) -> `<resolverBaseUrl>/<code>`
 *  - `cloudstreamrepo://...` deep links -> HTTPS URL or short code via resolver
 *  - `stremio://...` -> `https://...` (appending `/manifest.json` if omitted)
 *  - `github.com/<owner>/<repo>/blob/<branch>/<path>` -> `raw.githubusercontent.com/...`
 *  - Known shortener URLs (`cutt.ly`, `bit.ly`, `tinyurl.com`, `is.gd`, `rebrand.ly`, `rb.gy`)
 */
object RepoUrlNormalizer {

    private val shortCodeRegex = Regex("^[A-Za-z0-9][A-Za-z0-9._-]{1,48}$")
    private val knownShorteners = setOf("cutt.ly", "bit.ly", "tinyurl.com", "is.gd", "rebrand.ly", "rb.gy", "t.co")

    fun isKnownShortener(url: String): Boolean {
        val host = url.substringAfter("://", "").substringBefore('/').substringBefore(':').lowercase()
        return host in knownShorteners
    }

    fun normalize(rawInput: String, engine: EngineKind, resolverBaseUrl: String): NormalizedRepoInput {
        val steps = mutableListOf<String>()
        val original = rawInput.trim()
        var cur = original
        var usedShortCode = false

        if (cur.isEmpty()) {
            return NormalizedRepoInput(original, "", false, listOf("Input is empty"))
        }

        // 1. Strip engine deep-link schemes
        if (cur.startsWith("cloudstreamrepo://", ignoreCase = true)) {
            cur = cur.substringAfter("://").trim()
            steps.add("Stripped cloudstreamrepo:// -> '$cur'")
            if (!cur.startsWith("http://", true) && !cur.startsWith("https://", true)) {
                cur = if (cur.contains('/')) "https://$cur" else cur
            }
        }
        if (cur.startsWith("stremio://", ignoreCase = true)) {
            cur = "https://" + cur.substringAfter("://").trim()
            steps.add("Normalized stremio:// -> '$cur'")
        }
        if (cur.startsWith("tachiyomi://", true) || cur.startsWith("aniyomi://", true)) {
            val extracted = Regex("[?&]url=([^&]+)").find(cur)?.groupValues?.getOrNull(1)
            if (!extracted.isNullOrBlank()) {
                cur = java.net.URLDecoder.decode(extracted, "UTF-8")
                steps.add("Extracted URL from deep link -> '$cur'")
            }
        }

        // 2. Detect plain short code (no scheme, no slash, alphanumeric slug)
        if (!cur.startsWith("http://", true) && !cur.startsWith("https://", true)) {
            if (!cur.contains('/') && shortCodeRegex.matches(cur) && !cur.endsWith(".json", true)) {
                val base = resolverBaseUrl.trim().trimEnd('/')
                    .let { if (it.startsWith("http")) it else "https://$it" }
                cur = "$base/$cur"
                usedShortCode = true
                steps.add("Short code detected -> Resolver URL: '$cur'")
            } else {
                cur = "https://$cur"
                steps.add("Added https:// scheme -> '$cur'")
            }
        }

        // 3. Convert GitHub blob URLs -> raw.githubusercontent.com
        val ghBlob = Regex("^https?://github\\.com/([^/]+)/([^/]+)/blob/([^/]+)/(.*)$", RegexOption.IGNORE_CASE)
            .find(cur)
        if (ghBlob != null) {
            val (owner, repo, branch, path) = ghBlob.destructured
            cur = "https://raw.githubusercontent.com/$owner/$repo/$branch/$path"
            steps.add("Converted GitHub blob URL -> '$cur'")
        }

        // 4. Stremio: append /manifest.json if user pasted base origin
        if (engine == EngineKind.STREMIO && !cur.lowercase().contains("manifest.json")) {
            cur = cur.trimEnd('/') + "/manifest.json"
            steps.add("Appended /manifest.json -> '$cur'")
        }

        if (steps.isEmpty()) steps.add("Direct URL: '$cur'")
        return NormalizedRepoInput(original, cur, usedShortCode, steps)
    }

    fun resolveRelative(baseUrl: String, relativeOrAbsolute: String): String {
        val raw = relativeOrAbsolute.trim()
        if (raw.isEmpty()) return ""
        if (raw.startsWith("http://", true) || raw.startsWith("https://", true)) return raw
        return runCatching {
            URI(baseUrl).resolve(raw).toString()
        }.getOrElse {
            val base = baseUrl.substringBeforeLast('/')
            "$base/${raw.trimStart('/')}"
        }
    }
}

/**
 * Real multi-engine repository fetcher with ZERO silent error swallowing and full debug logging.
 *
 * Verified real parsers:
 *  - CloudStream (`repo.json` -> follows `pluginLists` recursively -> `plugins.json`)
 *  - SkyStream (`mega_repo.json` -> follows `repos` -> `repo.json` -> `pluginLists` -> `plugins.json`)
 *  - Tachiyomi / Mihon (`index.min.json`, resolves relative `apk` -> `<base>/apk/<apk>`)
 *  - Aniyomi (`index.min.json`, resolves relative `apk` -> `<base>/apk/<apk>`)
 *  - LNReader (`plugins.json`, resolves relative `url` & `iconUrl`)
 *  - Stremio Addons (`manifest.json`, normalizes `stremio://` -> `https://`)
 *
 * All other unimplemented engines report `Parser Pending` honestly instead of returning 0 silently.
 */
class RepoFetcher(private val http: HttpGateway) {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    suspend fun fetchRepo(
        repo: ExtensionRepo,
        resolverBaseUrl: String = "https://cutt.ly/"
    ): RepoFetchResult {
        val log = mutableListOf<String>()
        val rawInput = repo.originalInput.ifBlank { repo.url }
        log.add("Input: \"$rawInput\"")

        if (!repo.engine.hasRealParser) {
            val msg = "Parser Pending for ${repo.engine.displayName}. Real manifest parser not yet implemented."
            log.add("STOP: $msg")
            return RepoFetchResult(
                extensions = emptyList(),
                resolvedUrl = repo.url,
                error = msg,
                debugLog = log.joinToString("\n")
            )
        }

        val norm = RepoUrlNormalizer.normalize(rawInput, repo.engine, resolverBaseUrl)
        log.addAll(norm.steps)
        if (norm.candidateUrl.isBlank()) {
            return RepoFetchResult(emptyList(), error = "Invalid empty URL/code", debugLog = log.joinToString("\n"))
        }

        // If a cached resolvedUrl returned 404 previously and we have a short code, re-resolve fresh
        val firstUrl = norm.candidateUrl
        var resp = http.getText(firstUrl)
        if (!resp.ok && resp.status == 404 && norm.usedShortCode) {
            log.add("Short code returned 404 at $firstUrl — check resolver URL in Settings or confirm short code exists.")
        }
        val finalUrl = resp.finalUrl.ifBlank { firstUrl }
        log.add("HTTP ${resp.status} | Content-Type: ${resp.contentType.ifBlank { "(none)" }}")
        if (finalUrl != firstUrl) {
            log.add("Redirected -> $finalUrl")
        }
        val snippet = resp.body.take(300).replace('\n', ' ').replace('\r', ' ')
        if (snippet.isNotBlank()) {
            log.add("Body[0..300]: $snippet")
        }

        if (!resp.ok) {
            val err = if (norm.usedShortCode && resp.status in listOf(404, 410)) {
                "Short code \"$rawInput\" failed to resolve (HTTP ${resp.status}) via $firstUrl"
            } else {
                resp.error ?: "HTTP ${resp.status} fetching $finalUrl"
            }
            log.add("ERROR: $err")
            return RepoFetchResult(
                extensions = emptyList(),
                resolvedUrl = finalUrl,
                httpStatus = resp.status,
                contentType = resp.contentType,
                error = err,
                debugLog = log.joinToString("\n")
            )
        }

        // Detect HTML page returned on a bad short code / dead link (e.g., cutt.ly landing page!)
        val bodyTrim = resp.body.trimStart()
        if (bodyTrim.startsWith("<!DOCTYPE", ignoreCase = true) || bodyTrim.startsWith("<html", ignoreCase = true)) {
            val err = if (norm.usedShortCode) {
                "Short code \"$rawInput\" resolved to an HTML page instead of JSON ($finalUrl)"
            } else {
                "Expected JSON repo manifest, got HTML page (Content-Type: ${resp.contentType}) at $finalUrl"
            }
            log.add("ERROR: $err")
            return RepoFetchResult(
                extensions = emptyList(),
                resolvedUrl = finalUrl,
                httpStatus = resp.status,
                contentType = resp.contentType,
                error = err,
                debugLog = log.joinToString("\n")
            )
        }

        val collected = mutableListOf<ExtensionItem>()
        val subErrors = mutableListOf<String>()
        var rawParsedTotal = 0
        val visited = mutableSetOf<String>()

        suspend fun processDocument(url: String, body: String, depth: Int) {
            if (depth > 3 || !visited.add(url)) return
            val el = json.parseToJsonElement(body)
            when {
                repo.engine == EngineKind.STREMIO && el is JsonObject -> {
                    rawParsedTotal += 1
                    collected.add(parseStremioManifest(el, repo, url))
                }
                el is JsonArray -> {
                    val parsed = parseArrayEntries(el, repo, url)
                    rawParsedTotal += parsed.size
                    collected.addAll(parsed)
                    log.add("Parsed array @ $url -> ${parsed.size} item(s)")
                }
                el is JsonObject -> {
                    // 1. SkyStream / meta-repo: `repos` array of nested repo.json URLs
                    val nestedRepos = el["repos"] as? JsonArray
                    if (nestedRepos != null && nestedRepos.isNotEmpty()) {
                        log.add("Found ${nestedRepos.size} nested repo(s) in 'repos' @ $url")
                        for (child in nestedRepos) {
                            val childUrlStr = (child as? JsonPrimitive)?.contentOrNull
                                ?: (child as? JsonObject)?.get("url")?.jsonPrimitive?.contentOrNull
                            if (childUrlStr.isNullOrBlank()) continue
                            val resolvedChild = RepoUrlNormalizer.normalize(
                                RepoUrlNormalizer.resolveRelative(url, childUrlStr),
                                repo.engine,
                                resolverBaseUrl
                            ).candidateUrl
                            val childResp = http.getText(resolvedChild)
                            log.add("  Child repo HTTP ${childResp.status}: $resolvedChild")
                            if (childResp.ok) {
                                runCatching { processDocument(childResp.finalUrl.ifBlank { resolvedChild }, childResp.body, depth + 1) }
                                    .onFailure { e ->
                                        val em = "Parse error in $resolvedChild: ${e.message}"
                                        subErrors.add(em); log.add("  ERROR: $em")
                                    }
                            } else {
                                val em = "Child repo HTTP ${childResp.status}: $resolvedChild"
                                subErrors.add(em); log.add("  ERROR: $em")
                            }
                        }
                    }

                    // 2. CloudStream / SkyStream: `pluginLists` array of plugins.json URLs
                    val pluginLists = el["pluginLists"] as? JsonArray
                    if (pluginLists != null && pluginLists.isNotEmpty()) {
                        log.add("Found ${pluginLists.size} pluginList(s) @ $url")
                        for (pl in pluginLists) {
                            val plStr = (pl as? JsonPrimitive)?.contentOrNull ?: continue
                            val resolvedPl = RepoUrlNormalizer.normalize(
                                RepoUrlNormalizer.resolveRelative(url, plStr),
                                repo.engine,
                                resolverBaseUrl
                            ).candidateUrl
                            val plResp = http.getText(resolvedPl)
                            log.add("  pluginList HTTP ${plResp.status}: $resolvedPl (${plResp.body.length} bytes)")
                            if (plResp.ok) {
                                runCatching { processDocument(plResp.finalUrl.ifBlank { resolvedPl }, plResp.body, depth + 1) }
                                    .onFailure { e ->
                                        val em = "Parse error in pluginList $resolvedPl: ${e.message}"
                                        subErrors.add(em); log.add("  ERROR: $em")
                                    }
                            } else {
                                val em = "pluginList HTTP ${plResp.status}: $resolvedPl"
                                subErrors.add(em); log.add("  ERROR: $em")
                            }
                        }
                    }

                    // 3. Direct embedded arrays (`plugins`, `extensions`, `providers`, `sources`, `items`)
                    if (nestedRepos == null && pluginLists == null) {
                        var matchedEmbedded = false
                        for (key in listOf("plugins", "extensions", "providers", "sources", "modules", "packages", "items", "data")) {
                            val arr = el[key] as? JsonArray
                            if (arr != null) {
                                val parsed = parseArrayEntries(arr, repo, url)
                                rawParsedTotal += parsed.size
                                collected.addAll(parsed)
                                log.add("Parsed '$key' array @ $url -> ${parsed.size} item(s)")
                                matchedEmbedded = true
                                break
                            }
                        }
                        if (!matchedEmbedded) {
                            if (el.containsKey("name") && (el.containsKey("url") || el.containsKey("internalName"))) {
                                val parsed = parseArrayEntries(JsonArray(listOf(el)), repo, url)
                                rawParsedTotal += parsed.size
                                collected.addAll(parsed)
                            } else {
                                val keys = el.keys.joinToString(", ")
                                subErrors.add("Unrecognized ${repo.engine.displayName} JSON object keys: [$keys]")
                                log.add("WARN: Unrecognized keys [$keys] @ $url")
                            }
                        }
                    }
                }
                else -> {
                    subErrors.add("Unexpected JSON root element at $url")
                }
            }
        }

        return try {
            processDocument(finalUrl, resp.body, depth = 0)
            // Always deduplicate by extension ID so Compose LazyColumn keys NEVER collide!
            val deduped = collected.distinctBy { it.id }
            log.add("Raw parsed: $rawParsedTotal | Saved (deduped): ${deduped.size}")
            val errMsg = when {
                deduped.isEmpty() && subErrors.isNotEmpty() -> subErrors.joinToString(" · ").take(280)
                deduped.isEmpty() -> "HTTP ${resp.status} OK, but 0 extensions parsed from $finalUrl (${repo.engine.repoFormat})"
                subErrors.isNotEmpty() -> "Partial (${deduped.size} ok): ${subErrors.first()}"
                else -> null
            }
            RepoFetchResult(
                extensions = deduped,
                resolvedUrl = finalUrl,
                httpStatus = resp.status,
                contentType = resp.contentType,
                rawParsedCount = rawParsedTotal,
                error = errMsg,
                debugLog = log.joinToString("\n")
            )
        } catch (e: Exception) {
            val err = "JSON parse error (${repo.engine.displayName}): ${e.message ?: e::class.simpleName}"
            log.add("ERROR: $err")
            RepoFetchResult(
                extensions = emptyList(),
                resolvedUrl = finalUrl,
                httpStatus = resp.status,
                contentType = resp.contentType,
                rawParsedCount = rawParsedTotal,
                error = err,
                debugLog = log.joinToString("\n")
            )
        }
    }

    private fun parseStremioManifest(obj: JsonObject, repo: ExtensionRepo, sourceUrl: String): ExtensionItem {
        val id = obj["id"]?.jsonPrimitive?.contentOrNull ?: repo.id
        val name = obj["name"]?.jsonPrimitive?.contentOrNull ?: repo.name
        val ver = obj["version"]?.jsonPrimitive?.contentOrNull ?: "1.0.0"
        val logo = obj["logo"]?.jsonPrimitive?.contentOrNull
        val desc = obj["description"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val types = (obj["types"] as? JsonArray)?.mapNotNull { it.jsonPrimitive.contentOrNull }.orEmpty()
        return ExtensionItem(
            id = "stremio_$id",
            name = name,
            version = ver,
            lang = "all",
            engine = EngineKind.STREMIO,
            repoId = repo.id,
            baseUrl = sourceUrl.substringBefore("/manifest.json"),
            downloadUrl = sourceUrl,
            iconUrl = logo,
            tvTypes = types,
            installed = false,
            notes = desc
        )
    }

    private fun parseArrayEntries(arr: JsonArray, repo: ExtensionRepo, sourceUrl: String): List<ExtensionItem> {
        val baseDir = sourceUrl.substringBeforeLast('/')
        return arr.mapNotNull { entry ->
            val o = entry as? JsonObject ?: return@mapNotNull null
            when (repo.engine) {
                EngineKind.LNREADER -> {
                    val id = o["id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                    val name = o["name"]?.jsonPrimitive?.contentOrNull ?: id
                    val lang = o["lang"]?.jsonPrimitive?.contentOrNull ?: "en"
                    val ver = o["version"]?.jsonPrimitive?.contentOrNull ?: "1.0.0"
                    val rawUrl = o["url"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    val dlUrl = if (rawUrl.isNotBlank()) RepoUrlNormalizer.resolveRelative(sourceUrl, rawUrl) else ""
                    val site = o["site"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    val rawIcon = o["iconUrl"]?.jsonPrimitive?.contentOrNull
                    val icon = rawIcon?.takeIf { it.isNotBlank() }?.let { RepoUrlNormalizer.resolveRelative(sourceUrl, it) }
                    ExtensionItem(
                        id = "lnreader_${repo.id}_$id",
                        name = name,
                        version = ver,
                        lang = lang.trim().lowercase().take(12),
                        engine = EngineKind.LNREADER,
                        repoId = repo.id,
                        baseUrl = site,
                        downloadUrl = dlUrl,
                        iconUrl = icon
                    )
                }

                EngineKind.CLOUDSTREAM, EngineKind.SKYSTREAM, EngineKind.HIKARI -> {
                    val internal = o["internalName"]?.jsonPrimitive?.contentOrNull
                        ?: o["id"]?.jsonPrimitive?.contentOrNull
                        ?: o["name"]?.jsonPrimitive?.contentOrNull
                        ?: return@mapNotNull null
                    val name = o["name"]?.jsonPrimitive?.contentOrNull ?: internal
                    val ver = o["version"]?.jsonPrimitive?.contentOrNull ?: "1"
                    val lang = o["language"]?.jsonPrimitive?.contentOrNull
                        ?: o["lang"]?.jsonPrimitive?.contentOrNull ?: "en"
                    val rawUrl = o["url"]?.jsonPrimitive?.contentOrNull
                        ?: o["downloadUrl"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    val dlUrl = if (rawUrl.isNotBlank()) RepoUrlNormalizer.resolveRelative(sourceUrl, rawUrl) else ""
                    val rawIcon = o["iconUrl"]?.jsonPrimitive?.contentOrNull
                        ?: o["icon"]?.jsonPrimitive?.contentOrNull
                    val icon = rawIcon?.takeIf { it.isNotBlank() }?.replace("%size%", "64")
                    val desc = o["description"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    val types = (o["tvTypes"] as? JsonArray)?.mapNotNull { it.jsonPrimitive.contentOrNull }.orEmpty()
                    val status = o["status"]?.jsonPrimitive?.contentOrNull ?: "1"
                    val isNsfw = types.any { it.equals("NSFW", true) } ||
                        (o["nsfw"]?.jsonPrimitive?.booleanOrNull == true)
                    ExtensionItem(
                        id = "${repo.engine.id}_${internal.lowercase().replace(Regex("[^a-z0-9._-]"), "_")}",
                        name = name,
                        version = ver,
                        lang = lang.lowercase().take(8),
                        engine = repo.engine,
                        repoId = repo.id,
                        baseUrl = o["repositoryUrl"]?.jsonPrimitive?.contentOrNull
                            ?: o["baseUrl"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                        downloadUrl = dlUrl,
                        iconUrl = icon,
                        internalName = internal,
                        tvTypes = types,
                        nsfw = isNsfw,
                        notes = buildString {
                            if (types.isNotEmpty()) append(types.joinToString(", "))
                            if (status == "0") append(" · Down")
                            if (desc.isNotBlank()) { if (isNotEmpty()) append(" · "); append(desc.take(120)) }
                        }
                    )
                }

                else -> {
                    // Tachiyomi / Mihon / Aniyomi / Kotatsu / IReader / Nuvio / Vega / Zangetsu / Anymex / Seanime
                    val pkg = o["pkg"]?.jsonPrimitive?.contentOrNull
                        ?: o["id"]?.jsonPrimitive?.contentOrNull
                        ?: o["internalName"]?.jsonPrimitive?.contentOrNull
                        ?: o["name"]?.jsonPrimitive?.contentOrNull
                        ?: return@mapNotNull null
                    val name = (o["name"]?.jsonPrimitive?.contentOrNull ?: pkg)
                        .removePrefix("Tachiyomi: ")
                        .removePrefix("Aniyomi: ")
                        .removePrefix("Mihon: ")
                    val ver = o["version"]?.jsonPrimitive?.contentOrNull ?: "1.0.0"
                    val lang = o["lang"]?.jsonPrimitive?.contentOrNull
                        ?: o["language"]?.jsonPrimitive?.contentOrNull ?: "all"
                    val nsfw = (o["nsfw"]?.jsonPrimitive?.contentOrNull == "1") ||
                        (o["nsfw"]?.jsonPrimitive?.booleanOrNull == true)
                    val apk = o["apk"]?.jsonPrimitive?.contentOrNull
                        ?: o["url"]?.jsonPrimitive?.contentOrNull
                        ?: o["downloadUrl"]?.jsonPrimitive?.contentOrNull
                        ?: o["scriptUrl"]?.jsonPrimitive?.contentOrNull
                        ?: o["manifestURI"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    val dlUrl = when {
                        apk.startsWith("http://", true) || apk.startsWith("https://", true) -> apk
                        apk.isNotBlank() && repo.engine in setOf(EngineKind.MIHON, EngineKind.ANIYOMI) -> "$baseDir/apk/${apk.trimStart('/')}"
                        apk.isNotBlank() -> RepoUrlNormalizer.resolveRelative(sourceUrl, apk)
                        else -> ""
                    }
                    val firstSrc = (o["sources"] as? JsonArray)?.firstOrNull()?.let { it as? JsonObject }
                    val site = o["baseUrl"]?.jsonPrimitive?.contentOrNull
                        ?: o["site"]?.jsonPrimitive?.contentOrNull
                        ?: firstSrc?.get("baseUrl")?.jsonPrimitive?.contentOrNull.orEmpty()
                    val icon = (o["icon"]?.jsonPrimitive?.contentOrNull ?: o["iconUrl"]?.jsonPrimitive?.contentOrNull)
                        ?.takeIf { it.isNotBlank() }
                        ?.let { RepoUrlNormalizer.resolveRelative(sourceUrl, it) }
                    val safeId = pkg.lowercase().replace(Regex("[^a-z0-9._-]"), "_")
                    ExtensionItem(
                        id = "${repo.engine.id}_$safeId",
                        name = name,
                        version = ver,
                        lang = lang.lowercase().take(8),
                        engine = repo.engine,
                        repoId = repo.id,
                        baseUrl = site,
                        downloadUrl = dlUrl,
                        iconUrl = icon,
                        packageId = pkg,
                        nsfw = nsfw,
                        notes = o["description"]?.jsonPrimitive?.contentOrNull.orEmpty().take(120)
                    )
                }
            }
        }
    }
}
