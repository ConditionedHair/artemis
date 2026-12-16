package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.platform.minecraft189.nametag.Minecraft189Nametags
import net.minecraft.client.renderer.entity.Render
import net.minecraft.entity.Entity
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

@Hook("net/minecraft/client/renderer/entity/Render")
internal object RenderInjector : Injector() {
	@Modify(name = "renderLivingLabel", desc = "(Lnet/minecraft/entity/Entity;Ljava/lang/String;DDDI)V")
	fun renderLivingLabel(method: MethodNode) {
		if (hasCallback(method, "nametagLabel")) return
		val range = method.instructions.filterIsInstance<JumpInsnNode>().first()
		require(range.opcode == IFGT || range.opcode == IFLE)
		// Retain the exact vanilla range comparison, including OptiFine's spelling.
		val paint = InsnList().apply {
			add(VarInsnNode(ALOAD, 0))
			add(VarInsnNode(ALOAD, 1))
			add(VarInsnNode(ALOAD, 2))
			add(VarInsnNode(DLOAD, 3))
			add(VarInsnNode(DLOAD, 5))
			add(VarInsnNode(DLOAD, 7))
			add(callback("nametagLabel", "(Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/String;DDD)Z"))
		}
		if (range.opcode == IFGT) {
			paint.add(JumpInsnNode(IFNE, range.label))
			method.instructions.insert(range, paint)
		} else {
			val vanilla = LabelNode()
			paint.add(JumpInsnNode(IFEQ, vanilla))
			paint.add(InsnNode(RETURN))
			paint.add(vanilla)
			paint.add(FrameNode(F_SAME, 0, null, 0, null))
			val start = generateSequence(range.label.next) { it.next }.first { it.opcode >= 0 }
			method.instructions.insertBefore(start, paint)
		}
	}

	/** After the range check; true skips vanilla's label. */
	@JvmStatic
	fun nametagLabel(renderer: Any, entity: Any, text: String, x: Double, y: Double, z: Double): Boolean =
		Minecraft189Nametags.renderLabel(renderer as Render<*>, entity as Entity, text, x, y, z)
}
