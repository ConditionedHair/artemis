package com.github.conditioner.artemis.ui.screen

import com.github.conditioner.artemis.client.ArtemisClient.platform
import com.github.conditioner.artemis.client.ClientPreferences
import com.github.conditioner.artemis.input.InputCodes
import com.github.conditioner.artemis.input.InputState
import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.mod.ModRegistry
import com.github.conditioner.artemis.mod.ScreenPosition
import com.github.conditioner.artemis.mod.settings.ModSettingsStore
import com.github.conditioner.artemis.platform.PlatformInput
import com.github.conditioner.artemis.ui.element.DrawableElement
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.element.HollowRectangleElement
import com.github.conditioner.artemis.ui.element.ImageElement
import com.github.conditioner.artemis.ui.element.RoundedRectangleElement
import com.github.conditioner.artemis.ui.element.HollowRoundedRectangleElement
import com.github.conditioner.artemis.ui.element.RectangleElement
import com.github.conditioner.artemis.ui.element.text.TextElement
import com.github.conditioner.artemis.ui.motion.Animated
import com.github.conditioner.artemis.ui.motion.MotionToken
import com.github.conditioner.artemis.ui.render.UiIcon
import com.github.conditioner.artemis.ui.retained.GlyphShape
import com.github.conditioner.artemis.ui.retained.Glyphs
import com.github.conditioner.artemis.ui.retained.Theme
import com.github.conditioner.artemis.util.Maths
import java.awt.Color
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Drag-and-resize editor for enabled HUD modules. Moves snap to module edges, the screen centre and,
 * when shown, an 8-pixel grid; Shift places freely and the arrow keys nudge the selection.
 */
open class HudEditorScreen(draggableMods: List<HudMod>) : Screen(true) {
	private enum class DragHandle {
		NONE,
		MOVE,
		TOP_RIGHT,
		TOP_LEFT,
		BOTTOM_LEFT,
		BOTTOM_RIGHT;

		val isLeft: Boolean
			get() = this == TOP_LEFT || this == BOTTOM_LEFT

		val isTop: Boolean
			get() = this == TOP_LEFT || this == TOP_RIGHT
	}

	private val mods = draggableMods.toList()
	private var draggedMod: HudMod? = null
	private var dragHandle = DragHandle.NONE
	private var dragStartModX = 0.0
	private var dragStartModY = 0.0
	private var dragStartScale = 0.0
	private var dragStartMouseX = 0.0
	private var dragStartMouseY = 0.0
	private var hoverX = 0.0
	private var hoverY = 0.0
	private var mouseDown = false
	private var selected: HudMod? = null
	private val rise = Animated(0.0, MotionToken.SPRING)

	override fun init() {
		rise.play(0.0, 1.0, MotionToken.SPRING, 60L)
	}

	private val chrome: ChromeLayout
		get() = chromeLayout(platform.scaledWidth, platform.scaledHeight, rise.value)

	override fun renderScreen() {
		if (!mouseDown) {
			hoverX = InputState.mouseX
			hoverY = InputState.mouseY
		}
		if (selected?.enabled?.value != true) selected = null
		if (ClientPreferences.hudGrid.value) addGrid()
		val enabled = mods.filter { it.enabled.value }
		enabled.forEach(::addModuleOverlay)
		if (mouseDown && draggedMod != null) updateDraggedModule()
		// Controls sit above all module bodies and do not scale with HUD content.
		selected?.let {
			addLabelChip(it)
			addModuleActions(it, 0)
		}
		addDock(chrome)
		render()
	}

	/**
	 * Grid cells are fixed GUI units, so with Auto GUI scale they keep the same physical size on
	 * standard and high-density displays alike.
	 */
	private val gridStep: Double
		get() = GRID_UNITS

	private val gridSnapping: Boolean
		get() = ClientPreferences.hudGrid.value && !freePlacement

	/** Snaps whichever edge of a span lies nearer a grid line, so right- and bottom-aligned modules stay aligned. */
	private fun snapSpanToGrid(start: Double, size: Double): Double {
		val step = gridStep
		val leading = Math.round(start / step) * step - start
		val trailing = Math.round((start + size) / step) * step - (start + size)
		return start + if (abs(leading) <= abs(trailing)) leading else trailing
	}

	private val freePlacement: Boolean
		get() =
			PlatformInput.current.isDown(InputCodes.KeyMapping.KEY_LSHIFT) ||
				PlatformInput.current.isDown(InputCodes.KeyMapping.KEY_RSHIFT)

