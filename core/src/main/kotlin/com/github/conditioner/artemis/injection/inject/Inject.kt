package com.github.conditioner.artemis.injection.inject

@Target(AnnotationTarget.FUNCTION)
annotation class Inject(val name: String, val desc: String = "()V", val at: At)
