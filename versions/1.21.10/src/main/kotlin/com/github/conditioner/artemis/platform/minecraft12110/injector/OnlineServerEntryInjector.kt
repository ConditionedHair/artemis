package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.injection.At
import com.github.conditioner.artemis.injection.Effect
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Inject
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.injection.callsTo
import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110Lists
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

@Hook("net/minecraft/client/gui/screens/multiplayer/ServerSelectionList\$OnlineServerEntry")
internal object OnlineServerEntryInjector : Injector() {
	private const val SERVER_ENTRY = "net/minecraft/client/gui/screens/multiplayer/ServerSelectionList\$OnlineServerEntry"

	@Modify("renderContent", RENDER_CONTENT_DESC)
	fun patchRenderContent(method: MethodNode) {
		if (hasCallback(method, "beforePlay")) return
		method.redirectSprites(expected = 7, callback("drawSprite", SPRITE_CALLBACK_DESC))
		listOf("getContentWidth", "getContentRight").forEach { edge ->
			method.instructions.insert(
				method.callsTo(hookSymbols, SELECTION_ENTRY, edge, "()I", expected = 1, calledOn = SERVER_ENTRY).single(),
				InsnList().apply {
					add(VarInsnNode(ALOAD, 0))
					add(callback("beforePlay", "(I$ANY)I"))
				},
			)
		}
	}

	@JvmStatic
	fun beforePlay(edge: Int, entry: Any): Int = Minecraft12110Lists.beforePlay(edge, entry)

	@JvmStatic
	fun drawSprite(graphics: Any, pipeline: Any, sprite: Any, x: Int, y: Int, width: Int, height: Int) =
		Minecraft12110Lists.drawSprite(graphics, pipeline, sprite, x, y, width, height)

	@JvmStatic
	@Inject("mouseClicked", MOUSE_CLICKED_DESC, At("HEAD"), Effect.REPLACE_ARGUMENT, argument = 2)
	fun playClicked(entry: Any, event: Any, doubleClick: Boolean): Boolean =
		doubleClick || Minecraft12110Lists.playClicked(entry, event)
}
