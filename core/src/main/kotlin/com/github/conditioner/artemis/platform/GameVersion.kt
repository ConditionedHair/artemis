package com.github.conditioner.artemis.platform

/** Version metadata never loads a native adapter until that version is selected. */
enum class GameVersion(val versionString: String, private val implementation: String?) {
	ONE_EIGHT_NINE("1.8.9", "com.github.conditioner.artemis.platform.minecraft189.Minecraft189Platform"),
	ONE_TWENTY_ONE_TEN("1.21.10", "com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110Platform"),
	UNKNOWN("", null);

	@Volatile
	private var adapter: GamePlatform? = null

	val platform: GamePlatform
		get() = adapter ?: synchronized(this) {
			adapter ?: run {
				val name = checkNotNull(implementation) { "Unsupported Minecraft version" }
				val created = Class.forName(name, true, GameVersion::class.java.classLoader)
					.asSubclass(GamePlatform::class.java).getDeclaredConstructor().newInstance()
				adapter = created
				created
			}
		}

	companion object {
		/** Returns UNKNOWN for unsupported or null version names. */
		@JvmStatic
		fun parse(versionName: String?): GameVersion =
			entries.firstOrNull { it.versionString == versionName } ?: UNKNOWN
	}
}
