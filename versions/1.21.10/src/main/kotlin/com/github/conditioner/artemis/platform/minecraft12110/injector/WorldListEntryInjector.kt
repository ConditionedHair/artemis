package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110Lists
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

@Hook("net/minecraft/client/gui/screens/worldselection/WorldSelectionList\$WorldListEntry")
internal object WorldListEntryInjector : Injector() {
	@Modify("renderContent", RENDER_CONTENT_DESC)
	fun patchRenderContent(method: MethodNode) {
		if (hasCallback(method, "fitText")) return
		method.redirectSprites(expected = 9, callback("drawSprite", SPRITE_CALLBACK_DESC))
		method.instructions.insert(
			InsnList().apply {
				add(VarInsnNode(ALOAD, 0))
				add(callback("fitText", "($ANY)V"))
			},
		)
	}

	@JvmStatic
	fun fitText(entry: Any) = Minecraft12110Lists.fitWorldText(entry)

	@JvmStatic
	fun drawSprite(graphics: Any, pipeline: Any, sprite: Any, x: Int, y: Int, width: Int, height: Int) =
		Minecraft12110Lists.drawSprite(graphics, pipeline, sprite, x, y, width, height)

	@Modify("mouseClicked", MOUSE_CLICKED_DESC)
	fun patchMouseClicked(method: MethodNode) {
		if (hasCallback(method, "playClicked")) return
		method.playOnClick(callback("playClicked", "($ANY${ANY}Z)Z"))
	}

	@JvmStatic
	fun playClicked(entry: Any, event: Any, doubleClick: Boolean): Boolean =
		doubleClick || Minecraft12110Lists.playClicked(entry, event)
}
