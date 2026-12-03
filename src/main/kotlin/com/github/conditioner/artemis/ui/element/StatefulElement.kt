package com.github.conditioner.artemis.ui.element

/** Widget state restored in the same order returned by captureState, including null entries. */
interface StatefulElement {
    @JvmSuppressWildcards fun restoreState(state: List<Any?>): StatefulElement

    fun captureState(): MutableList<Any?>
}
