package com.github.conditioner.artemis.launcher

import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.attribute.PosixFileAttributeView
import java.nio.file.attribute.PosixFilePermissions

class LauncherFiles(val root: Path) {
	val cache: Path = root.resolve(".cache/launcher")
	val browserProfile: Path = cache.resolve("window")
	val pendingSignIn: Path = cache.resolve("sign-in")
	val preferences: Path = cache.resolve("preferences.json")
	val accounts: Path =
		System.getProperty("devlogin.storage")?.let(Path::of) ?: Path.of(System.getProperty("user.home"), ".devlogin")

	fun launchLog(version: String): Path = cache.resolve("launch-$version.log")
}

fun restrictToOwner(directory: Path): Path {
	Files.createDirectories(directory)
	Files.getFileAttributeView(directory, PosixFileAttributeView::class.java)
		?.setPermissions(PosixFilePermissions.fromString("rwx------"))
	return directory
}

fun replaceFile(file: Path, content: String) {
	Files.createDirectories(file.parent)
	val pending = Files.createTempFile(file.parent, ".artemis-launcher-", ".tmp")
	try {
		Files.writeString(pending, content)
		try {
			Files.move(pending, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
		} catch (_: AtomicMoveNotSupportedException) {
			Files.move(pending, file, StandardCopyOption.REPLACE_EXISTING)
		}
	} finally {
		Files.deleteIfExists(pending)
	}
}
