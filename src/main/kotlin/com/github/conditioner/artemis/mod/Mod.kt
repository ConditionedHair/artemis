package com.github.conditioner.artemis.mod

import com.github.conditioner.artemis.instrumentation.ClassTransformer
import com.github.conditioner.artemis.instrumentation.Transformer

/** Base for mods that register bytecode patches during construction. */
open class Mod {
    protected fun addTransformer(transformer: ClassTransformer) {
        Transformer.addTransformer(transformer)
    }
}
