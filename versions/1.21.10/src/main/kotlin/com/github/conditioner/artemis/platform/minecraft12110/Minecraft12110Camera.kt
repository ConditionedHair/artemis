package com.github.conditioner.artemis.platform.minecraft12110

import com.github.conditioner.artemis.platform.CameraSample
import net.minecraft.client.Minecraft
import org.joml.Matrix4f
import org.joml.Quaternionf

internal object Minecraft12110Camera {
	private var sample: CameraSample? = null

	fun capture(projection: Matrix4f) {
		val camera = Minecraft.getInstance().gameRenderer.mainCamera
		val position = camera.position
		val matrix = Matrix4f(projection).rotate(Quaternionf(camera.rotation()).conjugate())
		sample = CameraSample(position.x, position.y, position.z, matrix.get(FloatArray(16)))
	}

	fun sample(): CameraSample? = sample.takeIf { Minecraft.getInstance().level != null }
}
