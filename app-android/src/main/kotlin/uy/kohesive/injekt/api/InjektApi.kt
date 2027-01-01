package uy.kohesive.injekt.api

import java.lang.reflect.ParameterizedType
import java.lang.reflect.Type

interface TypeReference<T> {
    val type: Type
}

abstract class FullTypeReference<T> : TypeReference<T> {
    override val type: Type by lazy {
        val sc = javaClass.genericSuperclass
        if (sc is ParameterizedType) sc.actualTypeArguments[0] else Any::class.java
    }
}

interface InjektFactory {
    fun <R : Any> getInstance(forType: Type): R
    fun <R : Any> getInstanceOrNull(forType: Type): R?

    fun <R : Any> getInstance(fullType: TypeReference<R>): R = getInstance(fullType.type)
    fun <R : Any> getInstanceOrNull(fullType: TypeReference<R>): R? = getInstanceOrNull(fullType.type)

    fun <R : Any> get(forType: Type): R = getInstance(forType)
    fun <R : Any> getOrNull(forType: Type): R? = getInstanceOrNull(forType)

    fun <R : Any> get(fullType: TypeReference<R>): R = getInstance(fullType.type)
    fun <R : Any> getOrNull(fullType: TypeReference<R>): R? = getInstanceOrNull(fullType.type)
}

interface InjektRegistrar {
    fun <T : Any> addSingletonFactory(fullType: TypeReference<T>, factoryCalledOnce: () -> T) {}
    fun <T : Any> addSingleton(fullType: TypeReference<T>, singleInstance: T) {}
    fun <T : Any> addFactory(fullType: TypeReference<T>, factoryCalledEveryTime: () -> T) {}
    fun <T : Any> addPerThreadFactory(fullType: TypeReference<T>, factoryCalledOncePerThread: () -> T) {}
}

abstract class InjektScope : InjektFactory, InjektRegistrar {
    protected abstract fun resolveInstance(forType: Type): Any

    @Suppress("UNCHECKED_CAST")
    override fun <R : Any> getInstance(forType: Type): R = resolveInstance(forType) as R

    @Suppress("UNCHECKED_CAST")
    override fun <R : Any> getInstanceOrNull(forType: Type): R? =
        runCatching { resolveInstance(forType) as R }.getOrNull()
}

class InjektException(message: String) : RuntimeException(message)