	private fun addGrid() {
		val step = gridStep
		val width = platform.scaledWidth
		val height = platform.scaledHeight
		var index = 0
		while (index * step <= width) {
			addChild(RectangleElement("gridX", index * step, 0.0, 0.5, height, if (index % 4 == 0) GRID_MAJOR else GRID_MINOR))
			index++
		}
		index = 0
		while (index * step <= height) {
			addChild(RectangleElement("gridY", 0.0, index * step, width, 0.5, if (index % 4 == 0) GRID_MAJOR else GRID_MINOR))
			index++
		}
	}

	/** Name and top-left position above the selection, flipping below near the top edge. */
	private fun addLabelChip(mod: HudMod) {
		if (!hasContent(mod)) return
		val renderer = ScreenController.renderer
		val position = mod.position.value
		val x = position.getAbsoluteX(mod)
		val y = position.getAbsoluteY(mod)
		val name = mod.displayName
		val coordinates = "${x.roundToInt()}, ${y.roundToInt()}"
		val scale = CHIP_TEXT_SCALE
		val nameWidth = renderer.getStringWidth(name) * scale
		val width = nameWidth + 4.0 + renderer.getStringWidth(coordinates) * scale + 8.0
		val height = renderer.fontHeight * scale + 4.0
		val top = if (y - height - 3.0 >= 0.0) y - height - 3.0 else y + mod.realHeight * mod.scale.value + 3.0
		val left = x.coerceIn(0.0, (platform.scaledWidth - width).coerceAtLeast(0.0))
		val chip = ElementGroup("chip", left, top, 1.0, 1.0, Color.WHITE)
		addChild(chip)
		chip.addChild(RoundedRectangleElement("surface", 0.0, 0.0, width, height, 2.5, Theme.accent))
		chip.addChild(TextElement("name", name, 4.0, 2.0, scale, scale, Theme.accentInk))
		chip.addChild(TextElement("position", coordinates, 8.0 + nameWidth, 2.0, scale, scale, CHIP_MUTED))
	}

	private fun addModuleOverlay(mod: HudMod) {
		if (!hasContent(mod)) return
		val position = mod.position.value
		val scale = mod.scale.value
		val x = position.getAbsoluteX(mod)
		val y = position.getAbsoluteY(mod)
		val width = mod.realWidth * scale
		val height = mod.realHeight * scale
		val overlay = ElementGroup("group", x, y, 1.0, 1.0, Color.WHITE)
		addChild(overlay)
		val bodyHovered = hoverX > x && hoverX < x + width && hoverY > y && hoverY < y + height
		val locked = mod.locked.value
		val active = mod == selected || mod == draggedMod || bodyHovered
		if (!locked && active) {
			addResizeHandle(overlay, mod, DragHandle.TOP_RIGHT, "1", width, 0.0, x, y)
			addResizeHandle(overlay, mod, DragHandle.TOP_LEFT, "2", 0.0, 0.0, x, y)
			addResizeHandle(overlay, mod, DragHandle.BOTTOM_LEFT, "3", 0.0, height, x, y)
			addResizeHandle(overlay, mod, DragHandle.BOTTOM_RIGHT, "4", width, height, x, y)
		}
		overlay.addChild(
			HollowRectangleElement(
				"border",
				0.0,
				0.0,
				width,
				height,
				0.5,
				when {
					locked -> Theme.muted
					mod == draggedMod || bodyHovered -> Theme.accent
					else -> Theme.border
				},
			)
		)
		if (locked) {
			val badge = ElementGroup("lock-badge", width - LOCK_BADGE_SIZE - 1.0, 1.0, 1.0, 1.0, Color.WHITE)
			overlay.addChild(badge)
			badge.addChild(RoundedRectangleElement("surface", 0.0, 0.0, LOCK_BADGE_SIZE, LOCK_BADGE_SIZE, 1.5, Theme.surface))
			badge.addChild(actionIcon(LOCKED_CELL, 1.0, LOCK_BADGE_SIZE - 2.0))
		}
	}


	private fun moduleActions(mod: HudMod): ActionBar {
		val position = mod.position.value
		val scale = mod.scale.value
		val hasContent = hasContent(mod)
		return actionBar(
			position.getAbsoluteX(mod), position.getAbsoluteY(mod),
			if (hasContent) mod.realWidth * scale else 0.0,
			if (hasContent) mod.realHeight * scale else 0.0,
			platform.scaledWidth, platform.scaledHeight,
		)
	}

