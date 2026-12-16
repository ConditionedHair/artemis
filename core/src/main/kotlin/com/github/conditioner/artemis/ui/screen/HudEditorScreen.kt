package com.github.conditioner.artemis.ui.screen

import com.github.conditioner.artemis.client.ArtemisClient.platform
import com.github.conditioner.artemis.input.InputCodes
import com.github.conditioner.artemis.input.InputState
import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.mod.ModRegistry
import com.github.conditioner.artemis.mod.ScreenPosition
import com.github.conditioner.artemis.mod.settings.ModSettingsStore
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.element.HollowRectangleElement
import com.github.conditioner.artemis.ui.element.ImageElement
import com.github.conditioner.artemis.ui.element.RoundedRectangleElement
import com.github.conditioner.artemis.ui.element.HollowRoundedRectangleElement
import com.github.conditioner.artemis.ui.element.RectangleElement
import com.github.conditioner.artemis.ui.element.text.TextElement
import com.github.conditioner.artemis.ui.render.UiIcon
import com.github.conditioner.artemis.ui.retained.Theme
import com.github.conditioner.artemis.util.Maths
import java.awt.Color
import kotlin.math.abs
import kotlin.math.hypot

/** Drag-and-resize editor for enabled HUD modules, with edge alignment guides. */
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

	override fun renderScreen() {
		if (!mouseDown) {
			hoverX = InputState.mouseX
			hoverY = InputState.mouseY
		}
		val enabled = mods.filter { it.enabled.value }
		enabled.forEach(::addModuleOverlay)
		if (mouseDown && draggedMod != null) updateDraggedModule()
		val chrome = chromeLayout(platform.scaledWidth, platform.scaledHeight)
		// Controls sit above all module bodies and do not scale with HUD content.
		enabled.forEachIndexed { index, mod -> addModuleActions(mod, index) }
		addDock(chrome)
		render()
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
		if (!locked) {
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
		overlay.addChild(
			RectangleElement(
				name,
				localX - HANDLE_RADIUS,
				localY - HANDLE_RADIUS,
				3.0,
				3.0,
				overlayColor(mod, handle, hovered),
			)
		)
	}

	private fun overlayColor(mod: HudMod, handle: DragHandle, hovered: Boolean): Color {
		return alpha(Theme.accent, if (mod == draggedMod && dragHandle == handle) 255 else if (hovered) 210 else 120)
	}

	private fun addDock(chrome: ChromeLayout) {
		if (chrome.dockScale <= 0.0) return
		val dock = ElementGroup("editor-dock", chrome.dock.x, chrome.dock.y, chrome.dockScale, chrome.dockScale, Color.WHITE)
		addChild(dock)
		dock.addChild(RoundedRectangleElement("surface", 0.0, 0.0, DOCK_WIDTH, DOCK_HEIGHT, Theme.PANEL_RADIUS, Theme.surface))
		dock.addChild(HollowRoundedRectangleElement("border", 0.0, 0.0, DOCK_WIDTH, DOCK_HEIGHT, Theme.PANEL_RADIUS, 0.5, Theme.border))
		for (action in DockAction.entries) {
			val bounds = chrome.action(action)
			val x = (bounds.x - chrome.dock.x) / chrome.dockScale
			val y = (bounds.y - chrome.dock.y) / chrome.dockScale
			val hovered = bounds.contains(hoverX, hoverY)
			val group = ElementGroup(action.name.lowercase(), x, y, 1.0, 1.0, Color.WHITE)
			dock.addChild(group)
			val width = bounds.width / chrome.dockScale
			val height = bounds.height / chrome.dockScale
			group.addChild(RoundedRectangleElement("control", 0.0, 0.0, width, height, Theme.CONTROL_RADIUS, if (hovered) Theme.hover else Theme.control))
			if (action == DockAction.MODULES) {
				repeat(2) { row ->
					repeat(2) { column ->
						group.addChild(
							RectangleElement(
								"grid-$row-$column",
								10.0 + column * 4.0,
								7.0 + row * 4.0,
								3.0,
								3.0,
								Theme.muted,
							)
						)
					}
				}
			}
			val label = if (action == DockAction.MODULES) "Modules" else "Done"
			val scale = labelScale(label, width - if (action == DockAction.MODULES) 31.0 else 12.0, 16.0)
			val textWidth = ScreenController.renderer.getStringWidth(label) * scale
			val textX = if (action == DockAction.MODULES) 25.0 else (width - textWidth) / 2
			group.addChild(TextElement("label", label, textX, (height - ScreenController.renderer.fontHeight * scale) / 2, scale, scale, if (action == DockAction.DONE) Theme.accent else Theme.text))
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
		val xSnaps = collectSnapEdges(true)
		val ySnaps = collectSnapEdges(false)
		val xGuides = ArrayList<Double>()
		val yGuides = ArrayList<Double>()
		if (dragHandle == DragHandle.MOVE) {
			moveModule(position, mod.scale.value, xSnaps, ySnaps, xGuides, yGuides)
		} else if (dragHandle != DragHandle.NONE) {
			resizeModule(position, xSnaps, ySnaps, xGuides, yGuides)
		}
		addAlignmentGuides(xGuides, yGuides)
		saveAnchoredPosition(position)
	}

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
		x = snapAndRecord(xSnaps, x, xGuides)
		x = snapAndRecord(xSnaps, x + width, xGuides) - width
		y = snapAndRecord(ySnaps, y, yGuides)
		y = snapAndRecord(ySnaps, y + height, yGuides) - height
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
		for (x in xGuides) {
			addChild(RectangleElement("xAlign", x, 0.0, 0.5, platform.scaledHeight, alpha(Theme.accent, 160)))
		}
		for (y in yGuides) {
			addChild(RectangleElement("yAlign", 0.0, y, platform.scaledWidth, 0.5, alpha(Theme.accent, 160)))
		}
	}

	private fun saveAnchoredPosition(position: ScreenPosition) {
		val mod = draggedMod!!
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
		if (key == InputCodes.KeyMapping.KEY_ESCAPE) ScreenController.close(this)
	}

	override fun mouseClicked(button: Int, mouseX: Double, mouseY: Double) {
		if (button != 0) return
		cancelDrag()
		val chrome = chromeLayout(platform.scaledWidth, platform.scaledHeight)
		if (chrome.dock.contains(mouseX, mouseY)) {
			when (chrome.hit(mouseX, mouseY)) {
				DockAction.MODULES -> buttonPressed("settings")
				DockAction.DONE -> ScreenController.close(this)
				null -> Unit // Dock padding must not start a drag underneath.
			}
			return
		}
		// Match paint order: toolbars first, then the frontmost module body.
		for (mod in mods.asReversed()) {
			if (!mod.enabled.value) continue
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

	internal enum class DockAction { MODULES, DONE }

	internal data class ChromeRect(val x: Double, val y: Double, val width: Double, val height: Double) {
		fun contains(mouseX: Double, mouseY: Double): Boolean =
			mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height
	}

	internal data class ChromeLayout(val dock: ChromeRect, val dockScale: Double) {
		fun action(action: DockAction): ChromeRect = ChromeRect(
			dock.x + (if (action == DockAction.MODULES) 6.0 else 106.0) * dockScale,
			dock.y + 6.0 * dockScale,
			(if (action == DockAction.MODULES) 94.0 else 60.0) * dockScale,
			22.0 * dockScale,
		)

		fun hit(mouseX: Double, mouseY: Double): DockAction? =
			DockAction.entries.firstOrNull { action(it).contains(mouseX, mouseY) }
	}

	companion object {
		private const val DOCK_WIDTH = 172.0
		private const val DOCK_HEIGHT = 34.0

		/** Uniformly fit complete chrome, including labels and padding, inside tiny viewports. */
		internal fun chromeLayout(screenWidth: Double, screenHeight: Double): ChromeLayout {
			val width = screenWidth.coerceAtLeast(0.0)
			val height = screenHeight.coerceAtLeast(0.0)
			val margin = minOf(12.0, width / 20.0, height / 20.0)
			val dockScale = minOf(1.0, (width - margin * 2) / DOCK_WIDTH, (height - margin * 2) / DOCK_HEIGHT)
			return ChromeLayout(
				ChromeRect((width - DOCK_WIDTH * dockScale) / 2, height - margin - DOCK_HEIGHT * dockScale, DOCK_WIDTH * dockScale, DOCK_HEIGHT * dockScale),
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
