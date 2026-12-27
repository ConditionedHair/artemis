import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.OutputStream
import java.nio.file.Files
import java.nio.file.attribute.PosixFileAttributeView
import java.nio.file.attribute.PosixFilePermissions
import java.security.MessageDigest
import java.util.UUID

val devLoginVersion = providers.gradleProperty("DEVLOGIN_VERSION").get()
val devLoginSha256 = providers.gradleProperty("DEVLOGIN_SHA256").get()
val loginModes = setOf("offline", "microsoft")
val loginMode = providers.gradleProperty("clientLogin").orElse("offline").get()
require(loginMode in loginModes) {
	"clientLogin must be ${loginModes.joinToString(" or ")}, not '$loginMode'"
}

val clientLogin = configurations.create("clientLogin") { isTransitive = false }

fun restrictToOwner(directory: File) {
	val path = Files.createDirectories(directory.toPath())
	Files
		.getFileAttributeView(path, PosixFileAttributeView::class.java)
		?.setPermissions(PosixFilePermissions.fromString("rwx------"))
}

fun sha256(file: File): String =
	MessageDigest.getInstance("SHA-256").digest(file.readBytes()).joinToString("") { "%02x".format(it) }

fun openSignInPage() {
	val page = "https://www.microsoft.com/link"
	val os = System.getProperty("os.name").lowercase()
	val command =
		when {
			"mac" in os -> listOf("open", page)
			"win" in os -> listOf("rundll32", "url.dll,FileProtocolHandler", page)
			else -> listOf("xdg-open", page)
		}
	try {
		ProcessBuilder(command)
			.redirectOutput(ProcessBuilder.Redirect.DISCARD)
			.redirectError(ProcessBuilder.Redirect.DISCARD)
			.start()
		logger.lifecycle("Opening $page in your browser. The game starts after you enter the code above.")
	} catch (_: IOException) {
		logger.warn("Could not open a browser. Open $page yourself and enter the code above.")
	}
}

class SignInPromptWatcher(private val console: OutputStream, private val onPrompt: () -> Unit) : OutputStream() {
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
		val isPrompt = line.toString("UTF-8").startsWith("[DevLogin]: To sign in")
		line.reset()
		if (isPrompt && !prompted) {
			prompted = true
			console.flush()
			onPrompt()
		}
	}
}

tasks.named<JavaExec>("runClient") {
	doFirst {
		val username = providers.gradleProperty("clientUsername").orElse("ArtemisDev").get()
		require(Regex("[A-Za-z0-9_]{1,16}").matches(username)) {
			"clientUsername must be 1–16 letters, digits or underscores, not '$username'"
		}
		val uuid = UUID.nameUUIDFromBytes("OfflinePlayer:$username".toByteArray(Charsets.UTF_8))
		args("--username", username, "--uuid", uuid.toString(), "--accessToken", "0")
	}
}

if (loginMode == "microsoft") {
	repositories {
		maven("https://maven.covers1624.net") { content { includeModule("net.covers1624", "DevLogin") } }
	}
	dependencies { add(clientLogin.name, "net.covers1624:DevLogin:$devLoginVersion") }

	tasks.named<JavaExec>("runClient") {
		val gameMainClass = mainClass.get()
		mainClass = "net.covers1624.devlogin.DevLogin"
		systemProperty("devlogin.launch_target", gameMainClass)
		systemProperty(
			"devlogin.launch_profile",
			providers.gradleProperty("clientProfile").orElse("default").get(),
		)
		doFirst {
			val actual = sha256(clientLogin.singleFile)
			check(actual == devLoginSha256) { "DevLogin checksum mismatch: expected $devLoginSha256, got $actual" }
			restrictToOwner(File(System.getProperty("user.home"), ".devlogin"))
			standardOutput = SignInPromptWatcher(System.out, ::openSignInPage)
		}
	}
}
