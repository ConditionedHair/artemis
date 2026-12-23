package com.github.conditioner.artemis.perf

object FramePhaseHooks {
	fun overlayStart() {
		FramePhases.overlayStart(System.nanoTime())
	}

	fun overlayEnd() {
		FramePhases.overlayEnd(System.nanoTime())
	}

	fun frameEnd() {
		FramePhases.frameEnd(System.nanoTime())
		GuiDrawCalls.endFrame()
	}
}