	private fun addModuleActions(mod: HudMod, index: Int) {
		val bar = moduleActions(mod)
		addChild(RoundedRectangleElement("toolbar-$index", bar.x, bar.y, ACTION_WIDTH * bar.scale, ACTION_HEIGHT * bar.scale, 4.0 * bar.scale, Theme.surface))
		for (action in ModuleAction.entries) {
			val x = bar.x + (ACTION_PADDING + action.ordinal * (ACTION_SIZE + ACTION_GAP)) * bar.scale
			val group = ElementGroup("actions-$index-${action.name}", x, bar.y + ACTION_PADDING * bar.scale, bar.scale, bar.scale, Color.WHITE)
			addChild(group)
			if (bar.hit(hoverX, hoverY) == action) {
				group.addChild(RoundedRectangleElement("hover", 0.0, 0.0, ACTION_SIZE, ACTION_SIZE, 2.0, Theme.hover))
			}
			val cell =
				when (action) {
					ModuleAction.LOCK -> if (mod.locked.value) LOCKED_CELL else UNLOCKED_CELL
					else -> action.ordinal
				}
			group.addChild(actionIcon(cell, 1.5, 9.0))
		}
	}

	/** SETTINGS and REMOVE index [ACTION_RESOURCE] by ordinal; LOCK uses its two padlock cells. */
	private fun actionIcon(cell: Int, offset: Double, size: Double) =
		ImageElement("icon", ACTION_RESOURCE, offset, offset, size, size,
			cell * UiIcon.CELL_SIZE, 0.0, UiIcon.CELL_SIZE, UiIcon.CELL_SIZE,
			ACTION_SPRITE_CELLS * UiIcon.CELL_SIZE, UiIcon.CELL_SIZE, Color.WHITE)

	internal enum class ModuleAction { SETTINGS, REMOVE, LOCK }

	internal data class ActionBar(val x: Double, val y: Double, val scale: Double = 1.0) {
		fun contains(mouseX: Double, mouseY: Double): Boolean =
			mouseX >= x && mouseX < x + ACTION_WIDTH * scale && mouseY >= y && mouseY < y + ACTION_HEIGHT * scale

		fun hit(mouseX: Double, mouseY: Double): ModuleAction? {
			if (!contains(mouseX, mouseY) || scale <= 0.0) return null
			val localX = (mouseX - x) / scale
			val localY = (mouseY - y) / scale
			if (localY < ACTION_PADDING || localY >= ACTION_PADDING + ACTION_SIZE) return null
			return ModuleAction.entries.firstOrNull {
				val left = ACTION_PADDING + it.ordinal * (ACTION_SIZE + ACTION_GAP)
				localX >= left && localX < left + ACTION_SIZE
			}
		}
	}

	private fun addResizeHandle(
		overlay: ElementGroup,
		mod: HudMod,
		handle: DragHandle,
		name: String,
		localX: Double,
		localY: Double,
		moduleX: Double,
		moduleY: Double,
	) {
		val hovered = nearHandle(moduleX + localX, moduleY + localY, hoverX, hoverY)
		val grabbed = mod == draggedMod && dragHandle == handle
		val size = if (hovered || grabbed) 3.5 else 3.0
		overlay.addChild(RoundedRectangleElement("$name-ring", localX - size / 2, localY - size / 2, size, size, 0.8, Theme.accent))
		overlay.addChild(
			RoundedRectangleElement(
				name,
				localX - size / 2 + 0.6,
				localY - size / 2 + 0.6,
				size - 1.2,
				size - 1.2,
				0.4,
				if (grabbed) Theme.accent else Color.WHITE,
			)
		)
	}

