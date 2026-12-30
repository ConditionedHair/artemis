package com.github.conditioner.artemis.ui.chrome

enum class Typeface(
	resource: String,
	private val density: Int,
	val lineHeight: Int,
	val baseline: Double,
	val fallbackDrop: Double,
	private val ignoresStyles: Boolean,
) {
	TEXT("menu-font", 1, 12, 9.5, 1.5, true),
	TITLE("menu-title-font", 2, 12, 9.5, 1.5, true),
	HUD("hud-font", 2, 8, 6.9, -0.5, false);

	val atlas = "$resource.png"

	private val widths =
		checkNotNull(javaClass.getResourceAsStream("/$resource-widths.txt"))
			.bufferedReader(Charsets.US_ASCII)
			.use { it.readText().trim().split(Regex("\\s+")).map(String::toInt).toIntArray() }
			.also { check(it.size == 95 && it.all { width -> width in 0..60 }) }

	fun supports(text: String): Boolean = TypefaceMetrics.supports(text, ignoresStyles)

	fun texelsPerUnit(scale: Double): Double = density / (TypefaceMetrics.SCALE * scale)

	fun advance(index: Int): Double = widths[index] * TypefaceMetrics.SCALE

	fun cellWidth(index: Int): Int = widths[index] + 4

	fun width(text: String): Double {
		var width = 0.0
		TypefaceMetrics.glyphs(text) { index, _ -> width += advance(index) }
		return width
	}
}
