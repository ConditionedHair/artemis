package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.At
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Inject
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189SkinLayers
import net.minecraft.util.ResourceLocation
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

@Hook("net/minecraft/client/renderer/tileentity/TileEntitySkullRenderer")
internal object TileEntitySkullRendererInjector : Injector() {
	private const val RENDER_SKULL = "(FFFLnet/minecraft/util/EnumFacing;FILcom/mojang/authlib/GameProfile;I)V"

	@Modify("renderSkull", RENDER_SKULL)
	fun patchRenderSkull(method: MethodNode) {
		if (hasCallback(method, "bindHeadLayer")) return
		val bindDescriptor = hookSymbols.descriptor("(Lnet/minecraft/util/ResourceLocation;)V")
		val bind = method.instructions.toArray().filterIsInstance<MethodInsnNode>()
			.single { it.desc == bindDescriptor && it.previous.opcode == ALOAD }
		method.instructions.insertBefore(bind, InsnList().apply {
			add(InsnNode(DUP))
			add(callback("bindHeadLayer", "(Ljava/lang/Object;)V"))
		})
	}

	@JvmStatic
	@Inject("renderSkull", RENDER_SKULL, At("HEAD"))
	fun beginHeadLayer(renderer: Any, x: Float, y: Float, z: Float) = Minecraft189SkinLayers.beginHead(x, y, z)

	@JvmStatic
	fun bindHeadLayer(skin: Any) = Minecraft189SkinLayers.bindHead(skin as ResourceLocation)
}
