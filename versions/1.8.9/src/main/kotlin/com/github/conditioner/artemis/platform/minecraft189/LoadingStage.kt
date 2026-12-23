package com.github.conditioner.artemis.platform.minecraft189

internal enum class LoadingStage(val end: Double, val expected: Int) {
	SOUNDS(0.169, 246),
	BLOCK_STATES(0.307, 7_664),
	MODELS(0.513, 1_591),
	SPRITES(0.645, 595),
	MIPMAPS(0.817, 595),
	UPLOAD(0.830, 596),
	ITEM_MODELS(0.840, 269),
	BAKING(0.875, 3_101),
	RENDERERS(1.0, 2);

	val start: Double
		get() = if (ordinal == 0) 0.0 else entries[ordinal - 1].end
}
