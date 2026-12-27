package com.github.conditioner.artemis.mod.impl.optimizations

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.mod.ModCategory
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.platform.GameVersion

class OptimizationsMod : ConfigurableMod(), ModDescriptor by Companion {
	init {
		settings.group("Chat")
	}

	val chatBackground =
		settings.booleanAsInt("chatBackground", true, "Chat Background", listOf(GameVersion.ONE_EIGHT_NINE))
	val textShadow = settings.booleanAsInt("textShadow", true, "Chat Text Shadow")

	init {
		settings.group("Entity Culling")
	}

	val entityCulling = settings.boolean("entityCulling", true, "Entity Culling", ENTITY_CULLING_VERSIONS)
	val blockEntityCulling =
		settings.boolean("blockEntityCulling", true, "Block Entities", ENTITY_CULLING_VERSIONS) {
			entityCulling.value
		}
	val cullingDistance =
		settings.double(
			"cullingDistance",
			DEFAULT_CULLING_DISTANCE,
			"Tracing Distance",
			MIN_CULLING_DISTANCE..MAX_CULLING_DISTANCE,
			ENTITY_CULLING_VERSIONS,
		) {
			entityCulling.value
		}
	val nametagsThroughWalls =
		settings.boolean("nametagsThroughWalls", true, "Nametags Through Walls", ENTITY_CULLING_VERSIONS) {
			entityCulling.value
		}

	init {
		settings.group("Particles")
	}

	val particleCulling =
		settings.boolean("particleCulling", true, "Particle Culling", PARTICLE_CULLING_VERSIONS)

	init {
		settings.group("Chunk Building")
	}

	val chunkBuilderThreads =
		settings.choice(
			"chunkBuilderThreads",
			AUTO_CHUNK_BUILDER_THREADS,
			"Builder Threads",
			CHUNK_BUILDER_THREAD_OPTIONS,
			{ if (it == AUTO_CHUNK_BUILDER_THREADS) "Auto ($autoChunkBuilderThreads)" else it.toString() },
			CHUNK_BUILDING_VERSIONS,
		)

	init {
		settings.hint("Builder threads apply after a game restart", CHUNK_BUILDING_VERSIONS)
	}

	val asyncNearbyRebuilds =
		settings.boolean("asyncNearbyRebuilds", true, "Async Nearby Rebuilds", CHUNK_BUILDING_VERSIONS)
	val fastVisibilitySearch =
		settings.boolean("fastVisibilitySearch", true, "Fast Visibility Search", CHUNK_BUILDING_VERSIONS)
	val terrainRenderer =
		settings.boolean("terrainRenderer", false, "Region Terrain Renderer", TERRAIN_RENDERER_VERSIONS)

	init {
		settings.group("Clouds")
	}

	val cachedClouds = settings.boolean("cachedClouds", true, "Cached Fancy Clouds", CLOUD_CACHE_VERSIONS)

	init {
		settings.group("HUD & Text")
	}

	val textMeshCache = settings.boolean("textMeshCache", false, "Text Mesh Cache", TEXT_MESH_CACHE_VERSIONS)
	val hudCaching = settings.boolean("hudCaching", false, "HUD Caching", HUD_CACHE_VERSIONS)
	val hudCacheRate =
		settings.double(
			"hudCacheRate",
			DEFAULT_HUD_CACHE_RATE,
			"Refresh Rate",
			MIN_HUD_CACHE_RATE..MAX_HUD_CACHE_RATE,
			HUD_CACHE_VERSIONS,
		) {
			hudCaching.value
		}

	init {
		settings.group("Translucency")
	}

	val fastTranslucentSorting =
		settings.boolean("fastTranslucentSorting", true, "Fast Translucent Sorting", TRANSLUCENT_SORTING_VERSIONS)

	init {
		instance = this
	}

	val chatBackgroundScalar: Int
		get() = if (!chatBackground.value && enabled.value) 0 else 1

	val shouldDrawTextShadow: Boolean
		get() = textShadow.value || !enabled.value

	val entityCullingActive: Boolean
		get() = enabled.value && entityCulling.value && ArtemisClient.version in ENTITY_CULLING_VERSIONS

	val blockEntityCullingActive: Boolean
		get() = entityCullingActive && blockEntityCulling.value

	val particleCullingActive: Boolean
		get() = enabled.value && particleCulling.value && ArtemisClient.version in PARTICLE_CULLING_VERSIONS

	val chunkBuilderThreadCount: Int
		get() {
			if (!enabled.value || ArtemisClient.version !in CHUNK_BUILDING_VERSIONS) return VANILLA_CHUNK_BUILDER_THREADS
			val chosen = chunkBuilderThreads.value
			return if (chosen == AUTO_CHUNK_BUILDER_THREADS) autoChunkBuilderThreads else chosen
		}

