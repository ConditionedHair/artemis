package com.github.conditioner.artemis.platform

enum class WorldAction {
	PLAY,
	CREATE,
	EDIT,
	DELETE,
	RECREATE,
}

data class InfoPart(val text: String, val emphasized: Boolean = false)

class World(
	val id: String,
	val name: String,
	val played: String,
	val info: List<InfoPart>,
	val picture: Any?,
	val warning: List<String>,
	val playLabel: String,
	val quickPlay: Boolean,
	val actions: Set<WorldAction>,
)

sealed interface WorldList {
	object Loading : WorldList

	class Ready(val worlds: List<World>) : WorldList

	class Failed(val message: String) : WorldList
}

interface GameWorlds {
	val title: String
	val searchLabel: String
	val backLabel: String
	val list: WorldList

	fun reload()

	fun label(action: WorldAction): String

	fun perform(action: WorldAction, world: World?)

	fun release()
}
