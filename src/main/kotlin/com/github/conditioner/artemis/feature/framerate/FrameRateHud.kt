package com.github.conditioner.artemis.feature.framerate

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.event.EventManager
import com.github.conditioner.artemis.event.game.RenderGuiEvent
import com.github.conditioner.artemis.event.game.TickEvent
import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.element.text.MultiTextElement
import com.github.conditioner.artemis.ui.element.text.TextElement
import com.github.conditioner.artemis.ui.hud.HudElements
import com.github.conditioner.artemis.ui.retained.Element
import com.github.conditioner.artemis.ui.retained.Text
import com.github.conditioner.artemis.ui.settings.control.BooleanSettingControl
import com.github.conditioner.artemis.ui.settings.control.ChoiceSettingControl
import com.github.conditioner.artemis.ui.settings.control.ColorSettingControl
import com.github.conditioner.artemis.ui.settings.control.IntegerSettingControl
import com.github.conditioner.artemis.ui.settings.control.SettingsLabel
import com.github.conditioner.artemis.ui.settings.control.SliderSettingControl
import com.github.conditioner.artemis.ui.settings.control.TextSettingControl
import com.github.conditioner.artemis.ui.settings.section.SettingsGroup
import com.github.conditioner.artemis.ui.settings.section.SettingsSection
import java.awt.Color

open class FrameRateHud : HudMod(defaultSettings, defaultSettingsSections), ModDescriptor {
    private var fps = 0
    private val statistics = FrameStatistics()
    private val cache = FrameRateCache()

    init {
        EventManager.register(this, this::updateFPS)
        EventManager.register(this, this::sampleFrame)
    }

    private fun options() =
        FrameRateOptions(
            settings.get("format", String::class.java),
            settings.getInt("accuracy"),
            settings.getBoolean("trailingzeros"),
            settings.getDouble("updaterate"),
            settings.getBoolean("colorbyvalue"),
            settings.getDouble("qualitymin"),
            settings.getDouble("qualitymax"),
            settings.getInt("hideabove"),
            settings.getInt("fpsalpha"),
        )

    private val display: FrameRateDisplay
        get() =
            if (showPreview)
                FrameRateCache.present(141, FrameData.PREVIEW, 144.0, options())
                    .copy(visible = true)
            else cache.display

    private val tag: String
        get() =
            when (settings.getInt("mode")) {
                0 -> "FPS: "
                1 -> " FPS"
                else -> ""
            }

    override fun buildContent(group: ElementGroup) {
        val display = display
        if (!display.visible) return
        HudElements.addBackground(this, group)
        val font = ArtemisClient.platform.font
        val x = (width - font.getStringWidth(tag + display.text)) / 2
        val y = (height - font.fontHeight) / 2
        val tagElement = HudElements.text(settings, "tag", tag, x, y, "tag")
        val valueElement =
            display.color?.let {
                TextElement("fps", display.text, x, y, 1.0, 1.0, it)
            } ?: HudElements.text(settings, "fps", display.text, x, y, "fps")
        val tagFirst = settings.getInt("mode") == 0
        group.addChild(
            MultiTextElement(
                "text",
                0.0,
                0.0,
                1.0,
                1.0,
                Color.WHITE,
                if (tagFirst) tagElement else valueElement,
                if (tagFirst) valueElement else tagElement,
            )
        )
    }

    override val width: Double
        get() = maxOf(60.0, ArtemisClient.platform.font.getStringWidth(tag + display.text) + 10.0)

    override val height: Double = 15.0

    open fun updateFPS(event: TickEvent) {
        val currentFps = FrameRateAccess.fps
        if (settings.getInt("smoothfps") == 1) fps += Integer.compare(currentFps, fps)
        else fps = currentFps
    }

    /** One sample per rendered frame, including when this HUD is disabled or hidden. */
    fun sampleFrame(event: RenderGuiEvent) {
        val now = System.nanoTime()
        val options = options()
        statistics.record(now, "#low" in options.template && settings.getBoolean("enabled"))
        val currentFps = if (settings.getInt("smoothfps") == 1) fps else FrameRateAccess.fps
        cache.update(now, currentFps, statistics.latest, statistics.baseline, options)
    }

    override val displayName: String = "FPS"
    override val id: String = "FPSDisplay"
    override val supportedVersions: Array<String>
        get() = arrayOf("1.8.9")

    companion object {
        private fun hint(label: String) =
            object : SettingsLabel(label) {
                override fun createView(
                    mod: ConfigurableMod,
                    width: Double,
                ): Element = Text(text)
            }

        private val defaultSettings =
            hashMapOf<String, Any>(
                "smoothfps" to 0,
                "mode" to 0,
                "format" to "#fps",
                "updaterate" to 1.0,
                "accuracy" to 0,
                "trailingzeros" to true,
                "colorbyvalue" to false,
                "qualitymin" to 0.0,
                "qualitymax" to 100.0,
                "hideabove" to 0,
                "backgroundcolor" to Color(0, 0, 0),
                "backgroundchroma" to false,
                "backgroundalpha" to 50,
                "tagcolor" to Color.WHITE,
                "tagchroma" to false,
                "tagalpha" to 255,
                "fpscolor" to Color.WHITE,
                "fpschroma" to false,
                "fpsalpha" to 255,
            )
        private val defaultSettingsSections: ArrayList<SettingsSection> =
            arrayListOf(
                SettingsGroup(
                    8.0,
                    ChoiceSettingControl("Mode", 20.0, "mode", "FPS: 60", "60 FPS", "Value only"),
                    TextSettingControl("Format String", "format"),
                    hint("Tokens: #fps #avg #med #p50 #p95 #p99"),
                    hint("#low1 (1% low), #low01 (0.1% low), #cst (%)"),
                    SliderSettingControl(
                        "Update Rate (seconds, 0 = every frame)",
                        "updaterate",
                        0.0,
                        5.0,
                    ),
                    ChoiceSettingControl(
                        "Accuracy",
                        20.0,
                        "accuracy",
                        *(0..8).map { it.toString() }.toTypedArray(),
                    ),
                    BooleanSettingControl("Trailing Zeros", "trailingzeros"),
                    BooleanSettingControl("Smooth FPS (legacy)", "smoothfps"),
                ),
                SettingsGroup(
                    8.0,
                    BooleanSettingControl("Color By Value", "colorbyvalue"),
                    ColorSettingControl(
                        "Background Color",
                        "backgroundcolor",
                        "backgroundalpha",
                        "backgroundchroma",
                    ),
                    ColorSettingControl("FPS Tag Color", "tagcolor", "tagalpha", "tagchroma"),
                    ColorSettingControl("FPS Color", "fpscolor", "fpsalpha", "fpschroma"),
                ),
                SettingsGroup(
                    8.0,
                    hint("Quality: half usual FPS = 0%, usual = 100%"),
                    SliderSettingControl("Minimum Quality (%)", "qualitymin", 0.0, 100.0),
                    SliderSettingControl("Maximum Quality (%)", "qualitymax", 0.0, 100.0),
                    IntegerSettingControl(
                        "Hide Above FPS (0 = always show)",
                        "hideabove",
                        0..100000,
                    ),
                ),
            )
    }
}
