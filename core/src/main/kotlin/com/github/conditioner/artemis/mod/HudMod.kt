package com.github.conditioner.artemis.mod

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.mod.settings.ColorStyle
import com.github.conditioner.artemis.mod.settings.Setting
import com.github.conditioner.artemis.ui.hud.HudTag
import com.github.conditioner.artemis.ui.hud.TagPosition
import com.github.conditioner.artemis.ui.render.Canvas
import java.awt.Color

abstract class HudMod(
	defaultPosition: () -> ScreenPosition = {
		ScreenPosition(0.0, 0.0, ScreenPosition.Anchor.TOP_LEFT)
	}
) : ConfigurableMod() {
	val position: Setting<ScreenPosition> = settings.custom("position", defaultPosition)
	val scale: Setting<Double> = settings.double("scale", 1.0)
	val background: ColorStyle = settings.colorStyle("background", Color.BLACK, alpha = 128)
	val backgroundRadius: Setting<Double> = settings.double("backgroundRadius", 4.0)

	val locked: Setting<Boolean> = settings.boolean("locked", false, "Locked")

	init {
		settings.group()
	}

	var showPreview = false

	open val drawsLive: Boolean
		get() = false

	open fun beginRender() {}

	protected abstract fun Canvas.render()

	open fun <T> withLayout(action: () -> T): T = action()

	fun draw(canvas: Canvas) = canvas.render()

	protected fun Canvas.drawBackground() {
		val position = position.value
		val color = background.resolve(position.absoluteX(this@HudMod), position.absoluteY(this@HudMod))
		val radius = backgroundRadius.value.coerceIn(0.0, minOf(width, height) / 2)
		rectangle(0.0, 0.0, width, height, color, radius)
	}

	protected fun Canvas.drawTagged(
		tag: HudTag,
		position: TagPosition,
		value: String,
		tagStyle: ColorStyle,
		valueStyle: ColorStyle,
		valueColor: Color? = null,
	) {
		val x = (width - textWidth(tag.join(position, value))) / 2
		val y = (height - textHeight) / 2
		fun value(x: Double) = if (valueColor == null) text(value, x, y, valueStyle) else text(value, x, y, valueColor)
		when (position) {
			TagPosition.BEFORE -> value(text(tag.before, x, y, tagStyle))
			TagPosition.AFTER -> text(tag.after, value(x), y, tagStyle)
			TagPosition.NONE -> value(x)
		}
	}

	fun resetLayout() {
		position.reset()
		scale.reset()
	}

	override val keptOnReset: Set<Setting<*>>
		get() = super.keptOnReset + setOf(position, scale, locked)

	abstract val width: Double

	abstract val height: Double

	val realWidth: Double
		get() = width * ArtemisClient.platform.scaledWidth / 450.0

	val realHeight: Double
		get() = height * ArtemisClient.platform.scaledWidth / 450.0
}
