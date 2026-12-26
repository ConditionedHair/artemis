package com.github.conditioner.artemis.ui.settings.section

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.ui.component.Component
import com.github.conditioner.artemis.ui.component.configure
import com.github.conditioner.artemis.ui.component.impl.Block
import com.github.conditioner.artemis.ui.layout.Direction
import com.github.conditioner.artemis.ui.layout.Gap
import com.github.conditioner.artemis.ui.settings.control.SettingsContent
import com.github.conditioner.artemis.ui.style.Padding

class SettingsGroup(private vararg val controls: SettingsContent) : SettingsSection {
	override fun createView(width: Double): Component<*> =
		Block().configure {
			bounds.width = width
			layout {
				direction = Direction.VERTICAL
				gap = Gap(3.0)
			}
			style { padding = Padding(PADDING) }
			children(
				controls
					.filter { ArtemisClient.version in it.supportedVersions }
					.map { it.createView((width - PADDING * 2.0).coerceAtLeast(0.0)) }
			)
		}

	private companion object {
		const val PADDING = 2.0
	}
}
