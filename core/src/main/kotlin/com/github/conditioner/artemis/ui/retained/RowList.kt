package com.github.conditioner.artemis.ui.retained

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.input.InputCodes.KeyMapping
import com.github.conditioner.artemis.ui.control.Area
import com.github.conditioner.artemis.ui.control.ListPainter
import com.github.conditioner.artemis.ui.control.RowLayout
import com.github.conditioner.artemis.ui.motion.Motion
import com.github.conditioner.artemis.ui.render.GuiRenderer
import kotlin.math.floor
import kotlin.math.roundToInt

class RowList<T : Any>(
	private val rowWidth: Double,
	private val rowHeight: Double,
	private val key: (T) -> Any,
	private val drawRow: (GuiRenderer, T, Area, Boolean) -> Unit,
) : Element() {
	var rows: List<T> = emptyList()
		set(next) {
			field = next
			selected = selected?.let { find(key(it)) }
		}

	var selected: T? = null
		private set

	var hasPlay: (T) -> Boolean = { false }
	var onPlay: (T) -> Unit = {}

	private var offset = 0.0
	private var dragging = false
	private var draggedTo = 0.0
	private var clickedKey: Any? = null
	private var clickedAt = 0L

	private val view: Area
		get() = Area(left, top, measuredWidth, measuredHeight)

	private val contentHeight: Double
		get() = rows.size * rowHeight + PADDING * 2

	private val furthest: Double
		get() = (contentHeight - measuredHeight).coerceAtLeast(0.0)

	private val rowsTop: Double
		get() = top + PADDING - offset.roundToInt()

	private val rowsLeft: Double
		get() = left + (measuredWidth - rowWidth) / 2

	private val bar: Area
		get() = Area(rowsLeft + rowWidth + BAR_GAP, top, BAR_WIDTH, measuredHeight)

	private val thumbHeight: Double
		get() = (measuredHeight * measuredHeight / contentHeight).coerceAtLeast(SMALLEST_THUMB).coerceAtMost(measuredHeight - PADDING * 2)

	init {
		focusable = true
	}

	private fun find(wanted: Any): T? = rows.firstOrNull { key(it) == wanted }

	fun select(wanted: Any) {
		selected = find(wanted) ?: return
		revealSelected()
	}

	private fun revealSelected() {
		val rowTop = rows.indexOf(selected ?: return) * rowHeight + PADDING
		scrollTo(offset.coerceAtLeast(rowTop + rowHeight + PADDING - measuredHeight).coerceAtMost(rowTop - PADDING))
	}

	private fun scrollTo(next: Double) {
		offset = next.coerceIn(0.0, furthest)
	}

	private fun area(index: Int) = Area(rowsLeft, rowsTop + index * rowHeight, rowWidth, rowHeight)

	override fun draw(renderer: GuiRenderer) {
		renderer.drawRectangle(left, top, measuredWidth, measuredHeight, Theme.ink)
		renderer.drawRectangle(left, top - 1, measuredWidth, 1.0, Theme.line)
		renderer.drawRectangle(left, bottom, measuredWidth, 1.0, Theme.line)
		if (rows.isEmpty()) return
		scrollTo(offset)
		val firstShown = ((top - rowsTop) / rowHeight).toInt().coerceAtLeast(0)
		val lastShown = ((bottom - rowsTop) / rowHeight).toInt().coerceAtMost(rows.lastIndex)
		renderer.enableScissor(left, top, measuredWidth, measuredHeight)
		try {
			for (index in firstShown..lastShown) drawRow(renderer, index)
		} finally {
			renderer.disableScissor()
		}
		if (furthest <= 0.0) return
		val travelled = (measuredHeight - thumbHeight) * offset / furthest
		ListPainter.scrollTrack(renderer, bar)
		ListPainter.scrollThumb(renderer, bar.copy(y = top + travelled, height = thumbHeight), dragging)
	}

	private fun drawRow(renderer: GuiRenderer, index: Int) {
		val row = rows[index]
		val area = area(index)
		val chosen = row === selected
		if (chosen) ListPainter.selection(renderer, area, focused && scene?.focusShown == true)
		drawRow(renderer, row, area, chosen)
		if (!chosen || !hasPlay(row)) return
		val input = ArtemisClient.platform.input
		ListPainter.play(renderer, area, hovered && RowLayout.playClicked(area, view, input.mouseX, input.mouseY))
	}

	override fun pointerDown(button: Int, x: Double, y: Double): Boolean {
		if (button != 0) return false
		if (furthest > 0.0 && bar.contains(x, y)) {
			dragging = true
			draggedTo = y
			return true
		}
		val index = floor((y - rowsTop) / rowHeight).toInt()
		val row = rows.getOrNull(index)?.takeIf { area(index).contains(x, y) } ?: return true
		val now = Motion.now()
		val playing = row === selected && hasPlay(row) && RowLayout.playClicked(area(index), view, x, y)
		val again = clickedKey == key(row) && now - clickedAt <= DOUBLE_CLICK_NANOS
		selected = row
		clickedKey = key(row).takeUnless { playing || again }
		clickedAt = now
		if (playing || again) onPlay(row)
		return true
	}

	override fun pointerDrag(x: Double, y: Double) {
		if (!dragging) return
		scrollTo(offset + (y - draggedTo) * furthest / (measuredHeight - thumbHeight))
		draggedTo = y
	}

	override fun pointerUp(button: Int, x: Double, y: Double) = cancelInput()

	override fun cancelInput() {
		dragging = false
	}

	override fun scroll(delta: Double): Boolean {
		val previous = offset
		scrollTo(offset - delta * rowHeight / 2)
		return offset != previous
	}

	private fun step(by: Int): Boolean {
		val index = rows.indexOf(selected ?: rows.firstOrNull() ?: return true)
		selected = rows[if (selected == null) 0 else (index + by).coerceIn(rows.indices)]
		revealSelected()
		return true
	}

	override fun keyTyped(key: KeyMapping?, char: Char, repeat: Boolean): Boolean =
		when (key) {
			KeyMapping.KEY_UP -> step(-1)
			KeyMapping.KEY_DOWN -> step(1)
			KeyMapping.KEY_ENTER -> {
				if (!repeat) selected?.let(onPlay)
				true
			}
			else -> false
		}

	private companion object {
		const val PADDING = 4.0
		const val BAR_GAP = 8.0
		const val BAR_WIDTH = 6.0
		const val SMALLEST_THUMB = 32.0
		const val DOUBLE_CLICK_NANOS = 250_000_000L
	}
}
