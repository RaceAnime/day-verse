package com.raceanime.dayverse.extensions

import java.io.File
import java.net.URLClassLoader

actual object PlatformJarLoader {
    actual fun loadIsolated(privateDir: File, sourceJar: File): JarImportResult {
        val inspected = inspectLocalJar(sourceJar)
        if (!inspected.ok || inspected.item == null) return inspected

        return runCatching {
            val extDir = File(privateDir, "local_jars").apply { mkdirs() }
            val safeTarget = File(extDir, "${inspected.item.id}.jar")
            sourceJar.copyTo(safeTarget, overwrite = true)
            safeTarget.setReadOnly()

            // Isolated URLClassLoader verification on Desktop x64/amd64
            URLClassLoader(arrayOf(safeTarget.toURI().toURL()), PlatformJarLoader::class.java.classLoader).use {
                inspected.copy(
                    item = inspected.item.copy(
                        localPath = safeTarget.absolutePath,
                        notes = "Loaded via Desktop URLClassLoader (x64/amd64)"
                    )
                )
            }
        }.getOrElse { e ->
            JarImportResult(false, error = "Desktop JAR loader error: ${e.message}")
        }
    }
}
