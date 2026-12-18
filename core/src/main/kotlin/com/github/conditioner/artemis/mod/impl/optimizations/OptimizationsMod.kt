package com.github.conditioner.artemis.mod.impl.optimizations

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.mod.ModCategory
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.platform.GameVersion
import com.github.conditioner.artemis.ui.settings.control.BooleanSettingControl
import com.github.conditioner.artemis.ui.settings.control.ChoiceSettingControl
import com.github.conditioner.artemis.ui.settings.control.ConditionalSettingControl
import com.github.conditioner.artemis.ui.settings.control.SettingsLabel
import com.github.conditioner.artemis.ui.settings.control.SliderSettingControl
import com.github.conditioner.artemis.ui.settings.section.SettingsGroup
import com.github.conditioner.artemis.ui.settings.section.SettingsHeading
import com.github.conditioner.artemis.ui.settings.section.SettingsSection

open class OptimizationsMod : ConfigurableMod(), ModDescriptor by Companion {
	val chatBackground = settings.booleanAsInt("chatBackground", true)
	val textShadow = settings.booleanAsInt("textShadow", true)

	val entityCulling = settings.boolean("entityCulling", true)
	val blockEntityCulling = settings.boolean("blockEntityCulling", true)
	val cullingDistance = settings.double("cullingDistance", DEFAULT_CULLING_DISTANCE)
	val nametagsThroughWalls = settings.boolean("nametagsThroughWalls", true)

	val particleCulling = settings.boolean("particleCulling", true)

	val chunkBuilderThreads =
		settings.choice("chunkBuilderThreads", AUTO_CHUNK_BUILDER_THREADS, CHUNK_BUILDER_THREAD_OPTIONS) {
			if (it == AUTO_CHUNK_BUILDER_THREADS) "Auto ($autoChunkBuilderThreads)" else it.toString()
		}
	val asyncNearbyRebuilds = settings.boolean("asyncNearbyRebuilds", true)
	val fastVisibilitySearch = settings.boolean("fastVisibilitySearch", true)

	val terrainRenderer = settings.boolean("terrainRenderer", false)

	val fastTranslucentSorting = settings.boolean("fastTranslucentSorting", true)

	val cachedClouds = settings.boolean("cachedClouds", true)

	val textMeshCache = settings.boolean("textMeshCache", false)
	val hudCaching = settings.boolean("hudCaching", false)
	val hudCacheRate = settings.double("hudCacheRate", DEFAULT_HUD_CACHE_RATE)

	override val settingsSections: List<SettingsSection> = buildList {
		add(SettingsHeading("Chat"))
		add(
			SettingsGroup(
				8.0,
				object : BooleanSettingControl("Chat Background", chatBackground) {
					override val supportedVersions = listOf(GameVersion.ONE_EIGHT_NINE)
				},
				BooleanSettingControl("Chat Text Shadow", textShadow),
			)
		)
		if (ArtemisClient.version in ENTITY_CULLING_VERSIONS) {
			add(SettingsHeading("Entity Culling"))
			add(
				SettingsGroup(
					8.0,
					BooleanSettingControl("Entity Culling", entityCulling),
					ConditionalSettingControl(BooleanSettingControl("Block Entities", blockEntityCulling)) {
						entityCulling.value
					},
					ConditionalSettingControl(
						SliderSettingControl(
							"Tracing Distance",
							cullingDistance,
							MIN_CULLING_DISTANCE,
							MAX_CULLING_DISTANCE,
						)
					) {
						entityCulling.value
					},
					ConditionalSettingControl(BooleanSettingControl("Nametags Through Walls", nametagsThroughWalls)) {
						entityCulling.value
					},
				)
			)
		}
		if (ArtemisClient.version in PARTICLE_CULLING_VERSIONS) {
			add(SettingsHeading("Particles"))
			add(
				SettingsGroup(
					8.0,
					object : BooleanSettingControl("Particle Culling", particleCulling) {
						override val supportedVersions = PARTICLE_CULLING_VERSIONS
					},
				)
			)
		}
		if (ArtemisClient.version in CHUNK_BUILDING_VERSIONS) {
			add(SettingsHeading("Chunk Building"))
			add(
				SettingsGroup(
					8.0,
					object : ChoiceSettingControl("Builder Threads", 20.0, chunkBuilderThreads) {
						override val supportedVersions = CHUNK_BUILDING_VERSIONS
					},
					SettingsLabel("Builder threads apply after a game restart"),
					object : BooleanSettingControl("Async Nearby Rebuilds", asyncNearbyRebuilds) {
						override val supportedVersions = CHUNK_BUILDING_VERSIONS
					},
					object : BooleanSettingControl("Fast Visibility Search", fastVisibilitySearch) {
						override val supportedVersions = CHUNK_BUILDING_VERSIONS
					},
					object : BooleanSettingControl("Region Terrain Renderer", terrainRenderer) {
						override val supportedVersions = TERRAIN_RENDERER_VERSIONS
					},
				)
			)
		}
		if (ArtemisClient.version in CLOUD_CACHE_VERSIONS) {
			add(SettingsHeading("Clouds"))
			add(
				SettingsGroup(
					8.0,
					object : BooleanSettingControl("Cached Fancy Clouds", cachedClouds) {
						override val supportedVersions = CLOUD_CACHE_VERSIONS
					},
				)
			)
		}
		if (ArtemisClient.version in HUD_CACHE_VERSIONS) {
			add(SettingsHeading("HUD & Text"))
			add(
				SettingsGroup(
					8.0,
					object : BooleanSettingControl("Text Mesh Cache", textMeshCache) {
						override val supportedVersions = TEXT_MESH_CACHE_VERSIONS
					},
					object : BooleanSettingControl("HUD Caching", hudCaching) {
						override val supportedVersions = HUD_CACHE_VERSIONS
					},
					ConditionalSettingControl(
						object : SliderSettingControl(
							"Refresh Rate",
							hudCacheRate,
							MIN_HUD_CACHE_RATE,
							MAX_HUD_CACHE_RATE,
						) {
							override val supportedVersions = HUD_CACHE_VERSIONS
						}
					) {
						hudCaching.value
					},
				)
			)
		}
		add(SettingsHeading("Translucency"))
		add(
			SettingsGroup(
				8.0,
				object : BooleanSettingControl("Fast Translucent Sorting", fastTranslucentSorting) {
					override val supportedVersions = TRANSLUCENT_SORTING_VERSIONS
				},
			)
		)
	}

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
		override val displayName: String = "Optimizations"
		override val description get() = "Faster culling, sorting and terrain rendering."
		override val category get() = ModCategory.PERFORMANCE

		override val id: String = "Optimizations"

		override val supportedVersions: Array<String>
			get() = arrayOf("1.8.9", "1.21.10")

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

		@get:JvmStatic
		var instance: OptimizationsMod? = null
			private set
	}
}
