package com.github.conditioner.artemis.game

import com.github.conditioner.artemis.client.ArtemisClient

/** Shared game access backed by the selected version adapter. */
object GameAccess {
    val currentScreen: Any?
        get() = ArtemisClient.platform.currentScreen

    fun displayScreen(screen: Any?) {
        ArtemisClient.platform.displayScreen(screen)
    }
}
