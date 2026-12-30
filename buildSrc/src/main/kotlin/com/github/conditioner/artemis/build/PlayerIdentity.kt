package com.github.conditioner.artemis.build

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.nio.file.Files
import java.nio.file.attribute.PosixFileAttributeView
import java.nio.file.attribute.PosixFilePermissions
import java.util.UUID
import org.gradle.api.artifacts.Configuration
import org.gradle.api.logging.Logger
import org.gradle.api.tasks.JavaExec
import org.gradle.process.CommandLineArgumentProvider

const val DEV_LOGIN = "net.covers1624:DevLogin:0.1.0.5"
private const val DEV_LOGIN_SHA256 = "dfb3379a190c57c9601f34adc5bcb01c7d3298ffa02c97f1b26428c9301bbf86"
private const val SIGN_IN_PAGE = "https://www.microsoft.com/link"

internal fun JavaExec.playOffline() {
	val username = project.providers.gradleProperty("clientUsername").orElse("ArtemisDev")
	argumentProviders.add(
		CommandLineArgumentProvider {
			val name = username.get()
			require(Regex("[A-Za-z0-9_]{1,16}").matches(name)) {
				"clientUsername must be 1–16 letters, digits or underscores, not '$name'"
			}
			val uuid = UUID.nameUUIDFromBytes("OfflinePlayer:$name".toByteArray())
			listOf("--username", name, "--uuid", uuid.toString(), "--accessToken", "0")
		},
	)
}

internal fun JavaExec.signInWithMicrosoft(devLogin: Configuration) {
	playOffline()
	classpath(devLogin)
	systemProperty("devlogin.launch_target", mainClass.get())
	systemProperty("devlogin.launch_profile", project.providers.gradleProperty("clientProfile").getOrElse("default"))
	mainClass.set("net.covers1624.devlogin.DevLogin")
	doFirst {
		val actual = checksum(devLogin.singleFile)
		check(actual == DEV_LOGIN_SHA256) { "DevLogin checksum mismatch: expected $DEV_LOGIN_SHA256, got $actual" }
		restrictToOwner(File(System.getProperty("user.home"), ".devlogin"))
		standardOutput = SignInPromptWatcher(System.out) { openSignInPage(logger) }
	}
}

private fun restrictToOwner(directory: File) {
	val path = Files.createDirectories(directory.toPath())
	Files
		.getFileAttributeView(path, PosixFileAttributeView::class.java)
		?.setPermissions(PosixFilePermissions.fromString("rwx------"))
}

private fun openSignInPage(logger: Logger) {
	val os = System.getProperty("os.name").lowercase()
	val command =
		when {
			"mac" in os -> listOf("open", SIGN_IN_PAGE)
			"win" in os -> listOf("rundll32", "url.dll,FileProtocolHandler", SIGN_IN_PAGE)
			else -> listOf("xdg-open", SIGN_IN_PAGE)
		}
	try {
		ProcessBuilder(command)
			.redirectOutput(ProcessBuilder.Redirect.DISCARD)
			.redirectError(ProcessBuilder.Redirect.DISCARD)
			.start()
		logger.lifecycle("Opening $SIGN_IN_PAGE in your browser. The game starts after you enter the code above.")
	} catch (_: IOException) {
		logger.warn("Could not open a browser. Open $SIGN_IN_PAGE yourself and enter the code above.")
	}
}

private class SignInPromptWatcher(private val console: OutputStream, private val onPrompt: () -> Unit) : OutputStream() {
	private val line = ByteArrayOutputStream()
	private var prompted = false

	override fun write(byte: Int) = write(byteArrayOf(byte.toByte()), 0, 1)

	override fun write(bytes: ByteArray, offset: Int, length: Int) {
		console.write(bytes, offset, length)
		if (!prompted) (offset until offset + length).forEach { inspect(bytes[it]) }
	}

	override fun flush() = console.flush()

	private fun inspect(byte: Byte) {
		if (byte != '\n'.code.toByte()) return line.write(byte.toInt())
		val isPrompt = line.toString(Charsets.UTF_8).startsWith("[DevLogin]: To sign in")
		line.reset()
		if (isPrompt && !prompted) {
			prompted = true
			console.flush()
			onPrompt()
		}
	}
}
