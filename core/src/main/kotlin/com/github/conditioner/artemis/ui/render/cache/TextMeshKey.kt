package com.github.conditioner.artemis.ui.render.cache

data class TextMeshKey(
	val text: String,
	val shadow: Boolean,
	val colour: Int,
	val unicode: Boolean,
	val bidi: Boolean,
) {
	val cacheable: Boolean
		get() = !text.contains("§k") && !text.contains("§K")
}
