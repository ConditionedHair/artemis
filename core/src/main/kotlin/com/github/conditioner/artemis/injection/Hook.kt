package com.github.conditioner.artemis.injection

@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.RUNTIME)
annotation class Hook(val value: String)
