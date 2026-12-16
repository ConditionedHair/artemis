package com.github.conditioner.artemis.ui.settings.control

import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.retained.Box
import com.github.conditioner.artemis.ui.retained.Element
import com.github.conditioner.artemis.ui.settings.retainedView

/** Shows a wrapped control only while [shownWhen] holds, for example `{ style.value == Style.CUSTOM }`. */
open class ConditionalSettingControl(
	private val control: SettingControl,
	private val shownWhen: () -> Boolean,
) : SettingControl(control.text, control.height, *control.settingKeys) {
	private var shown = false
	private lateinit var mod: ConfigurableMod

	override fun createView(mod: ConfigurableMod, width: Double): Element =
		Box().apply {
			this.width = width
			add(control.retainedView(mod, width))
			visible = shownWhen()
			onUpdate = { visible = shownWhen() }
		}

	override val supportedVersions
		get() = control.supportedVersions

	override fun buildContent(
		group: ElementGroup,
		width: Double,
		mod: ConfigurableMod,
		firstLoad: Boolean,
	) {
		this.mod = mod
		shown = shownWhen()
		if (shown) {
			control.buildContent(group, width, mod, firstLoad)
			height = control.height
		} else {
			height = 0.0
		}
	}

	override fun mouseClicked(button: Int, mouseX: Double, mouseY: Double, panelOffsetY: Double) {
		control.mouseClicked(button, mouseX, mouseY, panelOffsetY)
	}

	override var values: Array<Any?>
		get() = if (shown) control.values else settingKeys.map { mod.settings.values[it] }.toTypedArray()
		set(value) {
			control.values = value
		}

	override var y: Double
		get() = control.y
		set(value) {
			control.y = value
		}


}