	private fun addDock(chrome: ChromeLayout) {
		if (chrome.dockScale <= 0.0) return
		val dock = ElementGroup("editor-dock", chrome.dock.x, chrome.dock.y, chrome.dockScale, chrome.dockScale, Color.WHITE)
		addChild(dock)
		dock.addChild(RoundedRectangleElement("shadow", 0.0, 2.0, DOCK_WIDTH, DOCK_HEIGHT, Theme.PANEL_RADIUS, DOCK_SHADOW))
		dock.addChild(RoundedRectangleElement("surface", 0.0, 0.0, DOCK_WIDTH, DOCK_HEIGHT, Theme.PANEL_RADIUS, Theme.surface))
		dock.addChild(HollowRoundedRectangleElement("border", 0.0, 0.0, DOCK_WIDTH, DOCK_HEIGHT, Theme.PANEL_RADIUS, 0.5, Theme.border))
		for (action in DockAction.entries) {
			val bounds = chrome.action(action)
			val x = (bounds.x - chrome.dock.x) / chrome.dockScale
			val y = (bounds.y - chrome.dock.y) / chrome.dockScale
			val hovered = bounds.contains(hoverX, hoverY)
			val on = isOn(action)
			val group = ElementGroup(action.name.lowercase(), x, y, 1.0, 1.0, Color.WHITE)
			dock.addChild(group)
			val width = bounds.width / chrome.dockScale
			val height = bounds.height / chrome.dockScale
			val fill =
				when {
					action == DockAction.DONE -> if (hovered) DONE_HOVER else Theme.accent
					on -> Theme.selected
					hovered -> Theme.hover
					else -> Theme.control
				}
			group.addChild(RoundedRectangleElement("control", 0.0, 0.0, width, height, Theme.CONTROL_RADIUS, fill))
			if (on) group.addChild(HollowRoundedRectangleElement("on", 0.0, 0.0, width, height, Theme.CONTROL_RADIUS, 0.5, Theme.cardOnBorder))
			val ink =
				when {
					action == DockAction.DONE -> Theme.accentInk
					on -> Theme.accent
					else -> Theme.text
				}
			val glyph = action.glyph
			if (glyph != null) group.addChild(GlyphElement("glyph", glyph, 7.0, (height - 9.0) / 2, 9.0, ink))
			val label = action.label
			val textLeft = if (glyph != null) 20.0 else 0.0
			val scale = labelScale(label, width - textLeft - 6.0, 16.0, 0.85)
			val textWidth = ScreenController.renderer.getStringWidth(label) * scale
			val textX = if (glyph != null) textLeft else (width - textWidth) / 2
			group.addChild(TextElement("label", label, textX, (height - ScreenController.renderer.fontHeight * scale) / 2, scale, scale, ink))
		}
	}

	private fun isOn(action: DockAction) =
		when (action) {
			DockAction.SNAP -> ClientPreferences.hudSnap.value
			DockAction.GRID -> ClientPreferences.hudGrid.value
			else -> false
		}

	/** A vector glyph inside the legacy element tree. */
	private class GlyphElement(name: String, private val shape: GlyphShape, x: Double, y: Double, private val size: Double, color: Color) :
		DrawableElement(name, x, y, 1.0, 1.0, color) {
		override val width: Double
			get() = size * xScale

		override val height: Double
			get() = size * yScale

		override fun render(left: Double, top: Double, xScale: Double, yScale: Double, color: Color) {
			Glyphs.draw(ScreenController.renderer, shape, left, top, size * xScale, color)
		}
	}

	private fun labelScale(text: String, width: Double, height: Double, preferred: Double = 1.0): Double =
		minOf(preferred, width / ScreenController.renderer.getStringWidth(text).coerceAtLeast(1), height / ScreenController.renderer.fontHeight.coerceAtLeast(1))

	private fun updateDraggedModule() {
		val mod = draggedMod!!
		if (!mod.enabled.value || !hasContent(mod) || mod.locked.value) {
			cancelDrag()
			return
		}
		val savedPosition = mod.position.value
		val position =
			ScreenPosition(
				savedPosition.getAbsoluteX(mod) / platform.scaledWidth,
				savedPosition.getAbsoluteY(mod) / platform.scaledHeight,
				ScreenPosition.Anchor.TOP_LEFT,
			)
		// With the grid on, the grid is the only snap target so positions always land on its lines.
		val snapping = ClientPreferences.hudSnap.value && !freePlacement && !gridSnapping
		val xSnaps = if (snapping) collectSnapEdges(true) else emptyList()
		val ySnaps = if (snapping) collectSnapEdges(false) else emptyList()
		centreGuides.clear()
		val xGuides = ArrayList<Double>()
		val yGuides = ArrayList<Double>()
		if (dragHandle == DragHandle.MOVE) {
			moveModule(position, mod.scale.value, xSnaps, ySnaps, xGuides, yGuides)
		} else if (dragHandle != DragHandle.NONE) {
			resizeModule(position, xSnaps, ySnaps, xGuides, yGuides)
		}
		addAlignmentGuides(xGuides, yGuides)
		saveAnchoredPosition(mod, position)
	}

	private val centreGuides = ArrayList<Boolean>()

