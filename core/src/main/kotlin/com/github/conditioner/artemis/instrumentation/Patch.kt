package com.github.conditioner.artemis.instrumentation

/**
 * Readable MCP method name and JVM descriptor, resolved in the hook owner's namespace. Legacy
 * obfuscated signatures remain supported. External owners retain their explicit method names while
 * readable vanilla types in descriptors still follow the runtime namespace. Set [owner] to the
 * declaring readable class when an external target overrides a vanilla member.
 */
@Target(AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.RUNTIME)
annotation class Patch(val name: String, val desc: String = "()V", val owner: String = "")
