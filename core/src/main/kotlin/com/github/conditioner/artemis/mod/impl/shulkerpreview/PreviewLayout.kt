package com.github.conditioner.artemis.mod.impl.shulkerpreview

class PreviewLayout(slots: Int) {
	val columns = slots.coerceIn(1, MAX_COLUMNS)
	val rows = (slots.coerceAtLeast(1) + MAX_COLUMNS - 1) / MAX_COLUMNS
	val width = columns * SLOT_SIZE + BORDER * 2
	val height = rows * SLOT_SIZE + BORDER * 2

	fun itemX(slot: Int): Int = BORDER + ITEM_INSET + slot % MAX_COLUMNS * SLOT_SIZE

	fun itemY(slot: Int): Int = BORDER + ITEM_INSET + slot / MAX_COLUMNS * SLOT_SIZE

	companion object {
		const val SLOTS = 27
		const val SLOT_SIZE = 18
		const val BORDER = 7

		private const val MAX_COLUMNS = 9
		private const val ITEM_INSET = 1
	}
}
