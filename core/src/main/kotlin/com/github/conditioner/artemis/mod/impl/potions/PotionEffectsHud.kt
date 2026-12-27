package com.github.conditioner.artemis.mod.impl.potions

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.mod.HudLayout
import com.github.conditioner.artemis.mod.MeasuredHud
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.mod.settings.Labeled
import com.github.conditioner.artemis.platform.GameVersion
import com.github.conditioner.artemis.platform.PotionEntry
import com.github.conditioner.artemis.ui.render.Canvas
import com.github.conditioner.artemis.ui.render.FontRenderer
import com.github.conditioner.artemis.ui.settings.control.BooleanSettingControl
import com.github.conditioner.artemis.ui.settings.control.ChoiceSettingControl
import com.github.conditioner.artemis.ui.settings.control.ColorSettingControl
import com.github.conditioner.artemis.ui.settings.control.SliderSettingControl
import com.github.conditioner.artemis.ui.settings.control.TextSettingControl
import com.github.conditioner.artemis.ui.settings.section.SettingsGroup
import com.github.conditioner.artemis.ui.settings.section.SettingsSection
import java.awt.Color

class PotionEffectsHud
	internal constructor(
		private val active: () -> List<PotionEntry>,
		private val dummy: () -> List<PotionEntry>,
		private val font: () -> FontRenderer,
	) : MeasuredHud(), ModDescriptor by Companion {
		constructor() :
			this(
				{ ArtemisClient.platform.observations.activeEffects },
				{ ArtemisClient.platform.observations.previewEffects },
				{ ArtemisClient.platform.font },
			)

		enum class Mode(override val label: String) : Labeled {
			FULL("Full"),
			SINGLE_LINE("Single Line"),
			STACKED("Stacked"),
		}

		enum class Direction(override val label: String) : Labeled {
			VERTICAL("Vertical"),
			HORIZONTAL("Horizontal"),
		}

		enum class Alignment(override val label: String) : Labeled {
			LEFT("Left"),
			CENTER("Center"),
			RIGHT("Right");

			internal fun offset(available: Double, size: Double): Double =
				when (this) {
					LEFT -> 0.0
					CENTER -> (available - size) / 2
					RIGHT -> available - size
				}
		}

		enum class Sorting(override val label: String) : Labeled {
			NATIVE("Native"),
			NAME("Name"),
			DURATION("Duration"),
			AMPLIFIER("Amplifier"),
			BENEFICIAL_FIRST("Beneficial First"),
			NONAMBIENT_FIRST("Nonambient First"),
		}

		enum class Numerals(override val label: String) : Labeled {
			ROMAN("Roman"),
			ARABIC("Arabic"),
		}

		enum class NameCase(override val label: String) : Labeled {
			ORIGINAL("Original"),
			UPPER("UPPER"),
			LOWER("lower"),
		}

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
		val layoutMode = settings.choice("layout", Mode.FULL)
		val direction = settings.choice("direction", Direction.VERTICAL)
		val alignment = settings.choice("alignment", Alignment.LEFT)
		val sorting = settings.choice("sorting", Sorting.NATIVE)
		val reversed = settings.booleanAsInt("reversed", false)
		val amplifierStyle = settings.choice("amplifierStyle", Numerals.ROMAN)
		val nameCase = settings.choice("nameCase", NameCase.ORIGINAL)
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
					ChoiceSettingControl("Layout", layoutMode),
					ChoiceSettingControl("List Direction", direction),
					ChoiceSettingControl("Text Alignment", alignment),
					SliderSettingControl("Effect Spacing", spacing, 0.0, 10.0),
					SliderSettingControl("Icon Spacing", iconSpacing, 0.0, 10.0),
					ChoiceSettingControl("Sorting", sorting),
					BooleanSettingControl("Reverse Order", reversed),
				),
				SettingsGroup(
					BooleanSettingControl("Show Icon", showIcon),
					BooleanSettingControl("Show Name", showName),
					BooleanSettingControl("Show Duration", showDuration),
					BooleanSettingControl("Show Amplifier", showAmplifier),
					ChoiceSettingControl("Amplifier Style", amplifierStyle),
					TextSettingControl("Custom Name (#effect)", customName),
					ChoiceSettingControl("Name Case", nameCase),
					BooleanSettingControl("Bold Name", nameFormat.bold),
					BooleanSettingControl("Italic Name", nameFormat.italic),
					BooleanSettingControl("Underline Name", nameFormat.underline),
					BooleanSettingControl("Bold Duration", durationFormat.bold),
					BooleanSettingControl("Italic Duration", durationFormat.italic),
					BooleanSettingControl("Underline Duration", durationFormat.underline),
				),
				SettingsGroup(
					BooleanSettingControl("Blink Icon", blinkIcon),
					BooleanSettingControl("Blink Name", blinkName),
					BooleanSettingControl("Blink Duration", blinkDuration),
					SliderSettingControl("Blink Threshold (s)", blinkThreshold, 0.0, 60.0),
				),
				SettingsGroup(
					BooleanSettingControl("Show Beneficial Effects", beneficial),
					BooleanSettingControl("Show Harmful Effects", harmful),
					BooleanSettingControl("Show Ambient Effects", ambient),
					BooleanSettingControl("Show Nonambient Effects", nonAmbient),
					BooleanSettingControl("Show Finite Effects", finite),
					BooleanSettingControl("Show Permanent Effects", permanent),
				),
				SettingsGroup(
					SliderSettingControl("Background Radius", backgroundRadius, 0.0, 16.0),
					ColorSettingControl("Background Color", background),
					ColorSettingControl("Name Color", nameStyle),
					ColorSettingControl("Duration Color", durationStyle),
				),
			)

		internal fun options() =
			PotionLayout.Options(
				mode = layoutMode.value,
				direction = direction.value,
				alignment = alignment.value,
				spacing = spacing.value.coerceIn(0.0, 10.0),
				iconSpacing = iconSpacing.value.coerceIn(0.0, 10.0),
				sorting = sorting.value,
				reversed = reversed.value,
				icon = showIcon.value,
				name = showName.value,
				duration = showDuration.value,
				amplifier = showAmplifier.value,
				numerals = amplifierStyle.value,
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

		override fun measure(): HudLayout {
			val font = font()
			val metrics = PotionLayout.TextMetrics(font.fontHeight.toDouble()) { font.stringWidth(it).toDouble() }
			val layout = PotionLayout.layout(PotionLayout.select(active(), showPreview, dummy), options(), metrics)
			if (layout.rows.isEmpty()) return HudLayout.EMPTY
			return HudLayout(layout.width, layout.height) {
				drawBackground()
				drawRows(layout.rows)
			}
		}

		private fun Canvas.drawRows(rows: List<PotionLayout.Row>) {
			val now = System.currentTimeMillis()
			for ((effect, name, duration, icon) in rows) {
				val hidden = PotionLayout.blinkHidden(effect, blinkThreshold.value, now, showPreview)
				fun shown(part: PotionLayout.Part?, blink: Boolean) = part?.takeUnless { hidden && blink }
				shown(icon, blinkIcon.value)?.let { part -> part.icon?.let { drawStatusIcon(it, part.x, part.y) } }
				shown(name, blinkName.value)?.let { text(it.text, it.x, it.y, nameStyle) }
				shown(duration, blinkDuration.value)?.let { text(it.text, it.x, it.y, durationStyle) }
			}
		}

		private fun Canvas.drawStatusIcon(icon: Int, x: Double, y: Double) {
			val region = ArtemisClient.platform.observations.effectIcon(icon) ?: return
			image(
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
			)
		}

		companion object : ModDescriptor {
			override val id = "PotionDisplay"
			override val displayName = "Potions"
			override val description = "Active effects with time remaining."
			override val supportedVersions = listOf(GameVersion.ONE_EIGHT_NINE, GameVersion.ONE_TWENTY_ONE_TEN)

		}
	}
