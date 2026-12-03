import groovy.json.JsonSlurper
import java.util.UUID
import java.util.zip.ZipFile

// Development only: nothing in this script is packaged in the Artemis agent.
val clientBootstrap = configurations.create("clientBootstrap")

dependencies {
    add(clientBootstrap.name, "net.minecraft:launchwrapper:1.12") { isTransitive = false }
    add(clientBootstrap.name, "org.ow2.asm:asm-debug-all:5.0.3")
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
val clientCache = layout.projectDirectory.dir(".cache/minecraft")
val clientGameDir = layout.projectDirectory.dir(".cache/client")
val clientJavaHome =
    providers
        .gradleProperty("clientJavaHome")
        .orElse(providers.environmentVariable("JAVA8_HOME"))
        .orElse(providers.gradleProperty("java8Home"))
        .orElse(if (clientOs == "osx") ".cache/jdk8-x64/Contents/Home" else ".cache/jdk8")
val optifineJar =
    providers.gradleProperty("optifineJar").orElse(".cache/optifine/OptiFine-1.8.9.jar")
val vanillaClient = providers.gradleProperty("vanillaClient").map(String::toBoolean).orElse(false)

// Import only a user-supplied JAR. OptiFine has no automatic download/redistribution path.
tasks.register("importOptiFine") {
    group = "development"
    description = "Validate and cache a local OptiFine 1.8.9 JAR supplied with -PoptifineJar."
    doLast {
        val source = file(optifineJar.get())
        check(source.isFile) {
            "Download OptiFine 1.8.9 from https://optifine.net/downloads, then run " +
                "importOptiFine -PoptifineJar=/absolute/path/to/OptiFine.jar"
        }
        ZipFile(source).use {
            check(it.getEntry("optifine/OptiFineTweaker.class") != null) {
                "The supplied JAR has no optifine.OptiFineTweaker: $source"
            }
        }
        val destination = file(".cache/optifine/OptiFine-1.8.9.jar")
        if (source.canonicalFile != destination.canonicalFile) {
            destination.parentFile.mkdirs()
            source.copyTo(destination, overwrite = true)
        }
        logger.lifecycle("Local OptiFine cached at ${destination.absolutePath}")
    }
}

val validateClientRuntime =
    tasks.register("validateClientRuntime") {
        group = "development"
        description = "Check Java 8 architecture and the locally supplied OptiFine JAR."
        doLast {
            val home = file(clientJavaHome.get())
            val java = home.resolve(if (clientOs == "windows") "bin/java.exe" else "bin/java")
            check(java.isFile) {
                "Java 8 not found at $java. Set clientJavaHome in ~/.gradle/gradle.properties " +
                    "(or JAVA8_HOME). macOS requires an Intel/x86_64 Java 8 and Rosetta on Apple Silicon."
            }
            val probe =
                providers
                    .exec {
                        commandLine(java.absolutePath, "-XshowSettings:properties", "-version")
                    }
                    .standardError
                    .asText
                    .get()
            check(Regex("java.version = 1\\.8\\.").containsMatchIn(probe)) {
                "Minecraft 1.8.9 requires Java 8: $java\n$probe"
            }
            check(Regex("os.arch = (amd64|x86_64)(\\s|$)").containsMatchIn(probe)) {
                "The development runtime uses x86_64 natives. Select an Intel/x64 Java 8, " +
                    "not ARM Java. On Apple Silicon, install Rosetta as well.\n$probe"
            }
            if (!vanillaClient.get()) {
                val optifine = file(optifineJar.get())
                check(optifine.isFile) {
                    "Supply OptiFine 1.8.9 at $optifine or set -PoptifineJar=/path/to/OptiFine.jar. " +
                        "It is not downloaded or redistributed. Use -PvanillaClient=true only for vanilla diagnostics."
                }
                ZipFile(optifine).use {
                    check(it.getEntry("optifine/OptiFineTweaker.class") != null) {
                        "The supplied JAR has no optifine.OptiFineTweaker: $optifine"
                    }
                }
            }
            logger.lifecycle("Client Java: ${java.absolutePath} (Java 8, x86_64)")
        }
    }

val prepareClientRuntime =
    tasks.register<Exec>("prepareClientRuntime") {
        group = "development"
        description = "Download checksum-verified Minecraft 1.8.9 libraries, assets and natives."
        // Always verify cached content; this does not require Java 8 or OptiFine.
        commandLine(
            providers.gradleProperty("pythonExecutable").orElse("python3").get(),
            layout.projectDirectory.file("tools/prepare_client.py").asFile.absolutePath,
            "--cache",
            clientCache.asFile.absolutePath,
            "--os",
            clientOs,
            "--arch",
            "x86_64",
        )
    }

// Serialise validation ahead of network preparation/build work when launching.
val prepareClientLaunch =
    tasks.register("prepareClientLaunch") {
        group = "development"
        description = "Build Artemis and prepare the standalone OptiFine development client."
        dependsOn(validateClientRuntime, prepareClientRuntime, "agentJar")
    }

prepareClientRuntime { mustRunAfter(validateClientRuntime, "agentJar") }

tasks.named("agentJar") { mustRunAfter(validateClientRuntime) }

val runClient =
    tasks.register<JavaExec>("runClient") {
        group = "development"
        description = "Launch Minecraft 1.8.9 directly with Artemis (no Minecraft Launcher needed)."
        dependsOn(prepareClientLaunch)
        mainClass = "net.minecraft.launchwrapper.Launch"
        maxHeapSize = "2G"
        debugOptions { host = "127.0.0.1" }
        workingDir(clientGameDir)
        setExecutable(
            file(clientJavaHome.get())
                .resolve(if (clientOs == "windows") "bin/java.exe" else "bin/java")
                .absolutePath
        )
        doFirst {
            @Suppress("UNCHECKED_CAST")
            val runtime =
                JsonSlurper().parse(clientCache.file("runtime.json").asFile) as Map<String, Any>
            val jars = (runtime.getValue("classpath") as List<*>).map { file(it as String) }
            classpath = files(jars) + clientBootstrap
            if (vanillaClient.get()) {
                mainClass = "net.minecraft.client.main.Main"
            } else {
                classpath += files(file(optifineJar.get()))
            }
            clientGameDir.asFile.mkdirs()
            val username = providers.gradleProperty("clientUsername").orElse("ArtemisDev").get()
            require(Regex("[A-Za-z0-9_]{1,16}").matches(username)) {
                "clientUsername must be 1–16 letters, digits or underscores"
            }
            val uuid = UUID.nameUUIDFromBytes("OfflinePlayer:$username".toByteArray(Charsets.UTF_8))
            setArgs(
                listOf(
                    "--username",
                    username,
                    "--version",
                    "1.8.9",
                    "--gameDir",
                    clientGameDir.asFile.absolutePath,
                    "--assetsDir",
                    runtime.getValue("assets").toString(),
                    "--assetIndex",
                    runtime.getValue("assetIndex").toString(),
                    "--uuid",
                    uuid.toString(),
                    "--accessToken",
                    "0",
                    "--userProperties",
                    "{}",
                    "--userType",
                    "legacy",
                ) +
                    if (vanillaClient.get()) emptyList()
                    else listOf("--tweakClass", "optifine.OptiFineTweaker")
            )
            jvmArgs(
                "-javaagent:${layout.buildDirectory.file("libs/Artemis.jar").get().asFile.absolutePath}=1.8.9,null",
                "-Djava.library.path=${runtime.getValue("natives")}",
                "-Dorg.lwjgl.librarypath=${runtime.getValue("natives")}",
                "-Dlog4j.configurationFile=${runtime.getValue("loggingConfig")}",
                "-Dlog4j2.formatMsgNoLookups=true",
            )
            // LWJGL 2 manages Cocoa itself. Do not add LWJGL 3's -XstartOnFirstThread flag.
            logger.lifecycle("Launching standalone client in ${clientGameDir.asFile}")
        }
    }

// CLI alternative: ./gradlew runClient --debug-jvm, then attach localhost:5005.
