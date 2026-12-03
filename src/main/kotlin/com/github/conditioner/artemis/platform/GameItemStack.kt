package com.github.conditioner.artemis.platform

/** A live item view owned by its platform adapter. Read on the game thread. */
interface GameItemStack {
    /** Opaque native stack, only for passing to the rendering seam. */
    val renderHandle: Any
    val durability: Int
    val maxDurability: Int

    /** Namespaced item identity, or empty when unavailable. */
    val registryName: String
        get() = ""

    val displayName: String
        get() = registryName

    val count: Int
        get() = 1

    /** Variant metadata. Only use for item identity when [hasSubtypes] is true. */
    val metadata: Int
        get() = 0

    val hasSubtypes: Boolean
        get() = false

    /** Remaining fraction in [0, 1]; non-damageable items report 1. */
    val durabilityFraction: Double
        get() =
            if (maxDurability <= 0) 1.0
            else (durability.toDouble() / maxDurability).coerceIn(0.0, 1.0)
}
