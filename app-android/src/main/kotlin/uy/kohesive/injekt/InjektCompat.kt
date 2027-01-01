@file:JvmName("InjektKt")
package uy.kohesive.injekt

import android.app.Application
import android.content.Context
import eu.kanade.tachiyomi.network.NetworkHelper
import uy.kohesive.injekt.api.FullTypeReference
import uy.kohesive.injekt.api.InjektFactory
import uy.kohesive.injekt.api.InjektRegistrar
import uy.kohesive.injekt.api.InjektScope
import uy.kohesive.injekt.api.TypeReference
import java.lang.reflect.Type
import java.util.concurrent.ConcurrentHashMap

private val defaultNetworkHelper = NetworkHelper()
private val singletonRegistry = ConcurrentHashMap<String, Any>()

private val defaultInjektScope: InjektScope = object : InjektScope() {
    override fun resolveInstance(forType: Type): Any {
        val typeDesc = forType.toString()
        singletonRegistry[typeDesc]?.let { return it }
        return when {
            typeDesc.contains("NetworkHelper") -> defaultNetworkHelper
            typeDesc.contains("Json") && typeDesc.contains("kotlinx.serialization") ->
                kotlinx.serialization.json.Json { ignoreUnknownKeys = true; isLenient = true; explicitNulls = false }
            typeDesc.contains("Application") ->
                (InjektAppHolder.appContext as? Application)
                    ?: (InjektAppHolder.appContext as? Context)?.applicationContext
                    ?: InjektAppHolder.appContext
                    ?: defaultNetworkHelper
            typeDesc.contains("Context") ->
                InjektAppHolder.appContext ?: defaultNetworkHelper
            typeDesc.contains("SharedPreferences") ->
                (InjektAppHolder.appContext as? Context)?.getSharedPreferences("dayverse_ext_prefs", Context.MODE_PRIVATE)
                    ?: defaultNetworkHelper
            else -> {
                // Attempt zero-arg instantiation if class name is resolvable
                val className = typeDesc.removePrefix("class ").removePrefix("interface ").trim()
                runCatching {
                    Class.forName(className).getDeclaredConstructor().newInstance()
                }.getOrDefault(defaultNetworkHelper)
            }
        }
    }

    override fun <T : Any> addSingletonFactory(fullType: TypeReference<T>, factoryCalledOnce: () -> T) {
        val key = fullType.type.toString()
        singletonRegistry.computeIfAbsent(key) { factoryCalledOnce() }
    }

    override fun <T : Any> addSingleton(fullType: TypeReference<T>, singleInstance: T) {
        singletonRegistry[fullType.type.toString()] = singleInstance
    }
}

val Injekt: InjektScope
    get() = defaultInjektScope

inline fun <reified T : Any> InjektFactory.get(): T =
    getInstance(object : FullTypeReference<T>() {}.type)

inline fun <reified T : Any> InjektFactory.getOrNull(): T? =
    getInstanceOrNull(object : FullTypeReference<T>() {}.type)

fun <T : Any> InjektRegistrar.register(fullType: TypeReference<T>, instance: T) =
    addSingleton(fullType, instance)

object InjektAppHolder {
    @Volatile
    var appContext: Any? = null
}
