package com.github.conditioner.artemis.ui.settings.control

import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.mod.settings.Setting
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.element.text.TextElement
import com.github.conditioner.artemis.ui.retained.Element
import com.github.conditioner.artemis.ui.retained.TextField
import java.awt.Color

/**
 * Retained text editor; the legacy path is a read-only label. [parse] returns null for input that
 * must not be committed yet.
 */
abstract class ParsedTextSettingControl<T>(text: String, private val setting: Setting<T>) :
	SettingControl(text, 15.0, setting) {
	private var value: Any? = ""

	protected abstract fun parse(text: String): T?

	override fun createView(mod: ConfigurableMod, width: Double): Element {
		val field = TextField(setting.value.toString()) { next -> parse(next)?.let { setting.value = it } }
		field.onUpdate = { if (!field.focused) field.value = setting.value.toString() }
		return settingRow(text, width, field)
	}

	override fun buildContent(
		group: ElementGroup,
		width: Double,
		mod: ConfigurableMod,
		firstLoad: Boolean,
	) {
		super.buildContent(group)
		group.addChild(TextElement("text", "$text: $value", width / 26, 4.0, 1.0, 1.0, Color.WHITE))
	}

	override var values: Array<Any?>
		get() = arrayOf(value)
		set(values) {
			value = values[0]
		}
}

open class TextSettingControl(text: String, setting: Setting<String>) :
	ParsedTextSettingControl<String>(text, setting) {
	override fun parse(text: String): String = text
}

/** Invalid intermediate input is left editable without committing an invalid configuration. */
class IntegerSettingControl(text: String, setting: Setting<Int>, private val range: IntRange) :
	ParsedTextSettingControl<Int>(text, setting) {
	override fun parse(text: String): Int? = text.toIntOrNull()?.coerceIn(range)
}