	private fun moveModule(
		position: ScreenPosition,
		scale: Double,
		xSnaps: List<Double>,
		ySnaps: List<Double>,
		xGuides: MutableList<Double>,
		yGuides: MutableList<Double>,
	) {
		val width = draggedMod!!.realWidth * scale
		val height = draggedMod!!.realHeight * scale
		var x =
			Maths.clampPosition(
				InputState.mouseX - dragStartMouseX + dragStartModX,
				width,
				0.0,
				platform.scaledWidth,
			)
		var y =
			Maths.clampPosition(
				InputState.mouseY - dragStartMouseY + dragStartModY,
				height,
				0.0,
				platform.scaledHeight,
			)
		if (!freePlacement) {
			if (gridSnapping) {
				x = Maths.clampPosition(snapSpanToGrid(x, width), width, 0.0, platform.scaledWidth)
				y = Maths.clampPosition(snapSpanToGrid(y, height), height, 0.0, platform.scaledHeight)
			} else if (ClientPreferences.hudSnap.value) {
				x = snapAndRecord(xSnaps, x, xGuides)
				x = snapAndRecord(xSnaps, x + width, xGuides) - width
				y = snapAndRecord(ySnaps, y, yGuides)
				y = snapAndRecord(ySnaps, y + height, yGuides) - height
				val centreX = platform.scaledWidth / 2
				val centreY = platform.scaledHeight / 2
				if (abs(x + width / 2 - centreX) < CENTRE_SNAP) {
					x = centreX - width / 2
					centreGuides.add(true)
				}
				if (abs(y + height / 2 - centreY) < CENTRE_SNAP) {
					y = centreY - height / 2
					centreGuides.add(false)
				}
			}
		}
		position.x = x / platform.scaledWidth
		position.y = y / platform.scaledHeight
	}

	private fun resizeModule(
		position: ScreenPosition,
		xSnaps: List<Double>,
		ySnaps: List<Double>,
		xGuides: MutableList<Double>,
		yGuides: MutableList<Double>,
	) {
		val mod = draggedMod!!
		val oldScale = mod.scale.value
		val width = mod.realWidth
		val height = mod.realHeight
		val mouseDelta = InputState.mouseX - dragStartMouseX
		var scale =
			Maths.clamp(
				dragStartScale + (if (dragHandle.isLeft) -mouseDelta else mouseDelta) / width,
				0.5,
				2.0,
			)
		val x = position.getAbsoluteX(mod)
		val y = position.getAbsoluteY(mod)

		// Resize about the opposite corner. Horizontal snapping precedes vertical snapping.
		if (gridSnapping) {
			// Scale is uniform, so only the dragged horizontal edge lands on a grid line.
			val right = x + width * oldScale
			val moving = if (dragHandle.isLeft) right - width * scale else x + width * scale
			val line = Math.round(moving / gridStep) * gridStep
			val snapped = Maths.clamp((if (dragHandle.isLeft) right - line else line - x) / width, 0.5, 2.0)
			if (snapped * width > 0.0) scale = snapped
		}
		val movingX = if (dragHandle.isLeft) x - (scale - oldScale) * width else x + width * scale
		val snappedX = nearestSnap(xSnaps, movingX)
		if (xSnaps.contains(snappedX)) {
			scale =
				if (dragHandle.isLeft) oldScale - (snappedX - x) / width else (snappedX - x) / width
			xGuides.add(snappedX)
		}
		val movingY = if (dragHandle.isTop) y - (scale - oldScale) * height else y + height * scale
		val snappedY = nearestSnap(ySnaps, movingY)
		if (ySnaps.contains(snappedY)) {
			scale =
				if (dragHandle.isTop) oldScale - (snappedY - y) / height
				else (snappedY - y) / height
			yGuides.add(snappedY)
		}
		mod.scale.value = scale
		position.adjust(
			if (dragHandle.isLeft) -(scale - oldScale) * width else 0.0,
			if (dragHandle.isTop) -(scale - oldScale) * height else 0.0,
		)
	}

	private fun addAlignmentGuides(xGuides: List<Double>, yGuides: List<Double>) {
		for (vertical in centreGuides) {
			if (vertical) addChild(RectangleElement("xCentre", platform.scaledWidth / 2 - 0.25, 0.0, 0.5, platform.scaledHeight, Theme.guide))
			else addChild(RectangleElement("yCentre", 0.0, platform.scaledHeight / 2 - 0.25, platform.scaledWidth, 0.5, Theme.guide))
		}
		for (x in xGuides) {
			addChild(RectangleElement("xAlign", x, 0.0, 0.5, platform.scaledHeight, alpha(Theme.accent, 160)))
		}
		for (y in yGuides) {
			addChild(RectangleElement("yAlign", 0.0, y, platform.scaledWidth, 0.5, alpha(Theme.accent, 160)))
		}
	}

