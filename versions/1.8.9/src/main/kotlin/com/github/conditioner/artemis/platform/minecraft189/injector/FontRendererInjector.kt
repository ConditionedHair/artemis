package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.At
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Inject
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.platform.minecraft189.text.Minecraft189TextMeshCache
import net.minecraft.client.gui.FontRenderer
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

@Hook("net/minecraft/client/gui/FontRenderer")
internal object FontRendererInjector : Injector() {
	private const val FONT_RENDERER = "net/minecraft/client/gui/FontRenderer"
	private const val BEGIN_DESC = "(Ljava/lang/Object;Ljava/lang/String;ZFFFFFF)F"

	@Modify(name = "renderStringAtPos", desc = "(Ljava/lang/String;Z)V")
	fun renderStringAtPos(method: MethodNode) {
		if (hasCallback(method, "beginCachedText")) return
		require(method.access and ACC_STATIC == 0 && method.desc == "(Ljava/lang/String;Z)V") {
			"FontRenderer.renderStringAtPos is no longer an instance method (Ljava/lang/String;Z)V"
		}
		val returns = method.instructions.filter { it.opcode == RETURN }
		require(returns.isNotEmpty()) { "FontRenderer.renderStringAtPos has no RETURN" }
		require(method.instructions.none { it.opcode in IRETURN..ARETURN || it.opcode == ATHROW }) {
			"FontRenderer.renderStringAtPos now leaves through a value return or throw"
		}
		val head = method.instructions.firstOrNull { it.opcode >= 0 || it is FrameNode }
		require(head != null && head !is FrameNode) { "FontRenderer.renderStringAtPos now starts with a frame or no code" }

		val owner = hookSymbols[FONT_RENDERER]
		val posX = hookSymbols.field(FONT_RENDERER, "posX")
		val posY = hookSymbols.field(FONT_RENDERER, "posY")
		val red = hookSymbols.field(FONT_RENDERER, "red")
		val green = hookSymbols.field(FONT_RENDERER, "green")
		val blue = hookSymbols.field(FONT_RENDERER, "blue")
		val alpha = hookSymbols.field(FONT_RENDERER, "alpha")
		fun field(name: String) = FieldInsnNode(GETFIELD, owner, name, "F")

		for (exit in returns) method.instructions.insertBefore(exit, callback("finishCachedText", "()V"))

		val notHit = LabelNode()
		val vanilla = LabelNode()
		method.instructions.insert(InsnList().apply {
			add(VarInsnNode(ALOAD, 0))
			add(VarInsnNode(ALOAD, 1))
			add(VarInsnNode(ILOAD, 2))
			add(VarInsnNode(ALOAD, 0))
			add(field(posX))
			add(VarInsnNode(ALOAD, 0))
			add(field(posY))
			add(VarInsnNode(ALOAD, 0))
			add(field(red))
			add(VarInsnNode(ALOAD, 0))
			add(field(blue))
			add(VarInsnNode(ALOAD, 0))
			add(field(green))
			add(VarInsnNode(ALOAD, 0))
			add(field(alpha))
			add(callback("beginCachedText", BEGIN_DESC))
			add(InsnNode(DUP))
			add(InsnNode(FCONST_0))
			add(InsnNode(FCMPL))
			add(JumpInsnNode(IFLT, notHit))
			add(VarInsnNode(ALOAD, 0))
			add(InsnNode(SWAP))
			add(VarInsnNode(ALOAD, 0))
			add(field(posX))
			add(InsnNode(FADD))
			add(FieldInsnNode(PUTFIELD, owner, posX, "F"))
			add(InsnNode(RETURN))
			add(notHit)
			add(FrameNode(F_SAME1, 0, null, 1, arrayOf(FLOAT)))
			add(LdcInsnNode(Minecraft189TextMeshCache.RECORD))
			add(InsnNode(FCMPL))
			add(JumpInsnNode(IFNE, vanilla))
			add(VarInsnNode(ALOAD, 0))
			add(InsnNode(FCONST_0))
			add(FieldInsnNode(PUTFIELD, owner, posX, "F"))
			add(VarInsnNode(ALOAD, 0))
			add(InsnNode(FCONST_0))
			add(FieldInsnNode(PUTFIELD, owner, posY, "F"))
			add(vanilla)
			add(FrameNode(F_SAME, 0, null, 0, null))
		})
	}

	@Inject(name = "onResourceManagerReload", desc = "(Lnet/minecraft/client/resources/IResourceManager;)V", at = At("RETURN"))
	@JvmStatic
	fun onFontReload() = Minecraft189TextMeshCache.clear()

	@JvmStatic
	fun beginCachedText(
		renderer: Any,
		text: String,
		shadow: Boolean,
		x: Float,
		y: Float,
		red: Float,
		green: Float,
		blue: Float,
		alpha: Float,
	): Float = Minecraft189TextMeshCache.begin(renderer as FontRenderer, text, shadow, x, y, red, green, blue, alpha)

	@JvmStatic
	fun finishCachedText() = Minecraft189TextMeshCache.finish()
}
