package com.github.conditioner.artemis.platform

interface GameItems {
    /**
     * Creates a detached stack using a namespaced registry ID, e.g. minecraft:diamond_boots.
     * Unknown IDs or invalid counts/damage throw IllegalArgumentException.
     */
    fun createStack(id: String, count: Int = 1, damage: Int = 0): GameItemStack
}