	private fun saveAnchoredPosition(mod: HudMod, position: ScreenPosition) {
		val relativeCenterX =
			(position.getAbsoluteX(mod) + mod.realWidth / 2.0) / platform.scaledWidth
		val relativeCenterY =
			(position.getAbsoluteY(mod) + mod.realHeight / 2.0) / platform.scaledHeight
		val anchor =
			ScreenPosition.Anchor.getAnchor(
				anchorCoordinate(relativeCenterX),
				anchorCoordinate(relativeCenterY),
			)
		mod.position.value = position.updateAnchor(anchor!!, mod)
	}

	private fun snapAndRecord(
		edges: List<Double>,
		coordinate: Double,
		guides: MutableList<Double>,
	): Double {
		val snapped = nearestSnap(edges, coordinate)
		if (edges.contains(snapped)) guides.add(snapped)
		return snapped
	}

	private fun collectSnapEdges(horizontal: Boolean): List<Double> =
		mods.filter { it != draggedMod && it.enabled.value && hasContent(it) }
			.flatMap { mod ->
				val position = mod.position.value
				val start =
					if (horizontal) position.getAbsoluteX(mod) else position.getAbsoluteY(mod)
				val size = if (horizontal) mod.realWidth else mod.realHeight
				listOf(start, start + size * mod.scale.value)
			}

	override fun exit() {
		mods.forEach { mod ->
			ModSettingsStore.save(mod)
		}
	}

	override fun keyTyped(key: InputCodes.KeyMapping?, character: Char, repeatEvent: Boolean) {
		val step = if (freePlacement) 1.0 else if (ClientPreferences.hudGrid.value) gridStep else 1.0
		when (key) {
			InputCodes.KeyMapping.KEY_ESCAPE -> if (selected != null) selected = null else ScreenController.close(this)
			InputCodes.KeyMapping.KEY_LEFT -> nudge(-step, 0.0)
			InputCodes.KeyMapping.KEY_RIGHT -> nudge(step, 0.0)
			InputCodes.KeyMapping.KEY_UP -> nudge(0.0, -step)
			InputCodes.KeyMapping.KEY_DOWN -> nudge(0.0, step)
			else -> Unit
		}
	}

	/** Moves the selection by whole GUI units, kept on screen; locked modules stay put. */
	private fun nudge(deltaX: Double, deltaY: Double) {
		val mod = selected ?: return
		if (mouseDown || mod.locked.value || !hasContent(mod)) return
		val saved = mod.position.value
		val scale = mod.scale.value
		val x = Maths.clampPosition(saved.getAbsoluteX(mod) + deltaX, mod.realWidth * scale, 0.0, platform.scaledWidth)
		val y = Maths.clampPosition(saved.getAbsoluteY(mod) + deltaY, mod.realHeight * scale, 0.0, platform.scaledHeight)
		saveAnchoredPosition(mod, ScreenPosition(x / platform.scaledWidth, y / platform.scaledHeight, ScreenPosition.Anchor.TOP_LEFT))
	}

	/** Restores every module's default position and size; enabled and locked states stay. */
	private fun resetLayout() {
		for (mod in mods) {
			if (mod.locked.value) continue
			val defaults = mod.settings.defaults()
			mod.settings.values["position"] = defaults["position"]
			mod.settings.values["scale"] = defaults["scale"]
			ModSettingsStore.save(mod)
		}
	}

	override fun mouseClicked(button: Int, mouseX: Double, mouseY: Double) {
		if (button != 0) return
		cancelDrag()
		val chrome = chrome
		if (chrome.dock.contains(mouseX, mouseY)) {
			when (chrome.hit(mouseX, mouseY)) {
				DockAction.MODULES -> buttonPressed("settings")
				DockAction.SNAP -> {
					ClientPreferences.hudSnap.value = !ClientPreferences.hudSnap.value
					ClientPreferences.save()
				}
				DockAction.GRID -> {
					ClientPreferences.hudGrid.value = !ClientPreferences.hudGrid.value
					ClientPreferences.save()
				}
				DockAction.RESET -> resetLayout()
				DockAction.DONE -> ScreenController.close(this)
				null -> Unit // Dock padding must not start a drag underneath.
			}
			return
		}
		// Match paint order: the selection's toolbar first, then the frontmost module body.
		selected?.let { mod ->
			val bar = moduleActions(mod)
			when (bar.hit(mouseX, mouseY)) {
				ModuleAction.REMOVE -> {
					mod.enabled.value = false
					ModSettingsStore.save(mod)
					return
				}
				ModuleAction.LOCK -> {
					mod.locked.value = !mod.locked.value
					ModSettingsStore.save(mod)
					return
				}
				ModuleAction.SETTINGS -> {
					// Keep this editor underneath; closing settings reveals it without rebuilding.
					ScreenController.show(ModSettingsScreen(mod, true) {})
					return
				}
				null -> if (bar.contains(mouseX, mouseY)) return
			}
		}
		selected = null
		// Branding is decorative: modules beneath it must remain draggable.
		for (mod in mods.asReversed()) {
			if (!mod.enabled.value || !hasContent(mod)) continue
			val position = mod.position.value
			val x = position.getAbsoluteX(mod)
			val y = position.getAbsoluteY(mod)
			val scale = mod.scale.value
			val handle =
				hitTest(
					mouseX,
					mouseY,
					x,
					y,
					mod.realWidth * scale,
					mod.realHeight * scale,
				)
			if (handle != DragHandle.NONE) {
				selected = mod
				// A locked module still absorbs the click so modules beneath it do not move.
				if (mod.locked.value) return
				dragHandle = handle
				dragStartScale = scale
				dragStartModX = x
				dragStartModY = y
				draggedMod = mod
				dragStartMouseX = mouseX
				dragStartMouseY = mouseY
				mouseDown = true
				return
			}
		}
	}

