package uy.kohesive.injekt

import eu.kanade.tachiyomi.network.NetworkHelper
import java.lang.reflect.Type

object InjektKt {
    @Volatile
    var appContext: Any? = null
    val networkHelper: NetworkHelper = NetworkHelper()

    fun get(type: Type): Any = networkHelper
}
