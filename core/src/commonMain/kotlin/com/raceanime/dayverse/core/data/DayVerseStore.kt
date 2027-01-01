package com.raceanime.dayverse.core.data

import com.raceanime.dayverse.core.model.DayVerseState
import com.raceanime.dayverse.core.model.DvBackupBundle
import com.raceanime.dayverse.core.model.ExtensionItem
import com.raceanime.dayverse.core.model.ExtensionRepo
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File

class DayVerseStore(private val storageFile: File) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Synchronized
    fun load(): DayVerseState {
        return runCatching {
            if (!storageFile.exists()) return DayVerseState()
            json.decodeFromString<DayVerseState>(storageFile.readText(Charsets.UTF_8))
        }.getOrDefault(DayVerseState())
    }

    @Synchronized
    fun save(state: DayVerseState) {
        runCatching {
            storageFile.parentFile?.mkdirs()
            val tmp = File(storageFile.parentFile, "${storageFile.name}.tmp")
            tmp.writeText(json.encodeToString(state), Charsets.UTF_8)
            if (!tmp.renameTo(storageFile)) {
                tmp.copyTo(storageFile, overwrite = true)
                tmp.delete()
            }
        }
    }

    /** Export full Day Verse backup (`*.dvbackup` JSON). Optionally omits local `.jar` metadata. */
    fun exportBackup(state: DayVerseState, includeLocalJars: Boolean = true): String {
        val cleaned = if (includeLocalJars) state else state.copy(
            extensions = state.extensions.filter { it.localPath == null }
        )
        return json.encodeToString(
            DvBackupBundle(
                formatVersion = 1,
                exportedAt = System.currentTimeMillis(),
                includeLocalJarMetadata = includeLocalJars,
                state = cleaned
            )
        )
    }

    /** Import `*.dvbackup` JSON safely. */
    fun importBackup(rawJson: String): Result<DayVerseState> = runCatching {
        val bundle = json.decodeFromString<DvBackupBundle>(rawJson)
        bundle.state
    }

    /** Export a shareable Repo Pack for the Clone tab. */
    fun exportRepoPack(repos: List<ExtensionRepo>): String = json.encodeToString(repos)

    /** Import a cloned Repo Pack JSON, deduplicating by repo URL. */
    fun importRepoPack(current: List<ExtensionRepo>, rawJson: String): Result<List<ExtensionRepo>> = runCatching {
        val incoming = json.decodeFromString<List<ExtensionRepo>>(rawJson)
        val byUrl = current.associateBy { it.url.trim().lowercase() }.toMutableMap()
        incoming.forEach { r ->
            val key = r.url.trim().lowercase()
            if (key.isNotEmpty() && key !in byUrl) byUrl[key] = r
        }
        byUrl.values.toList()
    }

    /** Best-effort importer for LNReader JSON backups (`novels` array) or simple repo URL lists. */
    fun importExternalRepoUrls(rawText: String, existing: List<ExtensionRepo>, engine: com.raceanime.dayverse.core.model.EngineKind): List<ExtensionRepo> {
        val urls = runCatching {
            val el = json.parseToJsonElement(rawText)
            el.jsonArray.mapNotNull { it.jsonPrimitive.content.takeIf { s -> s.startsWith("http") } }
        }.getOrElse {
            rawText.lines().map { it.trim() }.filter { it.startsWith("http://") || it.startsWith("https://") }
        }
        val known = existing.map { it.url.trim().lowercase() }.toSet()
        val added = urls.distinct().filter { it.lowercase() !in known }.mapIndexed { i, url ->
            val host = url.substringAfter("://").substringBefore('/')
            ExtensionRepo(
                id = "repo_${System.currentTimeMillis()}_$i",
                name = host.ifBlank { "Custom Repo" },
                url = url,
                engine = engine
            )
        }
        return existing + added
    }

    fun removeLocalExtension(state: DayVerseState, extId: String): DayVerseState {
        val target = state.extensions.firstOrNull { it.id == extId }
        target?.localPath?.let { p -> runCatching { File(p).delete() } }
        return state.copy(extensions = state.extensions.filterNot { it.id == extId })
    }

    fun togglePin(state: DayVerseState, extId: String): DayVerseState {
        return state.copy(
            extensions = state.extensions.map {
                if (it.id == extId) it.copy(pinned = !it.pinned) else it
            }
        )
    }

    fun upsertExtension(state: DayVerseState, item: ExtensionItem): DayVerseState {
        val exists = state.extensions.any { it.id == item.id }
        val next = if (exists) state.extensions.map { if (it.id == item.id) item else it }
        else listOf(item) + state.extensions
        return state.copy(extensions = next)
    }
}
