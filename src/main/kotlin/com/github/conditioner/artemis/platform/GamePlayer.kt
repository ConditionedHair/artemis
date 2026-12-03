package com.github.conditioner.artemis.platform

/** A live view of a player. Re-read GamePlatform.player after world/player changes. */
interface GamePlayer {
    val inventory: PlayerInventory
}
