package com.github.conditioner.artemis.agent.audit;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.spongepowered.asm.mixin.transformer.Config;

public final class MixinAudit {
	private static final String CONFIGURATION = "artemis.mixins.json";
	private static final String GAME = "net.minecraft.client.main.Main";
	private static final String HANDLER = "artemis$";

	private MixinAudit() {
	}

	public static void main(String[] arguments) {
		run(ClassLoader.getSystemClassLoader());
	}

	public static void run(ClassLoader game) {
		try {
			Class.forName(GAME, false, game);
			Set<String> targets = targets();
			if (targets.isEmpty()) throw new IllegalStateException("No mixin targets were registered");
			for (String target : targets) {
				check(Class.forName(target, false, game));
			}
			System.out.println("[Artemis] Applied mixins to all " + targets.size() + " target classes");
			Runtime.getRuntime().halt(0);
		} catch (Throwable failure) {
			failure.printStackTrace();
			Runtime.getRuntime().halt(1);
		}
	}

	private static Set<String> targets() throws ReflectiveOperationException {
		Field registered = Config.class.getDeclaredField("allConfigs");
		registered.setAccessible(true);
		Config configuration = (Config) ((Map<?, ?>) registered.get(null)).get(CONFIGURATION);
		return new TreeSet<>(configuration.getConfig().getTargets());
	}

	private static void check(Class<?> target) {
		boolean patched = Arrays.stream(target.getDeclaredMethods()).anyMatch(method -> method.getName().contains(HANDLER));
		if (!patched) throw new IllegalStateException("No mixin was applied to " + target.getName());
	}
}
