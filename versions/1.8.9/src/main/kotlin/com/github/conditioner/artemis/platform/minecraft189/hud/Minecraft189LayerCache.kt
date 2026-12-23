package com.github.conditioner.artemis.platform.minecraft189.hud

import com.github.conditioner.artemis.input.InputGeneration
import com.github.conditioner.artemis.mod.impl.optimizations.OptimizationsMod
import com.github.conditioner.artemis.platform.minecraft189.text.GlStateSync
import com.github.conditioner.artemis.ui.render.cache.HudCachePolicy.Decision
import com.github.conditioner.artemis.ui.render.cache.HudFrame
import com.github.conditioner.artemis.ui.render.cache.HudLayer
import com.github.conditioner.artemis.ui.render.cache.LayerCache
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.ScaledResolution
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.OpenGlHelper
import net.minecraft.client.shader.Framebuffer
import org.apache.logging.log4j.LogManager
import org.lwjgl.opengl.GL11

internal object Minecraft189LayerCache : LayerCache {
	private const val GL_ONE = GL11.GL_ONE
	private const val GL_ONE_MINUS_SRC_ALPHA = GL11.GL_ONE_MINUS_SRC_ALPHA

	private val logger = LogManager.getLogger("Artemis HUD Cache")
	private val framebuffers = arrayOfNulls<Framebuffer>(HudLayer.entries.size)
	private var unavailable = false
	private var savedBlend: IntArray? = null

	@get:JvmStatic
	var capturing: Boolean = false
		private set

	override fun frame(layer: HudLayer): HudFrame {
		val mc = Minecraft.getMinecraft()
		return HudFrame(
			now = System.nanoTime(),
			width = mc.displayWidth,
			height = mc.displayHeight,
			guiScale = ScaledResolution(mc).scaleFactor,
			inputGeneration = InputGeneration.current,
			screenKey = System.identityHashCode(mc.currentScreen),
			forceLive = false,
			ratePerSecond = OptimizationsMod.instance?.hudCacheRatePerSecond ?: OptimizationsMod.DEFAULT_HUD_CACHE_RATE,
		)
	}

	override fun draw(
		layer: HudLayer,
		decision: Decision,
		render: () -> Unit,
	) {
		when (decision) {
			Decision.LIVE -> render()
			Decision.REUSE -> if (!composite(layer)) render()
			Decision.REFRESH -> {
				if (!beginCapture(layer)) {
					render()
					return
				}
				try {
					render()
				} finally {
					endCapture()
				}
				composite(layer)
			}
		}
	}

	fun beginCapture(layer: HudLayer): Boolean {
		if (capturing) return false
		val framebuffer = framebufferFor(layer) ?: return false
		framebuffer.bindFramebuffer(true)
		GL11.glPushAttrib(GL11.GL_COLOR_BUFFER_BIT or GL11.GL_DEPTH_BUFFER_BIT or GL11.GL_SCISSOR_BIT)
		try {
			GL11.glDisable(GL11.GL_SCISSOR_TEST)
			GL11.glColorMask(true, true, true, true)
			GL11.glDepthMask(true)
			GL11.glClearColor(0f, 0f, 0f, 0f)
			GL11.glClearDepth(1.0)
			GL11.glClear(GL11.GL_COLOR_BUFFER_BIT or GL11.GL_DEPTH_BUFFER_BIT)
		} finally {
			GL11.glPopAttrib()
		}
		val blend = GlStateSync.blendFactors()
		savedBlend = blend
		capturing = true
		GlStateManager.tryBlendFuncSeparate(blend[0], blend[1], GL_ONE, GL_ONE_MINUS_SRC_ALPHA)
		return true
	}

	fun endCapture() {
		if (!capturing) return
		capturing = false
		savedBlend?.let { GlStateManager.tryBlendFuncSeparate(it[0], it[1], it[2], it[3]) }
		savedBlend = null
		Minecraft.getMinecraft().framebuffer.bindFramebuffer(true)
	}

