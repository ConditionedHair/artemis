package com.github.conditioner.artemis.mod.impl.armor

import com.github.conditioner.artemis.mod.impl.armor.ArmorHud.TextPosition

internal object ArmorLayout {
	private const val ICON_SIZE = 16.0
	private const val TEXT_GAP = 2.0
	private const val PLATE_PADDING = 1.0
	private const val TEXT_PADDING = 5.0
	private const val ICON_PADDING = 3.5
	private const val ICON_GAP = 5.0
	private const val HOTBAR_SLOT = 20.0
	private const val HOTBAR_THICKNESS = 22.0
	private const val HOTBAR_INSET = 3.0
	private const val HOTBAR_CENTRE = 11.0

	data class Placement(val iconX: Double, val iconY: Double, val textX: Double, val textY: Double) {
		fun movedBy(x: Double, y: Double) = Placement(iconX + x, iconY + y, textX + x, textY + y)
	}

	data class Plate(val x: Double, val y: Double, val width: Double, val height: Double)

	data class Result(
		val width: Double,
		val height: Double,
		val slots: List<Placement>,
		val plates: List<Plate> = emptyList(),
		val stripX: Double = 0.0,
		val stripY: Double = 0.0,
	)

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
		return Result(overhangLeft + length + overhangRight, HOTBAR_THICKNESS + gap + labelHeight, slots, stripX = overhangLeft, stripY = stripY)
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
		return Result(HOTBAR_THICKNESS + gap + labelWidth, hotbarLength(labels.size), slots, stripX = stripX)
	}

	private fun hotbarLength(slots: Int) = slots * HOTBAR_SLOT + 2.0

	private fun slotCentre(index: Int) = HOTBAR_CENTRE + index * HOTBAR_SLOT

	fun plates(
		labels: List<Double>,
		infoHeight: Double,
		horizontal: Boolean,
		gap: Double,
		position: TextPosition,
	): Result {
		if (labels.isEmpty()) return Result(0.0, 0.0, emptyList())
		val widest = labels.max()
		val cells = labels.map { cell(if (horizontal) it else widest, infoHeight, position) }
		var x = 0.0
		var y = 0.0
		val plates =
			cells.map { (width, height) ->
				Plate(x, y, width, height).also { if (horizontal) x += width + gap else y += height + gap }
			}
		return Result(
			plates.maxOf { it.x + it.width },
			plates.maxOf { it.y + it.height },
			cells.zip(plates) { cell, plate -> cell.placement.movedBy(plate.x, plate.y) },
			plates,
		)
	}

	private data class Cell(val width: Double, val height: Double, val placement: Placement)

	private fun cell(info: Double, infoHeight: Double, position: TextPosition): Cell =
		when {
			info <= 0.0 -> {
				val size = ICON_SIZE + PLATE_PADDING * 2
				Cell(size, size, Placement(PLATE_PADDING, PLATE_PADDING, PLATE_PADDING, PLATE_PADDING))
			}
			position.stacked -> stackedCell(info, infoHeight, position.beforeIcon)
			else -> besideCell(info, infoHeight, position.beforeIcon)
		}

	private fun stackedCell(info: Double, infoHeight: Double, textFirst: Boolean): Cell {
		val width = maxOf(ICON_SIZE, info) + TEXT_PADDING * 2
		val height = ICON_SIZE + infoHeight + PLATE_PADDING * 3 + TEXT_GAP
		val textEdge = PLATE_PADDING * 2
		val placement =
			Placement(
				(width - ICON_SIZE) / 2,
				if (textFirst) height - ICON_SIZE - PLATE_PADDING else PLATE_PADDING,
				(width - info) / 2,
				if (textFirst) textEdge else height - infoHeight - textEdge,
			)
		return Cell(width, height, placement)
	}

	private fun besideCell(info: Double, infoHeight: Double, textFirst: Boolean): Cell {
		val width = TEXT_PADDING + info + ICON_GAP + ICON_SIZE + ICON_PADDING
		val height = maxOf(ICON_SIZE, infoHeight) + PLATE_PADDING * 2
		val placement =
			Placement(
				if (textFirst) width - ICON_PADDING - ICON_SIZE else ICON_PADDING,
				(height - ICON_SIZE) / 2,
				if (textFirst) TEXT_PADDING else width - TEXT_PADDING - info,
				(height - infoHeight) / 2,
			)
		return Cell(width, height, placement)
	}
}
