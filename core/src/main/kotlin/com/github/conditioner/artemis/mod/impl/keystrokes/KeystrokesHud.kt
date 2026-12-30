package com.github.conditioner.artemis.mod.impl.keystrokes

import com.github.conditioner.artemis.mod.HudLayout
import com.github.conditioner.artemis.mod.MeasuredHud
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.mod.ScreenPosition
import com.github.conditioner.artemis.mod.settings.Labeled
import com.github.conditioner.artemis.mod.settings.Setting
import com.github.conditioner.artemis.platform.GameVersion
import com.github.conditioner.artemis.platform.Keybind
import com.github.conditioner.artemis.ui.hud.HudElements
import com.github.conditioner.artemis.ui.theme.colorScheme

class KeystrokesHud : MeasuredHud({ ScreenPosition(ScreenPosition.INSET_X, 1.0 - ScreenPosition.INSET_Y, ScreenPosition.Anchor.BOTTOM_LEFT) }), ModDescriptor by Companion {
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

	init {
		settings.add(KeystrokesRowsControl(rowOrder, rowShown))
		settings.group()
	}

	val arrows = settings.booleanAsInt("arrows", false, "Movement Arrows")
	val clickCounter = settings.choice("cpsMode", ClickCounter.NONE, "Click Counter")
	val jumpPulse = settings.booleanAsInt("jumpPulse", false, "Show Each Jump")
	val perTick = settings.booleanAsInt("perTick", false, "Per-Tick Updates")

	init {
		settings.group()
	}

	val keyGap = settings.double("keyGap", 1.5, "Key Spacing", 0.0..10.0)
	val keyRadius = settings.double("keyRadius", HudElements.PLATE_RADIUS, "Key Corner Radius", 0.0..16.0)
	val spaceHeight = settings.double("spaceHeight", 10.5, "Spacebar Height", 4.0..24.0)
	val spaceLineWidth = settings.double("spaceLineWidth", 16.0, "Spacebar Line Width", 1.0..60.0)
	val spaceLineThickness = settings.double("spaceLineThickness", 0.8, "Spacebar Line Thickness", 0.5..6.0)

	init {
		settings.group()
	}

	val key = settings.colorStyle("key", colorScheme.white, "Unpressed Key Color")
	val keyPress = settings.colorStyle("keyPress", colorScheme.onWhite, "Pressed Key Color")

	init {
		settings.show(background, "Unpressed BG Color")
	}

	val backgroundPress = settings.colorStyle("backgroundPress", colorScheme.white, "Pressed BG Color")

	init {
		settings.group()
	}

	val backgroundFadeIn = settings.double("bgFadeIn", 0.0, "Background Fade In (ms)", 0.0..250.0)
	val backgroundFadeOut = settings.double("bgFadeOut", 120.0, "Background Fade Out (ms)", 0.0..250.0)
	val textFadeIn = settings.double("textFadeIn", 0.0, "Text Fade In (ms)", 0.0..250.0)
	val textFadeOut = settings.double("textFadeOut", 120.0, "Text Fade Out (ms)", 0.0..250.0)

	override val look
		get() =
			super.look +
				listOf(
					keyGap, keyRadius, spaceHeight, spaceLineWidth, spaceLineThickness,
					backgroundFadeIn, backgroundFadeOut, textFadeIn, textFadeOut,
				)

	private val fades = Keybind.entries.associateWith { KeyFade() }

	override fun beginRender() {
		KeystrokesInput.registerEvents()
	}

	override fun measure(): HudLayout {
		val tiles =
			KeystrokesLayout.tiles(
				rowOrder.value.filter { rowShown.getValue(it).value },
				keyGap.value.coerceIn(0.0, 10.0),
				spaceHeight.value.coerceIn(4.0, 24.0),
			)
		if (tiles.isEmpty()) return HudLayout.EMPTY
		return HudLayout(tiles.maxOf { it.x + it.width }, tiles.maxOf { it.y + it.height }) {
			updateFades()
			for (tile in tiles) at(tile.x, tile.y) {
				KeystrokeTile(tile, fades.getValue(tile.key)).draw(this@KeystrokesHud, this)
			}
		}
	}

	private fun updateFades() {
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
	}

	companion object : ModDescriptor {
		override val id = "Keystrokes"
		override val previousIds = listOf("KeystrokesDisplay")
		override val displayName = "Keystrokes"
		override val description = "Movement keys and clicks, lit as pressed."
		override val supportedVersions = listOf(GameVersion.ONE_EIGHT_NINE, GameVersion.ONE_TWENTY_ONE_TEN)

	}
}
