package com.github.conditioner.artemis.agent;

import java.io.File;
import java.io.IOException;
import java.lang.instrument.ClassFileTransformer;
import java.lang.instrument.Instrumentation;
import java.nio.file.Path;
import java.util.List;
import java.util.jar.JarFile;
import java.util.stream.Collectors;

public final class ArtemisAgent {
	private static final String MIXIN_TRANSFORMER = "com.github.conditioner.artemis.agent.mixin.MixinTransformer";
	private static final String FABRIC_MODS = "fabric.addMods";

	private ArtemisAgent() {
	}

	public static void premain(String arguments, Instrumentation instrumentation) {
		try {
			start(GameSetup.detect(arguments), instrumentation);
		} catch (UnsupportedSetupException failure) {
			System.err.println("[Artemis] " + failure.getMessage());
			System.exit(1);
		} catch (Throwable failure) {
			System.err.println("[Artemis] Could not start.");
			failure.printStackTrace();
			System.exit(1);
		}
	}

	private static void start(GameSetup setup, Instrumentation instrumentation)
		throws IOException, ReflectiveOperationException {
		List<Path> jars = BundledJars.extract(setup.jars());
		System.out.println("[Artemis] Starting Minecraft " + setup.version() + " (" + setup.loader() + ")");
		if (setup.loader() == GameSetup.Loader.FABRIC) {
			addFabricMods(jars);
			return;
		}
		for (Path jar : jars) {
			instrumentation.appendToSystemClassLoaderSearch(new JarFile(jar.toFile()));
		}
		instrumentation.addTransformer(
			(ClassFileTransformer) Class.forName(MIXIN_TRANSFORMER, true, ClassLoader.getSystemClassLoader())
				.getDeclaredConstructor()
				.newInstance()
		);
	}

	private static void addFabricMods(List<Path> jars) {
		String mods = jars.stream().map(Path::toString).collect(Collectors.joining(File.pathSeparator));
		String existing = System.getProperty(FABRIC_MODS);
		System.setProperty(FABRIC_MODS, existing == null ? mods : existing + File.pathSeparator + mods);
	}
}
