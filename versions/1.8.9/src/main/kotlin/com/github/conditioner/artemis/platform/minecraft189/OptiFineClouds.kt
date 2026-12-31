package com.github.conditioner.artemis.platform.minecraft189

import java.lang.reflect.Field
import java.lang.reflect.Method

internal object OptiFineClouds {
	private val cloudsOff: Method? = runCatching { Class.forName("Config").getMethod("isCloudsOff") }.getOrNull()

	private val shaderPackLoaded: Field? =
		runCatching { Class.forName("net.optifine.shaders.Shaders").getField("shaderPackLoaded") }.getOrNull()

	val areReplaceable: Boolean
		get() = cloudsOff?.invoke(null) != true && shaderPackLoaded?.getBoolean(null) != true
}
