package uy.kohesive.injekt.api

import java.lang.reflect.Type

interface FullTypeReference<T> {
    val type: Type
}

interface InjektScope {
    fun get(type: Type): Any
}

interface InjektFactory : InjektScope {
    override fun get(type: Type): Any = uy.kohesive.injekt.InjektKt.networkHelper
}
