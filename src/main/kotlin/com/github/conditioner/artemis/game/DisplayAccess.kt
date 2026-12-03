package com.github.conditioner.artemis.game

import com.github.conditioner.artemis.client.ArtemisClient

object DisplayAccess {
    val scaledWidth: Double
        get() = ArtemisClient.platform.scaledWidth

    val scaledHeight: Double
        get() = ArtemisClient.platform.scaledHeight

    val displayWidth: Double
        get() = ArtemisClient.platform.displayWidth.toDouble()

    val displayHeight: Double
        get() = ArtemisClient.platform.displayHeight.toDouble()
}