	val asyncNearbyRebuildsActive: Boolean
		get() = enabled.value && asyncNearbyRebuilds.value && ArtemisClient.version in CHUNK_BUILDING_VERSIONS

	val fastVisibilitySearchActive: Boolean
		get() = enabled.value && fastVisibilitySearch.value && ArtemisClient.version in CHUNK_BUILDING_VERSIONS

	val terrainRendererActive: Boolean
		get() = enabled.value && terrainRenderer.value && ArtemisClient.version in TERRAIN_RENDERER_VERSIONS

	val fastTranslucentSortingActive: Boolean
		get() = enabled.value && fastTranslucentSorting.value && ArtemisClient.version in TRANSLUCENT_SORTING_VERSIONS

	val cachedCloudsActive: Boolean
		get() = enabled.value && cachedClouds.value && ArtemisClient.version in CLOUD_CACHE_VERSIONS

	val textMeshCacheActive: Boolean
		get() = enabled.value && textMeshCache.value && ArtemisClient.version in TEXT_MESH_CACHE_VERSIONS

	val hudCachingActive: Boolean
		get() = enabled.value && hudCaching.value && ArtemisClient.version in HUD_CACHE_VERSIONS

	val hudCacheRatePerSecond: Double
		get() =
			hudCacheRate.value
				.let { if (it.isFinite()) it else DEFAULT_HUD_CACHE_RATE }
				.coerceIn(MIN_HUD_CACHE_RATE, MAX_HUD_CACHE_RATE)

	val cullingDistanceBlocks: Int
		get() =
			cullingDistance.value
				.let { if (it.isFinite()) it else DEFAULT_CULLING_DISTANCE }
				.coerceIn(MIN_CULLING_DISTANCE, MAX_CULLING_DISTANCE)
				.toInt()

	companion object : ModDescriptor {
		override val id = "Optimizations"
		override val displayName = "Optimizations"
		override val description = "Faster culling, sorting and terrain rendering."
		override val category = ModCategory.PERFORMANCE
		override val supportedVersions = listOf(GameVersion.ONE_EIGHT_NINE, GameVersion.ONE_TWENTY_ONE_TEN)

		val ENTITY_CULLING_VERSIONS: List<GameVersion> = listOf(GameVersion.ONE_EIGHT_NINE, GameVersion.ONE_TWENTY_ONE_TEN)

		val PARTICLE_CULLING_VERSIONS: List<GameVersion> = listOf(GameVersion.ONE_EIGHT_NINE)

		val CHUNK_BUILDING_VERSIONS: List<GameVersion> = listOf(GameVersion.ONE_EIGHT_NINE)

		val TERRAIN_RENDERER_VERSIONS: List<GameVersion> = listOf(GameVersion.ONE_EIGHT_NINE)

		val TRANSLUCENT_SORTING_VERSIONS: List<GameVersion> =
			listOf(GameVersion.ONE_EIGHT_NINE, GameVersion.ONE_TWENTY_ONE_TEN)

		val CLOUD_CACHE_VERSIONS: List<GameVersion> = listOf(GameVersion.ONE_EIGHT_NINE)

		val TEXT_MESH_CACHE_VERSIONS: List<GameVersion> = listOf(GameVersion.ONE_EIGHT_NINE)

		val HUD_CACHE_VERSIONS: List<GameVersion> = listOf(GameVersion.ONE_EIGHT_NINE)

		const val MIN_HUD_CACHE_RATE = 20.0
		const val MAX_HUD_CACHE_RATE = 120.0
		const val DEFAULT_HUD_CACHE_RATE = 60.0

		const val VANILLA_CHUNK_BUILDER_THREADS = 2
		const val AUTO_CHUNK_BUILDER_THREADS = 0
		const val MAX_CHUNK_BUILDER_THREADS = 8

		const val SPARE_CHUNK_BUILDER_BUFFERS = 3

		val CHUNK_BUILDER_THREAD_OPTIONS: List<Int> = listOf(AUTO_CHUNK_BUILDER_THREADS) + (1..MAX_CHUNK_BUILDER_THREADS)

		val autoChunkBuilderThreads: Int
			get() =
				(Runtime.getRuntime().availableProcessors() - 2)
					.coerceIn(VANILLA_CHUNK_BUILDER_THREADS, MAX_CHUNK_BUILDER_THREADS)

		const val MIN_CULLING_DISTANCE = 32.0
		const val MAX_CULLING_DISTANCE = 128.0
		const val DEFAULT_CULLING_DISTANCE = 128.0

		var instance: OptimizationsMod? = null
			private set
	}
}
