package com.github.conditioner.artemis.input

import com.github.conditioner.artemis.client.ArtemisClient

object InputState {
    val mouseX: Double
        get() = ArtemisClient.platform.mouseX

    val mouseY: Double
        get() = ArtemisClient.platform.mouseY

    fun pollMouseWheel(): Int = ArtemisClient.platform.pollMouseWheel()
}
