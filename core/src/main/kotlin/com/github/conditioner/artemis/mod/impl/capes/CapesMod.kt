package com.github.conditioner.artemis.mod.impl.capes

import com.github.conditioner.artemis.cape.Cape
import com.github.conditioner.artemis.cape.CapeStore
import com.github.conditioner.artemis.cape.CapeTextures
import com.github.conditioner.artemis.cape.OptifineCapes
import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.event.EventManager
import com.github.conditioner.artemis.event.impl.TickEvent
import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.mod.ModCategory
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.platform.GameVersion
import java.awt.image.BufferedImage

class CapesMod : ConfigurableMod(), ModDescriptor by Companion {
	init {
		settings.group("Capes")
	}

	private val optifineCapes = settings.boolean("optifineCapes", true, "OptiFine Capes")
	private val elytraTexture =
		settings.boolean("elytraTexture", true, "Elytra Texture", listOf(GameVersion.ONE_TWENTY_ONE_TEN))
	private val store = CapeStore(OptifineCapes(), PlatformCapeTextures)

	private val active: Boolean
		get() = enabled.value && optifineCapes.value

	init {
		instance = this
		EventManager.register(this::onTick)
	}

	private fun onTick(event: TickEvent) {
		if (!active || ArtemisClient.platform.player == null) store.clear()
		store.uploadLoaded()
	}

	private object PlatformCapeTextures : CapeTextures {
		override fun upload(name: String, image: BufferedImage): Any = ArtemisClient.platform.loadTexture(name, image)

		override fun release(name: String) = ArtemisClient.platform.releaseTexture(name)
	}

	companion object : ModDescriptor {
		override val id = "Capes"
		override val displayName = "Capes"
		override val description = "Show OptiFine capes without OptiFine."
		override val category = ModCategory.VISUAL
		override val supportedVersions = listOf(GameVersion.ONE_EIGHT_NINE, GameVersion.ONE_TWENTY_ONE_TEN)

		private var instance: CapesMod? = null

		fun cape(playerName: String?): Cape? =
			instance?.takeIf { it.active }?.let { mod -> playerName?.let(mod.store::cape) }

		fun showsElytra(cape: Cape): Boolean = cape.hasElytra && instance?.elytraTexture?.value == true
	}
}
