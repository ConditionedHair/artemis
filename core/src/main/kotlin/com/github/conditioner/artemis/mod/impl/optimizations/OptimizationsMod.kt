package com.github.conditioner.artemis.mod.impl.optimizations

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.platform.GameVersion
import com.github.conditioner.artemis.ui.settings.control.BooleanSettingControl
import com.github.conditioner.artemis.ui.settings.control.ConditionalSettingControl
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

	/** Whole blocks traced from the camera; anything beyond is left to vanilla. Clamped at the boundary. */
	val cullingDistanceBlocks: Int
		get() =
			cullingDistance.value
				.let { if (it.isFinite()) it else DEFAULT_CULLING_DISTANCE }
				.coerceIn(MIN_CULLING_DISTANCE, MAX_CULLING_DISTANCE)
				.toInt()

	companion object : ModDescriptor {
		override val displayName: String = "Optimizations"

		// Also the settings filename: unchanged so existing chat settings still load.
		override val id: String = "Optimizations"

		override val supportedVersions: Array<String>
			get() = arrayOf("1.8.9", "1.21.10")

		/** Versions whose module wires the culling engine. */
		val ENTITY_CULLING_VERSIONS: List<GameVersion> = listOf(GameVersion.ONE_EIGHT_NINE, GameVersion.ONE_TWENTY_ONE_TEN)

		/** Versions whose vanilla particle renderer draws every particle without a frustum test. */
		val PARTICLE_CULLING_VERSIONS: List<GameVersion> = listOf(GameVersion.ONE_EIGHT_NINE)

		const val MIN_CULLING_DISTANCE = 32.0
		// The tracer's cache is (2 * distance)^3 / 4 bytes: 4 MiB at 128.
		const val MAX_CULLING_DISTANCE = 128.0
		const val DEFAULT_CULLING_DISTANCE = 128.0

		@get:JvmStatic
		var instance: OptimizationsMod? = null
			private set
	}
}
