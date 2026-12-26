package com.github.conditioner.artemis.mod.impl.armor

import com.github.conditioner.artemis.mod.impl.armor.ArmorHud.TextPosition

internal object ArmorLayout {
	private const val ICON_SIZE = 16.0
	private const val TEXT_GAP = 2.0
	private const val HOTBAR_SLOT = 20.0
	private const val HOTBAR_THICKNESS = 22.0
	private const val HOTBAR_INSET = 3.0
	private const val HOTBAR_CENTRE = 11.0

	data class Placement(val iconX: Double, val iconY: Double, val textX: Double, val textY: Double) {
		fun movedBy(x: Double, y: Double) = Placement(iconX + x, iconY + y, textX + x, textY + y)
	}

	data class Result(
		val width: Double,
		val height: Double,
		val slots: List<Placement>,
		val stripX: Double = 0.0,
		val stripY: Double = 0.0,
	)

	private class Cell(val width: Double, val height: Double, val placement: Placement)

	fun hotbar(labels: List<Double>, textHeight: Double, horizontal: Boolean, position: TextPosition): Result {
		if (labels.isEmpty()) return Result(0.0, 0.0, emptyList())
		val labelled = labels.any { it > 0.0 }
		val gap = if (labelled) TEXT_GAP else 0.0
		val labelHeight = if (labelled) textHeight else 0.0
		return if (horizontal) hotbarRow(labels, labelHeight, gap, position.beforeIcon)
		else hotbarColumn(labels, labelHeight, gap, position.beforeIcon)
	}

	private fun hotbarRow(labels: List<Double>, labelHeight: Double, gap: Double, textFirst: Boolean): Result {
		val length = hotbarLength(labels.size)
		val overhangLeft = labels.withIndex().maxOf { (i, label) -> maxOf(0.0, label / 2 - slotCentre(i)) }
		val overhangRight = labels.withIndex().maxOf { (i, label) -> maxOf(0.0, slotCentre(i) + label / 2 - length) }
		val stripY = if (textFirst) labelHeight + gap else 0.0
		val textY = if (textFirst) 0.0 else HOTBAR_THICKNESS + gap
		val slots =
			labels.mapIndexed { i, label ->
				Placement(
					overhangLeft + HOTBAR_INSET + i * HOTBAR_SLOT,
					stripY + HOTBAR_INSET,
					overhangLeft + slotCentre(i) - label / 2,
					textY,
				)
			}
		return Result(overhangLeft + length + overhangRight, HOTBAR_THICKNESS + gap + labelHeight, slots, overhangLeft, stripY)
	}

	private fun hotbarColumn(labels: List<Double>, labelHeight: Double, gap: Double, textFirst: Boolean): Result {
		val labelWidth = labels.max()
		val stripX = if (textFirst) labelWidth + gap else 0.0
		val slots =
			labels.mapIndexed { i, label ->
				Placement(
					stripX + HOTBAR_INSET,
					HOTBAR_INSET + i * HOTBAR_SLOT,
					if (textFirst) labelWidth - label else HOTBAR_THICKNESS + gap,
					slotCentre(i) - labelHeight / 2,
				)
			}
		return Result(HOTBAR_THICKNESS + gap + labelWidth, hotbarLength(labels.size), slots, stripX, 0.0)
	}

	private fun hotbarLength(slots: Int) = slots * HOTBAR_SLOT + 2.0

	private fun slotCentre(index: Int) = HOTBAR_CENTRE + index * HOTBAR_SLOT

	fun spaced(
		labels: List<Double>,
		textHeight: Double,
		horizontal: Boolean,
		padding: Double,
		position: TextPosition,
	): Result {
		if (labels.isEmpty()) return Result(0.0, 0.0, emptyList())
		val cells = labels.map { cell(it, textHeight, position) }
		return if (horizontal) row(cells, padding) else column(cells, padding, position)
	}

	private fun cell(label: Double, textHeight: Double, position: TextPosition): Cell =
		when {
			label <= 0.0 -> Cell(ICON_SIZE, ICON_SIZE, Placement(0.0, 0.0, 0.0, 0.0))
			position.stacked -> stackedCell(label, textHeight, position.beforeIcon)
			else -> besideCell(label, textHeight, position.beforeIcon)
		}

	private fun stackedCell(label: Double, textHeight: Double, textFirst: Boolean): Cell {
		val width = maxOf(ICON_SIZE, label)
		val iconY = if (textFirst) textHeight + TEXT_GAP else 0.0
		val textY = if (textFirst) 0.0 else ICON_SIZE + TEXT_GAP
		val placement = Placement((width - ICON_SIZE) / 2, iconY, (width - label) / 2, textY)
		return Cell(width, ICON_SIZE + TEXT_GAP + textHeight, placement)
	}

	private fun besideCell(label: Double, textHeight: Double, textFirst: Boolean): Cell {
		val height = maxOf(ICON_SIZE, textHeight)
		val iconX = if (textFirst) label + TEXT_GAP else 0.0
		val textX = if (textFirst) 0.0 else ICON_SIZE + TEXT_GAP
		val placement = Placement(iconX, (height - ICON_SIZE) / 2, textX, (height - textHeight) / 2)
		return Cell(ICON_SIZE + TEXT_GAP + label, height, placement)
	}

	private fun row(cells: List<Cell>, padding: Double): Result {
		val height = cells.maxOf { it.height }
		var x = 0.0
		val slots =
			cells.map { cell ->
				cell.placement.movedBy(x, (height - cell.height) / 2).also { x += cell.width + padding }
			}
		return Result(x - padding, height, slots)
	}

	private fun column(cells: List<Cell>, padding: Double, position: TextPosition): Result {
		val width = cells.maxOf { it.width }
		var y = 0.0
		val slots =
			cells.map { cell ->
				val spare = width - cell.width
				val x =
					when (position) {
						TextPosition.LEFT -> spare
						TextPosition.RIGHT -> 0.0
						TextPosition.ABOVE, TextPosition.BELOW -> spare / 2
					}
				cell.placement.movedBy(x, y).also { y += cell.height + padding }
			}
		return Result(width, y - padding, slots)
	}
}
