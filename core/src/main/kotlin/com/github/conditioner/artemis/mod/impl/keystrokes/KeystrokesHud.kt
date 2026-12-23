package com.github.conditioner.artemis.mod.impl.keystrokes

import com.github.conditioner.artemis.platform.Keybind
import com.github.conditioner.artemis.platform.GameVersion
import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.mod.settings.Setting
import com.github.conditioner.artemis.mod.settings.Labeled
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.settings.control.BooleanSettingControl
import com.github.conditioner.artemis.ui.settings.control.ChoiceSettingControl
import com.github.conditioner.artemis.ui.settings.control.ColorSettingControl
import com.github.conditioner.artemis.ui.settings.control.SliderSettingControl
import com.github.conditioner.artemis.ui.settings.section.SettingsGroup
import com.github.conditioner.artemis.ui.settings.section.SettingsSection
import java.awt.Color

class KeystrokesHud : HudMod(), ModDescriptor by Companion {
	enum class ClickCounter(override val label: String) : Labeled {
		NONE("None"),
		SMALL("Small"),
		LARGE("Large"),
		ONLY("Only"),
	}

	internal val rowOrder =
		settings.mapped(
			"rowOrder",
			KeystrokesLayout.Row.entries.toList(),
			KeystrokesLayout::order,
			{ rows: List<KeystrokesLayout.Row> -> rows.joinToString(",") { it.name } },
		)
	internal val rowShown: Map<KeystrokesLayout.Row, Setting<Boolean>> =
		KeystrokesLayout.Row.entries.associateWith { row ->
			settings.booleanAsInt(
				row.settingKey,
				row == KeystrokesLayout.Row.MOVEMENT ||
					row == KeystrokesLayout.Row.SPACEBAR ||
					row == KeystrokesLayout.Row.MOUSE,
			)
		}
	val arrows = settings.booleanAsInt("arrows", false)
	val clickCounter = settings.choice("cpsMode", ClickCounter.NONE)
	val keyGap = settings.double("keyGap", 2.0)
	val keyRadius = settings.double("keyRadius", 4.0)
	val spaceHeight = settings.double("spaceHeight", 11.0)
	val spaceLineWidth = settings.double("spaceLineWidth", 11.0)
	val spaceLineThickness = settings.double("spaceLineThickness", 1.0)
	val jumpPulse = settings.booleanAsInt("jumpPulse", false)
	val perTick = settings.booleanAsInt("perTick", false)
	val backgroundFadeIn = settings.double("bgFadeIn", 75.0)
	val backgroundFadeOut = settings.double("bgFadeOut", 75.0)
	val textFadeIn = settings.double("textFadeIn", 0.0)
	val textFadeOut = settings.double("textFadeOut", 0.0)
	val key = settings.colorStyle("key", Color.WHITE)
	val keyPress = settings.colorStyle("keyPress", Color.BLACK)
	val backgroundPress = settings.colorStyle("backgroundPress", Color.WHITE)

	override val settingsSections: List<SettingsSection> =
		listOf(
			SettingsGroup(KeystrokesRowsControl(rowOrder, rowShown)),
			SettingsGroup(
				BooleanSettingControl("Movement Arrows", arrows),
				ChoiceSettingControl("Click Counter", clickCounter),
				BooleanSettingControl("Show Each Jump", jumpPulse),
				BooleanSettingControl("Per-Tick Updates", perTick),
			),
			SettingsGroup(
				SliderSettingControl("Key Spacing", keyGap, 0.0, 10.0),
				SliderSettingControl("Key Corner Radius", keyRadius, 0.0, 16.0),
				SliderSettingControl("Spacebar Height", spaceHeight, 4.0, 24.0),
				SliderSettingControl("Spacebar Line Width", spaceLineWidth, 1.0, 60.0),
				SliderSettingControl("Spacebar Line Thickness", spaceLineThickness, 0.5, 6.0),
			),
			SettingsGroup(
				ColorSettingControl("Unpressed Key Color", key),
				ColorSettingControl("Pressed Key Color", keyPress),
				ColorSettingControl("Unpressed BG Color", background),
				ColorSettingControl("Pressed BG Color", backgroundPress),
			),
			SettingsGroup(
				SliderSettingControl("Background Fade In (ms)", backgroundFadeIn, 0.0, 250.0),
				SliderSettingControl("Background Fade Out (ms)", backgroundFadeOut, 0.0, 250.0),
				SliderSettingControl("Text Fade In (ms)", textFadeIn, 0.0, 250.0),
				SliderSettingControl("Text Fade Out (ms)", textFadeOut, 0.0, 250.0),
			),
		)

	private val fades = Keybind.entries.associateWith { KeyFade() }

	override fun beginRender() {
		KeystrokesInput.registerEvents()
	}

	private fun layout(): List<KeystrokesLayout.Tile> =
		KeystrokesLayout.tiles(
			rowOrder.value.filter { rowShown.getValue(it).value },
			keyGap.value.coerceIn(0.0, 10.0),
			spaceHeight.value.coerceIn(4.0, 24.0),
		)

	override fun buildContent(group: ElementGroup) {
		val now = System.nanoTime()
		val perTick = perTick.value
		for (key in Keybind.entries) {
			val held = !showPreview && KeyBindingAccess.held(key, perTick)
			val pressed =
				if (key == Keybind.JUMP && jumpPulse.value)
					KeystrokesInput.jumpShown(held, now)
				else held
			fades
				.getValue(key)
				.update(
					pressed,
					now,
					backgroundFadeIn.value,
					backgroundFadeOut.value,
					textFadeIn.value,
					textFadeOut.value,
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
		override val id = "KeystrokesDisplay"
		override val displayName = "Keystrokes"
		override val description = "Movement keys and clicks, lit as pressed."
		override val supportedVersions = listOf(GameVersion.ONE_EIGHT_NINE, GameVersion.ONE_TWENTY_ONE_TEN)

	}
}
