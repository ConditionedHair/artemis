package com.github.conditioner.artemis.instrumentation

/** Readable MCP class path (dots or slashes). Legacy obfuscated paths remain supported. */
@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.RUNTIME)
annotation class Hook(val value: String)
