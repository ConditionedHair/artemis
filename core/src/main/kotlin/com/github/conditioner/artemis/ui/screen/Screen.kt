package com.github.conditioner.artemis.ui.screen

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.input.InputCodes.KeyMapping
import com.github.conditioner.artemis.ui.callback.Closed
import com.github.conditioner.artemis.ui.callback.Opened
import com.github.conditioner.artemis.ui.callback.Updated
import com.github.conditioner.artemis.ui.component.Component
import com.github.conditioner.artemis.ui.component.ComponentInput
import com.github.conditioner.artemis.ui.component.ComponentWithChildren
import com.github.conditioner.artemis.ui.component.Rect
import com.github.conditioner.artemis.ui.component.childClip
import com.github.conditioner.artemis.ui.render.FadedRenderer
import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.github.conditioner.artemis.ui.style.ComponentStyles

abstract class Screen(val capturesGameInput: Boolean = true) : ComponentWithChildren<ComponentStyles>() {
	val input = ComponentInput(this)

	override val screen: Screen
		get() = this

	open val usesMenuFont = false

	internal var rendering = false
		private set

	private var built = false
	private var opening = false
	private var shown = false
	private var faded: FadedRenderer? = null

	private val receivesInput: Boolean
		get() = capturesGameInput && this === ScreenController.inputScreen

	protected abstract fun init()

	fun opened() {
		opening = true
	}

	fun closed() {
		opening = false
		cancelInteraction()
		if (!shown) return
		shown = false
		emit(Closed())
	}

	fun cancelInteraction() = input.cancel()

	private fun prepare() {
		if (!built) {
			init()
			built = true
		}
		if (!opening) return
		opening = false
		shown = true
		emit(Opened())
	}

	open fun renderScreen() {
		val platform = ArtemisClient.platform
		bounds.width = platform.scaledWidth
		bounds.height = platform.scaledHeight
		prepare()
		update(this)
		input.validate()
		paint(ScreenController.renderer)
		if (!receivesInput) return
		val pointer = platform.input
		input.pointerMove(pointer.mouseX, pointer.mouseY)
		val wheel = pointer.pollMouseWheel()
		if (wheel != 0) input.scroll(wheel / WHEEL_NOTCH, pointer.mouseX, pointer.mouseY)
	}

	private fun update(component: Component<*>) {
		component.emit(Updated)
		if (component is ComponentWithChildren<*>) component.children.forEach(::update)
	}

	private fun paint(renderer: GuiRenderer) {
		check(!rendering)
		rendering = true
		try {
			measure(renderer)
			arrange()
			val fader = faded?.takeIf { it.base === renderer } ?: FadedRenderer(renderer).also { faded = it }
			paint(fader, this, null, 1.0)
		} finally {
			rendering = false
			renderer.disableScissor()
		}
	}

	private fun paint(renderer: FadedRenderer, component: Component<*>, clip: Rect?, inherited: Double) {
		if (!component.visible) return
		val alpha = inherited * component.opacity
		if (alpha <= INVISIBLE) return
		renderer.alpha = alpha
		applyClip(renderer, clip)
		component.render(renderer)
		if (component is ComponentWithChildren<*>) {
			val inner = component.childClip(clip)
			component.children.forEach { paint(renderer, it, inner, alpha) }
			renderer.alpha = alpha
			applyClip(renderer, clip)
			component.renderAbove(renderer)
		}
		renderer.alpha = inherited
		applyClip(renderer, clip)
	}

	private fun applyClip(renderer: GuiRenderer, clip: Rect?) {
		if (clip == null) renderer.disableScissor()
		else {
			val width = maxOf(0.0, clip.right - clip.left)
			renderer.enableScissor(clip.left, clip.top, width, maxOf(0.0, clip.bottom - clip.top))
		}
	}

	fun mouseClicked(button: Int, mouseX: Double, mouseY: Double) = input.pointerDown(button, mouseX, mouseY)

	fun mouseDragged(button: Int, mouseX: Double, mouseY: Double) {
		if (button == 0) input.pointerDrag(mouseX, mouseY)
	}

	fun mouseReleased(button: Int, mouseX: Double, mouseY: Double) = input.pointerUp(button, mouseX, mouseY)

	fun keyReleased(key: KeyMapping?) = input.keyReleased(key)

	open fun keyTyped(key: KeyMapping?, character: Char, repeatEvent: Boolean) {
		if (!input.keyTyped(key, character, repeatEvent) && key == KeyMapping.KEY_ESCAPE) ScreenController.close(this)
	}

	private companion object {
		const val INVISIBLE = 0.004
		const val WHEEL_NOTCH = 120.0
	}
}
