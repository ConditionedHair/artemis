package com.github.conditioner.artemis.mod.impl.chat

import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.platform.GameVersion
import com.github.conditioner.artemis.ui.settings.control.BooleanSettingControl
import com.github.conditioner.artemis.ui.settings.section.SettingsGroup
import com.github.conditioner.artemis.ui.settings.section.SettingsSection

/** Optional chat background and text-shadow rendering reductions. */
open class ChatOptimizationsMod :
	ConfigurableMod(createDefaultSettings(), createSettingsSections()), ModDescriptor by Companion {
	init {
		instance = this
	}

	/** Zero suppresses the background alpha; one leaves vanilla alpha intact. */
	val chatBackgroundScalar: Int
		get() =
			if (settings.getInt("chatBackground") == 0 && settings.getBoolean("enabled")) 0
			else 1

	val shouldDrawTextShadow: Boolean
		get() = settings.getInt("textShadow") != 0 || !settings.getBoolean("enabled")

	companion object : ModDescriptor {
		override val displayName: String = "Optimizations"

		override val id: String = "Optimizations"

		override val supportedVersions: Array<String>
			get() = arrayOf("1.8.9", "1.21.10")

		@get:JvmStatic
		var instance: ChatOptimizationsMod? = null
			private set

		private fun createDefaultSettings(): Map<String, Any> =
			hashMapOf("chatBackground" to 1, "textShadow" to 1)

		private fun createSettingsSections(): List<SettingsSection> =
			listOf(
				SettingsGroup(
					8.0,
					// 1.21.10 already has Accessibility > Text Background Opacity for the chat background.
					object : BooleanSettingControl("Chat Background", "chatBackground") {
						override val supportedVersions = listOf(GameVersion.ONE_EIGHT_NINE)
					},
					BooleanSettingControl("Chat Text Shadow", "textShadow"),
				)
			)
	}
}
