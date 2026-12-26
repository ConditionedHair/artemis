package com.github.conditioner.artemis.ui.screen

import com.github.conditioner.artemis.client.ArtemisClient.platform
import com.github.conditioner.artemis.client.ClientPreferences
import com.github.conditioner.artemis.input.InputCodes.KeyMapping
import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.mod.settings.ModSettingsStore
import com.github.conditioner.artemis.ui.callback.Closed
import com.github.conditioner.artemis.ui.callback.InputCancelled
import com.github.conditioner.artemis.ui.callback.Opened
import com.github.conditioner.artemis.ui.callback.Pressed
import com.github.conditioner.artemis.ui.callback.Released
import com.github.conditioner.artemis.ui.callback.Updated
import com.github.conditioner.artemis.ui.component.configure
import com.github.conditioner.artemis.ui.component.impl.CustomWidget
import com.github.conditioner.artemis.ui.hud.editor.HudBox
import com.github.conditioner.artemis.ui.hud.editor.HudDrag
import com.github.conditioner.artemis.ui.hud.editor.HudEditorDock
import com.github.conditioner.artemis.ui.hud.editor.HudEditorToolbar
import com.github.conditioner.artemis.ui.hud.editor.HudSnapping
import com.github.conditioner.artemis.ui.hud.editor.OutlineState
import com.github.conditioner.artemis.ui.hud.editor.SnapMode
import com.github.conditioner.artemis.ui.hud.editor.box
import com.github.conditioner.artemis.ui.hud.editor.drawGrid
import com.github.conditioner.artemis.ui.hud.editor.drawGuides
import com.github.conditioner.artemis.ui.hud.editor.drawLabelChip
import com.github.conditioner.artemis.ui.hud.editor.drawOutline
import com.github.conditioner.artemis.ui.hud.editor.moveTo
import com.github.conditioner.artemis.ui.layout.StackLayout
import com.github.conditioner.artemis.ui.render.Canvas
import com.github.conditioner.artemis.util.Maths

class HudEditorScreen(draggableMods: List<HudMod>) : Screen() {
	private val mods = draggableMods.toList()
	private val dock = HudEditorDock(dragging = { drag != null }, resetLayout = ::resetLayout)
	private val toolbar = HudEditorToolbar(selected = { selected }, dragging = { drag != null })
	private var selected: HudMod? = null
	private var drag: HudDrag? = null
	private var snapping: HudSnapping? = null
	private var boxes = emptyList<HudBox>()
	private var pointerX = 0.0
	private var pointerY = 0.0

	override val usesMenuFont = true

	init {
		on<Opened> { dock.slideIn() }
		on<Closed> { mods.forEach(ModSettingsStore::save) }
	}

	override fun init() {
		layout = StackLayout()
		children(layoutView(), toolbar, dock)
	}

	private fun layoutView() =
		CustomWidget().configure {
			fill()
			on<Pressed> {
				it.consume()
				grab(it.mouseX, it.mouseY)
			}
			on<Released> { drag = null }
			on<InputCancelled> { drag = null }
			on<Updated> { updateLayout() }
			onRender { drawLayout() }
		}

	private fun Canvas.drawLayout() {
		if (ClientPreferences.hudGrid.value) drawGrid()
		for (box in boxes) {
			drawOutline(box, OutlineState(box.mod == selected, drag?.takeIf { it.mod == box.mod }, pointerX, pointerY))
		}
		snapping?.let { drawGuides(it) }
		selected?.box()?.takeIf { it.hasContent }?.let { drawLabelChip(it) }
	}

	private fun visibleBoxes() = mods.filter { it.enabled.value }.map { it.box() }.filter { it.hasContent }

	private fun updateLayout() {
		if (drag == null) {
			pointerX = platform.input.mouseX
			pointerY = platform.input.mouseY
		}
		if (selected?.enabled?.value != true) selected = null
		boxes = visibleBoxes()
		snapping = null
		drag?.let(::updateDrag)
	}

	private fun updateDrag(current: HudDrag) {
		if (current.mod.locked.value || boxes.none { it.mod == current.mod }) {
			drag = null
			return
		}
		val next = HudSnapping(SnapMode.current, boxes.filter { it.mod != current.mod })
		current.update(platform.input.mouseX, platform.input.mouseY, next)
		snapping = next
	}

	private fun grab(mouseX: Double, mouseY: Double) {
		val grabbed = visibleBoxes().asReversed().firstNotNullOfOrNull { HudDrag.grab(it, mouseX, mouseY) }
		selected = grabbed?.mod
		drag = grabbed?.takeUnless { it.mod.locked.value }
	}

	override fun keyTyped(key: KeyMapping?, character: Char, repeatEvent: Boolean) {
		val step = if (ClientPreferences.hudGrid.value && !SnapMode.freePlacement) HudSnapping.GRID_STEP else 1.0
		when (key) {
			KeyMapping.KEY_ESCAPE -> if (selected != null) selected = null else ScreenController.close(this)
			KeyMapping.KEY_LEFT -> nudge(-step, 0.0)
			KeyMapping.KEY_RIGHT -> nudge(step, 0.0)
			KeyMapping.KEY_UP -> nudge(0.0, -step)
			KeyMapping.KEY_DOWN -> nudge(0.0, step)
			else -> Unit
		}
	}

	private fun nudge(deltaX: Double, deltaY: Double) {
		val box = selected?.box() ?: return
		if (drag != null || box.mod.locked.value || !box.hasContent) return
		box.mod.moveTo(
			Maths.clampPosition(box.x + deltaX, box.width, 0.0, platform.scaledWidth),
			Maths.clampPosition(box.y + deltaY, box.height, 0.0, platform.scaledHeight),
		)
	}

	private fun resetLayout() {
		for (mod in mods.filterNot { it.locked.value }) {
			mod.resetLayout()
			ModSettingsStore.save(mod)
		}
	}
}
