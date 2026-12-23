import groovy.json.JsonSlurper

val clientCache = rootProject.layout.projectDirectory.dir(".cache/vanilla12110")
val clientGameDir = clientCache.dir("dev-game")
val clientRuntime = clientCache.dir("dev-runtime")
val descriptor = clientCache.file("1.21.10.json").asFile
val patchedClient = layout.buildDirectory.file("minecraft/artemis-1.21.10.jar")

val prepareClientRuntime =
	tasks.register<Exec>("prepareClientRuntime") {
		group = "development"
		description = "Download checksum-verified Minecraft 1.21.10 libraries, assets and natives."
		dependsOn("downloadMinecraft")
		workingDir = rootDir
		commandLine(
			providers.gradleProperty("pythonExecutable").orElse("python3").get(),
			"tools/prepare_12110_runtime.py",
			descriptor,
			clientRuntime.asFile,
			System.getProperty("os.arch"),
		)
	}

tasks.register<JavaExec>("runClient") {
	group = "development"
	description = "Launch the patched vanilla 1.21.10 development client."
	dependsOn("patchedClient", prepareClientRuntime)
	mainClass = "net.minecraft.client.main.Main"
	workingDir(clientGameDir)
	if (System.getProperty("os.name").startsWith("Mac")) jvmArgs("-XstartOnFirstThread")
	doFirst {
		clientGameDir.asFile.mkdirs()
		val libraries = clientRuntime.file("classpath.txt").asFile.readLines().filter { it.isNotBlank() }
		classpath = files(patchedClient, libraries) + configurations["clientLogin"]
		val metadata = JsonSlurper().parse(descriptor) as Map<*, *>
		args(
			"--version", "artemis-1.21.10",
			"--versionType", "Artemis dev",
			"--gameDir", clientGameDir.asFile,
			"--assetsDir", clientRuntime.dir("assets").asFile,
			"--assetIndex", (metadata["assetIndex"] as Map<*, *>)["id"] as String,
		)
	}
}

tasks.register<Exec>("installClientProfile") {
	group = "development"
	description = "Install the local patched version into an explicit Minecraft launcher directory."
	dependsOn("patchedClient")
	workingDir = rootDir
	val minecraftDir = providers.gradleProperty("minecraftDir")
	doFirst {
		commandLine(
			"python3",
			"tools/install_12110_profile.py",
			"--minecraft-dir",
			minecraftDir.orNull ?: error("Specify -PminecraftDir=/absolute/path/to/.minecraft"),
			"--version-json",
			descriptor,
			"--patched-jar",
			patchedClient.get().asFile,
		)
	}
}

apply(from = rootProject.file("gradle/client-login.gradle.kts"))
