package com.github.conditioner.artemis.build

import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.io.OutputStream
import java.net.URI
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.security.DigestInputStream
import java.security.MessageDigest
import org.gradle.api.GradleException

private const val DOWNLOAD_ATTEMPTS = 5
private const val TIMEOUT_MILLIS = 30_000

fun downloadVerified(address: String, target: File, digest: String, algorithm: String = "SHA-256"): File {
	require(address.startsWith("https://")) { "Downloads must use HTTPS: $address" }
	if (target.isFile && checksum(target, algorithm) == digest) return target
	val directory = Files.createDirectories(target.toPath().parent)
	val temporary = Files.createTempFile(directory, ".download", null)
	try {
		fetchWithRetries(address, temporary)
		val actual = checksum(temporary.toFile(), algorithm)
		if (actual != digest) throw GradleException("Checksum mismatch for $address: expected $digest, got $actual")
		Files.move(temporary, target.toPath(), StandardCopyOption.REPLACE_EXISTING)
	} finally {
		Files.deleteIfExists(temporary)
	}
	return target
}

fun checksum(file: File, algorithm: String = "SHA-256"): String {
	val digest = MessageDigest.getInstance(algorithm)
	DigestInputStream(file.inputStream(), digest).use { it.copyTo(OutputStream.nullOutputStream()) }
	return digest.digest().joinToString("") { "%02x".format(it) }
}

private fun fetchWithRetries(address: String, target: Path) {
	repeat(DOWNLOAD_ATTEMPTS) { attempt ->
		try {
			return fetch(address, target)
		} catch (failure: IOException) {
			if (failure is FileNotFoundException || attempt == DOWNLOAD_ATTEMPTS - 1) throw failure
			Thread.sleep(1000L shl attempt)
		}
	}
}

private fun fetch(address: String, target: Path) {
	val connection = URI(address).toURL().openConnection()
	connection.connectTimeout = TIMEOUT_MILLIS
	connection.readTimeout = TIMEOUT_MILLIS
	connection.getInputStream().use { Files.copy(it, target, StandardCopyOption.REPLACE_EXISTING) }
}