	override fun mouseDragged(button: Int, mouseX: Double, mouseY: Double) {
		// Drag position is sampled once per rendered frame.
	}

	override fun mouseReleased(button: Int, mouseX: Double, mouseY: Double) {
		cancelDrag()
	}

	private fun cancelDrag() {
		draggedMod = null
		dragHandle = DragHandle.NONE
		mouseDown = false
	}

	override fun buttonPressed(name: String) {
		if (name == "settings") {
			ScreenController.close(this)
			ScreenController.show(
				ModCatalogScreen(ModRegistry.findMods(ConfigurableMod::class.java), false)
			)
		}
	}

	internal enum class DockAction(val label: String, val glyph: GlyphShape?, val width: Double) {
		MODULES("Modules", GlyphShape.SLIDERS, 70.0),
		SNAP("Snap", GlyphShape.SNAP, 48.0),
		GRID("Grid", GlyphShape.GRID, 46.0),
		RESET("Reset", GlyphShape.RESET, 50.0),
		DONE("Done", null, 48.0);

		/** Left edge inside the dock, in unscaled dock units. */
		val offset: Double
			get() = DOCK_PADDING + entries.take(ordinal).sumOf { it.width + DOCK_GAP }
	}

	internal data class ChromeRect(val x: Double, val y: Double, val width: Double, val height: Double) {
		fun contains(mouseX: Double, mouseY: Double): Boolean =
			mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height
	}

	internal data class ChromeLayout(val dock: ChromeRect, val dockScale: Double) {
		fun action(action: DockAction): ChromeRect = ChromeRect(
			dock.x + action.offset * dockScale,
			dock.y + DOCK_PADDING * dockScale,
			action.width * dockScale,
			(DOCK_HEIGHT - DOCK_PADDING * 2) * dockScale,
		)

		fun hit(mouseX: Double, mouseY: Double): DockAction? =
			DockAction.entries.firstOrNull { action(it).contains(mouseX, mouseY) }
	}

