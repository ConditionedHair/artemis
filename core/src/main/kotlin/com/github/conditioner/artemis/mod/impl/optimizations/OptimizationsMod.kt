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

/**
 * The single home for performance and rendering reductions. Each optimisation is a settings
 * section, gated by both the mod's own toggle and its feature toggle, so disabling the mod
 * restores vanilla everywhere. Engines that act on these settings live beside this class.
 */
open class OptimizationsMod : ConfigurableMod(), ModDescriptor by Companion {
	val chatBackground = settings.booleanAsInt("chatBackground", true)
	val textShadow = settings.booleanAsInt("textShadow", true)

	val entityCulling = settings.boolean("entityCulling", true)
	val blockEntityCulling = settings.boolean("blockEntityCulling", true)
	val cullingDistance = settings.double("cullingDistance", DEFAULT_CULLING_DISTANCE)
	val nametagsThroughWalls = settings.boolean("nametagsThroughWalls", true)

	val particleCulling = settings.boolean("particleCulling", true)

	/** Zero is Auto; any other option is an exact worker count. */
	val chunkBuilderThreads =
		settings.choice("chunkBuilderThreads", AUTO_CHUNK_BUILDER_THREADS, CHUNK_BUILDER_THREAD_OPTIONS) {
			if (it == AUTO_CHUNK_BUILDER_THREADS) "Auto ($autoChunkBuilderThreads)" else it.toString()
		}
	val asyncNearbyRebuilds = settings.boolean("asyncNearbyRebuilds", true)
	val fastVisibilitySearch = settings.boolean("fastVisibilitySearch", true)

	/** Off by default until the region renderer's later milestones; see `docs/RENDERER.md`. */
	val terrainRenderer = settings.boolean("terrainRenderer", false)

	val fastTranslucentSorting = settings.boolean("fastTranslucentSorting", true)

	val cachedClouds = settings.boolean("cachedClouds", true)

