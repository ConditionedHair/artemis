package com.github.conditioner.artemis.mod.impl.resourcepack

data class ResourcePackInfo(val title: String, val description: String, val icon: Any? = null) {
	companion object {
		val DEFAULT = ResourcePackInfo("Default", "The classic Minecraft experience.")
	}
}
