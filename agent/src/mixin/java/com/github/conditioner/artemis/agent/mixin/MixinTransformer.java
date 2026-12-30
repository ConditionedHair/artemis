package com.github.conditioner.artemis.agent.mixin;

import java.lang.instrument.ClassFileTransformer;
import java.lang.reflect.Method;
import java.security.ProtectionDomain;
import org.spongepowered.asm.launch.MixinBootstrap;
import org.spongepowered.asm.mixin.MixinEnvironment;
import org.spongepowered.asm.mixin.Mixins;
import org.spongepowered.asm.mixin.transformer.IMixinTransformer;
import org.spongepowered.asm.service.MixinService;

public final class MixinTransformer implements ClassFileTransformer {
	private static final String CONFIGURATION = "artemis.mixins.json";

	private final IMixinTransformer transformer;

	public MixinTransformer() throws ReflectiveOperationException {
		MixinBootstrap.init();
		MixinEnvironment.getDefaultEnvironment().setSide(MixinEnvironment.Side.CLIENT);
		Mixins.addConfiguration(CONFIGURATION);
		enterDefaultPhase();
		transformer = ((AgentMixinService) MixinService.getService()).createTransformer();
	}

	@Override
	public byte[] transform(
		ClassLoader loader,
		String internalName,
		Class<?> redefined,
		ProtectionDomain domain,
		byte[] bytes
	) {
		if (loader == null || internalName == null || isInfrastructure(internalName)) return null;
		try {
			String name = internalName.replace('/', '.');
			byte[] transformed = transformer.transformClassBytes(name, name, bytes);
			return transformed == bytes ? null : transformed;
		} catch (Throwable failure) {
			System.err.println("[Artemis] Could not patch " + internalName + ". Stopping the game.");
			failure.printStackTrace();
			Runtime.getRuntime().halt(1);
			return null;
		}
	}

	private static void enterDefaultPhase() throws ReflectiveOperationException {
		Method enterPhase = MixinEnvironment.class.getDeclaredMethod("gotoPhase", MixinEnvironment.Phase.class);
		enterPhase.setAccessible(true);
		enterPhase.invoke(null, MixinEnvironment.Phase.DEFAULT);
	}

	private static boolean isInfrastructure(String name) {
		return name.startsWith("org/spongepowered/") || name.startsWith("com/github/conditioner/artemis/");
	}
}
