package com.github.conditioner.artemis.agent;

import java.io.IOException;
import java.io.InputStream;
import java.net.JarURLConnection;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.zip.CRC32;

final class BundledJars {
	private static final Path RUNTIME = Paths.get("Artemis", "runtime").toAbsolutePath();

	private BundledJars() {
	}

	static List<Path> extract(List<String> names) throws IOException {
		List<Path> jars = new ArrayList<>();
		for (String name : names) {
			jars.add(extract(name));
		}
		return jars;
	}

	private static Path extract(String name) throws IOException {
		URL resource = BundledJars.class.getResource("/artemis/" + name);
		if (resource == null) throw new IOException("Artemis.jar has no " + name);
		JarURLConnection connection = (JarURLConnection) resource.openConnection();
		JarEntry entry = connection.getJarEntry();
		Path target = RUNTIME.resolve(String.format("%08x-%x", entry.getCrc(), entry.getSize())).resolve(name);
		if (Files.isRegularFile(target) && isIntact(target, entry)) return target;
		Files.createDirectories(target.getParent());
		Path temporary = Files.createTempFile(target.getParent(), name, ".tmp");
		try {
			try (InputStream input = connection.getInputStream()) {
				Files.copy(input, temporary, StandardCopyOption.REPLACE_EXISTING);
			}
			Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
		} finally {
			Files.deleteIfExists(temporary);
		}
		return target;
	}

	private static boolean isIntact(Path file, JarEntry entry) throws IOException {
		if (Files.size(file) != entry.getSize()) return false;
		CRC32 checksum = new CRC32();
		checksum.update(Files.readAllBytes(file));
		return checksum.getValue() == entry.getCrc();
	}
}
