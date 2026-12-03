import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar
import java.net.URI
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import org.jetbrains.kotlin.gradle.dsl.JvmDefaultMode
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    kotlin("jvm") version "2.4.21"
    id("com.gradleup.shadow") version "9.6.1"
}

group = "com.github.conditioner"

version = "1.0.0"

repositories {
    mavenCentral()
    maven("https://libraries.minecraft.net")
}

val remapper = configurations.create("remapper")
val kotlinFormatter = configurations.create("kotlinFormatter")
val decompiler = configurations.create("decompiler")
val smoke = sourceSets.create("smoke")
val gameCache = layout.projectDirectory.dir(".cache/minecraft")
val originalClient = gameCache.file("client-1.8.9.jar").asFile
val namedClient = gameCache.file("client-1.8.9-mcp.jar").asFile
val mappingFile = gameCache.file("obf-to-mcp.srg").asFile

// Development inputs only. Mojang classes and game libraries are never packaged.
dependencies {
    implementation("org.ow2.asm:asm:9.11.1")
    implementation("org.ow2.asm:asm-tree:9.11.1")
    implementation("org.ow2.asm:asm-commons:9.11.1")
    implementation("com.cedarsoftware:json-io:4.118.0")
    compileOnly(files(namedClient))
    compileOnly("com.google.code.gson:gson:2.15.0")
    compileOnly("com.google.guava:guava:33.8.0-jre")
    // These versions are the game's native/authentication ABI, not bundled agent libraries.
    compileOnly("com.mojang:authlib:1.5.21")
    compileOnly("org.lwjgl.lwjgl:lwjgl:2.9.3")
    compileOnly("org.lwjgl.lwjgl:lwjgl_util:2.9.3")
    remapper("net.md-5:SpecialSource:1.11.6")
    kotlinFormatter("com.facebook:ktfmt:0.64")
    decompiler("org.vineflower:vineflower:1.11.2")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.ow2.asm:asm-util:9.11.1")
}

java {
    sourceCompatibility = JavaVersion.VERSION_1_8
    targetCompatibility = JavaVersion.VERSION_1_8
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_1_8
        jvmDefault = JvmDefaultMode.ENABLE
        // Also restrict JDK API usage, not just the generated class-file version.
        freeCompilerArgs.add("-Xjdk-release=8")
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.release = 8
    options.encoding = "UTF-8"
}

