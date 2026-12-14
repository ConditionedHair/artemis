package com.github.conditioner.artemis.mod.impl.keystrokes

import com.github.conditioner.artemis.event.EventManager
import com.github.conditioner.artemis.event.impl.game.CloseGameEvent
import com.github.conditioner.artemis.event.impl.game.TickEvent
import com.github.conditioner.artemis.mod.impl.keystrokes.KeyBindingAccess.Keybind
import com.github.conditioner.artemis.platform.PlatformInput
import java.util.ArrayDeque

/** Game-thread-owned input history, shared by all keystrokes HUD instances. */
object KeystrokesInput {
	private val state = KeystrokesInputState(KeyBindingAccess::code)
	private var registered = false
	private var player: Any? = null

	fun registerEvents() {
		if (registered) return
		registered = true
		EventManager.register<TickEvent>(this) {
			trackPlayer(PlatformInput.current.playerIdentity)
			KeyBindingAccess.snapshot()
		}
		EventManager.register<CloseGameEvent>(this) { reset() }
	}

	/** Wrap each event-queue advance once, in gameplay and GuiScreen input loops. */
	@JvmStatic
	fun nextMouseEvent(): Boolean = PlatformInput.current.nextMouseEvent()

	/** Vanilla may dispatch the same key event twice when it opens a screen mid-event. */
	@JvmStatic
	fun nextKeyboardEvent(): Boolean = PlatformInput.current.nextKeyboardEvent()

	/** Called by the native queue observer, once per physical press. */
	fun press(inputCode: Int, repeat: Boolean = false) {
		state.press(inputCode, repeat)
	}

	/** Raw press count for the currently bound ATTACK or USE action over the last second. */
	fun cps(key: Keybind): Int = state.cps(key)

	/** Most recent press survives CPS expiry, but not a reset or binding change. */
	fun lastPress(key: Keybind): Long? = state.lastPress(key)

	/** A held jump tile lights for 150 ms after an actual local-player jump. */
	fun jumpShown(held: Boolean, now: Long = System.nanoTime()): Boolean =
		state.jumpShown(held, now)

	/** Clears history, not subscriptions. Safe to use when restarting a HUD/session. */
	fun reset() {
		state.reset()
		KeyBindingAccess.reset()
		player = null
	}

	fun onJump(entity: Any?) {
		val localPlayer = PlatformInput.current.playerIdentity ?: return
		if (entity !== localPlayer) return
		trackPlayer(localPlayer)
		state.jump()
	}

	private fun trackPlayer(current: Any?) {
		if (current === player) return
		reset()
		player = current
	}
}

/** The timing policy is independent of Minecraft and native input for deterministic tests. */
internal class KeystrokesInputState(
	private val code: (Keybind) -> Int,
	private val clock: () -> Long = System::nanoTime,
) {
	private class Clicks {
		var binding = 0
		var lastPress: Long? = null
		val presses = ArrayDeque<Long>()
	}

	private val clicks = mapOf(Keybind.ATTACK to Clicks(), Keybind.USE to Clicks())
	private var lastJump: Long? = null

	fun press(inputCode: Int, repeat: Boolean = false) {
		if (inputCode == 0 || repeat) return
		val now = clock()
		for ((key, history) in clicks) {
			updateBinding(key, history)
			expire(history, now)
			if (history.binding == inputCode) {
				history.presses.addLast(now)
				history.lastPress = now
			}
		}
	}

	fun cps(key: Keybind): Int {
		val history = clicks[key] ?: return 0
		updateBinding(key, history)
		expire(history, clock())
		return history.presses.size
	}

	fun lastPress(key: Keybind): Long? {
		val history = clicks[key] ?: return null
		updateBinding(key, history)
		return history.lastPress
	}

	fun jump() {
		lastJump = clock()
	}

	fun jumpShown(held: Boolean, now: Long): Boolean {
		val jumped = lastJump ?: return false
		val elapsed = now - jumped
		return held && elapsed >= 0 && elapsed < 150_000_000L
	}

	fun reset() {
		clicks.values.forEach {
			it.binding = 0
			it.lastPress = null
			it.presses.clear()
		}
		lastJump = null
	}

	private fun updateBinding(key: Keybind, history: Clicks) {
		val current = code(key)
		if (current == history.binding) return
		history.binding = current
		history.lastPress = null
		history.presses.clear()
	}

	private fun expire(history: Clicks, now: Long) {
		while (
			history.presses.isNotEmpty() && now - history.presses.peekFirst() >= 1_000_000_000L
		) {
			history.presses.removeFirst()
		}
	}
}
