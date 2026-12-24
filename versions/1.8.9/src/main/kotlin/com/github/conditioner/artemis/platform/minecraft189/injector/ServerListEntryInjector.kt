package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.injection.callsTo
import com.github.conditioner.artemis.injection.redirect
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189Lists
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

@Hook("net/minecraft/client/gui/ServerListEntryNormal")
internal object ServerListEntryInjector : Injector() {
	@Modify("drawEntry", "(IIIIIIIZ)V")
	fun patchDrawEntry(method: MethodNode) {
		if (hasCallback(method, "drawSprite")) return
		val sprites = method.callsTo(hookSymbols, GUI, "drawModalRectWithCustomSizedTexture", SPRITE_DESC, expected = 7)
		method.redirect(sprites, callback("drawSprite", SPRITE_DESC))
	}

	@JvmStatic
	fun drawSprite(
		x: Int,
		y: Int,
		u: Float,
		v: Float,
		width: Int,
		height: Int,
		textureWidth: Float,
		textureHeight: Float,
	) = Minecraft189Lists.drawServerSprite(x, y, u, v, width, height, textureWidth, textureHeight)
}
