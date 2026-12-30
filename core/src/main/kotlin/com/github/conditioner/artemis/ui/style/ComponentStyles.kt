package com.github.conditioner.artemis.ui.style

import com.github.conditioner.artemis.ui.theme.Theme
import com.github.conditioner.artemis.ui.theme.colorScheme
import java.awt.Color
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

enum class Position {
	RELATIVE,
	ABSOLUTE,
}

data class Border(val color: Color, val thickness: Double = Theme.STROKE)

data class Padding(val top: Double = 0.0, val right: Double = 0.0, val bottom: Double = 0.0, val left: Double = 0.0) {
	constructor(all: Double) : this(all, all, all, all)

	val horizontal: Double
		get() = left + right

	val vertical: Double
		get() = top + bottom

	companion object {
		val NONE = Padding()
	}
}

open class ComponentStyles(private val base: ComponentStyles? = null) {
	private val values = HashMap<String, Any?>()

	protected fun <T> styled(default: () -> T): ReadWriteProperty<ComponentStyles, T> =
		object : ReadWriteProperty<ComponentStyles, T> {
			@Suppress("UNCHECKED_CAST")
			override fun getValue(thisRef: ComponentStyles, property: KProperty<*>): T {
				var styles: ComponentStyles? = thisRef
				while (styles != null) {
					if (property.name in styles.values) return styles.values[property.name] as T
					styles = styles.base
				}
				return default()
			}

			override fun setValue(thisRef: ComponentStyles, property: KProperty<*>, value: T) {
				thisRef.values[property.name] = value
			}
		}

	var position: Position by styled { Position.RELATIVE }
	var padding: Padding by styled { Padding.NONE }
	var backgroundColor: Color? by styled { null }
	var border: Border? by styled { null }
	var borderRadius: Double by styled { 0.0 }
	var color: Color by styled { colorScheme.white }
	var fontSize: Double by styled { 1.0 }
}
