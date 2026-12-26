package com.github.conditioner.artemis.client

import com.github.conditioner.artemis.event.EventManager
import com.github.conditioner.artemis.event.impl.KeyPressEvent
import com.github.conditioner.artemis.input.InputCodes
import com.github.conditioner.artemis.input.InputGeneration
import com.github.conditioner.artemis.mapping.Mappings
import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.mod.ModRegistry
import com.github.conditioner.artemis.mod.impl.inventory.EnderChestTracker
import com.github.conditioner.artemis.platform.GamePlatform
import com.github.conditioner.artemis.platform.GameVersion
import com.github.conditioner.artemis.resource.ImageResources
import com.github.conditioner.artemis.ui.hud.HudVisibilityController
import com.github.conditioner.artemis.ui.screen.HudEditorScreen
import com.github.conditioner.artemis.ui.screen.ModCatalogScreen
import com.github.conditioner.artemis.ui.screen.ModSettingsScreen
import com.github.conditioner.artemis.ui.screen.ScreenController
import java.util.concurrent.atomic.AtomicBoolean

object ArtemisClient {
	private val IMAGES = listOf("menu-font.png", "module-icons.png", "hud-editor-actions.png")

	private val started = AtomicBoolean()

	@Volatile
	lateinit var version: GameVersion
		private set

	val initialized: Boolean
		get() = ::version.isInitialized

	@Volatile
	var mappings: Mappings? = null
		private set

	val platform: GamePlatform
		get() = version.platform

	fun initialize(versionName: String, mappings: Mappings? = null) {
		val selectedVersion = GameVersion.parse(versionName)
		require(selectedVersion != GameVersion.UNKNOWN) {
			"Unsupported Minecraft version: $versionName"
		}
		if (!started.compareAndSet(false, true)) return
		version = selectedVersion
		this.mappings = mappings
		registerClientFeatures()
	}

	private fun registerClientFeatures() {
		ScreenController.renderer = platform.renderer
		ModRegistry.registerMods(version)
		ModRegistry.restoreSettings()
		ClientPreferences.restore()
		IMAGES.forEach(ImageResources::load)
		EventManager.register(this::onKeyPressed)
		InputGeneration.registerEvents()
		EnderChestTracker.registerEvents()
		ImageResources.registerEvents()
		ScreenController.registerEvents()
		HudVisibilityController.registerEvents()
	}

	fun onKeyPressed(event: KeyPressEvent) {
		if (
			event.key == InputCodes.KeyMapping.KEY_RSHIFT &&
			!event.isRepeatEvent &&
			platform.currentScreen == null &&
			!ScreenController.isScreenOpen<HudEditorScreen>() &&
			!ScreenController.isScreenOpen<ModCatalogScreen>() &&
			!ScreenController.isScreenOpen<ModSettingsScreen>()
		) {
			ScreenController.show(HudEditorScreen(ModRegistry.findMods<HudMod>()))
		}
	}
}
