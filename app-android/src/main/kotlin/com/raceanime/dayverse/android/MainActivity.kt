package com.raceanime.dayverse.android

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.remember
import com.raceanime.dayverse.core.data.DayVerseStore
import com.raceanime.dayverse.extensions.PlatformJarLoader
import com.raceanime.dayverse.ui.DayVerseApp
import java.io.File
import java.io.FileOutputStream

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        val store = DayVerseStore(File(filesDir, "dayverse_state.json"))

        setContent {
            var pendingStatusCb: ((String) -> Unit)? = remember { null }
            val jarPicker = rememberLauncherForActivityResult(
                ActivityResultContracts.OpenMultipleDocuments()
            ) { uris ->
                if (uris.isEmpty()) return@rememberLauncherForActivityResult
                var imported = 0
                var state = store.load()
                uris.forEach { uri ->
                    runCatching {
                        val tmp = File(cacheDir, "import_${System.currentTimeMillis()}.jar")
                        contentResolver.openInputStream(uri)?.use { inp ->
                            FileOutputStream(tmp).use { out -> inp.copyTo(out) }
                        }
                        val res = PlatformJarLoader.loadIsolated(filesDir, tmp)
                        tmp.delete()
                        val loaded = res.item
                        if (res.ok && loaded != null) {
                            state = store.upsertExtension(state, loaded)
                            imported++
                        }
                    }
                }
                store.save(state)
                pendingStatusCb?.invoke("Imported $imported of ${uris.size} local .jar extension(s)")
            }

            DayVerseApp(
                isDesktop = false,
                store = store,
                storageDir = filesDir,
                onPickLocalJar = { cb ->
                    pendingStatusCb = cb
                    jarPicker.launch(arrayOf("application/java-archive", "application/octet-stream", "*/*"))
                },
                onExportText = { fileName, content ->
                    val share = Intent(Intent.ACTION_SEND).apply {
                        type = "application/json"
                        putExtra(Intent.EXTRA_SUBJECT, fileName)
                        putExtra(Intent.EXTRA_TEXT, content)
                    }
                    startActivity(Intent.createChooser(share, "Export $fileName"))
                },
                onOpenExternal = { url ->
                    runCatching {
                        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                    }
                }
            )
        }
    }
}
