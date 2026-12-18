package com.github.conditioner.artemis.ui.render.cache

interface LayerCache {
	fun frame(layer: HudLayer): HudFrame

	fun draw(
		layer: HudLayer,
		decision: HudCachePolicy.Decision,
		render: () -> Unit,
	)

	fun release()
}