	companion object {
		private const val DOCK_PADDING = 6.0
		private const val DOCK_GAP = 4.0
		private val DOCK_WIDTH = DockAction.entries.sumOf { it.width } + DOCK_GAP * (DockAction.entries.size - 1) + DOCK_PADDING * 2
		private const val DOCK_HEIGHT = 34.0
		private const val GRID_UNITS = 4.0
		private const val CENTRE_SNAP = 3.0
		private const val CHIP_TEXT_SCALE = 0.6
		private val GRID_MINOR = Color(255, 255, 255, 14)
		private val GRID_MAJOR = Color(255, 255, 255, 30)
		private val CHIP_MUTED = Color(0x4a, 0x41, 0x80)
		private val DONE_HOVER = Color(0xcfc3ff)
		private val DOCK_SHADOW = Color(0, 0, 0, 90)

		/**
		 * Uniformly fit complete chrome, including labels and padding, inside tiny viewports. [rise]
		 * runs 0 to 1 (overshooting with the spring) as the dock slides up from below the screen.
		 */
		internal fun chromeLayout(screenWidth: Double, screenHeight: Double, rise: Double = 1.0): ChromeLayout {
			val width = screenWidth.coerceAtLeast(0.0)
			val height = screenHeight.coerceAtLeast(0.0)
			val margin = minOf(12.0, width / 20.0, height / 20.0)
			val dockScale = minOf(1.0, (width - margin * 2) / DOCK_WIDTH, (height - margin * 2) / DOCK_HEIGHT)
			return ChromeLayout(
				ChromeRect(
					(width - DOCK_WIDTH * dockScale) / 2,
					height - margin - DOCK_HEIGHT * dockScale + (1 - rise) * (DOCK_HEIGHT * dockScale + margin + 4.0),
					DOCK_WIDTH * dockScale,
					DOCK_HEIGHT * dockScale,
				),
				dockScale,
			)
		}

		private fun alpha(color: Color, alpha: Int) = Color(color.red, color.green, color.blue, alpha)

		internal const val ACTION_RESOURCE = "hud-editor-actions.png"
		private const val ACTION_SIZE = 12.0
		private const val ACTION_GAP = 2.0
		private const val ACTION_PADDING = 2.0
		/** Cells of [ACTION_RESOURCE]; sources are design/icons/hud-editor-actions, rebuilt by design/icons/rasterize.sh. */
		private const val ACTION_SPRITE_CELLS = 4
		private const val UNLOCKED_CELL = 2
		private const val LOCKED_CELL = 3
		private const val LOCK_BADGE_SIZE = 7.0
		private val ACTION_COUNT = ModuleAction.entries.size
		private val ACTION_WIDTH = ACTION_SIZE * ACTION_COUNT + ACTION_GAP * (ACTION_COUNT - 1) + ACTION_PADDING * 2
		private const val ACTION_HEIGHT = ACTION_SIZE + ACTION_PADDING * 2

		/** Centre below the module, flipping above only when the toolbar would leave the screen. */
		internal fun actionBar(x: Double, y: Double, width: Double, height: Double, screenWidth: Double, screenHeight: Double): ActionBar {
			val scale = minOf(1.0, screenWidth.coerceAtLeast(0.0) / ACTION_WIDTH, screenHeight.coerceAtLeast(0.0) / ACTION_HEIGHT)
			val below = y + height + 4.0
			val top = if (below + ACTION_HEIGHT * scale <= screenHeight) below else y - ACTION_HEIGHT * scale - 4.0
			return ActionBar(
				(x + (width - ACTION_WIDTH * scale) / 2).coerceIn(0.0, (screenWidth - ACTION_WIDTH * scale).coerceAtLeast(0.0)),
				top.coerceIn(0.0, (screenHeight - ACTION_HEIGHT * scale).coerceAtLeast(0.0)),
				scale,
			)
		}

		private const val SNAP_DISTANCE = 2.0
		private const val HANDLE_RADIUS = 1.5

		internal fun hasContent(mod: HudMod): Boolean {
			val width = mod.width
			val height = mod.height
			return width.isFinite() && height.isFinite() && width > 0.0 && height > 0.0
		}

		@JvmStatic
		fun anchorCoordinate(relativeCenter: Double): Double =
			if (relativeCenter > 0.33333334f.toDouble()) {
				if (relativeCenter > 0.6666667f.toDouble()) 1.0 else 0.5
			} else {
				0.0
			}

		@JvmStatic
		fun nearestSnap(edges: List<Double>, coordinate: Double): Double {
			// Keep the existing tie ordering while selecting only nearby edges.
			val distances = HashMap<Double, Double>()
			for (edge in edges) {
				val distance = abs(edge - coordinate)
				if (distance < SNAP_DISTANCE) distances[edge] = distance
			}
			var result = coordinate
			var shortestDistance = Double.POSITIVE_INFINITY
			for ((edge, distance) in distances) {
				if (distance < shortestDistance) {
					result = edge
					shortestDistance = distance
				}
			}
			return result
		}

		@JvmStatic
		private fun hitTest(
			mouseX: Double,
			mouseY: Double,
			x: Double,
			y: Double,
			width: Double,
			height: Double,
		): DragHandle {
			if (nearHandle(x + width, y + height, mouseX, mouseY)) return DragHandle.BOTTOM_RIGHT
			if (nearHandle(x + width, y, mouseX, mouseY)) return DragHandle.TOP_RIGHT
			if (nearHandle(x, y, mouseX, mouseY)) return DragHandle.TOP_LEFT
			if (nearHandle(x, y + height, mouseX, mouseY)) return DragHandle.BOTTOM_LEFT
			return if (mouseX > x && mouseX < x + width && mouseY > y && mouseY < y + height) {
				DragHandle.MOVE
			} else {
				DragHandle.NONE
			}
		}

		@JvmStatic
		private fun nearHandle(x: Double, y: Double, mouseX: Double, mouseY: Double): Boolean =
			hypot(mouseX - x, mouseY - y) < HANDLE_RADIUS
	}
}
