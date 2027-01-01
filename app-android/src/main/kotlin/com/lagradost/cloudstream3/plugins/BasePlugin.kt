package com.lagradost.cloudstream3.plugins

import android.content.Context
import android.content.res.Resources
import com.lagradost.cloudstream3.MainAPI
import com.lagradost.cloudstream3.utils.ExtractorApi

@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.RUNTIME)
annotation class CloudstreamPlugin

abstract class BasePlugin {
    val registeredApis = mutableListOf<MainAPI>()
    val registeredExtractors = mutableListOf<Any>()

    var resources: Resources? = null
    var openSettings: ((context: Context) -> Unit)? = null
    var __filename: String? = null

    /** Modern CloudStream v3 zero-arg load() */
    open fun load() {}

    /** Legacy CloudStream v3 Context load(context) — delegates to load() by default */
    open fun load(context: Context) {
        load()
    }

    open fun beforeUnload() {}

    fun registerMainAPI(element: MainAPI) {
        registeredApis.add(element)
    }

    fun registerExtractorAPI(element: ExtractorApi) {
        registeredExtractors.add(element)
    }

    fun registerExtractorAPI(element: Any) {
        registeredExtractors.add(element)
    }
}

abstract class Plugin : BasePlugin()
