import com.github.conditioner.artemis.build.downloadVerified
import com.github.conditioner.artemis.build.optifineJar
import com.github.conditioner.artemis.build.writeMcpTinyMappings

plugins {
	id("artemis.minecraft")
}

repositories {
	maven("https://maven.cloverclient.com/releases") { content { includeGroup("pl.tomgirl") } }
}

val decompiler = configurations.create("decompiler")
val pylon = configurations.create("pylon") { isTransitive = false }
val launchWrapper = configurations.create("launchWrapper")
val cache = minecraft.cache

dependencies {
	compileOnly("com.google.code.gson:gson:2.15.0")
	compileOnly("com.google.guava:guava:33.8.0-jre")
	compileOnly("com.mojang:authlib:1.5.21")
	compileOnly("io.netty:netty-all:4.0.23.Final")
	compileOnly("pl.tomgirl:pylon:0.3.3") { isTransitive = false }
	decompiler("org.vineflower:vineflower:1.11.2")
	pylon("pl.tomgirl:pylon:0.3.3")
	launchWrapper(project(":agent", "optifineRuntime"))
}

tasks.prepareMappings {
	doLast {
		val maven = "https://maven.minecraftforge.net/de/oceanlabs/mcp"
		val srg =
			downloadVerified(
				"$maven/mcp/1.8.9/mcp-1.8.9-srg.zip",
				cache.input("mcp-1.8.9-srg.zip"),
				"ea6fdd37e68569a378fd149b0ab7cfede1de7fa3e794f4ed81f9018366fbdc51",
			)
		val names =
			downloadVerified(
				"$maven/mcp_stable/22-1.8.9/mcp_stable-22-1.8.9.zip",
				cache.input("mcp-stable-22.zip"),
				"aeed0aaba9d159b7ce60a21e2dcc36adb249fade65ce2f76c730dd0ec7270763",
			)
		writeMcpTinyMappings(srg, names, cache.client, cache.mappings)
	}
}

tasks.gameJar {
	libraries.setFrom(configurations.compileClasspath.map { files -> files.filter { !it.name.startsWith("pylon") } })
}

val tokenSafeLogging =
	tasks.register("tokenSafeLogging") {
		description = "Derive a Log4j configuration that never prints the session token."
		dependsOn(tasks.prepareClientRuntime)
		val config = layout.buildDirectory.file("client/log4j2.xml")
		inputs.file(cache.logging)
		outputs.file(config)
		doLast {
			val vanilla = cache.logging.readText()
			val filters = "<filters>"
			check(filters in vanilla) { "Cannot hide the session token: no $filters in ${cache.logging}" }
			val sessionFilter =
				"""<RegexFilter regex="(?s).*Session ID is.*" onMatch="DENY" onMismatch="NEUTRAL"/>"""
			config.get().asFile.writeText(vanilla.replace(filters, filters + sessionFilter))
		}
	}

fun JavaExec.useLegacyRuntime() {
	val highDpi = providers.gradleProperty("clientHighDpi").getOrElse("true")
	dependsOn(tokenSafeLogging)
	javaLauncher =
		javaToolchains.launcherFor {
			languageVersion = JavaLanguageVersion.of(8)
			vendor = JvmVendorSpec.AZUL
		}
	maxHeapSize = "2G"
	classpath = classpath.filter { "/org/lwjgl/lwjgl/" !in it.invariantSeparatorsPath } + pylon
	args("--userProperties", "{}", "--userType", "legacy")
	jvmArgs(
		"-Dpylon.fullscreen=borderless",
		"-Dpylon.highDpi=$highDpi",
		"-Dlog4j.configurationFile=${layout.buildDirectory.file("client/log4j2.xml").get()}",
		"-Dlog4j2.formatMsgNoLookups=true",
	)
	jvmArgumentProviders.add { listOf("-javaagent:${pylon.singleFile}") }
}

minecraft {
	metadataSha1 = "d546f1707a3f2b7d034eece5ea2e311eda875787"
	client(loader = null, "net.minecraft.client.main.Main") { useLegacyRuntime() }
	client("OptiFine", "net.minecraft.launchwrapper.Launch") {
		val optifine = optifineJar()
		useLegacyRuntime()
		classpath += files(optifine) + launchWrapper
		args("--tweakClass", "optifine.OptiFineTweaker")
		doFirst {
			check(optifine.isFile) {
				"OptiFine not found at $optifine. Download OptiFine 1.8.9 HD U M5 from optifine.net and " +
					"save it there, or set optifineJar to its path."
			}
		}
	}
}

tasks.register<JavaExec>("minecraftSources") {
	group = "minecraft"
	description = "Decompile Minecraft 1.8.9 for local reading."
	inputs.files(tasks.prepareMinecraft)
	outputs.dir(cache.sources)
	classpath = decompiler
	mainClass = "org.jetbrains.java.decompiler.main.decompiler.ConsoleDecompiler"
	maxHeapSize = "2G"
	args("-dgs=1", "-rsy=1", cache.namedClient, cache.sources)
}
