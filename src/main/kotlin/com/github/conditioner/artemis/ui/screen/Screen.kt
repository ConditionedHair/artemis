package com.github.conditioner.artemis.ui.screen

import com.github.conditioner.artemis.input.InputCodes
import com.github.conditioner.artemis.ui.control.InteractiveElement
import com.github.conditioner.artemis.ui.element.DrawableElement
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.element.StatefulElement
import java.awt.Color

/** Rebuilt each frame, restoring transient widget state by qualified element name. */
abstract class Screen protected constructor(open val capturesGameInput: Boolean) :
	ElementGroup("screen", 0.0, 0.0, 1.0, 1.0, Color.WHITE) {
		private var childrenCache: List<DrawableElement> = emptyList()

		open fun init() {}

		abstract fun renderScreen()

		open fun exit() {}

		override fun addChild(child: DrawableElement?): MutableList<DrawableElement> {
			val added = requireNotNull(child) { "child" }
			added.update(this, null, localName)
			val addedElements = super.addChild(added)
			addedElements.forEach { element ->
				if (element !is StatefulElement) return@forEach
				childrenCache.forEach { cached ->
					if (cached is StatefulElement && cached.name == element.name) {
						element.restoreState(cached.captureState())
					}
				}
			}
			return addedElements
		}

		open fun preRender() {
			childrenCache = allChildren.toList()
			directChildren.clear()
			allChildren.clear()
		}

		open fun mouseClicked(button: Int, mouseX: Double, mouseY: Double) {
			forEachInteractive { it.mouseClicked(button, mouseX, mouseY) }
		}

		open fun mouseDragged(button: Int, mouseX: Double, mouseY: Double) {
			forEachInteractive { it.mouseDragged(button, mouseX, mouseY) }
		}

		open fun mouseReleased(button: Int, mouseX: Double, mouseY: Double) {
			forEachInteractive { it.mouseReleased(button, mouseX, mouseY) }
		}

		open fun keyTyped(key: InputCodes.KeyMapping?, character: Char, repeatEvent: Boolean) {
			forEachInteractive { it.keyTyped(key, character, repeatEvent) }
		}

		private inline fun forEachInteractive(action: (InteractiveElement) -> Unit) {
			allChildren.forEach { if (it is InteractiveElement) action(it) }
		}

		open fun buttonPressed(name: String) {}
	}
