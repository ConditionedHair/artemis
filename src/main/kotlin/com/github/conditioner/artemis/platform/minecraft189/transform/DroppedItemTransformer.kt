package com.github.conditioner.artemis.platform.minecraft189.transform

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.instrumentation.ClassTransformer
import com.github.conditioner.artemis.instrumentation.Hook
import com.github.conditioner.artemis.instrumentation.Patch
import com.github.conditioner.artemis.mapping.RuntimeMappings
import com.github.conditioner.artemis.mod.impl.itemphysics.ItemPhysicsMod
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.entity.Entity
import net.minecraft.entity.item.EntityItem
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.Type
import org.objectweb.asm.tree.*

/** Replaces the dropped-item translation and rotation, leaving model rendering intact. */
@Hook("net/minecraft/client/renderer/entity/RenderEntityItem")
open class DroppedItemTransformer : ClassTransformer() {
	companion object {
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
						Type.getInternalName(DroppedItemTransformer::class.java),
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
			if (ItemPhysicsMod.instance!!.settings.getBoolean("enabled")) {
				val entity = itemEntity as Entity
				GlStateManager.translate(x, y + 0.01F * groundScaleY, z)
				GlStateManager.rotate(90.0F, 1.0F, 0.0F, 0.0F)
				if (!entity.onGround)
					GlStateManager.rotate(
						bobOffset * 5000.0F,
						entity.motionY.toFloat(),
						entity.motionX.toFloat(),
						0.0F,
					)
			} else {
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
