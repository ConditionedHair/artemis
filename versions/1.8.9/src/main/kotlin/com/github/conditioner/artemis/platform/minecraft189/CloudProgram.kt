package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.mod.impl.volumetricclouds.CloudShader
import java.nio.FloatBuffer
import org.lwjgl.BufferUtils
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL20

internal class CloudProgram(vertex: CloudShader, fragment: CloudShader) {
	private val program = GL20.glCreateProgram()
	private val locations = HashMap<String, Int>()
	private val values = BufferUtils.createFloatBuffer(LARGEST_UNIFORM)

	init {
		val stages = listOf(compile(vertex, GL20.GL_VERTEX_SHADER), compile(fragment, GL20.GL_FRAGMENT_SHADER))
		stages.forEach { GL20.glAttachShader(program, it) }
		GL20.glLinkProgram(program)
		stages.forEach(GL20::glDeleteShader)
		check(GL20.glGetProgrami(program, GL20.GL_LINK_STATUS) == GL11.GL_TRUE) {
			"Could not link the cloud shaders: ${GL20.glGetProgramInfoLog(program, LOG_LENGTH)}"
		}
	}

	fun use() = GL20.glUseProgram(program)

	fun sampler(name: String, unit: Int) = GL20.glUniform1i(location(name), unit)

	fun vectors(name: String, vectors: FloatArray) = GL20.glUniform4(location(name), filled(vectors))

	private fun filled(vectors: FloatArray): FloatBuffer {
		values.clear()
		values.put(vectors)
		values.flip()
		return values
	}

	private fun location(name: String): Int = locations.getOrPut(name) { GL20.glGetUniformLocation(program, name) }

	private fun compile(shader: CloudShader, stage: Int): Int {
		val id = GL20.glCreateShader(stage)
		GL20.glShaderSource(id, shader.source(CloudShader.Language.GLSL_120))
		GL20.glCompileShader(id)
		check(GL20.glGetShaderi(id, GL20.GL_COMPILE_STATUS) == GL11.GL_TRUE) {
			"Could not compile $shader: ${GL20.glGetShaderInfoLog(id, LOG_LENGTH)}"
		}
		return id
	}

	private companion object {
		const val LARGEST_UNIFORM = 64
		const val LOG_LENGTH = 4096
	}
}
