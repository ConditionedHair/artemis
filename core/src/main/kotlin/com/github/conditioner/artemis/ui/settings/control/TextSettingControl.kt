package com.github.conditioner.artemis.ui.settings.control

import com.github.conditioner.artemis.mod.settings.Setting
import com.github.conditioner.artemis.ui.callback.Updated
import com.github.conditioner.artemis.ui.component.Component
import com.github.conditioner.artemis.ui.component.configure
import com.github.conditioner.artemis.ui.component.impl.TextField

abstract class ParsedTextSettingControl<T>(text: String, private val setting: Setting<T>) :
	SettingsContent(text) {
	protected abstract fun parse(text: String): T?

	override fun createView(width: Double): Component<*> =
		settingRow(
			text,
			width,
			TextField(setting.value.toString()).configure {
				onChange { next -> parse(next)?.let { setting.value = it } }
				on<Updated> { if (!focused) value = setting.value.toString() }
			},
		)
}

class TextSettingControl(text: String, setting: Setting<String>) :
	ParsedTextSettingControl<String>(text, setting) {
	override fun parse(text: String): String = text
}

class IntegerSettingControl(text: String, setting: Setting<Int>, private val range: IntRange) :
	ParsedTextSettingControl<Int>(text, setting) {
	override fun parse(text: String): Int? = text.toIntOrNull()?.coerceIn(range)
}
