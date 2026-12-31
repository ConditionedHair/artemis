package com.github.conditioner.artemis.mod.impl.volumetricclouds

enum class CloudShader(private val body: String, private val stage: String) {
	PUFF_VERTEX("puff", "vsh"),
	PUFF_FRAGMENT("puff", "fsh"),
	SCREEN_VERTEX("screen", "vsh"),
	SCREEN_FRAGMENT("screen", "fsh");

	fun source(language: Language): String = read("${language.header}.$stage") + read("$body.$stage")

	enum class Language(internal val header: String) {
		GLSL_120("glsl120"),
		GLSL_330("glsl330"),
	}

	private companion object {
		fun read(name: String): String =
			checkNotNull(CloudShader::class.java.getResourceAsStream("/clouds/$name")) { "Missing cloud shader: $name" }
				.bufferedReader()
				.use { it.readText() }
	}
}
