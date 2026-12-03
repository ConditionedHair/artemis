package com.github.conditioner.artemis.ui.settings.control

import com.github.conditioner.artemis.mod.ModSettings
import com.github.conditioner.artemis.ui.retained.Element
import com.github.conditioner.artemis.ui.retained.Row
import com.github.conditioner.artemis.ui.retained.Text
import com.github.conditioner.artemis.ui.retained.Theme
import com.github.conditioner.artemis.ui.retained.Toggle

/** Shared layout only; retained controls own their typed state and callbacks. */
internal fun settingRow(text: String, width: Double, control: Element): Row =
    Row().apply {
        this.width = width
        gap = 10.0
        padding = 6.0
        background = Theme.surface
        add(Text(text).apply { fillWidth = true })
        control.width = if (control is Toggle) 30.0 else minOf(120.0, width * 0.42)
        control.height = 20.0
        add(control)
    }

internal fun ModSettings.checked(key: String): Boolean =
    when (val value = this[key]) {
        is Boolean -> value
        is Int -> value != 0
        else -> false
    }

internal fun ModSettings.setChecked(key: String, checked: Boolean) {
    this[key] =
        if (this[key] is Int) {
            if (checked) 1 else 0
        } else checked
}
