import groovy.json.JsonSlurper

val clientBootstrap = configurations.create("clientBootstrap")
val clientPylon = configurations.create("clientPylon")

dependencies {
	add(clientBootstrap.name, "net.minecraft:launchwrapper:1.12") { isTransitive = false }
	add(clientBootstrap.name, "org.ow2.asm:asm-debug-all:5.0.3")
	add(clientPylon.name, "pl.tomgirl:pylon:0.3.3") { isTransitive = false }
}

val clientOs =
	System.getProperty("os.name").lowercase().let {
		when {
			it.contains("mac") -> "osx"
			it.contains("win") -> "windows"
			it.contains("linux") -> "linux"
			else -> throw GradleException("Unsupported Minecraft development OS: $it")
		}
	}
val clientCache = rootProject.layout.projectDirectory.dir(".cache/minecraft")
val clientGameDir = rootProject.layout.projectDirectory.dir(".cache/client")
fun defaultClientJavaHome(): String {
	if (clientOs != "osx") return ".cache/jdk8"
	val arm64Home = ".cache/jdk8-arm64/Contents/Home"
	val hostIsArm64 = System.getProperty("os.arch") in setOf("aarch64", "arm64")
	return if (hostIsArm64 && rootProject.file("$arm64Home/bin/java").isFile) arm64Home
	else ".cache/jdk8-x64/Contents/Home"
}

val clientJavaHome =
	providers
		.gradleProperty("clientJavaHome")
		.orElse(providers.environmentVariable("JAVA8_HOME"))
		.orElse(providers.gradleProperty("java8Home"))
		.orElse(defaultClientJavaHome())
val clientJava =
	clientJavaHome.map {
		rootProject.file(it).resolve(if (clientOs == "windows") "bin/java.exe" else "bin/java")
	}
val supportedClientArchitectures =
	if (clientOs == "osx") setOf("x86_64", "aarch64") else setOf("x86_64")

fun javaProperties(java: File): String =
	providers
		.exec { commandLine(java.absolutePath, "-XshowSettings:properties", "-version") }
		.standardError
		.asText
		.get()

fun javaArchitecture(properties: String): String? =
	Regex("os.arch = (\\S+)").find(properties)?.groupValues?.get(1)?.let {
		when (it) {
			"amd64",
			"x86_64" -> "x86_64"
			"aarch64",
			"arm64" -> "aarch64"
			else -> it
		}
	}

val validateClientRuntime =
	tasks.register("validateClientRuntime") {
		group = "development"
		description = "Check that the client Java is a Java 8 whose architecture Pylon supports."
		doLast {
			val java = clientJava.get()
			check(java.isFile) {
				"Java 8 not found at $java. Set clientJavaHome in ~/.gradle/gradle.properties " +
					"(or JAVA8_HOME). macOS accepts an arm64 or x86_64 Java 8; other systems need x86_64."
			}
			val probe = javaProperties(java)
			check(Regex("java.version = 1\\.8\\.").containsMatchIn(probe)) {
				"Minecraft 1.8.9 requires Java 8: $java\n$probe"
			}
			val architecture = javaArchitecture(probe)
			check(architecture in supportedClientArchitectures) {
				"Java 8 at $java is $architecture. The $clientOs development runtime supports " +
					"${supportedClientArchitectures.joinToString(" or ")} Java 8.\n$probe"
			}
			logger.lifecycle("Client Java: ${java.absolutePath} (Java 8, $architecture)")
		}
	}

val prepareClientRuntime =
	tasks.register<Exec>("prepareClientRuntime") {
		group = "development"
		description = "Download checksum-verified Minecraft 1.8.9 libraries, assets and natives."
		doFirst {
			val java = clientJava.get()
			val architecture =
				java
					.takeIf { it.isFile }
					?.let { javaArchitecture(javaProperties(it)) }
					?.takeIf { it in supportedClientArchitectures } ?: "x86_64"
			commandLine(
				providers.gradleProperty("pythonExecutable").orElse("python3").get(),
				rootProject.layout.projectDirectory.file("tools/prepare_client.py").asFile.absolutePath,
				"--cache",
				clientCache.asFile.absolutePath,
				"--os",
				clientOs,
				"--arch",
				architecture,
			)
		}
	}

val prepareClientLaunch =
	tasks.register("prepareClientLaunch") {
		group = "development"
		description = "Build Artemis and prepare the standalone development client."
		dependsOn(validateClientRuntime, prepareClientRuntime, "clientJar")
	}

prepareClientRuntime { mustRunAfter(validateClientRuntime, "clientJar") }

tasks.named("clientJar") { mustRunAfter(validateClientRuntime) }

fun tokenSafeLogging(vanillaConfig: File): File {
	val vanilla = vanillaConfig.readText()
	val filters = "<filters>"
	check(filters in vanilla) { "Cannot hide the session token: no $filters in $vanillaConfig" }
	val sessionFilter =
		"""<RegexFilter regex="(?s).*Session ID is.*" onMatch="DENY" onMismatch="NEUTRAL"/>"""
	return layout.buildDirectory.file("client/log4j2.xml").get().asFile.apply {
		parentFile.mkdirs()
		writeText(vanilla.replace(filters, filters + sessionFilter))
	}
}

tasks.register<JavaExec>("runClient") {
	group = "development"
	description = "Launch Minecraft 1.8.9 directly with Artemis (no Minecraft Launcher needed)."
	dependsOn(prepareClientLaunch)
	mainClass = "net.minecraft.launchwrapper.Launch"
	maxHeapSize = "2G"
	debugOptions { host = "127.0.0.1" }
	workingDir(clientGameDir)
	setExecutable(clientJava.get().absolutePath)
	doFirst {
		@Suppress("UNCHECKED_CAST")
		val runtime =
			JsonSlurper().parse(clientCache.file("runtime.json").asFile) as Map<String, Any>
		val jars =
			(runtime.getValue("classpath") as List<*>)
				.map { file(it as String) }
				.filterNot { it.invariantSeparatorsPath.contains("/org/lwjgl/lwjgl/") }
		val pylon = clientPylon.singleFile
		val artemisJar = rootProject.layout.buildDirectory.file("libs/Artemis.jar")
		classpath = files(jars, pylon, artemisJar) + clientBootstrap + configurations["clientLogin"]
		clientGameDir.asFile.mkdirs()
		args(
			"--version", "1.8.9",
			"--gameDir", clientGameDir.asFile.absolutePath,
			"--assetsDir", runtime.getValue("assets").toString(),
			"--assetIndex", runtime.getValue("assetIndex").toString(),
			"--userProperties", "{}",
			"--userType", "legacy",
			"--tweakClass", "com.github.conditioner.artemis.launch.ArtemisTweaker",
		)
		jvmArgs(
			"-javaagent:${pylon.absolutePath}",
			"-Dpylon.fullscreen=borderless",
			"-Dpylon.highDpi=${providers.gradleProperty("clientHighDpi").orElse("true").get()}",
			"-Dlog4j.configurationFile=${tokenSafeLogging(file(runtime.getValue("loggingConfig")))}",
			"-Dlog4j2.formatMsgNoLookups=true",
		)
		logger.lifecycle("Launching standalone client in ${clientGameDir.asFile}")
	}
}

apply(from = rootProject.file("gradle/client-login.gradle.kts"))
