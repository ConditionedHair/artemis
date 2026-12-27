package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.platform.CameraSample
import net.minecraft.client.Minecraft
import org.lwjgl.BufferUtils
import org.lwjgl.opengl.GL11
import org.lwjgl.util.vector.Matrix4f

internal object Minecraft189Camera {
	private val values = BufferUtils.createFloatBuffer(16)
	private val view = Matrix4f()
	private val projection = Matrix4f()
	private var captured = false

	fun capture() {
		read(GL11.GL_MODELVIEW_MATRIX, view)
		read(GL11.GL_PROJECTION_MATRIX, projection)
		captured = true
	}

	fun sample(): CameraSample? {
		val client = Minecraft.getMinecraft()
		if (!captured || client.theWorld == null) return null
		val viewer = client.renderManager
		values.clear()
		Matrix4f.mul(projection, view, null).store(values)
		values.flip()
		return CameraSample(viewer.viewerPosX, viewer.viewerPosY, viewer.viewerPosZ, FloatArray(16).also { values.get(it) })
	}

	private fun read(name: Int, target: Matrix4f) {
		values.clear()
		GL11.glGetFloat(name, values)
		target.load(values)
	}
}
