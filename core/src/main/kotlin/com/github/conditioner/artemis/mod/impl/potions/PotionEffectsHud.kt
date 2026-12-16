package com.github.conditioner.artemis.mod.impl.potions

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.ui.element.DrawableElement
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.element.ImageElement
import com.github.conditioner.artemis.ui.hud.HudElements
import com.github.conditioner.artemis.ui.render.FontRenderer
import com.github.conditioner.artemis.ui.settings.control.BooleanSettingControl
import com.github.conditioner.artemis.ui.settings.control.ChoiceSettingControl
import com.github.conditioner.artemis.ui.settings.control.ColorSettingControl
import com.github.conditioner.artemis.ui.settings.control.SliderSettingControl
import com.github.conditioner.artemis.ui.settings.control.TextSettingControl
import com.github.conditioner.artemis.ui.settings.section.SettingsGroup
import com.github.conditioner.artemis.ui.settings.section.SettingsSection
import java.awt.Color

/** EvergreenHUD-inspired core controls using Artemis's own renderer and settings. */
open class PotionEffectsHud
	internal constructor(
		private val active: () -> List<PotionEntry>,
		private val dummy: () -> List<PotionEntry>,
		private val font: () -> FontRenderer,
	) : HudMod(createDefaultSettings(), createSettingsSections()), ModDescriptor by Companion {
		constructor() :
			this(
				{ ArtemisClient.platform.observations.activeEffects },
				{ ArtemisClient.platform.observations.previewEffects },
				{ ArtemisClient.platform.font },
			)

		private fun checked(key: String) = settings.getInt(key) == 1

		private fun formatting(prefix: String) = buildString {
			if (checked(prefix + "Bold")) append("§l")
			if (checked(prefix + "Italic")) append("§o")
			if (checked(prefix + "Underline")) append("§n")
		}

		internal fun options() =
			PotionLayout.Options(
				mode = settings.getInt("layout"),
				horizontal = settings.getInt("direction") == 1,
				alignment = settings.getInt("alignment"),
				spacing = settings.getDouble("spacing").coerceIn(0.0, 10.0),
				iconSpacing = settings.getDouble("iconSpacing").coerceIn(0.0, 10.0),
				sorting = settings.getInt("sorting"),
				reversed = checked("reversed"),
				icon = checked("showIcon"),
				name = checked("showName"),
				duration = checked("showDuration"),
				amplifier = checked("showAmplifier"),
				arabic = settings.getInt("amplifierStyle") == 1,
				customName = settings["customName"] as String,
				case = settings.getInt("nameCase"),
				nameFormatting = formatting("name"),
				durationFormatting = formatting("duration"),
				beneficial = checked("beneficial"),
				harmful = checked("harmful"),
				ambient = checked("ambient"),
				nonambient = checked("nonAmbient"),
				finite = checked("finite"),
				permanent = checked("permanent"),
			)

		private fun layout(): PotionLayout.Layout {
			val entries = PotionLayout.select(active(), showPreview, dummy)
			val font = font()
			return PotionLayout.layout(entries, options(), font.fontHeight.toDouble()) {
				font.getStringWidth(it).toDouble()
			}
		}

		override fun buildContent(group: ElementGroup) {
			val layout = layout()
			if (layout.rows.isEmpty()) return
			HudElements.addBackground(this, group)
			val now = System.currentTimeMillis()
			for ((index, row) in layout.rows.withIndex()) {
				val hidden =
					PotionLayout.blinkHidden(
						row.effect,
						settings.getDouble("blinkThreshold"),
						now,
						showPreview,
					)
				row.icon?.let { icon ->
					val texture = icon.icon
					if (texture != null && !(hidden && checked("blinkIcon"))) {
						drawStatusIcon(group, texture, icon.x, icon.y, "icon$index")
					}
				}
				fun text(part: PotionLayout.Part?, style: String) {
					if (part != null && !(hidden && checked("blink${style.replaceFirstChar { it.uppercaseChar() }}"))) {
						group.addChild(
							HudElements.text(settings, "$style$index", part.text, part.x, part.y, style)
								as DrawableElement
						)
					}
				}
				text(row.name, "name")
				text(row.duration, "duration")
			}
		}

		private fun drawStatusIcon(group: ElementGroup, icon: Int, x: Double, y: Double, id: String) {
			val region = ArtemisClient.platform.observations.effectIcon(icon) ?: return
			group.addChild(
				ImageElement(
					id,
					region.texture,
					x,
					y,
					18.0,
					18.0,
					region.x,
					region.y,
					region.width,
					region.height,
					region.textureWidth,
					region.textureHeight,
					Color.WHITE,
				)
			)
		}

		override val width: Double
			get() = layout().width

		override val height: Double
			get() = layout().height



		companion object : ModDescriptor {
			override val displayName = "Potions"
			override val id = "PotionDisplay"
			override val supportedVersions get() = arrayOf("1.8.9", "1.21.10")
			internal fun createDefaultSettings(): Map<String, Any> = buildMap {
				for (prefix in listOf("background", "name", "duration")) {
					put(prefix + "Color", if (prefix == "background") Color.BLACK else Color.WHITE)
					put(prefix + "Chroma", false)
					put(prefix + "Alpha", if (prefix == "background") 128 else 255)
				}
				for (key in
					listOf(
						"showIcon",
						"showName",
						"showDuration",
						"showAmplifier",
						"beneficial",
						"harmful",
						"ambient",
						"nonAmbient",
						"finite",
						"permanent",
					)) put(key, 1)
				for (key in
					listOf(
						"layout",
						"direction",
						"alignment",
						"sorting",
						"reversed",
						"amplifierStyle",
						"nameCase",
						"blinkIcon",
						"blinkName",
						"blinkDuration",
						"nameBold",
						"nameItalic",
						"nameUnderline",
						"durationBold",
						"durationItalic",
						"durationUnderline",
					)) put(key, 0)
				put("spacing", 2.0)
				put("iconSpacing", 3.0)
				put("blinkThreshold", 10.0)
				put("customName", "#effect")
			}

			private fun choice(label: String, key: String, vararg modes: String) =
				ChoiceSettingControl(label, 20.0, key, *modes)

			private fun toggle(label: String, key: String) = BooleanSettingControl(label, key)

			private fun createSettingsSections(): List<SettingsSection> =
				listOf(
					SettingsGroup(
						8.0,
						choice("Layout", "layout", "Full", "Single Line", "Stacked"),
						choice("List Direction", "direction", "Vertical", "Horizontal"),
						choice("Text Alignment", "alignment", "Left", "Center", "Right"),
						SliderSettingControl("Effect Spacing", "spacing", 0.0, 10.0),
						SliderSettingControl("Icon Spacing", "iconSpacing", 0.0, 10.0),
						choice(
							"Sorting",
							"sorting",
							"Native",
							"Name",
							"Duration",
							"Amplifier",
							"Beneficial First",
							"Nonambient First",
						),
						toggle("Reverse Order", "reversed"),
					),
					SettingsGroup(
						8.0,
						toggle("Show Icon", "showIcon"),
						toggle("Show Name", "showName"),
						toggle("Show Duration", "showDuration"),
						toggle("Show Amplifier", "showAmplifier"),
						choice("Amplifier Style", "amplifierStyle", "Roman", "Arabic"),
						TextSettingControl("Custom Name (#effect)", "customName"),
						choice("Name Case", "nameCase", "Original", "UPPER", "lower"),
						toggle("Bold Name", "nameBold"),
						toggle("Italic Name", "nameItalic"),
						toggle("Underline Name", "nameUnderline"),
						toggle("Bold Duration", "durationBold"),
						toggle("Italic Duration", "durationItalic"),
						toggle("Underline Duration", "durationUnderline"),
					),
					SettingsGroup(
						8.0,
						toggle("Blink Icon", "blinkIcon"),
						toggle("Blink Name", "blinkName"),
						toggle("Blink Duration", "blinkDuration"),
						SliderSettingControl("Blink Threshold (s)", "blinkThreshold", 0.0, 60.0),
					),
					SettingsGroup(
						8.0,
						toggle("Show Beneficial Effects", "beneficial"),
						toggle("Show Harmful Effects", "harmful"),
						toggle("Show Ambient Effects", "ambient"),
						toggle("Show Nonambient Effects", "nonAmbient"),
						toggle("Show Finite Effects", "finite"),
						toggle("Show Permanent Effects", "permanent"),
					),
					SettingsGroup(
						8.0,
						SliderSettingControl("Background Radius", "backgroundRadius", 0.0, 16.0),
						ColorSettingControl(
							"Background Color",
							"backgroundColor",
							"backgroundAlpha",
							"backgroundChroma",
						),
						ColorSettingControl("Name Color", "nameColor", "nameAlpha", "nameChroma"),
						ColorSettingControl(
							"Duration Color",
							"durationColor",
							"durationAlpha",
							"durationChroma",
						),
					),
				)
		}
	}
