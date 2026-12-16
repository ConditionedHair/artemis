package com.github.conditioner.artemis.launch

import com.github.conditioner.artemis.injection.InjectionEngine
import com.github.conditioner.artemis.platform.minecraft189.injector.hookSymbols
import com.github.conditioner.artemis.platform.minecraft189.injector.injectors
import net.minecraft.launchwrapper.IClassTransformer

/** Game-loader adapter. It never loads a Minecraft class to inspect or patch it. */
class ArtemisClassTransformer : IClassTransformer {
	private val engine = InjectionEngine(injectors, hookSymbols)

	override fun transform(name: String?, transformedName: String?, basicClass: ByteArray?): ByteArray? =
		if (name == null || basicClass == null) basicClass else engine.apply(name, basicClass)
}
