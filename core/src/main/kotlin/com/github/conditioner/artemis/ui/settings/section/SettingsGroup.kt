package com.github.conditioner.artemis.ui.settings.section

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.ui.retained.Column
import com.github.conditioner.artemis.ui.retained.Element
import com.github.conditioner.artemis.ui.settings.control.SettingsContent

class SettingsGroup(private vararg val controls: SettingsContent) : SettingsSection {
	override fun createView(width: Double): Element =
		Column().apply {
			this.width = width
			padding = PADDING
			gap = 3.0
			controls
				.filter { ArtemisClient.version in it.supportedVersions }
				.forEach { add(it.createView((width - PADDING * 2.0).coerceAtLeast(0.0))) }
		}

	private companion object {
		const val PADDING = 2.0
	}
}
