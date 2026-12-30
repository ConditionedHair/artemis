package com.github.conditioner.artemis.mod.impl.shulkerpreview

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.input.InputCodes.KeyMapping
import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.mod.ModCategory
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.mod.settings.Setting
import com.github.conditioner.artemis.platform.GameVersion

class ShulkerPreviewMod : ConfigurableMod(), ModDescriptor by Companion {
	init {
		settings.group("Preview")
	}

	private val alwaysShow = settings.boolean("alwaysShow", false, "Always Show")
	private val previewKey =
		settings.key("previewKey", KeyMapping.KEY_LSHIFT, "Preview Key") { !alwaysShow.value }
	private val switchKey = settings.key("switchKey", KeyMapping.KEY_LALT, "Switch View Key")
	private val fullFirst = settings.boolean("fullFirst", false, "Full View First")
	private val enderChest = settings.boolean("enderChest", true, "Ender Chest")

	init {
		settings.hint("Open your Ender Chest once per session to preview it.")
		settings.group("Appearance")
	}

	private val colored = settings.boolean("colored", true, "Match Box Color")
	private val shortCounts = settings.boolean("shortCounts", true, "Short Item Counts")
	private val hideItemList = settings.boolean("hideItemList", true, "Hide Item List")
	private val keyHints = settings.boolean("keyHints", true, "Key Hints")

	init {
		instance = this
	}

	val previewsEnderChest: Boolean get() = enderChest.value
	val matchesBoxColor: Boolean get() = colored.value
	val hidesItemList: Boolean get() = hideItemList.value

	private val requested get() = alwaysShow.value || previewKey.isDown
	private val switched get() = switchKey.isDown

	val mode: PreviewMode
		get() =
			when {
				!requested -> PreviewMode.HIDDEN
				fullFirst.value != switched -> PreviewMode.FULL
				else -> PreviewMode.COMPACT
			}

	val hint: PreviewHint?
		get() {
			val key = previewKey.label
			val switch = switchKey.label
			return when {
				!keyHints.value -> null
				!requested -> PreviewHint(key, "Show contents")
				switched -> null
				else ->
					PreviewHint(
						if (alwaysShow.value) switch else "$key + $switch",
						if (fullFirst.value) "Show item totals" else "Show every slot",
					)
			}
		}

	fun countLabel(count: Int): String? =
		when {
			count == 1 -> null
			shortCounts.value -> StackMerger.shorten(count)
			else -> count.toString()
		}

	private val Setting<KeyMapping>.isDown get() = ArtemisClient.platform.input.isDown(value)

	private val Setting<KeyMapping>.label get() = value.displayName.removePrefix("KEY_")

	companion object : ModDescriptor {
		override val id = "ShulkerPreview"
		override val displayName = "Shulker Preview"
		override val description = "See inside shulker boxes from their tooltip."
		override val category = ModCategory.VISUAL
		override val supportedVersions = listOf(GameVersion.ONE_TWENTY_ONE_TEN)

		private var instance: ShulkerPreviewMod? = null

		val active: ShulkerPreviewMod?
			get() = instance?.takeIf { it.enabled.value }
	}
}
