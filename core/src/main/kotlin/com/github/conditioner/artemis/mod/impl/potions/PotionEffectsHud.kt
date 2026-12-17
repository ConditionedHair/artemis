package com.github.conditioner.artemis.mod.impl.potions

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.mod.settings.ColorStyle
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
	) : HudMod(), ModDescriptor by Companion {
		constructor() :
			this(
				{ ArtemisClient.platform.observations.activeEffects },
				{ ArtemisClient.platform.observations.previewEffects },
				{ ArtemisClient.platform.font },
			)

		/** Bold, italic and underline toggles for one text part. */
		inner class TextFormat(prefix: String) {
			val bold = settings.booleanAsInt(prefix + "Bold", false)
			val italic = settings.booleanAsInt(prefix + "Italic", false)
			val underline = settings.booleanAsInt(prefix + "Underline", false)

			fun codes() = buildString {
				if (bold.value) append("§l")
				if (italic.value) append("§o")
				if (underline.value) append("§n")
			}
		}

		val nameStyle = settings.colorStyle("name", Color.WHITE)
		val durationStyle = settings.colorStyle("duration", Color.WHITE)
		val showIcon = settings.booleanAsInt("showIcon", true)
		val showName = settings.booleanAsInt("showName", true)
		val showDuration = settings.booleanAsInt("showDuration", true)
		val showAmplifier = settings.booleanAsInt("showAmplifier", true)
		val beneficial = settings.booleanAsInt("beneficial", true)
		val harmful = settings.booleanAsInt("harmful", true)
		val ambient = settings.booleanAsInt("ambient", true)
		val nonAmbient = settings.booleanAsInt("nonAmbient", true)
		val finite = settings.booleanAsInt("finite", true)
		val permanent = settings.booleanAsInt("permanent", true)
		val layoutMode = settings.choice("layout", 0, "Full", "Single Line", "Stacked")
		val direction = settings.choice("direction", 0, "Vertical", "Horizontal")
		val alignment = settings.choice("alignment", 0, "Left", "Center", "Right")
		val sorting =
			settings.choice(
				"sorting",
				0,
				"Native",
				"Name",
				"Duration",
				"Amplifier",
				"Beneficial First",
				"Nonambient First",
			)
		val reversed = settings.booleanAsInt("reversed", false)
		val amplifierStyle = settings.choice("amplifierStyle", 0, "Roman", "Arabic")
		val nameCase = settings.choice("nameCase", 0, "Original", "UPPER", "lower")
		val blinkIcon = settings.booleanAsInt("blinkIcon", false)
		val blinkName = settings.booleanAsInt("blinkName", false)
		val blinkDuration = settings.booleanAsInt("blinkDuration", false)
		val nameFormat = TextFormat("name")
		val durationFormat = TextFormat("duration")
		val spacing = settings.double("spacing", 2.0)
		val iconSpacing = settings.double("iconSpacing", 3.0)
		val blinkThreshold = settings.double("blinkThreshold", 10.0)
		val customName = settings.string("customName", "#effect")

		override val settingsSections: List<SettingsSection> =
			listOf(
				SettingsGroup(
					8.0,
					ChoiceSettingControl("Layout", 20.0, layoutMode),
					ChoiceSettingControl("List Direction", 20.0, direction),
					ChoiceSettingControl("Text Alignment", 20.0, alignment),
					SliderSettingControl("Effect Spacing", spacing, 0.0, 10.0),
					SliderSettingControl("Icon Spacing", iconSpacing, 0.0, 10.0),
					ChoiceSettingControl("Sorting", 20.0, sorting),
					BooleanSettingControl("Reverse Order", reversed),
				),
				SettingsGroup(
					8.0,
					BooleanSettingControl("Show Icon", showIcon),
					BooleanSettingControl("Show Name", showName),
					BooleanSettingControl("Show Duration", showDuration),
					BooleanSettingControl("Show Amplifier", showAmplifier),
					ChoiceSettingControl("Amplifier Style", 20.0, amplifierStyle),
					TextSettingControl("Custom Name (#effect)", customName),
					ChoiceSettingControl("Name Case", 20.0, nameCase),
					BooleanSettingControl("Bold Name", nameFormat.bold),
					BooleanSettingControl("Italic Name", nameFormat.italic),
					BooleanSettingControl("Underline Name", nameFormat.underline),
					BooleanSettingControl("Bold Duration", durationFormat.bold),
					BooleanSettingControl("Italic Duration", durationFormat.italic),
					BooleanSettingControl("Underline Duration", durationFormat.underline),
				),
				SettingsGroup(
					8.0,
					BooleanSettingControl("Blink Icon", blinkIcon),
					BooleanSettingControl("Blink Name", blinkName),
					BooleanSettingControl("Blink Duration", blinkDuration),
					SliderSettingControl("Blink Threshold (s)", blinkThreshold, 0.0, 60.0),
				),
				SettingsGroup(
					8.0,
					BooleanSettingControl("Show Beneficial Effects", beneficial),
					BooleanSettingControl("Show Harmful Effects", harmful),
					BooleanSettingControl("Show Ambient Effects", ambient),
					BooleanSettingControl("Show Nonambient Effects", nonAmbient),
					BooleanSettingControl("Show Finite Effects", finite),
					BooleanSettingControl("Show Permanent Effects", permanent),
				),
				SettingsGroup(
					8.0,
					SliderSettingControl("Background Radius", backgroundRadius, 0.0, 16.0),
					ColorSettingControl("Background Color", background),
					ColorSettingControl("Name Color", nameStyle),
					ColorSettingControl("Duration Color", durationStyle),
				),
			)

		internal fun options() =
			PotionLayout.Options(
				mode = layoutMode.value,
				horizontal = direction.value == 1,
				alignment = alignment.value,
				spacing = spacing.value.coerceIn(0.0, 10.0),
				iconSpacing = iconSpacing.value.coerceIn(0.0, 10.0),
				sorting = sorting.value,
				reversed = reversed.value,
				icon = showIcon.value,
				name = showName.value,
				duration = showDuration.value,
				amplifier = showAmplifier.value,
				arabic = amplifierStyle.value == 1,
				customName = customName.value,
				case = nameCase.value,
				nameFormatting = nameFormat.codes(),
				durationFormatting = durationFormat.codes(),
				beneficial = beneficial.value,
				harmful = harmful.value,
				ambient = ambient.value,
				nonambient = nonAmbient.value,
				finite = finite.value,
				permanent = permanent.value,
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
						blinkThreshold.value,
						now,
						showPreview,
					)
				row.icon?.let { icon ->
					val texture = icon.icon
					if (texture != null && !(hidden && blinkIcon.value)) {
						drawStatusIcon(group, texture, icon.x, icon.y, "icon$index")
					}
				}
				fun text(part: PotionLayout.Part?, style: ColorStyle, blink: Boolean) {
					if (part != null && !(hidden && blink)) {
						group.addChild(
							HudElements.text(style, "${style.prefix}$index", part.text, part.x, part.y)
								as DrawableElement
						)
					}
				}
				text(row.name, nameStyle, blinkName.value)
				text(row.duration, durationStyle, blinkDuration.value)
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
			override val description get() = "Active effects with time remaining."
			override val id = "PotionDisplay"
			override val supportedVersions get() = arrayOf("1.8.9", "1.21.10")
		}
	}
