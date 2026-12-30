package com.github.conditioner.artemis.mod.impl.potions

import com.github.conditioner.artemis.mod.impl.potions.PotionsHud.Alignment
import com.github.conditioner.artemis.mod.impl.potions.PotionsHud.Direction
import com.github.conditioner.artemis.mod.impl.potions.PotionsHud.Mode
import com.github.conditioner.artemis.mod.impl.potions.PotionsHud.NameCase
import com.github.conditioner.artemis.mod.impl.potions.PotionsHud.Numerals
import com.github.conditioner.artemis.mod.impl.potions.PotionsHud.Sorting
import com.github.conditioner.artemis.platform.PotionEntry
import java.util.Locale

internal object PotionLayout {
	private const val ICON_SIZE = 18.0
	private const val LINE_GAP = 1.0

	data class Options(
		val mode: Mode = Mode.FULL,
		val direction: Direction = Direction.VERTICAL,
		val alignment: Alignment = Alignment.LEFT,
		val spacing: Double = 4.0,
		val iconSpacing: Double = 5.5,
		val sorting: Sorting = Sorting.NATIVE,
		val reversed: Boolean = false,
		val icon: Boolean = true,
		val name: Boolean = true,
		val duration: Boolean = true,
		val amplifier: Boolean = true,
		val numerals: Numerals = Numerals.ROMAN,
		val customName: String = "#effect",
		val case: NameCase = NameCase.ORIGINAL,
		val nameFormatting: String = "",
		val durationFormatting: String = "",
		val beneficial: Boolean = true,
		val harmful: Boolean = true,
		val ambient: Boolean = true,
		val nonambient: Boolean = true,
		val finite: Boolean = true,
		val permanent: Boolean = true,
	)

	data class Part(val x: Double, val y: Double, val text: String = "", val icon: Int? = null) {
		fun movedBy(x: Double, y: Double) = copy(x = this.x + x, y = this.y + y)
	}

	data class Row(val effect: PotionEntry, val name: Part?, val duration: Part?, val icon: Part?) {
		fun movedBy(x: Double, y: Double) =
			copy(name = name?.movedBy(x, y), duration = duration?.movedBy(x, y), icon = icon?.movedBy(x, y))
	}

	data class Layout(val rows: List<Row>, val width: Double, val height: Double)

	class TextMetrics(val lineHeight: Double, val width: (String) -> Double)

	private class Cell(val row: Row, val width: Double, val height: Double)

	private class TextBlock(val name: Part?, val duration: Part?, val width: Double, val height: Double)

	fun select(active: List<PotionEntry>, preview: Boolean, dummy: () -> List<PotionEntry>) =
		if (preview && active.isEmpty()) dummy() else active

	fun effects(entries: List<PotionEntry>, options: Options): List<PotionEntry> {
		val filtered = entries.filter {
			(if (it.harmful) options.harmful else options.beneficial) &&
				(if (it.ambient) options.ambient else options.nonambient) &&
				(if (it.permanent) options.permanent else options.finite)
		}
		val sorted =
			when (options.sorting) {
				Sorting.NAME -> filtered.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
				Sorting.DURATION -> filtered.sortedBy { if (it.permanent) Int.MAX_VALUE else it.ticks }
				Sorting.AMPLIFIER -> filtered.sortedByDescending { it.amplifier }
				Sorting.BENEFICIAL_FIRST -> filtered.sortedBy { it.harmful }
				Sorting.NONAMBIENT_FIRST -> filtered.sortedBy { it.ambient }
				Sorting.NATIVE -> filtered
			}
		return if (options.reversed) sorted.asReversed() else sorted
	}

	fun name(effect: PotionEntry, options: Options): String {
		val base = options.customName.replace("#effect", effect.name)
		val cased =
			when (options.case) {
				NameCase.UPPER -> base.uppercase(Locale.ROOT)
				NameCase.LOWER -> base.lowercase(Locale.ROOT)
				NameCase.ORIGINAL -> base
			}
		val suffix =
			if (!options.amplifier || cased.isEmpty()) ""
			else {
				val level = effect.amplifier.coerceIn(0, 255) + 1
				" ${if (options.numerals == Numerals.ARABIC) level.toString() else roman(level)}"
			}
		return if (cased.isEmpty()) "" else options.nameFormatting + cased + suffix
	}

	fun duration(effect: PotionEntry): String {
		if (effect.permanent) return "**:**"
		val seconds = effect.ticks.coerceAtLeast(0) / 20
		return "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"
	}

	private fun roman(level: Int): String {
		var remaining = level
		return buildString {
			for ((value, symbol) in
			listOf(
				100 to "C",
				90 to "XC",
				50 to "L",
				40 to "XL",
				10 to "X",
				9 to "IX",
				5 to "V",
				4 to "IV",
				1 to "I",
			)) {
				while (remaining >= value) {
					append(symbol)
					remaining -= value
				}
			}
		}
	}

