package com.github.conditioner.artemis.mod.impl.ping

internal data class LatencyText(val text: String, val measured: Boolean) {
	companion object {
		private val token = Regex("#ping|#avg|#high")

		fun parts(template: String, current: Long, average: Long, highest: Long): List<LatencyText> = buildList {
			var position = 0
			fun label(end: Int) {
				if (end > position) add(LatencyText(template.substring(position, end), measured = false))
			}
			for (match in token.findAll(template)) {
				label(match.range.first)
				val value =
					when (match.value) {
						"#ping" -> current
						"#avg" -> average
						else -> highest
					}
				add(LatencyText(value.toString(), measured = true))
				position = match.range.last + 1
			}
			label(template.length)
		}
	}
}
