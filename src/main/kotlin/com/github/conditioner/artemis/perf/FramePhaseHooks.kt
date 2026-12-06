package com.github.conditioner.artemis.perf

/**
 * Bytecode injection targets for [FramePhases].
 *
 * Kept separate from the recorder so a transformer can name one stable owner for every mark
 * without depending on whether the FPS HUD is installed.
 */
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
