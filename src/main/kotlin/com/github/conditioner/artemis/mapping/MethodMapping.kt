package com.github.conditioner.artemis.mapping

/** Method names plus the descriptor in the obfuscated namespace. */
open class MethodMapping(
    open val methodNameObf: String,
    open val methodDesc: String,
    open val methodNameDeobf: String,
)