	fun blinkHidden(
		effect: PotionEntry,
		thresholdSeconds: Double,
		nowMillis: Long,
		preview: Boolean,
	): Boolean =
		!preview &&
			!effect.permanent &&
			thresholdSeconds > 0 &&
			effect.ticks <= thresholdSeconds * 20 &&
			nowMillis % 1000 >= 500

	fun layout(entries: List<PotionEntry>, options: Options, metrics: TextMetrics): Layout {
		val cells = effects(entries, options).mapNotNull { cell(it, options, metrics) }
		return when {
			cells.isEmpty() -> Layout(emptyList(), 0.0, 0.0)
			options.direction == Direction.HORIZONTAL -> row(cells, options.spacing)
			else -> column(cells, options)
		}
	}

	private fun row(cells: List<Cell>, spacing: Double): Layout {
		val height = cells.maxOf { it.height }
		var x = 0.0
		val rows = cells.map { cell -> cell.row.movedBy(x, (height - cell.height) / 2).also { x += cell.width + spacing } }
		return Layout(rows, x - spacing, height)
	}

	private fun column(cells: List<Cell>, options: Options): Layout {
		val width = cells.maxOf { it.width }
		var y = 0.0
		val rows =
			cells.map { cell ->
				cell.row.movedBy(options.alignment.offset(width, cell.width), y).also { y += cell.height + options.spacing }
			}
		return Layout(rows, width, y - options.spacing)
	}

	private fun cell(effect: PotionEntry, options: Options, metrics: TextMetrics): Cell? {
		val name = if (options.name) name(effect, options) else ""
		val duration = if (options.duration) options.durationFormatting + duration(effect) else ""
		val icon = effect.icon.takeIf { options.icon }
		if (name.isEmpty() && duration.isEmpty() && icon == null) return null
		val text = textBlock(name, duration, options, metrics)
		val iconSize = if (icon != null) ICON_SIZE else 0.0
		val gap = if (icon != null && text.height > 0.0) options.iconSpacing else 0.0
		return if (options.mode == Mode.STACKED) stackedCell(effect, icon, iconSize, gap, text, options.alignment)
		else besideCell(effect, icon, iconSize, gap, text)
	}

	private fun stackedCell(
		effect: PotionEntry,
		icon: Int?,
		iconSize: Double,
		gap: Double,
		text: TextBlock,
		alignment: Alignment,
	): Cell {
		val width = maxOf(iconSize, text.width)
		val textX = alignment.offset(width, text.width)
		val textY = iconSize + gap
		val row =
			Row(
				effect,
				text.name?.movedBy(textX, textY),
				text.duration?.movedBy(textX, textY),
				icon?.let { Part(alignment.offset(width, ICON_SIZE), 0.0, icon = it) },
			)
		return Cell(row, width, textY + text.height)
	}

	private fun besideCell(effect: PotionEntry, icon: Int?, iconSize: Double, gap: Double, text: TextBlock): Cell {
		val height = maxOf(iconSize, text.height)
		val textX = iconSize + gap
		val textY = (height - text.height) / 2
		val row =
			Row(
				effect,
				text.name?.movedBy(textX, textY),
				text.duration?.movedBy(textX, textY),
				icon?.let { Part(0.0, (height - iconSize) / 2, icon = it) },
			)
		return Cell(row, textX + text.width, height)
	}

	private fun textBlock(name: String, duration: String, options: Options, metrics: TextMetrics): TextBlock =
		when {
			name.isEmpty() && duration.isEmpty() -> TextBlock(null, null, 0.0, 0.0)
			name.isEmpty() -> TextBlock(null, Part(0.0, 0.0, duration), metrics.width(duration), metrics.lineHeight)
			duration.isEmpty() -> TextBlock(Part(0.0, 0.0, name), null, metrics.width(name), metrics.lineHeight)
			options.mode == Mode.SINGLE_LINE -> singleLine(name, duration, metrics)
			else -> twoLines(name, duration, options.alignment, metrics)
		}

	private fun singleLine(name: String, duration: String, metrics: TextMetrics): TextBlock {
		val durationX = metrics.width(name) + metrics.width(" ")
		return TextBlock(
			Part(0.0, 0.0, name),
			Part(durationX, 0.0, duration),
			durationX + metrics.width(duration),
			metrics.lineHeight,
		)
	}

	private fun twoLines(name: String, duration: String, alignment: Alignment, metrics: TextMetrics): TextBlock {
		val nameWidth = metrics.width(name)
		val durationWidth = metrics.width(duration)
		val width = maxOf(nameWidth, durationWidth)
		val durationY = metrics.lineHeight + LINE_GAP
		return TextBlock(
			Part(alignment.offset(width, nameWidth), 0.0, name),
			Part(alignment.offset(width, durationWidth), durationY, duration),
			width,
			durationY + metrics.lineHeight,
		)
	}
}