	override val settingsSections: List<SettingsSection> = buildList {
		add(SettingsHeading("Chat"))
		add(
			SettingsGroup(
				8.0,
				// 1.21.10 already has Accessibility > Text Background Opacity for the chat background.
				object : BooleanSettingControl("Chat Background", chatBackground) {
					override val supportedVersions = listOf(GameVersion.ONE_EIGHT_NINE)
				},
				BooleanSettingControl("Chat Text Shadow", textShadow),
			)
		)
		// Shown only on versions whose module provides the culling hooks.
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
		// 1.21.10 already frustum-tests every quad particle when it extracts render states.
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
		// 1.21.10 already compiles sections on a worker pool and has Video Settings > Chunk Builder.
		if (ArtemisClient.version in CHUNK_BUILDING_VERSIONS) {
			add(SettingsHeading("Chunk Building"))
			add(
				SettingsGroup(
					8.0,
					object : ChoiceSettingControl("Builder Threads", 20.0, chunkBuilderThreads) {
						override val supportedVersions = CHUNK_BUILDING_VERSIONS
					},
					// The dispatcher is built once with the world renderer, at game start.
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
		// 1.21.10 already keeps its cloud mesh in a buffer and rebuilds it only when it changes.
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

	/** Zero suppresses the background alpha; one leaves vanilla alpha intact. */
	val chatBackgroundScalar: Int
		get() = if (!chatBackground.value && enabled.value) 0 else 1

	val shouldDrawTextShadow: Boolean
		get() = textShadow.value || !enabled.value

	/** True while hidden entities should be skipped. False on versions without culling hooks. */
	val entityCullingActive: Boolean
		get() = enabled.value && entityCulling.value && ArtemisClient.version in ENTITY_CULLING_VERSIONS

	val blockEntityCullingActive: Boolean
		get() = entityCullingActive && blockEntityCulling.value

	/** True while particles outside the view frustum should be skipped. False where vanilla already culls them. */
	val particleCullingActive: Boolean
		get() = enabled.value && particleCulling.value && ArtemisClient.version in PARTICLE_CULLING_VERSIONS

	/**
	 * Section compile workers for a newly built chunk dispatcher: vanilla's two unless the mod is on.
	 * Read once per dispatcher, so a change applies to the next one only.
	 */
	val chunkBuilderThreadCount: Int
		get() {
			if (!enabled.value || ArtemisClient.version !in CHUNK_BUILDING_VERSIONS) return VANILLA_CHUNK_BUILDER_THREADS
			val chosen = chunkBuilderThreads.value
			return if (chosen == AUTO_CHUNK_BUILDER_THREADS) autoChunkBuilderThreads else chosen
		}

	/** True while sections containing the camera should rebuild on a worker instead of the render thread. */
	val asyncNearbyRebuildsActive: Boolean
		get() = enabled.value && asyncNearbyRebuilds.value && ArtemisClient.version in CHUNK_BUILDING_VERSIONS

	/**
	 * True while the per-frame chunk-section visibility search should run on the allocation-free
	 * search in `optimizations/terrain`. It gives vanilla's exact section list; 1.21.10 already
	 * searches its section graph off the render thread.
	 */
	val fastVisibilitySearchActive: Boolean
		get() = enabled.value && fastVisibilitySearch.value && ArtemisClient.version in CHUNK_BUILDING_VERSIONS

	/**
	 * True while terrain should be kept in region buffers and drawn by the region renderer
	 * (`optimizations/terrain/render`, `docs/RENDERER.md`). The version module also requires an
	 * OpenGL context with 1.5 buffers and `glMultiDrawArrays`, which core cannot check. The renderer
	 * latches this when it reloads, so a change takes effect through a renderer reload.
	 */
	val terrainRendererActive: Boolean
		get() = enabled.value && terrainRenderer.value && ArtemisClient.version in TERRAIN_RENDERER_VERSIONS

	/**
	 * True while translucent quads should be ordered by `optimizations/sorting/QuadSorter`
	 * instead of vanilla's comparison sort. Both give the same order; see `docs/OPTIMIZATIONS.md`.
	 */
	val fastTranslucentSortingActive: Boolean
		get() = enabled.value && fastTranslucentSorting.value && ArtemisClient.version in TRANSLUCENT_SORTING_VERSIONS

	/**
	 * True while fancy clouds should be drawn from a cached mesh, rebuilt only when it changes,
	 * instead of vanilla's per-frame immediate rebuild. Both draw the same clouds.
	 */
	val cachedCloudsActive: Boolean
		get() = enabled.value && cachedClouds.value && ArtemisClient.version in CLOUD_CACHE_VERSIONS

	/** Whole blocks traced from the camera; anything beyond is left to vanilla. Clamped at the boundary. */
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

		// Also the settings filename: unchanged so existing chat settings still load.
		override val id: String = "Optimizations"

		override val supportedVersions: Array<String>
			get() = arrayOf("1.8.9", "1.21.10")

		/** Versions whose module wires the culling engine. */
		val ENTITY_CULLING_VERSIONS: List<GameVersion> = listOf(GameVersion.ONE_EIGHT_NINE, GameVersion.ONE_TWENTY_ONE_TEN)

		/** Versions whose vanilla particle renderer draws every particle without a frustum test. */
		val PARTICLE_CULLING_VERSIONS: List<GameVersion> = listOf(GameVersion.ONE_EIGHT_NINE)

		/** Versions whose vanilla chunk dispatcher has a fixed pool and rebuilds nearby sections inline. */
		val CHUNK_BUILDING_VERSIONS: List<GameVersion> = listOf(GameVersion.ONE_EIGHT_NINE)

		/** Versions whose module can draw terrain from region buffers instead of per-section buffers. */
		val TERRAIN_RENDERER_VERSIONS: List<GameVersion> = listOf(GameVersion.ONE_EIGHT_NINE)

		/** Versions whose module routes vanilla's back-to-front quad sort through `QuadSorter`. */
		val TRANSLUCENT_SORTING_VERSIONS: List<GameVersion> =
			listOf(GameVersion.ONE_EIGHT_NINE, GameVersion.ONE_TWENTY_ONE_TEN)

		/** Versions whose vanilla fancy clouds rebuild their whole mesh every frame. */
		val CLOUD_CACHE_VERSIONS: List<GameVersion> = listOf(GameVersion.ONE_EIGHT_NINE)

		const val VANILLA_CHUNK_BUILDER_THREADS = 2
		const val AUTO_CHUNK_BUILDER_THREADS = 0
		const val MAX_CHUNK_BUILDER_THREADS = 8

		// Vanilla's five region buffers are one per worker plus three that hold compiled sections
		// until the render thread uploads them, so workers keep compiling meanwhile.
		const val SPARE_CHUNK_BUILDER_BUFFERS = 3

		val CHUNK_BUILDER_THREAD_OPTIONS: List<Int> = listOf(AUTO_CHUNK_BUILDER_THREADS) + (1..MAX_CHUNK_BUILDER_THREADS)

		/** Leaves two cores for the client and server threads; never below vanilla's two. */
		val autoChunkBuilderThreads: Int
			get() =
				(Runtime.getRuntime().availableProcessors() - 2)
					.coerceIn(VANILLA_CHUNK_BUILDER_THREADS, MAX_CHUNK_BUILDER_THREADS)

		const val MIN_CULLING_DISTANCE = 32.0
		// The tracer's cache is (2 * distance)^3 / 4 bytes: 4 MiB at 128.
		const val MAX_CULLING_DISTANCE = 128.0
		const val DEFAULT_CULLING_DISTANCE = 128.0

		@get:JvmStatic
		var instance: OptimizationsMod? = null
			private set
	}
}
