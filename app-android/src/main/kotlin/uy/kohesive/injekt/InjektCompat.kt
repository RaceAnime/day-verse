@file:JvmName("InjektKt")
package uy.kohesive.injekt

import eu.kanade.tachiyomi.network.NetworkHelper
import uy.kohesive.injekt.api.InjektScope
import java.lang.reflect.Type

private val defaultNetworkHelper = NetworkHelper()

val Injekt: InjektScope = object : InjektScope() {
    override fun getInstance(forType: Type): Any = when {
        forType.typeName.contains("NetworkHelper") -> defaultNetworkHelper
        forType.typeName.contains("Application") || forType.typeName.contains("Context") ->
            InjektAppHolder.appContext ?: defaultNetworkHelper
        else -> defaultNetworkHelper
    }
}

object InjektAppHolder {
    @Volatile
    var appContext: Any? = null
}
