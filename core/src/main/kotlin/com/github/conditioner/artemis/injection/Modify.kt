package com.github.conditioner.artemis.injection

@Target(AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.RUNTIME)
annotation class Modify(val name: String, val desc: String = "()V", val owner: String = "")
