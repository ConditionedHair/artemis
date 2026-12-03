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
        if (child == null) throw NullPointerException("child")
        child.update(this, null, localName)
        val addedElements = super.addChild(child)
        for (added in addedElements) {
            if (added is StatefulElement) {
                for (cached in childrenCache) {
                    if (added.name!!.equals(cached.name)) {
                        added.restoreState((cached as StatefulElement).captureState())
                    }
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
        for (child in allChildren) {
            if (child is InteractiveElement) child.mouseClicked(button, mouseX, mouseY)
        }
    }

    open fun mouseDragged(button: Int, mouseX: Double, mouseY: Double) {
        for (child in allChildren) {
            if (child is InteractiveElement) child.mouseDragged(button, mouseX, mouseY)
        }
    }

    open fun mouseReleased(button: Int, mouseX: Double, mouseY: Double) {
        for (child in allChildren) {
            if (child is InteractiveElement) child.mouseReleased(button, mouseX, mouseY)
        }
    }

    open fun keyTyped(key: InputCodes.KeyMapping?, character: Char, repeatEvent: Boolean) {
        for (child in allChildren) {
            if (child is InteractiveElement) child.keyTyped(key, character, repeatEvent)
        }
    }

    open fun buttonPressed(name: String) {}
}
