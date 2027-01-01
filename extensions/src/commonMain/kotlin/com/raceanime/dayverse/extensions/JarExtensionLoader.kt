package com.raceanime.dayverse.extensions

import com.raceanime.dayverse.core.model.EngineKind
import com.raceanime.dayverse.core.model.ExtensionItem
import java.io.File
import java.util.jar.JarFile

data class JarImportResult(
    val ok: Boolean,
    val item: ExtensionItem? = null,
    val isDuplicate: Boolean = false,
    val warning: String = "",
    val error: String? = null
)

/**
 * Inspects manifest metadata from a local `.jar` file (Kototoro / custom JVM parser)
 * without crashing on invalid archives.
 */
fun inspectLocalJar(jarFile: File): JarImportResult {
    if (!jarFile.exists() || !jarFile.name.endsWith(".jar", ignoreCase = true)) {
        return JarImportResult(false, error = "File is not a valid .jar archive")
    }
    return runCatching {
        JarFile(jarFile).use { jf ->
            val attrs = jf.manifest?.mainAttributes
            val name = attrs?.getValue("Extension-Name")
                ?: attrs?.getValue("Implementation-Title")
                ?: jarFile.nameWithoutExtension
            val version = attrs?.getValue("Extension-Version")
                ?: attrs?.getValue("Implementation-Version")
                ?: "1.0.0"
            val pkg = attrs?.getValue("Extension-Id")
                ?: attrs?.getValue("Bundle-SymbolicName")
                ?: jarFile.nameWithoutExtension.lowercase().replace(Regex("[^a-z0-9._-]"), "_")
            val lang = attrs?.getValue("Extension-Lang") ?: "all"
            val baseUrl = attrs?.getValue("Extension-Base-Url").orEmpty()
            val hasDex = jf.getEntry("classes.dex") != null
            val item = ExtensionItem(
                id = "jar_$pkg",
                name = name,
                version = version,
                lang = lang,
                engine = EngineKind.LOCAL_JAR,
                baseUrl = baseUrl,
                localPath = jarFile.absolutePath,
                installed = true,
                enabled = true,
                trusted = false,
                notes = if (hasDex) "DEX-ready JAR" else "JVM bytecode JAR"
            )
            JarImportResult(
                ok = true,
                item = item,
                warning = "Local .jar extensions run third-party code. Only import parsers you trust."
            )
        }
    }.getOrElse { e ->
        JarImportResult(false, error = "Could not inspect JAR: ${e.message}")
    }
}

expect object PlatformJarLoader {
    /** Copies JAR into private read-only app storage and verifies loadability cleanly. */
    fun loadIsolated(privateDir: File, sourceJar: File): JarImportResult
}
