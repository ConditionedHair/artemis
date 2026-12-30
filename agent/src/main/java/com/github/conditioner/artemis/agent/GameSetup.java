package com.github.conditioner.artemis.agent;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class GameSetup {
	private static final String LEGACY = "1.8.9";
	private static final String MODERN = "1.21.10";
	private static final List<String> SUPPORTED = Arrays.asList(LEGACY, MODERN);
	private static final Pattern VERSION_ID = Pattern.compile("\"id\"\\s*:\\s*\"([^\"]+)\"");
	private static final String FABRIC = "net/fabricmc/loader/impl/launch/knot/Knot.class";
	private static final String LAUNCH_WRAPPER = "net/minecraft/launchwrapper/Launch.class";
	private static final List<String> FORGE = Arrays.asList(
		"net/minecraftforge/fml/common/launcher/FMLTweaker.class",
		"cpw/mods/bootstraplauncher/BootstrapLauncher.class",
		"net/neoforged/fml/loading/FMLLoader.class"
	);

	private final String version;
	private final Loader loader;

	private GameSetup(String version, Loader loader) {
		this.version = version;
		this.loader = loader;
	}

	static GameSetup detect(String arguments) throws UnsupportedSetupException, IOException {
		String version = arguments == null ? "" : arguments.trim();
		if (!SUPPORTED.contains(version)) {
			throw new UnsupportedSetupException(
				"Set the Minecraft version in the launch argument: -javaagent:/path/Artemis.jar="
					+ LEGACY + " or =" + MODERN + (version.isEmpty() ? "." : ". Unsupported version: " + version)
			);
		}
		String installed = installedVersion();
		boolean matches = installed == null ? version.equals(LEGACY) : version.equals(installed);
		if (!matches) {
			throw new UnsupportedSetupException(
				"The launch argument asks for " + version + ", but the game is "
					+ (installed == null ? "an older version" : installed) + "."
			);
		}
		if (FORGE.stream().anyMatch(GameSetup::isPresent)) {
			throw new UnsupportedSetupException("Forge is not supported. Use vanilla, OptiFine on 1.8.9 or Fabric on 1.21.10.");
		}
		if (isPresent(FABRIC)) {
			if (version.equals(LEGACY)) {
				throw new UnsupportedSetupException("Fabric is supported only on " + MODERN + ".");
			}
			return new GameSetup(version, Loader.FABRIC);
		}
		return new GameSetup(version, isPresent(LAUNCH_WRAPPER) ? Loader.LAUNCH_WRAPPER : Loader.VANILLA);
	}

	String version() {
		return version;
	}

	Loader loader() {
		return loader;
	}

	List<String> jars() {
		return loader == Loader.FABRIC
			? Arrays.asList("core.jar", version + "-fabric.jar")
			: Arrays.asList("mixin.jar", "core.jar", version + ".jar");
	}

	private static boolean isPresent(String resource) {
		return ClassLoader.getSystemResource(resource) != null;
	}

	private static String installedVersion() throws IOException {
		try (InputStream input = ClassLoader.getSystemResourceAsStream("version.json")) {
			if (input == null) return null;
			ByteArrayOutputStream content = new ByteArrayOutputStream();
			byte[] buffer = new byte[1024];
			for (int count = input.read(buffer); count >= 0; count = input.read(buffer)) {
				content.write(buffer, 0, count);
			}
			Matcher id = VERSION_ID.matcher(new String(content.toByteArray(), StandardCharsets.UTF_8));
			return id.find() ? id.group(1) : null;
		}
	}

	enum Loader {
		VANILLA("vanilla"),
		LAUNCH_WRAPPER("LaunchWrapper"),
		FABRIC("Fabric");

		private final String label;

		Loader(String label) {
			this.label = label;
		}

		@Override
		public String toString() {
			return label;
		}
	}
}
