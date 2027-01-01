package uy.kohesive.injekt.api

import java.lang.reflect.ParameterizedType
import java.lang.reflect.Type

abstract class FullTypeReference<T> {
    val type: Type by lazy {
        val sc = javaClass.genericSuperclass
        if (sc is ParameterizedType) sc.actualTypeArguments[0] else Any::class.java
    }
}

interface InjektFactory {
    fun <R : Any> getInstance(forType: Type): R
    fun <R : Any> getInstanceOrNull(forType: Type): R?
}

abstract class InjektScope : InjektFactory {
    abstract fun getInstance(forType: Type): Any

    @Suppress("UNCHECKED_CAST")
    override fun <R : Any> getInstance(forType: Type): R = getInstance(forType) as R

    @Suppress("UNCHECKED_CAST")
    override fun <R : Any> getInstanceOrNull(forType: Type): R? = runCatching { getInstance(forType) as R }.getOrNull()
}
