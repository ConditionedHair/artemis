package com.github.conditioner.artemis.instrumentation

@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.RUNTIME)
annotation class Hook(val value: String)
