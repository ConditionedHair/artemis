package com.github.conditioner.artemis.ui.element

interface StatefulElement {
	@JvmSuppressWildcards fun restoreState(state: List<Any?>): StatefulElement

	fun captureState(): MutableList<Any?>
}
