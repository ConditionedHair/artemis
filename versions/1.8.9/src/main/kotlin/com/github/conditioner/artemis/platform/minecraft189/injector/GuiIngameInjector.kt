package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.At
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Inject
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.mod.impl.legacyanimations.LegacyAnimationsMod
import com.github.conditioner.artemis.mod.impl.optimizations.OptimizationsMod
import com.github.conditioner.artemis.perf.FramePhaseHooks
import com.github.conditioner.artemis.platform.minecraft189.hud.LiveOverlayPasses
import com.github.conditioner.artemis.platform.minecraft189.hud.Minecraft189LayerCache
import com.github.conditioner.artemis.ui.render.cache.HudCachePolicy.Decision
import com.github.conditioner.artemis.ui.render.cache.HudCaching
import com.github.conditioner.artemis.ui.render.cache.HudLayer
import com.github.conditioner.artemis.ui.screen.HudEditorScreen
import com.github.conditioner.artemis.ui.screen.ScreenController
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiIngame
import net.minecraft.client.gui.ScaledResolution
import net.minecraft.potion.Potion
import net.minecraft.util.MovingObjectPosition.MovingObjectType
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

@Hook("net/minecraft/client/gui/GuiIngame")
internal object GuiIngameInjector : Injector() {
	private const val GUI_INGAME = "net/minecraft/client/gui/GuiIngame"
	private const val RESOLUTION = "Lnet/minecraft/client/gui/ScaledResolution;"

	private var livePassesAllowed = true
	private var vanillaCacheInUse = false
	private var capturedGui: GuiIngame? = null
	private var capturedPartialTicks = 0f

	@Inject(name = "renderGameOverlay", desc = "(F)V", at = At("HEAD"))
	@JvmStatic
	fun onOverlayStart() {
		updateBlockHitSwing()
		FramePhaseHooks.overlayStart()
	}

	@Inject(name = "renderGameOverlay", desc = "(F)V", at = At("RETURN"))
	@JvmStatic
	fun onOverlayEnd() {
		FramePhaseHooks.overlayEnd()
	}

	@Modify(name = "renderGameOverlay", desc = "(F)V")
	fun renderGameOverlay(method: MethodNode) {
		if (hasCallback(method, "beginOverlay")) return
		require(method.access and ACC_STATIC == 0 && method.desc == "(F)V") {
			"GuiIngame.renderGameOverlay is no longer an instance method (F)V"
		}
		val head = method.instructions.firstOrNull { it.opcode >= 0 || it is FrameNode }
		require(head != null && head !is FrameNode) { "GuiIngame.renderGameOverlay now starts with a frame or no code" }
		val returns = method.instructions.filter { it.opcode == RETURN }
		require(returns.isNotEmpty()) { "GuiIngame.renderGameOverlay has no RETURN" }

		val owner = hookSymbols[GUI_INGAME]
		val sites =
			listOf(
				Triple("renderVignette", "(F$RESOLUTION)V", "liveVignette"),
				Triple("renderPumpkinOverlay", "($RESOLUTION)V", "livePumpkin"),
				Triple("renderPortal", "(F$RESOLUTION)V", "livePortal"),
			).map { (name, desc, callback) ->
				val mappedName = hookSymbols.method(GUI_INGAME, name, desc)
				val mappedDesc = hookSymbols.descriptor(desc)
				val matches =
					method.instructions.filterIsInstance<MethodInsnNode>().filter {
						it.owner == owner && it.name == mappedName && it.desc == mappedDesc
					}
				require(matches.size == 1) { "GuiIngame.renderGameOverlay calls $name ${matches.size} times, expected once" }
				matches.single() to callback
			}
		val showCrosshair = hookSymbols.method(GUI_INGAME, "showCrosshair", "()Z")
		val crosshairCheck =
			method.instructions.filterIsInstance<MethodInsnNode>().filter {
				it.owner == owner && it.name == showCrosshair && it.desc == "()Z"
			}
		require(crosshairCheck.size == 1) { "GuiIngame.renderGameOverlay checks showCrosshair ${crosshairCheck.size} times" }
		val rectName = hookSymbols.method("net/minecraft/client/gui/Gui", "drawTexturedModalRect", "(IIIIII)V")
		val crosshairRect =
			generateSequence(crosshairCheck.single().next) { it.next }
				.filterIsInstance<MethodInsnNode>()
				.firstOrNull { it.name == rectName && it.desc == "(IIIIII)V" }
		requireNotNull(crosshairRect) { "GuiIngame.renderGameOverlay no longer draws the crosshair after showCrosshair" }

		val order = (sites.map { it.first } + crosshairCheck.single() + crosshairRect).map(method.instructions::indexOf)
		require(order.zipWithNext().all { (a, b) -> a < b }) {
			"GuiIngame.renderGameOverlay no longer draws vignette, pumpkin, portal and crosshair in that order"
		}

		sites.forEach { (call, callback) ->
			val parameters = call.desc.substringAfter('(').substringBefore(')').replace(Regex("L[^;]+;"), "Ljava/lang/Object;")
			method.instructions.set(call, callback(callback, "(Ljava/lang/Object;$parameters)V"))
		}
		method.instructions.set(crosshairRect, callback("liveCrosshairRect", "(Ljava/lang/Object;IIIIII)V"))

		returns.forEach { method.instructions.insertBefore(it, callback("endOverlay", "()V")) }

		val vanilla = LabelNode()
		method.instructions.insert(InsnList().apply {
			add(VarInsnNode(ALOAD, 0))
			add(VarInsnNode(FLOAD, 1))
			add(callback("beginOverlay", "(Ljava/lang/Object;F)Z"))
			add(JumpInsnNode(IFEQ, vanilla))
			add(InsnNode(RETURN))
			add(vanilla)
			add(FrameNode(F_SAME, 0, null, 0, null))
		})
	}

