package com.raceanime.dayverse.desktop

import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.raceanime.dayverse.core.data.DayVerseStore
import com.raceanime.dayverse.extensions.PlatformJarLoader
import com.raceanime.dayverse.ui.DayVerseApp
import java.awt.Desktop
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import java.net.URI
import javax.imageio.ImageIO

fun main() = application {
    val home = File(System.getProperty("user.home"), ".dayverse").apply { mkdirs() }
    val store = DayVerseStore(File(home, "dayverse_state.json"))

    val windowIcon = runCatching {
        object {}.javaClass.getResourceAsStream("/dayverse_icon.png")?.use { inp ->
            BitmapPainter(ImageIO.read(inp).toComposeImageBitmap())
        }
    }.getOrNull()

    Window(
        onCloseRequest = ::exitApplication,
        title = "Day Verse",
        icon = windowIcon,
        state = rememberWindowState(width = 1280.dp, height = 820.dp)
    ) {
        DayVerseApp(
            isDesktop = true,
            store = store,
            storageDir = home,
            onPickLocalJar = { cb ->
                val fd = FileDialog(null as Frame?, "Import Local .jar Extension(s)", FileDialog.LOAD).apply {
                    isMultipleMode = true
                    setFilenameFilter { _, name -> name.endsWith(".jar", ignoreCase = true) }
                    isVisible = true
                }
                val files = fd.files ?: emptyArray()
                var imported = 0
                var state = store.load()
                files.forEach { f ->
                    val res = PlatformJarLoader.loadIsolated(home, f)
                    val loaded = res.item
                    if (res.ok && loaded != null) {
                        state = store.upsertExtension(state, loaded)
                        imported++
                    }
                }
                store.save(state)
                cb("Imported $imported of ${files.size} local .jar extension(s)")
            },
            onExportText = { fileName, content ->
                val fd = FileDialog(null as Frame?, "Save $fileName", FileDialog.SAVE).apply {
                    file = fileName
                    isVisible = true
                }
                val dir = fd.directory
                val name = fd.file
                if (dir != null && name != null) {
                    File(dir, name).writeText(content, Charsets.UTF_8)
                }
            },
            onOpenExternal = { url ->
                runCatching {
                    if (Desktop.isDesktopSupported()) Desktop.getDesktop().browse(URI(url))
                }
            }
        )
    }
}
