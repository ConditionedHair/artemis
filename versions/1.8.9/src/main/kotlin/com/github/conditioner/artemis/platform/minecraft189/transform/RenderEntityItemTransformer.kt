package com.github.conditioner.artemis.platform.minecraft189.transform

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.instrumentation.ClassTransformer
import com.github.conditioner.artemis.instrumentation.Hook
import com.github.conditioner.artemis.instrumentation.Patch
import com.github.conditioner.artemis.mapping.RuntimeMappings
import com.github.conditioner.artemis.mod.impl.itemphysics.ItemPhysicsInput
import com.github.conditioner.artemis.mod.impl.itemphysics.ItemPhysicsMod
import com.github.conditioner.artemis.ui.render.ModelTransform
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.entity.Entity
import net.minecraft.entity.item.EntityItem
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.Type
import org.objectweb.asm.tree.*

/** Replaces the dropped-item translation and rotation, leaving model rendering intact. */
@Hook("net/minecraft/client/renderer/entity/RenderEntityItem")
open class RenderEntityItemTransformer : ClassTransformer() {
	companion object {
		private val transform = object : ModelTransform {
			override fun translate(x: Double, y: Double, z: Double) = GlStateManager.translate(x, y, z)

			override fun rotate(angle: Float, x: Float, y: Float, z: Float) = GlStateManager.rotate(angle, x, y, z)
		}

		@JvmStatic
		@Patch(
			name = "func_177077_a",
			desc = "(Lnet/minecraft/entity/item/EntityItem;DDDFLnet/minecraft/client/resources/model/IBakedModel;)I",
		)
		fun patchItemTransform(method: MethodNode) {
			val mappings = RuntimeMappings.configured(ArtemisClient.mappings)
			val rotateMethod = mappings.method(
				"net/minecraft/client/renderer/GlStateManager", "rotate", "(FFFF)V"
			)

			val instructions = method.instructions
			val translation = instructions.dropWhile {
				it !is VarInsnNode || it.opcode != DLOAD || it.`var` != 2
			}

			val insertionPoint = translation.firstOrNull()?.previous ?: return
			val rotationIndex = translation.indexOfFirst {
				it is MethodInsnNode &&
					it.name == rotateMethod &&
					it.desc == "(FFFF)V"
			}

			if (rotationIndex == -1) return

			translation.subList(1, rotationIndex + 1)
				.forEach(instructions::remove)

			instructions.insertBefore(insertionPoint, InsnList().apply {
				add(VarInsnNode(ALOAD, 1))
				add(VarInsnNode(DLOAD, 2))
				add(VarInsnNode(DLOAD, 4))
				add(VarInsnNode(FLOAD, 16))
				add(VarInsnNode(DLOAD, 6))
				add(VarInsnNode(FLOAD, 15))
				add(VarInsnNode(FLOAD, 8))
				add(
					MethodInsnNode(
						INVOKESTATIC,
						Type.getInternalName(RenderEntityItemTransformer::class.java),
						"applyItemTransform",
						"(Ljava/lang/Object;DDFDFF)V",
						false,
					)
				)
			})
		}

		/**
		 * Applies custom physics or the original bobbing transform within the caller's matrix
		 * scope.
		 */
		@JvmStatic
		fun applyItemTransform(
			itemEntity: Any?,
			x: Double,
			y: Double,
			groundScaleY: Float,
			z: Double,
			bobOffset: Float,
			partialTicks: Float,
		) {
			val entity = itemEntity as Entity
			val customTransformApplied = ItemPhysicsMod.instance?.render(
				transform,
				ItemPhysicsInput(x, y, z, groundScaleY, bobOffset, entity.onGround, entity.motionX, entity.motionY),
			) == true
			if (!customTransformApplied) {
				val entity = itemEntity as EntityItem
				GlStateManager.translate(x, y + bobOffset + 0.25F * groundScaleY, z)
				val rotationDegrees =
					((entity.age + partialTicks) / 20.0F + entity.hoverStart) *
						(180.0F / Math.PI.toFloat())
				GlStateManager.rotate(rotationDegrees, 0.0F, 1.0F, 0.0F)
			}
		}
	}
}
