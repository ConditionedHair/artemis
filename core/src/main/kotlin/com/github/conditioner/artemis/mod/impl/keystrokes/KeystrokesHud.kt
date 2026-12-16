package com.github.conditioner.artemis.mod.impl.keystrokes

import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.settings.control.BooleanSettingControl
import com.github.conditioner.artemis.ui.settings.control.ChoiceSettingControl
import com.github.conditioner.artemis.ui.settings.control.ColorSettingControl
import com.github.conditioner.artemis.ui.settings.control.SliderSettingControl
import com.github.conditioner.artemis.ui.settings.section.SettingsGroup
import com.github.conditioner.artemis.ui.settings.section.SettingsSection
import java.awt.Color

open class KeystrokesHud :
	HudMod(createDefaultSettings(), createSettingsSections()), ModDescriptor by Companion {
	private val fades = KeyBindingAccess.Keybind.entries.associateWith { KeyFade() }

	override fun beginRender() {
		KeystrokesInput.registerEvents()
	}

	private fun layout(): List<KeystrokesLayout.Tile> =
		KeystrokesLayout.tiles(
			KeystrokesLayout.order(settings["rowOrder"] as String).filter {
				settings.getInt(it.settingKey) == 1
			},
			settings.getDouble("keyGap").coerceIn(0.0, 10.0),
			settings.getDouble("spaceHeight").coerceIn(4.0, 24.0),
		)

	override fun buildContent(group: ElementGroup) {
		val now = System.nanoTime()
		val perTick = settings.getInt("perTick") == 1
		for (key in KeyBindingAccess.Keybind.entries) {
			val held = !showPreview && KeyBindingAccess.held(key, perTick)
			val pressed =
				if (key == KeyBindingAccess.Keybind.JUMP && settings.getInt("jumpPulse") == 1)
					KeystrokesInput.jumpShown(held, now)
				else held
			fades
				.getValue(key)
				.update(
					pressed,
					now,
					settings.getDouble("bgFadeIn"),
					settings.getDouble("bgFadeOut"),
					settings.getDouble("textFadeIn"),
					settings.getDouble("textFadeOut"),
				)
		}
		for (tile in layout()) KeystrokeTile(tile, fades.getValue(tile.key))
			.buildContent(this, group)
	}

	override val width: Double
		get() = layout().maxOfOrNull { it.x + it.width } ?: 0.0

	override val height: Double
		get() = layout().maxOfOrNull { it.y + it.height } ?: 0.0



	companion object : ModDescriptor {
		override val displayName = "Keystrokes"
		override val id = "KeystrokesDisplay"
		override val supportedVersions get() = arrayOf("1.8.9", "1.21.10")
		internal fun createDefaultSettings(): Map<String, Any> = buildMap {
			put("rowOrder", "MOVEMENT,SPACEBAR,MOUSE,SPRINT,SNEAK")
			for (row in KeystrokesLayout.Row.entries) put(
				row.settingKey,
				when (row) {
					KeystrokesLayout.Row.MOVEMENT,
					KeystrokesLayout.Row.SPACEBAR,
					KeystrokesLayout.Row.MOUSE -> 1
					else -> 0
				},
			)
			put("arrows", 0)
			put("cpsMode", 0)
			put("keyGap", 2.0)
			put("keyRadius", 4.0)
			put("spaceHeight", 11.0)
			put("spaceLineWidth", 11.0)
			put("spaceLineThickness", 1.0)
			put("jumpPulse", 0)
			put("perTick", 0)
			for (key in listOf("bgFadeIn", "bgFadeOut")) put(key, 75.0)
			for (key in listOf("textFadeIn", "textFadeOut")) put(key, 0.0)
			for ((prefix, color, alpha) in
			listOf(
				Triple("key", Color.WHITE, 255),
				Triple("keyPress", Color.BLACK, 255),
				Triple("background", Color.BLACK, 128),
				Triple("backgroundPress", Color.WHITE, 255),
			)) {
				put("${prefix}Color", color)
				put("${prefix}Chroma", false)
				put("${prefix}Alpha", alpha)
			}
		}

		private fun createSettingsSections(): List<SettingsSection> =
			listOf(
				SettingsGroup(8.0, KeystrokesRowsControl()),
				SettingsGroup(
					8.0,
					BooleanSettingControl("Movement Arrows", "arrows"),
					ChoiceSettingControl(
						"Click Counter",
						20.0,
						"cpsMode",
						"None",
						"Small",
						"Large",
						"Only",
					),
					BooleanSettingControl("Show Each Jump", "jumpPulse"),
					BooleanSettingControl("Per-Tick Updates", "perTick"),
				),
				SettingsGroup(
					8.0,
					SliderSettingControl("Key Spacing", "keyGap", 0.0, 10.0),
					SliderSettingControl("Key Corner Radius", "keyRadius", 0.0, 16.0),
					SliderSettingControl("Spacebar Height", "spaceHeight", 4.0, 24.0),
					SliderSettingControl("Spacebar Line Width", "spaceLineWidth", 1.0, 60.0),
					SliderSettingControl("Spacebar Line Thickness", "spaceLineThickness", 0.5, 6.0),
				),
				SettingsGroup(
					8.0,
					ColorSettingControl("Unpressed Key Color", "keyColor", "keyAlpha", "keyChroma"),
					ColorSettingControl(
						"Pressed Key Color",
						"keyPressColor",
						"keyPressAlpha",
						"keyPressChroma",
					),
					ColorSettingControl(
						"Unpressed BG Color",
						"backgroundColor",
						"backgroundAlpha",
						"backgroundChroma",
					),
					ColorSettingControl(
						"Pressed BG Color",
						"backgroundPressColor",
						"backgroundPressAlpha",
						"backgroundPressChroma",
					),
				),
				SettingsGroup(
					8.0,
					SliderSettingControl("Background Fade In (ms)", "bgFadeIn", 0.0, 250.0),
					SliderSettingControl("Background Fade Out (ms)", "bgFadeOut", 0.0, 250.0),
					SliderSettingControl("Text Fade In (ms)", "textFadeIn", 0.0, 250.0),
					SliderSettingControl("Text Fade Out (ms)", "textFadeOut", 0.0, 250.0),
				),
			)
	}
}
