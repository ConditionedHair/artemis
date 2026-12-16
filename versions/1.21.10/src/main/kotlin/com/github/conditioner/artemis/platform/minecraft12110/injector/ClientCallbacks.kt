package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.event.call
import com.github.conditioner.artemis.event.impl.game.RenderGuiEvent
import com.github.conditioner.artemis.event.impl.game.TickEvent
import com.github.conditioner.artemis.event.impl.input.keyboard.KeyPressEvent
import com.github.conditioner.artemis.event.impl.input.keyboard.KeyReleaseEvent
import com.github.conditioner.artemis.input.InputCodes
import com.github.conditioner.artemis.mod.ModRegistry
import com.github.conditioner.artemis.mod.impl.chat.ChatOptimizationsMod
import com.github.conditioner.artemis.mod.impl.keystrokes.KeystrokesInput
import com.github.conditioner.artemis.mod.impl.reach.PlayerAttackEvent
import com.github.conditioner.artemis.mod.impl.reach.ReachDistanceHud
import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110EnderChestTracker
import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110Input
import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110Platform
import com.github.conditioner.artemis.platform.minecraft12110.nametag.Minecraft12110Nametags
import com.mojang.blaze3d.vertex.PoseStack
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.Font
import net.minecraft.client.renderer.MultiBufferSource
import net.minecraft.client.renderer.SubmitNodeCollection
import net.minecraft.client.renderer.entity.EntityRenderer
import net.minecraft.client.renderer.feature.NameTagFeatureRenderer
import net.minecraft.client.renderer.state.CameraRenderState
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.Entity
import net.minecraft.world.phys.Vec3
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.input.MouseButtonInfo
import org.lwjgl.glfw.GLFW

internal object ClientCallbacks {
	@JvmStatic
	fun start() = ArtemisClient.initialize("1.21.10")

	@JvmStatic
	fun tick() {
		Minecraft12110EnderChestTracker.tick()
		TickEvent().call()
	}

	/** AbstractContainerScreen.removed HEAD: the screen still owns its final menu. */
	@JvmStatic
	fun containerClosed(screen: Any) = Minecraft12110EnderChestTracker.onClose(screen)

	@JvmStatic
	fun keyPress(window: Long, action: Int, event: Any) {
		val game = Minecraft.getInstance()
		if (window != game.window.handle()) return
		val key = (event as KeyEvent).key
		Minecraft12110Input.keyPressed(key, action)
		// Like 1.8.9's dispatchKeypresses: in-world keys only; open screens get keys from vanilla.
		if (game.player == null || game.screen != null || game.overlay != null) return
		val mapping = InputCodes.KeyMapping.getKeyMapping(key, InputCodes.LwjglVersion.LWJGL3)
		when (action) {
			GLFW.GLFW_PRESS, GLFW.GLFW_REPEAT -> KeyPressEvent(mapping, '\u0000', action == GLFW.GLFW_REPEAT).call()
			GLFW.GLFW_RELEASE -> KeyReleaseEvent(mapping).call()
		}
	}

	/** KeyboardInput.tick, after keyShift.isDown(): vanilla is building this tick's Input record. */
	@JvmStatic
	fun sneakKey(down: Boolean): Boolean = Minecraft12110Input.sneakKey(down)

	/** KeyboardInput.tick, after keySprint.isDown(). */
	@JvmStatic
	fun sprintKey(down: Boolean): Boolean = Minecraft12110Input.sprintKey(down)

	/** MouseHandler.onButton HEAD, in and out of screens, like the 1.8.9 queue observer. */
	@JvmStatic
	fun mouseButton(window: Long, info: Any, action: Int) {
		if (window == Minecraft.getInstance().window.handle()) {
			Minecraft12110Input.buttonPressed((info as MouseButtonInfo).button(), action)
		}
	}

	@JvmStatic
	fun turnPlayer(deltaX: Double, deltaY: Double) = Minecraft12110Input.recordMotion(deltaX, deltaY)

	/** LivingEntity.jumpFromGround HEAD; KeystrokesInput ignores every entity but the local player. */
	@JvmStatic
	fun jump(entity: Any) = KeystrokesInput.onJump(entity)

	/** MultiPlayerGameMode.attack HEAD, while the crosshair hit result is still the attacked target. */
	@JvmStatic
	fun attack(victim: Any, attacker: Any) {
		// Keep the latest attack available when the registered HUD is toggled back on.
		if (ModRegistry.findMods(ReachDistanceHud::class.java).isNotEmpty()) PlayerAttackEvent(victim, attacker).call()
	}

	/** Every implicit-shadow GuiGraphics.drawString in ChatComponent. */
	@JvmStatic
	fun chatTextShadow(): Boolean = ChatOptimizationsMod.instance?.shouldDrawTextShadow ?: true

	/** LivingEntityRenderer.shouldShowName, after Minecraft.renderNames(). */
	@JvmStatic
	fun nametagGuiEnabled(vanilla: Boolean, entity: Any): Boolean = Minecraft12110Nametags.guiEnabled(vanilla, entity as Entity)

	/** LivingEntityRenderer.shouldShowName, in place of `entity == getCameraEntity()`. */
	@JvmStatic
	fun nametagIsCamera(entity: Any, camera: Any?): Boolean = Minecraft12110Nametags.isCameraEntity(entity as Entity, camera as Entity?)

	/** EntityRenderer.extractRenderState, after shouldShowName. */
	@JvmStatic
	fun nametagVisible(vanilla: Boolean, entity: Any): Boolean = Minecraft12110Nametags.nameVisible(vanilla, entity as Entity)

	/** InventoryScreen.renderEntityInInventory, in place of EntityRenderer.createRenderState. */
	@JvmStatic
	fun inventoryRenderState(renderer: Any, entity: Any, partialTick: Float): Any =
		Minecraft12110Nametags.inventoryRenderState(renderer as EntityRenderer<*, *>, entity as Entity, partialTick)

	/** NameTagFeatureRenderer.Storage.add HEAD; the result replaces the attachment argument. */
	@JvmStatic
	fun nametagSubmit(
		storage: Any,
		poseStack: Any,
		attachment: Any?,
		yOffset: Int,
		text: Any,
		seeThrough: Boolean,
		light: Int,
		distance: Double,
		camera: Any,
	): Any? = Minecraft12110Nametags.submit(
		storage as NameTagFeatureRenderer.Storage, poseStack as PoseStack, attachment as Vec3?, yOffset,
		text as Component, seeThrough, light, distance, camera as CameraRenderState,
	)

	/** NameTagFeatureRenderer.render HEAD. */
	@JvmStatic
	fun nametagsRender(collection: Any, buffers: Any, font: Any) =
		Minecraft12110Nametags.render((collection as SubmitNodeCollection).nameTagSubmits, buffers as MultiBufferSource, font as Font)

	/** NameTagFeatureRenderer.Storage.clear HEAD. */
	@JvmStatic
	fun nametagsCleared(storage: Any) = Minecraft12110Nametags.clear(storage as NameTagFeatureRenderer.Storage)

	@JvmStatic
	fun render(graphics: Any) {
		val platform = ArtemisClient.platform as Minecraft12110Platform
		val game = Minecraft.getInstance()
		if (game.player != null && game.overlay == null) {
			platform.render(graphics as GuiGraphics) { RenderGuiEvent().call() }
		}
	}
}
