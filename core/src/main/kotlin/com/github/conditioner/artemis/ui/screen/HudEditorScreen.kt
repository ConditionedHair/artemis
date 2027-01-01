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
import com.github.conditioner.artemis.ui.hud.HudGlide
import com.github.conditioner.artemis.ui.hud.editor.GridMotion
import com.github.conditioner.artemis.ui.hud.editor.GuideMotion
import com.github.conditioner.artemis.ui.hud.editor.HudBox
import com.github.conditioner.artemis.ui.hud.editor.HudDrag
import com.github.conditioner.artemis.ui.hud.editor.HudEditorDock
import com.github.conditioner.artemis.ui.hud.editor.HudEditorToolbar
import com.github.conditioner.artemis.ui.hud.editor.HudSnapping
import com.github.conditioner.artemis.ui.hud.editor.OutlineMotion
import com.github.conditioner.artemis.ui.hud.editor.OutlineState
import com.github.conditioner.artemis.ui.hud.editor.SelectionMotion
import com.github.conditioner.artemis.ui.hud.editor.SnapMode
import com.github.conditioner.artemis.ui.hud.editor.box
import com.github.conditioner.artemis.ui.hud.editor.drawGrid
import com.github.conditioner.artemis.ui.hud.editor.drawGuide
import com.github.conditioner.artemis.ui.hud.editor.drawLabelChip
import com.github.conditioner.artemis.ui.hud.editor.drawOutline
import com.github.conditioner.artemis.ui.hud.editor.guideLines
import com.github.conditioner.artemis.ui.hud.editor.moveTo
import com.github.conditioner.artemis.ui.layout.StackLayout
import com.github.conditioner.artemis.ui.motion.Animated
import com.github.conditioner.artemis.ui.motion.Motion
import com.github.conditioner.artemis.ui.motion.MotionToken
import com.github.conditioner.artemis.ui.render.Canvas
import com.github.conditioner.artemis.util.Maths

class HudEditorScreen(draggableMods: List<HudMod>) : Screen() {
	private val mods = draggableMods.toList()
	private val dock = HudEditorDock(dragging = { drag != null }, resetLayout = ::resetLayout, leave = ::leave)
	private val selection = SelectionMotion()
	private val toolbar = HudEditorToolbar({ selected }, { drag != null }, selection) { presence }
	private val guides = GuideMotion()
	private val grid = GridMotion()
	private val outlines = HashMap<HudMod, OutlineMotion>()
	private val enter = Animated(0.0, MotionToken.ENTER, essential = true)
	private val exit = Animated(0.0, MotionToken.EXIT, essential = true)
	private var afterExit: (() -> Unit)? = null
	private var selected: HudMod? = null
	private var drag: HudDrag? = null
	private var boxes = emptyList<HudBox>()
	private var pointerX = 0.0
	private var pointerY = 0.0

	private val presence: Double
		get() = enter.value * (1 - exit.value)

	override val usesMenuFont = true

	init {
		on<Opened> {
			afterExit = null
			exit.snapTo(0.0)
			enter.play(0.0, 1.0)
			grid.reset()
		}
		on<Updated> { animateChrome() }
		on<Closed> {
			HudGlide.stop()
			mods.forEach(ModSettingsStore::save)
		}
	}

	override fun init() {
		layout = StackLayout()
		children(layoutView(), toolbar, dock)
	}

	private fun animateChrome() {
		dock.opacity = presence
		dock.offsetY = Motion.travel(DOCK_RISE * (1 - enter.value) + DOCK_SINK * exit.value)
		grid.update(ClientPreferences.hudGrid.value)
		val then = afterExit ?: return
		if (exit.value < 1.0) return
		afterExit = null
		ScreenController.close(this)
		then()
	}

	private fun leave(then: () -> Unit) {
		if (afterExit != null) return
		cancelInteraction()
		afterExit = then
		exit.animateTo(1.0)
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
			on<Updated> {
				opacity = presence
				updateLayout()
			}
			onRender { drawLayout() }
		}

	private fun Canvas.drawLayout() {
		drawGrid(grid)
		for (box in boxes) {
			val state = OutlineState(box.mod == selected, drag?.takeIf { it.mod == box.mod }, pointerX, pointerY)
			val motion = outlines.getOrPut(box.mod, ::OutlineMotion)
			motion.update(box, state)
			drawOutline(box, state, motion)
		}
		guides.guides.forEach { drawGuide(it) }
		selection.mod?.box()?.takeIf { it.hasContent }?.let { drawLabelChip(it, selection) }
	}

	private fun visibleBoxes() = mods.filter { it.enabled.value }.map { it.box() }.filter { it.hasContent }

	private fun updateLayout() {
		if (drag == null) {
			pointerX = platform.input.mouseX
			pointerY = platform.input.mouseY
		}
		if (selected?.enabled?.value != true) selected = null
		boxes = visibleBoxes()
		val snapping = drag?.let(::updateDrag)
		guides.update(snapping?.guideLines().orEmpty(), drag?.mod?.box())
		selection.update(selected)
	}

	private fun updateDrag(current: HudDrag): HudSnapping? {
		if (current.mod.locked.value || boxes.none { it.mod == current.mod }) {
			drag = null
			return null
		}
		val next = HudSnapping(SnapMode.current, boxes.filter { it.mod != current.mod })
		current.update(platform.input.mouseX, platform.input.mouseY, next)
		return next
	}

	private fun grab(mouseX: Double, mouseY: Double) {
		HudGlide.stop()
		val grabbed = visibleBoxes().asReversed().firstNotNullOfOrNull { HudDrag.grab(it, mouseX, mouseY) }
		selected = grabbed?.mod
		drag = grabbed?.takeUnless { it.mod.locked.value }
	}

	override fun keyTyped(key: KeyMapping?, character: Char, repeatEvent: Boolean) {
		val step = if (ClientPreferences.hudGrid.value && !SnapMode.freePlacement) HudSnapping.GRID_STEP else 1.0
		when (key) {
			KeyMapping.KEY_ESCAPE -> if (selected != null) selected = null else leave {}
			KeyMapping.KEY_LEFT -> nudge(-step, 0.0)
			KeyMapping.KEY_RIGHT -> nudge(step, 0.0)
			KeyMapping.KEY_UP -> nudge(0.0, -step)
			KeyMapping.KEY_DOWN -> nudge(0.0, step)
			else -> Unit
		}
	}

	private fun nudge(deltaX: Double, deltaY: Double) {
		selected?.let(HudGlide::stop)
		val box = selected?.box() ?: return
		if (drag != null || box.mod.locked.value || !box.hasContent) return
		box.mod.moveTo(
			Maths.clampPosition(box.x + deltaX, box.width, 0.0, platform.scaledWidth),
			Maths.clampPosition(box.y + deltaY, box.height, 0.0, platform.scaledHeight),
		)
	}

	private fun resetLayout() {
		for (mod in mods.filterNot { it.locked.value }) {
			val before = mod.box()
			HudGlide.stop(mod)
			mod.resetLayout()
			val after = mod.box()
			if (before.hasContent && after.hasContent) {
				HudGlide.start(mod, before.x - after.x, before.y - after.y, before.width / after.width)
			}
			ModSettingsStore.save(mod)
		}
	}

	private companion object {
		const val DOCK_RISE = 12.0
		const val DOCK_SINK = 6.0
	}
}
