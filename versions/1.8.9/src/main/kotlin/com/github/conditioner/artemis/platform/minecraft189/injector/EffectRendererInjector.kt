package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189ParticleCulling
import net.minecraft.client.particle.EntityFX
import net.minecraft.client.renderer.WorldRenderer
import net.minecraft.entity.Entity
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

/**
 * Particle frustum culling: each particle pass resets the frame's frustum at HEAD, and its one
 * `EntityFX.renderParticle` call is redirected through a gate that draws unless the particle is
 * off screen. The redirect keeps vanilla's crash-report try block around the draw.
 */
@Hook("net/minecraft/client/particle/EffectRenderer")
internal object EffectRendererInjector : Injector() {
	private const val PARTICLE = "net/minecraft/client/particle/EntityFX"
	private const val RENDER_PARTICLE_DESC =
		"(Lnet/minecraft/client/renderer/WorldRenderer;Lnet/minecraft/entity/Entity;FFFFFF)V"
	private const val RENDER_CALLBACK_DESC = "(Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;FFFFFF)V"

	@Modify(name = "renderParticles", desc = "(Lnet/minecraft/entity/Entity;F)V")
	fun renderParticles(method: MethodNode) = patchPass(method)

	@Modify(name = "renderLitParticles", desc = "(Lnet/minecraft/entity/Entity;F)V")
	fun renderLitParticles(method: MethodNode) = patchPass(method)

	private fun patchPass(method: MethodNode) {
		if (hasCallback(method, "particleCullingRender")) return
		val mappings = hookSymbols
		val owner = mappings[PARTICLE]
		val name = mappings.method(PARTICLE, "renderParticle", RENDER_PARTICLE_DESC)
		val desc = mappings.descriptor(RENDER_PARTICLE_DESC)
		val calls = method.instructions.filterIsInstance<MethodInsnNode>().filter {
			it.opcode == INVOKEVIRTUAL && it.owner == owner && it.name == name && it.desc == desc
		}
		require(calls.size == 1) {
			"Expected one EntityFX.renderParticle call in EffectRenderer.${method.name}${method.desc}, found ${calls.size}"
		}
		// The particle comes straight from the layer list, so the receiver is the drawn particle.
		val cast = generateSequence(calls.single().previous) { it.previous }.firstOrNull { it.opcode == CHECKCAST }
		require((cast as? TypeInsnNode)?.desc == owner) {
			"EffectRenderer.${method.name} no longer casts the particle it draws to EntityFX"
		}
		// Same operand stack: the receiver becomes the first argument.
		method.instructions.set(calls.single(), callback("particleCullingRender", RENDER_CALLBACK_DESC))
		method.instructions.insert(callback("particleCullingBeginPass", "()V"))
	}

	/** renderParticles and renderLitParticles HEAD. */
	@JvmStatic
	fun particleCullingBeginPass() = Minecraft189ParticleCulling.beginPass()

	/** In place of `EntityFX.renderParticle`; draws unless the particle is off screen. */
	@JvmStatic
	fun particleCullingRender(
		particle: Any,
		renderer: Any,
		viewer: Any,
		partialTicks: Float,
		rotationX: Float,
		rotationZ: Float,
		rotationYZ: Float,
		rotationXY: Float,
		rotationXZ: Float,
	) = Minecraft189ParticleCulling.render(
		particle as EntityFX,
		renderer as WorldRenderer,
		viewer as Entity,
		partialTicks,
		rotationX,
		rotationZ,
		rotationYZ,
		rotationXY,
		rotationXZ,
	)
}
