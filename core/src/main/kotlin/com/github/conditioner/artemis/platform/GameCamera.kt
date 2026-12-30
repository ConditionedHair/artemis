package com.github.conditioner.artemis.platform

interface GameCamera {
	val playerRotation: CameraRotation?

	var perspective: Perspective
}

data class CameraRotation(val yaw: Float, val pitch: Float)

enum class Perspective(val label: String) {
	FIRST_PERSON("First Person"),
	BEHIND("Behind"),
	FRONT("Front"),
}
