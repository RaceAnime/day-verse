package com.lagradost.cloudstream3.plugins

import android.content.Context
import com.lagradost.cloudstream3.MainAPI

@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.RUNTIME)
annotation class CloudstreamPlugin

abstract class BasePlugin {
    val registeredApis = mutableListOf<MainAPI>()
    open fun load(context: Context) {}
    fun registerMainAPI(element: MainAPI) {
        registeredApis.add(element)
    }
    fun registerExtractorAPI(element: Any) {}
    open fun beforeUnload() {}
}

abstract class Plugin : BasePlugin()
