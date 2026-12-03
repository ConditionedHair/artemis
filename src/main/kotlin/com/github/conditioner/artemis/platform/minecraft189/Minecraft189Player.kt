package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.platform.GamePlayer
import com.github.conditioner.artemis.platform.PlayerInventory
import net.minecraft.entity.player.EntityPlayer

class Minecraft189Player(player: EntityPlayer) : GamePlayer {
    override val inventory: PlayerInventory = Minecraft189Inventory(player.inventory)
}
