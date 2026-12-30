package com.github.conditioner.artemis.mod.impl.chat

import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.mod.ModCategory
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.platform.GameVersion

class ChatMod : ConfigurableMod(), ModDescriptor by Companion {
	val chatBackground =
		settings.booleanAsInt("chatBackground", true, "Chat Background", listOf(GameVersion.ONE_EIGHT_NINE))
	val textShadow = settings.booleanAsInt("textShadow", true, "Chat Text Shadow")

	init {
		instance = this
	}

	val chatBackgroundScalar: Int
		get() = if (!chatBackground.value && enabled.value) 0 else 1

	val shouldDrawTextShadow: Boolean
		get() = textShadow.value || !enabled.value

	companion object : ModDescriptor {
		override val id = "Chat"
		override val previousIds = listOf("Optimizations")
		override val displayName = "Chat"
		override val description = "Chat background and text shadow."
		override val category = ModCategory.VISUAL
		override val supportedVersions = listOf(GameVersion.ONE_EIGHT_NINE, GameVersion.ONE_TWENTY_ONE_TEN)

		var instance: ChatMod? = null
			private set
	}
}
