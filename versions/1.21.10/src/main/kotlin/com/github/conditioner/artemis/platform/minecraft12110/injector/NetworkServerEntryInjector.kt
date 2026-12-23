package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110Lists
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

@Hook("net/minecraft/client/gui/screens/multiplayer/ServerSelectionList\$NetworkServerEntry")
internal object NetworkServerEntryInjector : Injector() {
	@Modify("mouseClicked", MOUSE_CLICKED_DESC)
	fun patchMouseClicked(method: MethodNode) {
		if (hasCallback(method, "playClicked")) return
		method.playOnClick(callback("playClicked", "($ANY${ANY}Z)Z"))
	}

	@JvmStatic
	fun playClicked(entry: Any, event: Any, doubleClick: Boolean): Boolean =
		doubleClick || Minecraft12110Lists.playClicked(entry, event)
}
