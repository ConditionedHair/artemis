package com.github.conditioner.artemis.mod.impl.freelook

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.event.EventManager
import com.github.conditioner.artemis.event.impl.KeyPressEvent
import com.github.conditioner.artemis.event.impl.KeyReleaseEvent
import com.github.conditioner.artemis.event.impl.TickEvent
import com.github.conditioner.artemis.input.InputCodes.KeyMapping
import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.mod.ModCategory
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.platform.CameraRotation
import com.github.conditioner.artemis.platform.GameVersion
import com.github.conditioner.artemis.platform.Perspective
import com.github.conditioner.artemis.ui.motion.Animated
import com.github.conditioner.artemis.ui.motion.MotionToken
import com.github.conditioner.artemis.ui.screen.ScreenController

class FreelookMod : ConfigurableMod(), ModDescriptor by Companion {
	val key = settings.key("key", KeyMapping.KEY_LALT, "Freelook Key")
	val toggle = settings.boolean("toggle", false, "Press to Toggle")
	val perspective =
		settings.choice("perspective", Perspective.BEHIND, "Perspective", Perspective.entries, { it.label })
	val smoothCamera = settings.boolean("smoothCamera", true, "Smooth Camera")
	val invertYaw = settings.boolean("invertYaw", false, "Invert Horizontal")
	val invertPitch = settings.boolean("invertPitch", false, "Invert Vertical")

	private var session: FreelookSession? = null
	private val distance = Animated(1.0, MotionToken.CAMERA)

	val rotation: CameraRotation?
		get() = session?.rotation

	val distanceScale: Double
		get() = if (session == null) 1.0 else distance.value

	init {
		EventManager.register(this::onKeyPress)
		EventManager.register(this::onKeyRelease)
		EventManager.register(this::onTick)
		instance = this
	}

	fun onKeyPress(event: KeyPressEvent) {
		if (event.isRepeatEvent || event.key != key.value) return
		if (session != null) stop() else if (canLook) start()
	}

	fun onKeyRelease(event: KeyReleaseEvent) {
		if (event.key == key.value && !toggle.value) stop()
	}

	fun onTick(event: TickEvent) {
		if (session == null) return
		val released = !toggle.value && !ArtemisClient.platform.input.isDown(key.value)
		if (released || !canLook) {
			stop()
		} else {
			showPerspective(perspective.value)
		}
	}

	fun turn(yaw: Float, pitch: Float): Boolean {
		val current = session ?: return false
		current.turn(if (invertYaw.value) -yaw else yaw, if (invertPitch.value) -pitch else pitch)
		return true
	}

	private val canLook: Boolean
		get() {
			val platform = ArtemisClient.platform
			return enabled.value && platform.camera.playerRotation != null &&
				platform.currentScreen == null && ScreenController.inputScreen == null
		}

	private fun start() {
		val camera = ArtemisClient.platform.camera
		val previous = camera.perspective
		session = FreelookSession(camera.playerRotation ?: return, previous)
		if (smoothCamera.value && previous == Perspective.FIRST_PERSON) {
			distance.play(START_DISTANCE, 1.0)
		} else {
			distance.snapTo(1.0)
		}
		showPerspective(perspective.value)
	}

	private fun stop() {
		val ended = session ?: return
		session = null
		showPerspective(ended.previousPerspective)
	}

	private fun showPerspective(perspective: Perspective) {
		val camera = ArtemisClient.platform.camera
		if (camera.perspective != perspective) camera.perspective = perspective
	}

	companion object : ModDescriptor {
		override val id = "Freelook"
		override val displayName = "Freelook"
		override val description = "Look around without turning your player."
		override val category = ModCategory.GAMEPLAY
		override val supportedVersions = listOf(GameVersion.ONE_EIGHT_NINE, GameVersion.ONE_TWENTY_ONE_TEN)

		private const val START_DISTANCE = 0.25

		var instance: FreelookMod? = null
			private set
	}
}