	fun composite(layer: HudLayer): Boolean {
		val framebuffer = framebuffers[layer.ordinal] ?: return false
		val mc = Minecraft.getMinecraft()
		if (framebuffer.framebufferWidth != mc.displayWidth || framebuffer.framebufferHeight != mc.displayHeight) return false
		val resolution = ScaledResolution(mc)
		val width = resolution.scaledWidth_double
		val height = resolution.scaledHeight_double
		val u = framebuffer.framebufferWidth.toDouble() / framebuffer.framebufferTextureWidth
		val v = framebuffer.framebufferHeight.toDouble() / framebuffer.framebufferTextureHeight
		GL11.glPushAttrib(
			GL11.GL_ENABLE_BIT or GL11.GL_COLOR_BUFFER_BIT or GL11.GL_DEPTH_BUFFER_BIT or GL11.GL_TEXTURE_BIT or
				GL11.GL_CURRENT_BIT,
		)
		try {
			OpenGlHelper.setActiveTexture(OpenGlHelper.defaultTexUnit)
			GL11.glEnable(GL11.GL_TEXTURE_2D)
			GL11.glBindTexture(GL11.GL_TEXTURE_2D, framebuffer.framebufferTexture)
			GL11.glDisable(GL11.GL_ALPHA_TEST)
			GL11.glDisable(GL11.GL_DEPTH_TEST)
			GL11.glDisable(GL11.GL_LIGHTING)
			GL11.glDisable(GL11.GL_FOG)
			GL11.glEnable(GL11.GL_BLEND)
			OpenGlHelper.glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA, GL_ONE, GL_ONE_MINUS_SRC_ALPHA)
			GL11.glColorMask(true, true, true, true)
			GL11.glColor4f(1f, 1f, 1f, 1f)
			GL11.glBegin(GL11.GL_QUADS)
			GL11.glTexCoord2d(0.0, v)
			GL11.glVertex3d(0.0, 0.0, 0.0)
			GL11.glTexCoord2d(0.0, 0.0)
			GL11.glVertex3d(0.0, height, 0.0)
			GL11.glTexCoord2d(u, 0.0)
			GL11.glVertex3d(width, height, 0.0)
			GL11.glTexCoord2d(u, v)
			GL11.glVertex3d(width, 0.0, 0.0)
			GL11.glEnd()
		} finally {
			GL11.glPopAttrib()
		}
		return true
	}

	override fun release() {
		if (capturing) endCapture()
		framebuffers.indices.forEach { slot ->
			framebuffers[slot]?.deleteFramebuffer()
			framebuffers[slot] = null
		}
	}

	private fun framebufferFor(layer: HudLayer): Framebuffer? {
		if (!OpenGlHelper.isFramebufferEnabled()) {
			warnUnavailable("framebuffers are disabled or unsupported")
			return null
		}
		val mc = Minecraft.getMinecraft()
		val existing = framebuffers[layer.ordinal]
		if (existing != null && existing.framebufferWidth == mc.displayWidth && existing.framebufferHeight == mc.displayHeight) {
			return existing
		}
		existing?.deleteFramebuffer()
		framebuffers[layer.ordinal] = null
		return runCatching {
			Framebuffer(mc.displayWidth, mc.displayHeight, true).apply {
				setFramebufferColor(0f, 0f, 0f, 0f)
				setFramebufferFilter(GL11.GL_NEAREST)
			}
		}.onFailure {
			warnUnavailable("framebuffer creation failed: ${it.message}")
			mc.framebuffer.bindFramebuffer(true)
		}.getOrNull()?.also { framebuffers[layer.ordinal] = it }
	}

	private fun warnUnavailable(reason: String) {
		if (unavailable) return
		unavailable = true
		logger.warn("Artemis HUD caching is drawing live: $reason")
	}
}
