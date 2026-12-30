package com.github.conditioner.artemis.mod.impl.cps

import com.github.conditioner.artemis.event.EventManager
import com.github.conditioner.artemis.event.impl.RenderGuiEvent
import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.mod.ScreenPosition
import com.github.conditioner.artemis.mod.impl.keystrokes.KeystrokesInput
import com.github.conditioner.artemis.platform.GameVersion
import com.github.conditioner.artemis.platform.Keybind
import com.github.conditioner.artemis.ui.hud.HudElements
import com.github.conditioner.artemis.ui.hud.HudTag
import com.github.conditioner.artemis.ui.hud.TagPosition
import com.github.conditioner.artemis.ui.render.Canvas
import com.github.conditioner.artemis.ui.theme.colorScheme
import java.awt.Color

class CpsHud : HudMod({ ScreenPosition(ScreenPosition.INSET_X, 0.111, ScreenPosition.Anchor.TOP_LEFT) }), ModDescriptor by Companion {
	val mode =
		settings.choice("mode", TagPosition.AFTER, "Mode", TagPosition.entries, { label.example(it, "6") })
	val button = settings.choice("button", 2, "Button", listOf("Left (Attack)", "Right (Use)", "Both"))
	val divider = settings.string("divider", " | ", "CPS Button Divider")
	val hideAfter = settings.double("hideAfter", 0.0, "Hide After (seconds, 0 = always show)", 0.0..30.0)

	init {
		settings.group()
		settings.show(background, "Background Color")
		settings.show(backgroundRadius, "Background Radius", 0.0..16.0)
	}

	val tag = settings.colorStyle("tag", colorScheme.silver, "CPS Tag Color")
	val cps = settings.colorStyle("cps", colorScheme.white, "CPS Color")

	override val look get() = super.look + mode

	private val presentation = ClickRatePresentation()
	private var current = ClickRateDisplay("0 | 0", true)

	init {
		KeystrokesInput.registerEvents()
		EventManager.register(this::sampleInput)
	}

	private fun options() =
		ClickRateOptions(button.value, divider.value, hideAfter.value)

	private val display: ClickRateDisplay
		get() =
			if (showPreview) ClickRateDisplay(ClickRatePresentation.text(9, 4, options()), true)
			else current

	fun sampleInput(event: RenderGuiEvent) {
		current = presentation.update(
			System.nanoTime(),
			KeystrokesInput.cps(Keybind.ATTACK),
			KeystrokesInput.cps(Keybind.USE),
			KeystrokesInput.lastPress(Keybind.ATTACK),
			KeystrokesInput.lastPress(Keybind.USE),
			options(),
		)
	}

	override fun Canvas.render() {
		val display = display
		if (!display.visible) return
		drawBackground()
		drawTagged(label, mode.value, display.text, tag, cps)
	}

	override val width: Double
		get() = HudElements.textWidth(label.join(mode.value, display.text))

	override val height: Double
		get() = HudElements.textHeight()

	companion object : ModDescriptor {
		private val label = HudTag("CPS ", " CPS")

		override val id = "CPS"
		override val previousIds = listOf("CPSDisplay")
		override val displayName = "CPS"
		override val description = "Clicks per second for each mouse button."
		override val supportedVersions = listOf(GameVersion.ONE_EIGHT_NINE, GameVersion.ONE_TWENTY_ONE_TEN)

	}
}
