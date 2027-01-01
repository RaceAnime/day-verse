package com.raceanime.dayverse.extensions

import com.raceanime.dayverse.core.model.EngineKind
import com.raceanime.dayverse.core.model.ExtensionItem
import com.raceanime.dayverse.core.net.HttpGateway
import java.io.File

data class ExtensionInstallResult(
    val ok: Boolean,
    val item: ExtensionItem? = null,
    val bytes: Long = 0L,
    val error: String? = null
)

/**
 * Real extension package downloader & local storage manager.
 * Downloads actual `.apk`, `.cs3`, `.jar`, `.js`, or `manifest.json` files into app-private
 * storage (`extensions_pkg/<engine>/<safeId>.<ext>`) with live progress callbacks, and ONLY
 * marks an extension as `installed = true` after bytes are written & verified on disk.
 */
class ExtensionInstaller(
    private val http: HttpGateway,
    private val baseStorageDir: File
) {
    private val pkgRoot = File(baseStorageDir, "extensions_pkg").apply { mkdirs() }

    private fun safeId(raw: String): String =
        raw.replace(Regex("[^A-Za-z0-9._-]"), "_").take(80).ifBlank { "ext" }

    private fun targetFileFor(ext: ExtensionItem): File {
        val urlLower = ext.downloadUrl.lowercase()
        val fileExt = when {
            ext.engine == EngineKind.STREMIO -> "json"
            ext.engine == EngineKind.HIKARI || urlLower.endsWith(".hiki") -> "hiki"
            ext.engine == EngineKind.LNREADER || ext.engine == EngineKind.ANYMEX || urlLower.endsWith(".js") -> "js"
            ext.engine == EngineKind.CLOUDSTREAM || ext.engine == EngineKind.SKYSTREAM || urlLower.endsWith(".cs3") -> "cs3"
            urlLower.endsWith(".jar") -> "jar"
            urlLower.endsWith(".apk") -> "apk"
            else -> "bin"
        }
        val engineDir = File(pkgRoot, ext.engine.id).apply { mkdirs() }
        return File(engineDir, "${safeId(ext.id)}.$fileExt")
    }

    suspend fun install(
        ext: ExtensionItem,
        onProgress: ((downloaded: Long, total: Long) -> Unit)? = null
    ): ExtensionInstallResult {
        val url = ext.downloadUrl.trim()
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            return ExtensionInstallResult(
                ok = false,
                error = "Missing valid download URL for ${ext.name} (got: '${url.ifBlank { "empty" }}')"
            )
        }
        val dest = targetFileFor(ext)
        val dl = http.downloadToFile(url, dest, onProgress = onProgress)
        if (!dl.ok || !dest.exists() || dest.length() <= 0L) {
            return ExtensionInstallResult(
                ok = false,
                error = dl.error ?: "Failed to save package file for ${ext.name}"
            )
        }

        // Verify downloaded payload isn't an HTML 404/error page masquerading as HTTP 200
        val headBytes = runCatching {
            dest.inputStream().use { inp ->
                val b = ByteArray(minOf(256, dest.length().toInt()))
                val n = inp.read(b)
                if (n > 0) String(b, 0, n, Charsets.UTF_8) else ""
            }
        }.getOrDefault("")
        val trimmed = headBytes.trimStart().lowercase()
        val expectsBinary = dest.extension.lowercase() in setOf("apk", "cs3", "jar")
        if (expectsBinary && (trimmed.startsWith("<!doctype html") || trimmed.startsWith("<html"))) {
            dest.delete()
            return ExtensionInstallResult(
                ok = false,
                error = "Server returned an HTML error page instead of .${dest.extension} binary ($url)"
            )
        }

        val note = when (dest.extension.lowercase()) {
            "js" -> "Downloaded JS plugin (${formatBytes(dest.length())}) · Rhino runtime ready"
            "json" -> "Saved Stremio manifest (${formatBytes(dest.length())}) · HTTP addon ready"
            "cs3" -> "Downloaded .cs3 package (${formatBytes(dest.length())}) · saved locally"
            "apk" -> "Downloaded .apk package (${formatBytes(dest.length())}) · saved locally"
            "jar" -> "Downloaded .jar package (${formatBytes(dest.length())})"
            else -> "Downloaded (${formatBytes(dest.length())})"
        }
        val updated = ext.copy(
            installed = true,
            enabled = true,
            trusted = true,
            localPath = dest.absolutePath,
            downloadedBytes = dest.length(),
            version = ext.availableVersion ?: ext.version,
            availableVersion = null,
            notes = note
        )
        return ExtensionInstallResult(ok = true, item = updated, bytes = dest.length())
    }

    fun uninstall(ext: ExtensionItem): ExtensionItem {
        ext.localPath?.let { path -> runCatching { File(path).delete() } }
        return ext.copy(
            installed = false,
            enabled = false,
            trusted = false,
            localPath = null,
            downloadedBytes = 0L
        )
    }

    fun isPackagePresent(ext: ExtensionItem): Boolean {
        val p = ext.localPath ?: return false
        return runCatching { File(p).let { it.exists() && it.length() > 0L } }.getOrDefault(false)
    }

    companion object {
        fun formatBytes(b: Long): String = when {
            b >= 1024 * 1024 -> String.format("%.2f MB", b / (1024.0 * 1024.0))
            b >= 1024 -> String.format("%.1f KB", b / 1024.0)
            else -> "$b B"
        }
    }
}
