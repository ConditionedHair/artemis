package com.github.conditioner.artemis.ui.render

abstract class RenderAdjustment {
    abstract fun apply()

    abstract fun restore()
}