fun download(address: String, target: File, digest: String, algorithm: String) {
    fun checksum(file: File) =
        MessageDigest.getInstance(algorithm).digest(file.readBytes()).joinToString("") {
            "%02x".format(it)
        }
    if (target.exists() && checksum(target) == digest) return
    target.parentFile.mkdirs()
    val temporary = File(target.path + ".download")
    URI(address).toURL().openStream().use { input ->
        temporary.outputStream().use(input::copyTo)
    }
    if (checksum(temporary) != digest) {
        temporary.delete()
        throw GradleException("Checksum mismatch downloading $address")
    }
    Files.move(temporary.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
}

val prepareMappings =
    tasks.register("prepareMappings") {
        group = "development"
        description = "Download MCP 1.8.9/stable 22 mappings and generate the named SRG mapping."
        inputs.property("srgSha256", providers.gradleProperty("MCP_SRG_SHA256"))
        inputs.property("namesSha256", providers.gradleProperty("MCP_NAMES_SHA256"))
        outputs.file(mappingFile)
        doLast {
            val srg = gameCache.file("mcp-1.8.9-srg.zip").asFile
            val names = gameCache.file("mcp-stable-22.zip").asFile
            download(
                "https://maven.minecraftforge.net/de/oceanlabs/mcp/mcp/1.8.9/mcp-1.8.9-srg.zip",
                srg,
                providers.gradleProperty("MCP_SRG_SHA256").get(),
                "SHA-256",
            )
            download(
                "https://maven.minecraftforge.net/de/oceanlabs/mcp/mcp_stable/22-1.8.9/mcp_stable-22-1.8.9.zip",
                names,
                providers.gradleProperty("MCP_NAMES_SHA256").get(),
                "SHA-256",
            )
            val members = mutableMapOf<String, String>()
            ZipFile(names).use { zip ->
                listOf("fields.csv", "methods.csv").forEach { name ->
                    zip.getInputStream(zip.getEntry(name))
                        .bufferedReader(Charsets.UTF_8)
                        .useLines { lines ->
                            lines.drop(1).forEach { line ->
                                val columns = line.split(',', limit = 3)
                                if (columns.size >= 2) members[columns[0]] = columns[1]
                            }
                        }
                }
            }
            ZipFile(srg).use { zip ->
                val lines =
                    zip.getInputStream(zip.getEntry("joined.srg"))
                        .bufferedReader(Charsets.UTF_8)
                        .use { it.readLines() }
                mappingFile.writeText(
                    lines.joinToString("\n", postfix = "\n") { line ->
                        val parts = line.split(' ').toMutableList()
                        if (parts[0] == "FD:" || parts[0] == "MD:") {
                            val index = if (parts[0] == "FD:") 2 else 3
                            val slash = parts[index].lastIndexOf('/')
                            val member = parts[index].substring(slash + 1)
                            parts[index] =
                                parts[index].substring(0, slash + 1) +
                                    members.getOrDefault(member, member)
                        }
                        parts.joinToString(" ")
                    }
                )
            }
        }
    }

val downloadMinecraft =
    tasks.register("downloadMinecraft") {
        group = "development"
        description = "Download the checksum-verified official Minecraft 1.8.9 client JAR."
        outputs.file(originalClient)
        doLast {
            download(
                "https://launcher.mojang.com/v1/objects/3870888a6c3d349d3771a3e9d16c9bf5e076b908/client.jar",
                originalClient,
                "3870888a6c3d349d3771a3e9d16c9bf5e076b908",
                "SHA-1",
            )
        }
    }

val prepareMinecraft =
    tasks.register<JavaExec>("prepareMinecraft") {
        group = "development"
        description = "Prepare the MCP-named Minecraft 1.8.9 compile-only JAR."
        dependsOn(prepareMappings, downloadMinecraft)
        inputs.files(originalClient, mappingFile)
        outputs.file(namedClient)
        classpath = remapper
        mainClass = "net.md_5.specialsource.SpecialSource"
        args("-i", originalClient, "-o", namedClient, "-m", mappingFile, "--stable")
    }

// Optional IDE/reference sources only. Never commit or package decompiled game code.
tasks.register<JavaExec>("minecraftSources") {
    group = "development"
    description = "Decompile the MCP-named client for local source browsing (not needed to build)."
    dependsOn(prepareMinecraft)
    inputs.file(namedClient)
    val destination = gameCache.dir("sources")
    outputs.dir(destination)
    classpath = decompiler
    mainClass = "org.jetbrains.java.decompiler.main.decompiler.ConsoleDecompiler"
    maxHeapSize = "2G"
    args("-dgs=1", "-rsy=1", namedClient, destination.asFile)
    doFirst { destination.asFile.mkdirs() }
}

tasks.named("compileKotlin") { dependsOn(prepareMinecraft) }

tasks.named("compileJava") { dependsOn(prepareMinecraft) }

tasks.withType<AbstractArchiveTask>().configureEach {
    isPreserveFileTimestamps = false
    isReproducibleFileOrder = true
}

tasks.jar { archiveClassifier = "dev" }

val shadowJar =
    tasks.named<ShadowJar>("shadowJar") {
        archiveClassifier = "named-all"
        filesMatching("META-INF/*.kotlin_module") {
            duplicatesStrategy = DuplicatesStrategy.INCLUDE
        }
        relocate("org.objectweb.asm", "com.github.conditioner.artemis.internal.asm")
        relocate("com.cedarsoftware", "com.github.conditioner.artemis.internal.jsonio")
        // Isolate the agent's Kotlin runtime from any Kotlin bundled by a game/mod loader.
        relocate("kotlin", "com.github.conditioner.artemis.internal.kotlin")
        exclude(
            "META-INF/*.SF",
            "META-INF/*.RSA",
            "META-INF/*.DSA",
            "module-info.class",
            "META-INF/versions/**",
        )
        manifest {
            attributes(
                "Premain-Class" to "com.github.conditioner.artemis.agent.ArtemisAgent",
                "Can-Retransform-Classes" to "true",
                "Can-Redefine-Classes" to "true",
                "Implementation-Version" to project.version,
            )
        }
        // json-io resolves factories/writers from text registries as well as bytecode.
        doLast {
            val artifact = archiveFile.get().asFile
            val staged = File(temporaryDir, "relocated-metadata.jar")
            ZipFile(artifact).use { source ->
                ZipOutputStream(staged.outputStream()).use { target ->
                    source
                        .entries()
                        .asSequence()
                        .sortedBy { it.name }
                        .forEach { entry ->
                            val copy = ZipEntry(entry.name).apply { time = 0L }
                            target.putNextEntry(copy)
                            if (!entry.isDirectory) {
                                var content = source.getInputStream(entry).use { it.readBytes() }
                                if (
                                    entry.name.startsWith("config/") && entry.name.endsWith(".txt")
                                ) {
                                    content =
                                        content
                                            .toString(Charsets.UTF_8)
                                            .replace(
                                                "com.cedarsoftware.",
                                                "com.github.conditioner.artemis.internal.jsonio.",
                                            )
                                            .toByteArray(Charsets.UTF_8)
                                }
                                target.write(content)
                            }
                            target.closeEntry()
                        }
                }
            }
            Files.move(staged.toPath(), artifact.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }

val agentJar =
    tasks.register<JavaExec>("agentJar") {
        dependsOn(shadowJar, prepareMinecraft)
        val namedJar = shadowJar.flatMap { it.archiveFile }
        val outputJar = layout.buildDirectory.file("libs/Artemis.jar")
        inputs.file(namedJar)
        inputs.file(mappingFile)
        outputs.file(outputJar)
        classpath = remapper + sourceSets.main.get().compileClasspath + sourceSets.main.get().output
        mainClass = "net.md_5.specialsource.SpecialSource"
        doFirst {
            setArgs(
                listOf(
                    "-i",
                    namedJar.get().asFile.path,
                    "-o",
                    outputJar.get().asFile.path,
                    "-m",
                    mappingFile.path,
                    "--reverse",
                    "--live",
                    "--stable",
                )
            )
        }
    }

tasks.assemble { dependsOn(agentJar) }

apply(from = "gradle/client.gradle.kts")

val agentSmoke =
    tasks.register<JavaExec>("agentSmoke") {
        dependsOn(agentJar, tasks.named(smoke.classesTaskName))
        classpath = smoke.runtimeClasspath
        mainClass = "artemis.smoke.AgentSmoke"
        providers.gradleProperty("java8Home").orNull?.let {
            setExecutable(file("$it/bin/java").absolutePath)
        }
        doFirst {
            setJvmArgs(
                listOf(
                    "-Xverify:all",
                    "-javaagent:${layout.buildDirectory.file("libs/Artemis.jar").get().asFile.path}=1.8.9,null",
                )
            )
        }
    }

val kotlinSources =
    fileTree("src") { include("**/*.kt") } +
        fileTree("gradle") { include("**/*.gradle.kts") } +
        files("build.gradle.kts", "settings.gradle.kts")

val formatKotlin =
    tasks.register<JavaExec>("formatKotlin") {
        group = "formatting"
        description = "Format active Kotlin sources and build scripts using Kotlin conventions."
        classpath = kotlinFormatter
        mainClass = "com.facebook.ktfmt.cli.Main"
        doFirst {
            setArgs(listOf("--kotlinlang-style") + kotlinSources.files.sorted().map { it.path })
        }
    }

val checkKotlinFormat =
    tasks.register<JavaExec>("checkKotlinFormat") {
        group = "verification"
        description = "Check Kotlin formatting without changing files."
        classpath = kotlinFormatter
        mainClass = "com.facebook.ktfmt.cli.Main"
        doFirst {
            setArgs(
                listOf("--kotlinlang-style", "--dry-run", "--set-exit-if-changed") +
                    kotlinSources.files.sorted().map { it.path }
            )
        }
    }

tasks.check { dependsOn(agentSmoke, checkKotlinFormat) }

tasks.test {
    dependsOn(agentJar)
    useJUnit()
    providers.gradleProperty("java8Home").orNull?.let {
        executable = file("$it/bin/java").absolutePath
    }
    maxHeapSize = "512m"
    inputs.file(layout.buildDirectory.file("libs/Artemis.jar"))
    doFirst {
        systemProperty(
            "artemis.agentJar",
            layout.buildDirectory.file("libs/Artemis.jar").get().asFile.path,
        )
        systemProperty("artemis.clientJar", originalClient.path)
        systemProperty(
            "artemis.gameLibraries",
            configurations.compileClasspath
                .get()
                .files
                .filter { it != namedClient }
                .joinToString(File.pathSeparator) { it.path },
        )
    }
}
