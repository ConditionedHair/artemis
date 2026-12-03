package com.github.conditioner.artemis.platform.minecraft189.input

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.event.input.mouse.MouseClickEvent
import com.github.conditioner.artemis.event.input.mouse.MouseDragEvent
import com.github.conditioner.artemis.event.input.mouse.MouseReleaseEvent

/** Tracks one held button; -1 reports pointer movement. */
object MouseEventDispatcher {
    private var eventButton = 0
    private var lastMouseEvent = 0L

    @JvmStatic
    fun handleMouse(button: Int, pressed: Boolean) {
        if (pressed) {
            eventButton = button
            lastMouseEvent = System.currentTimeMillis()
            ArtemisClient.events.post(MouseClickEvent(eventButton))
        } else if (button != -1) {
            eventButton = -1
            ArtemisClient.events.post(MouseReleaseEvent(button))
        } else if (eventButton != -1 && lastMouseEvent > 0L) {
            ArtemisClient.events.post(MouseDragEvent(eventButton))
        }
    }
}
