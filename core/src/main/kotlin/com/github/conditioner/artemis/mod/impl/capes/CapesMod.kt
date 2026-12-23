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
import com.github.conditioner.artemis.ui.settings.control.BooleanSettingControl
import com.github.conditioner.artemis.ui.settings.section.SettingsGroup
import com.github.conditioner.artemis.ui.settings.section.SettingsHeading
import com.github.conditioner.artemis.ui.settings.section.SettingsSection
import java.awt.image.BufferedImage

class CapesMod : ConfigurableMod(), ModDescriptor by Companion {
	private val optifineCapes = settings.boolean("optifineCapes", true)
	private val elytraTexture = settings.boolean("elytraTexture", true)
	private val store = CapeStore(OptifineCapes(), PlatformCapeTextures)

	private val active: Boolean
		get() = enabled.value && optifineCapes.value

	override val settingsSections: List<SettingsSection> =
		listOf(
			SettingsHeading("Capes"),
			SettingsGroup(
				BooleanSettingControl("OptiFine Capes", optifineCapes),
				BooleanSettingControl("Elytra Texture", elytraTexture, listOf(GameVersion.ONE_TWENTY_ONE_TEN)),
			),
		)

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
