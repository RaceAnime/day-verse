package com.raceanime.dayverse.extensions

import dalvik.system.DexClassLoader
import java.io.File
import java.util.jar.JarFile

actual object PlatformJarLoader {
    actual fun loadIsolated(privateDir: File, sourceJar: File): JarImportResult {
        val inspected = inspectLocalJar(sourceJar)
        if (!inspected.ok || inspected.item == null) return inspected

        return runCatching {
            val extDir = File(privateDir, "local_jars").apply { mkdirs() }
            val safeTarget = File(extDir, "${inspected.item.id}.jar")
            sourceJar.copyTo(safeTarget, overwrite = true)
            // Android 14+ requires dynamically loaded DEX/JAR files to be read-only!
            safeTarget.setReadOnly()

            val hasDex = JarFile(safeTarget).use { it.getEntry("classes.dex") != null }
            val finalItem = if (hasDex) {
                val optDir = File(privateDir, "jar_opt").apply { mkdirs() }
                // Smoke-construct isolated DexClassLoader safely (never crashes app on bad bytecode)
                DexClassLoader(safeTarget.absolutePath, optDir.absolutePath, null, PlatformJarLoader::class.java.classLoader)
                inspected.item.copy(localPath = safeTarget.absolutePath, notes = "Loaded via Android DexClassLoader (read-only)")
            } else {
                inspected.item.copy(localPath = safeTarget.absolutePath, notes = "Registered (JVM-only JAR — needs classes.dex on Android)")
            }
            inspected.copy(item = finalItem)
        }.getOrElse { e ->
            JarImportResult(false, error = "Android JAR loader isolated error: ${e.message}")
        }
    }
}
