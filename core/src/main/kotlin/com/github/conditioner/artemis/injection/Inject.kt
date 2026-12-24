package com.github.conditioner.artemis.injection

@Target(AnnotationTarget.FUNCTION)
annotation class Inject(
	val name: String,
	val desc: String = "()V",
	val at: At,
	val effect: Effect = Effect.NOTIFY,
	val argument: Int = 0,
)
