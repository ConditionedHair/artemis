package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110Lists
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

@Hook("net/minecraft/client/gui/screens/packs/TransferableSelectionList\$PackEntry")
internal object PackEntryInjector : Injector() {
	@Modify("renderContent", RENDER_CONTENT_DESC)
	fun patchRenderContent(method: MethodNode) {
		if (hasCallback(method, "drawSprite")) return
		method.redirectSprites(expected = 8, callback("drawSprite", SPRITE_CALLBACK_DESC))
	}

	@JvmStatic
	fun drawSprite(graphics: Any, pipeline: Any, sprite: Any, x: Int, y: Int, width: Int, height: Int) =
		Minecraft12110Lists.drawSprite(graphics, pipeline, sprite, x, y, width, height)
}
