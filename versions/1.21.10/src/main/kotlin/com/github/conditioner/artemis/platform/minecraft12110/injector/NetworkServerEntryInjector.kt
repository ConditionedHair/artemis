package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.injection.At
import com.github.conditioner.artemis.injection.Effect
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Inject
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110Lists

@Hook("net/minecraft/client/gui/screens/multiplayer/ServerSelectionList\$NetworkServerEntry")
internal object NetworkServerEntryInjector : Injector() {
	@JvmStatic
	@Inject("mouseClicked", MOUSE_CLICKED_DESC, At("HEAD"), Effect.REPLACE_ARGUMENT, argument = 2)
	fun playClicked(entry: Any, event: Any, doubleClick: Boolean): Boolean =
		doubleClick || Minecraft12110Lists.playClicked(entry, event)
}
