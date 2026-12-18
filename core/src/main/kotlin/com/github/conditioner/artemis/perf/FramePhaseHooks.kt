package com.github.conditioner.artemis.perf

object FramePhaseHooks {
	@JvmStatic
	fun overlayStart() {
		FramePhases.overlayStart(System.nanoTime())
	}

	@JvmStatic
	fun overlayEnd() {
		FramePhases.overlayEnd(System.nanoTime())
	}

	@JvmStatic
	fun frameEnd() {
		FramePhases.frameEnd(System.nanoTime())
		GuiDrawCalls.endFrame()
	}
}
