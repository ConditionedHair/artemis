package com.github.conditioner.artemis.client

import com.github.conditioner.artemis.event.EventBus
import com.github.conditioner.artemis.event.EventHook
import com.github.conditioner.artemis.event.input.keyboard.KeyPressEvent
import com.github.conditioner.artemis.game.GameAccess
import com.github.conditioner.artemis.input.InputCodes
import com.github.conditioner.artemis.instrumentation.Transformer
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
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.lang.instrument.Instrumentation
import java.util.concurrent.atomic.AtomicBoolean

/** Client lifecycle, defined in Minecraft's loader, with one feature registration location. */
object ArtemisClient {
    val events = EventBus()
    private val started = AtomicBoolean()
    @Volatile
    lateinit var version: GameVersion
        private set

    @Volatile
    var mappings: Mappings? = null
        private set

    val platform: GamePlatform
        get() = version.platform

    /** Static JVM entry called reflectively by the agent before game event dispatch begins. */
    @JvmStatic
    fun initialize(
        instrumentation: Instrumentation,
        versionName: String,
        mappingName: String?,
        externalModFiles: Array<File>?,
    ) {
        val selectedVersion = GameVersion.parse(versionName)
        require(selectedVersion != GameVersion.UNKNOWN) {
            "Unsupported Minecraft version: $versionName"
        }
        if (!started.compareAndSet(false, true)) return
        version = selectedVersion
        mappings = loadMappings(mappingName)
        platform.transformers.forEach(Transformer::addTransformer)
        registerClientFeatures(instrumentation, externalModFiles?.asList().orEmpty())
        Transformer.applyTransformers(instrumentation)
    }

    private fun registerClientFeatures(instrumentation: Instrumentation, externalMods: List<File>) {
        ScreenController.renderer = platform.renderer
        ModRegistry.registerBuiltIns()
        ModRegistry.loadExternalMods(instrumentation, externalMods)
        ModRegistry.restoreSettings()
        registerImage("asciiFont.png")
        registerImage("colorPicker.png")
        registerImage("module-icons.png")
        events.addListener(this)
        events.addListener(ImageResources)
        events.addListener(ScreenController)
        events.addListener(HudVisibilityController)
    }

    private fun loadMappings(mappingName: String?): Mappings? {
        if (mappingName == null || mappingName == "null") return null
        val file = File(File("Artemis", "mappings"), "$mappingName.txt")
        return try {
            Mappings(file)
        } catch (failure: FileNotFoundException) {
            throw IllegalArgumentException("Cannot read mappings $mappingName", failure)
        }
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

    @EventHook
    fun onKeyPressed(event: KeyPressEvent) {
        if (
            event.key == InputCodes.KeyMapping.KEY_RSHIFT &&
                !event.isRepeatEvent &&
                GameAccess.currentScreen == null &&
                !ScreenController.isScreenOpen(HudEditorScreen::class.java) &&
                !ScreenController.isScreenOpen(ModCatalogScreen::class.java) &&
                !ScreenController.isScreenOpen(ModSettingsScreen::class.java)
        ) {
            ScreenController.show(HudEditorScreen(ModRegistry.findMods(HudMod::class.java)))
        }
    }
}
