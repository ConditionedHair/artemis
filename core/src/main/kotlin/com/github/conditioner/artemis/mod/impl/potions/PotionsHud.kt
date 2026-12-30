package com.github.conditioner.artemis.mod.impl.potions

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.mod.HudLayout
import com.github.conditioner.artemis.mod.MeasuredHud
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.mod.ScreenPosition
import com.github.conditioner.artemis.mod.settings.Labeled
import com.github.conditioner.artemis.platform.GameVersion
import com.github.conditioner.artemis.platform.PotionEntry
import com.github.conditioner.artemis.ui.render.Canvas
import com.github.conditioner.artemis.ui.render.FontRenderer
import com.github.conditioner.artemis.ui.theme.colorScheme
import java.awt.Color

class PotionsHud
	internal constructor(
		private val active: () -> List<PotionEntry>,
		private val dummy: () -> List<PotionEntry>,
		private val font: () -> FontRenderer,
	) : MeasuredHud({ ScreenPosition(1.0 - ScreenPosition.INSET_X, ScreenPosition.INSET_Y, ScreenPosition.Anchor.TOP_RIGHT) }), ModDescriptor by Companion {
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

		inner class TextFormat(prefix: String, title: String) {
			val bold = settings.booleanAsInt(prefix + "Bold", false, "Bold $title")
			val italic = settings.booleanAsInt(prefix + "Italic", false, "Italic $title")
			val underline = settings.booleanAsInt(prefix + "Underline", false, "Underline $title")

			fun codes() = buildString {
				if (bold.value) append("§l")
				if (italic.value) append("§o")
				if (underline.value) append("§n")
			}
		}

		val layoutMode = settings.choice("layout", Mode.FULL, "Layout")
		val direction = settings.choice("direction", Direction.VERTICAL, "List Direction")
		val alignment = settings.choice("alignment", Alignment.LEFT, "Text Alignment")
		val spacing = settings.double("spacing", 4.0, "Effect Spacing", 0.0..10.0)
		val iconSpacing = settings.double("iconSpacing", 5.5, "Icon Spacing", 0.0..10.0)
		val sorting = settings.choice("sorting", Sorting.NATIVE, "Sorting")
		val reversed = settings.booleanAsInt("reversed", false, "Reverse Order")

		init {
			settings.group()
		}

		val showIcon = settings.booleanAsInt("showIcon", true, "Show Icon")
		val hideVanillaIcons =
			settings.boolean(
				"hideVanillaIcons",
				true,
				"Hide Minecraft's Icons",
				listOf(GameVersion.ONE_TWENTY_ONE_TEN),
			)
		val showName = settings.booleanAsInt("showName", true, "Show Name")
		val showDuration = settings.booleanAsInt("showDuration", true, "Show Duration")
		val showAmplifier = settings.booleanAsInt("showAmplifier", true, "Show Amplifier")
		val amplifierStyle = settings.choice("amplifierStyle", Numerals.ROMAN, "Amplifier Style")
		val customName = settings.string("customName", "#effect", "Custom Name (#effect)")
		val nameCase = settings.choice("nameCase", NameCase.ORIGINAL, "Name Case")
		val nameFormat = TextFormat("name", "Name")
		val durationFormat = TextFormat("duration", "Duration")

		init {
			settings.group()
		}

		val blinkIcon = settings.booleanAsInt("blinkIcon", false, "Blink Icon")
		val blinkName = settings.booleanAsInt("blinkName", false, "Blink Name")
		val blinkDuration = settings.booleanAsInt("blinkDuration", false, "Blink Duration")
		val blinkThreshold = settings.double("blinkThreshold", 10.0, "Blink Threshold (s)", 0.0..60.0)

		init {
			settings.group()
		}

		val beneficial = settings.booleanAsInt("beneficial", true, "Show Beneficial Effects")
		val harmful = settings.booleanAsInt("harmful", true, "Show Harmful Effects")
		val ambient = settings.booleanAsInt("ambient", true, "Show Ambient Effects")
		val nonAmbient = settings.booleanAsInt("nonAmbient", true, "Show Nonambient Effects")
		val finite = settings.booleanAsInt("finite", true, "Show Finite Effects")
		val permanent = settings.booleanAsInt("permanent", true, "Show Permanent Effects")

		init {
			settings.group()
			settings.show(backgroundRadius, "Background Radius", 0.0..16.0)
			settings.show(background, "Background Color")
		}

		val nameStyle = settings.colorStyle("name", colorScheme.white, "Name Color")
		val durationStyle = settings.colorStyle("duration", colorScheme.silver, "Duration Color")
		val endingStyle = settings.colorStyle("ending", colorScheme.danger, "Last Ten Seconds Color")

		internal val hidesVanillaIcons get() = enabled.value && hideVanillaIcons.value

		init {
			instance = this
		}

		override val look get() = super.look + listOf(spacing, iconSpacing)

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
			val metrics = PotionLayout.TextMetrics(font.fontHeight.toDouble()) { font.stringWidth(it) }
			val layout = PotionLayout.layout(PotionLayout.select(active(), showPreview, dummy), options(), metrics)
			if (layout.rows.isEmpty()) return HudLayout.EMPTY
			return HudLayout(layout.width + PADDING_X * 2, layout.height + PADDING_Y * 2) {
				drawBackground()
				at(PADDING_X, PADDING_Y) { drawRows(layout.rows) }
			}
		}

		private fun Canvas.drawRows(rows: List<PotionLayout.Row>) {
			val now = System.currentTimeMillis()
			for ((effect, name, duration, icon) in rows) {
				val hidden = PotionLayout.blinkHidden(effect, blinkThreshold.value, now, showPreview)
				fun shown(part: PotionLayout.Part?, blink: Boolean) = part?.takeUnless { hidden && blink }
				shown(icon, blinkIcon.value)?.let { part -> part.icon?.let { drawStatusIcon(it, part.x, part.y) } }
				shown(name, blinkName.value)?.let { text(it.text, it.x, it.y, nameStyle) }
				shown(duration, blinkDuration.value)?.let {
					text(it.text, it.x, it.y, if (effect.endsWithin(ENDING_TICKS)) endingStyle else durationStyle)
				}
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
			private const val PADDING_X = 6.0
			private const val PADDING_Y = 4.5
			private const val ENDING_TICKS = 200

			internal var instance: PotionsHud? = null
				private set

			override val id = "Potions"
			override val previousIds = listOf("PotionDisplay")
			override val displayName = "Potions"
			override val description = "Active effects with time remaining."
			override val supportedVersions = listOf(GameVersion.ONE_EIGHT_NINE, GameVersion.ONE_TWENTY_ONE_TEN)

		}
	}
