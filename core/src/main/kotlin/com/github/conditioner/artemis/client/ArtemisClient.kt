package com.github.conditioner.artemis.client

import com.github.conditioner.artemis.event.EventManager
import com.github.conditioner.artemis.event.impl.input.keyboard.KeyPressEvent
import com.github.conditioner.artemis.input.InputCodes
import com.github.conditioner.artemis.mapping.Mappings
import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.mod.ModRegistry
import com.github.conditioner.artemis.platform.GamePlatform
import com.github.conditioner.artemis.platform.GameVersion
import com.github.conditioner.artemis.resource.ImageResources
import com.github.conditioner.artemis.ui.hud.HudVisibilityController
import com.github.conditioner.artemis.ui.screen.HudEditorScreen
import com.github.conditioner.artemis.ui.screen.ModCatalogScreen
import com.github.conditioner.artemis.ui.screen.ModSettingsScreen
import com.github.conditioner.artemis.ui.screen.ScreenController
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean

/** Client lifecycle, defined in Minecraft's loader, with one feature registration location. */
object ArtemisClient {
	private val started = AtomicBoolean()
	@Volatile
	lateinit var version: GameVersion
		private set

	@Volatile
	var mappings: Mappings? = null
		private set

	val platform: GamePlatform
		get() = version.platform

	/** Called on the game thread before native startup callbacks run. */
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
		ModRegistry.registerMods(version.versionString)
		ModRegistry.restoreSettings()
		registerImage("asciiFont.png")
		registerImage("startup-font.png")
		registerImage("colorPicker.png")
		registerImage("module-icons.png")
		registerImage("artemis-mark.png")
		registerImage("artemis-mark-small.png")
		registerImage("hud-editor-actions.png")
		EventManager.register(this, this::onKeyPressed)
		ImageResources.registerEvents()
		ScreenController.registerEvents()
		HudVisibilityController.registerEvents()
	}

	private fun registerImage(name: String) {
		val resource =
			ArtemisClient::class.java.getResource("/$name")
				?: error("Missing packaged resource: $name")
		try {
			ImageResources.addResourceToLoad(resource, resource.openStream())
		} catch (failure: IOException) {
			throw IllegalStateException("Cannot load resource $name", failure)
		}
	}

	fun onKeyPressed(event: KeyPressEvent) {
		if (
			event.key == InputCodes.KeyMapping.KEY_RSHIFT &&
			!event.isRepeatEvent &&
			platform.currentScreen == null &&
			!ScreenController.isScreenOpen(HudEditorScreen::class.java) &&
			!ScreenController.isScreenOpen(ModCatalogScreen::class.java) &&
			!ScreenController.isScreenOpen(ModSettingsScreen::class.java)
		) {
			ScreenController.show(HudEditorScreen(ModRegistry.findMods(HudMod::class.java)))
		}
	}
}