	@JvmStatic
	fun beginOverlay(gui: Any, partialTicks: Float): Boolean {
		livePassesAllowed = true
		if (capturedGui != null) {
			capturedGui = null
			Minecraft189LayerCache.endCapture()
		}
		if (OptimizationsMod.instance?.hudCachingActive != true) {
			if (vanillaCacheInUse) {
				vanillaCacheInUse = false
				Minecraft189LayerCache.release()
				HudCaching.policy.invalidate(HudLayer.VANILLA)
			}
			return false
		}
		vanillaCacheInUse = true
		val overlay = gui as GuiIngame
		val frame =
			Minecraft189LayerCache.frame(HudLayer.VANILLA).copy(forceLive = ScreenController.isScreenOpen(HudEditorScreen::class.java))
		return when (HudCaching.policy.decide(HudLayer.VANILLA, frame)) {
			Decision.LIVE -> false
			Decision.REUSE -> drawFromCache(overlay, partialTicks)
			Decision.REFRESH -> {
				if (Minecraft189LayerCache.beginCapture(HudLayer.VANILLA)) {
					livePassesAllowed = false
					capturedGui = overlay
					capturedPartialTicks = partialTicks
				}
				false
			}
		}
	}

	@JvmStatic
	fun endOverlay() {
		val gui = capturedGui ?: return
		capturedGui = null
		livePassesAllowed = true
		Minecraft189LayerCache.endCapture()
		val resolution = ScaledResolution(Minecraft.getMinecraft())
		LiveOverlayPasses.drawUnder(gui, capturedPartialTicks, resolution)
		LiveOverlayPasses.drawCrosshair(gui, resolution)
		Minecraft189LayerCache.composite(HudLayer.VANILLA)
		LiveOverlayPasses.finishOverlayState()
	}

	@JvmStatic
	fun liveVignette(gui: Any, brightness: Float, resolution: Any) {
		if (livePassesAllowed) LiveOverlayPasses.vignette(gui as GuiIngame, brightness, resolution as ScaledResolution)
	}

	@JvmStatic
	fun livePumpkin(gui: Any, resolution: Any) {
		if (livePassesAllowed) LiveOverlayPasses.pumpkin(gui as GuiIngame, resolution as ScaledResolution)
	}

	@JvmStatic
	fun livePortal(gui: Any, timeInPortal: Float, resolution: Any) {
		if (livePassesAllowed) LiveOverlayPasses.portal(gui as GuiIngame, timeInPortal, resolution as ScaledResolution)
	}

	@JvmStatic
	fun liveCrosshairRect(gui: Any, x: Int, y: Int, u: Int, v: Int, width: Int, height: Int) {
		if (livePassesAllowed) (gui as GuiIngame).drawTexturedModalRect(x, y, u, v, width, height)
	}

	private fun drawFromCache(gui: GuiIngame, partialTicks: Float): Boolean {
		val mc = Minecraft.getMinecraft()
		val resolution = ScaledResolution(mc)
		mc.entityRenderer.setupOverlayRendering()
		LiveOverlayPasses.drawUnder(gui, partialTicks, resolution)
		LiveOverlayPasses.drawCrosshair(gui, resolution)
		val composited = Minecraft189LayerCache.composite(HudLayer.VANILLA)
		LiveOverlayPasses.finishOverlayState()
		if (!composited) HudCaching.policy.invalidate(HudLayer.VANILLA)
		return composited
	}

	@JvmStatic
	fun updateBlockHitSwing() {
		val mod = LegacyAnimationsMod.instance ?: return
		val client = Minecraft.getMinecraft()
		val player = client.thePlayer ?: return
		if (
			mod.shouldSwingWhileUsing(
				player.heldItem != null,
				player.itemInUseCount > 0,
				client.gameSettings.keyBindAttack.isKeyDown,
				client.gameSettings.keyBindUseItem.isKeyDown,
				client.objectMouseOver?.typeOfHit == MovingObjectType.BLOCK,
			)
		)
			restartSwingIfReady()
	}

	private fun restartSwingIfReady() {
		val mod = LegacyAnimationsMod.instance ?: return
		val player = Minecraft.getMinecraft().thePlayer ?: return
		if (
			mod.shouldRestartSwing(
				player.isSwingInProgress,
				player.swingProgressInt,
				player.getActivePotionEffect(Potion.digSpeed)?.amplifier,
				player.getActivePotionEffect(Potion.digSlowdown)?.amplifier,
			)
		) {
			player.swingProgressInt = -1
			player.isSwingInProgress = true
		}
	}
}
