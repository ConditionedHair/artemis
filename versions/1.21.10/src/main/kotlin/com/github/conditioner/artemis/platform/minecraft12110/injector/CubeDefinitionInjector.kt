package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.injection.At
import com.github.conditioner.artemis.injection.Effect
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Inject
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.platform.minecraft12110.SkinLayerCube
import net.minecraft.client.model.geom.ModelPart

@Hook("net/minecraft/client/model/geom/builders/CubeDefinition")
internal object CubeDefinitionInjector : Injector() {
	@JvmStatic
	@Inject("bake", "(II)Lnet/minecraft/client/model/geom/ModelPart\$Cube;", At("RETURN"), Effect.REPLACE_RESULT)
	fun skinLayerCube(vanilla: Any): Any = SkinLayerCube.replacing(vanilla as ModelPart.Cube)
}
