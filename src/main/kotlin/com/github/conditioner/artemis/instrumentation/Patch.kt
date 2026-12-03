package com.github.conditioner.artemis.instrumentation

@Target(AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.RUNTIME)
annotation class Patch(val name: String, val desc: String = "()V")
