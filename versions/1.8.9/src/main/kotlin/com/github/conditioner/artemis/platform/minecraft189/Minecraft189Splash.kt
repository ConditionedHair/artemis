package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.resource.ImageResources
import com.github.conditioner.artemis.ui.splash.SplashAnimation
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.ScaledResolution
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.OpenGlHelper
import org.lwjgl.BufferUtils
import org.lwjgl.opengl.Display
import org.lwjgl.opengl.GL11

internal object Minecraft189Splash {
	private const val FRAME_NANOS = 16_000_000L
	private const val GL_FRAMEBUFFER_BINDING = 36006

	private val viewport = BufferUtils.createIntBuffer(16)
	private val counts = IntArray(LoadingStage.entries.size)
	private val renderer by lazy { Minecraft189Renderer().menuRenderer }
	private var animation: SplashAnimation? = null
	private var loading = false
	private var previousFrame = 0L

	fun begin() = guarded {
		Display.setVSyncEnabled(false)
		animation = SplashAnimation()
		loading = true
		drawLoadingFrame()
	}

	fun advance(stage: LoadingStage) {
		if (!loading) return
		val count = ++counts[stage.ordinal]
		guarded {
			val fraction = minOf(1.0, count.toDouble() / stage.expected)
			animation?.report(stage.start + (stage.end - stage.start) * fraction)
			if (System.nanoTime() - previousFrame >= FRAME_NANOS) drawLoadingFrame()
		}
	}

	fun complete() {
		loading = false
		guarded {
			ImageResources.uploadPending()
			animation?.complete()
		}
	}

	fun drawEnding() {
		val ending = animation ?: return
		guarded {
			preservingState { draw(ending) }
			if (ending.finished) animation = null
		}
	}

	fun dismiss() {
		if (loading) return
		guarded { animation?.dismiss() }
	}

	private fun drawLoadingFrame() {
		val current = animation ?: return
		preservingState {
			if (Display.getWidth() > 0 && Display.getHeight() > 0) draw(current)
			Minecraft.getMinecraft().updateDisplay()
		}
		previousFrame = System.nanoTime()
	}

	private fun draw(current: SplashAnimation) {
		val minecraft = Minecraft.getMinecraft()
		val resolution = ScaledResolution(minecraft)
		val width = resolution.scaledWidth_double
		val height = resolution.scaledHeight_double
		OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, 0)
		GlStateManager.viewport(0, 0, minecraft.displayWidth, minecraft.displayHeight)
		GlStateManager.matrixMode(GL11.GL_PROJECTION)
		GlStateManager.loadIdentity()
		GlStateManager.ortho(0.0, width, height, 0.0, 1000.0, 3000.0)
		GlStateManager.matrixMode(GL11.GL_MODELVIEW)
		GlStateManager.loadIdentity()
		GlStateManager.translate(0f, 0f, -2000f)
		GlStateManager.disableLighting()
		GlStateManager.disableDepth()
		GlStateManager.disableAlpha()
		GlStateManager.disableCull()
		current.draw(renderer, width, height)
	}

	private inline fun preservingState(action: () -> Unit) {
		val matrixMode = GL11.glGetInteger(GL11.GL_MATRIX_MODE)
		GL11.glGetInteger(GL11.GL_VIEWPORT, viewport)
		val framebuffer = if (OpenGlHelper.framebufferSupported) GL11.glGetInteger(GL_FRAMEBUFFER_BINDING) else 0
		GlStateManager.matrixMode(GL11.GL_PROJECTION)
		GlStateManager.pushMatrix()
		GlStateManager.matrixMode(GL11.GL_MODELVIEW)
		try {
			Minecraft189RenderState().use { action() }
		} finally {
			GlStateManager.matrixMode(GL11.GL_PROJECTION)
			GlStateManager.popMatrix()
			GlStateManager.matrixMode(matrixMode)
			GlStateManager.viewport(viewport.get(0), viewport.get(1), viewport.get(2), viewport.get(3))
			OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, framebuffer)
		}
	}

	private inline fun guarded(action: () -> Unit) {
		try {
			action()
		} catch (failure: Throwable) {
			loading = false
			animation = null
			System.err.println("[Artemis] Splash screen turned off: $failure")
		}
	}
}
