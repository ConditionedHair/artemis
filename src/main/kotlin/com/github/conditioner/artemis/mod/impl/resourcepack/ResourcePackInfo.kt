package com.github.conditioner.artemis.mod.impl.resourcepack

/** Render-ready pack metadata. The platform owns the texture handle and its lifetime. */
data class ResourcePackInfo(val title: String, val description: String, val icon: Any? = null) {
	companion object {
		val DEFAULT = ResourcePackInfo("Default", "The classic Minecraft experience.")
	}
}
