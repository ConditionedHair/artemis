import com.github.conditioner.artemis.build.minecraftClasspath
import com.github.conditioner.artemis.build.optifineJar
import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar
import org.jetbrains.kotlin.gradle.plugin.getKotlinPluginVersion

plugins {
	java
	id("com.gradleup.shadow")
}

val mixin = sourceSets.create("mixin")
val audit = sourceSets.create("audit")
val asmVersion = "9.11.1"
val mixinLibrary = "net.fabricmc:sponge-mixin:0.17.5+mixin.0.8.7"
val fabricLoader = "net.fabricmc:fabric-loader:0.20.1"
val launchWrapper = "net.minecraft:launchwrapper:1.12"
val gameModules = listOf(":versions:1.8.9", ":versions:1.21.10")
val gameJars = configurations.create("gameJars") { isCanBeConsumed = false }
val coreClasses = configurations.create("coreClasses") { isCanBeConsumed = false }
val kotlinLibrary = configurations.create("kotlinLibrary") { isCanBeConsumed = false }
val gameClasses = configurations.create("gameClasses") { isCanBeConsumed = false }

val fabricRuntime = configurations.create("fabricRuntime")
val optifineRuntime = configurations.create("optifineRuntime")

repositories {
	google { content { includeGroup("com.android.tools") } }
	maven("https://libraries.minecraft.net") { content { includeGroup("net.minecraft") } }
}

dependencies {
	add(mixin.implementationConfigurationName, mixinLibrary)
	listOf("asm", "asm-analysis", "asm-commons", "asm-tree", "asm-util").forEach {
		add(mixin.implementationConfigurationName, "org.ow2.asm:$it:$asmVersion")
	}
	gameModules.forEach { gameJars(project(it, "gameJars")) }
	coreClasses(project(":core", "runtimeElements")) { isTransitive = false }
	kotlinLibrary("org.jetbrains.kotlin:kotlin-stdlib:${getKotlinPluginVersion()}") { isTransitive = false }
	gameModules.forEach { gameClasses(project(it, "runtimeElements")) { isTransitive = false } }
	add(audit.compileOnlyConfigurationName, mixinLibrary)
	add(audit.compileOnlyConfigurationName, fabricLoader) { isTransitive = false }
	add(audit.compileOnlyConfigurationName, launchWrapper) { isTransitive = false }
	fabricRuntime(mixinLibrary) { isTransitive = false }
	fabricRuntime(fabricLoader) { isTransitive = false }
	fabricRuntime("net.fabricmc:intermediary:1.21.10") { isTransitive = false }
	listOf("asm", "asm-analysis", "asm-commons", "asm-tree", "asm-util").forEach {
		fabricRuntime("org.ow2.asm:$it:9.10.1")
	}
	optifineRuntime(launchWrapper) { isTransitive = false }
	optifineRuntime("org.ow2.asm:asm-debug-all:5.0.3")
}

val mixinJar =
	tasks.register<ShadowJar>("mixinJar") {
		from(mixin.output)
		configurations = listOf(project.configurations[mixin.runtimeClasspathConfigurationName])
		archiveFileName = "mixin.jar"
		relocate("org.objectweb.asm", "com.github.conditioner.artemis.internal.asm")
		duplicatesStrategy = DuplicatesStrategy.EXCLUDE
		manifest {
			attributes(
				mapOf("Implementation-Version" to asmVersion),
				"com/github/conditioner/artemis/internal/asm/",
			)
		}
		exclude(
			"module-info.class",
			"META-INF/versions/**",
			"META-INF/maven/**",
			"META-INF/services/cpw.mods.*",
			"META-INF/services/javax.annotation.processing.Processor",
			"META-INF/services/org.spongepowered.asm.service.IMixinServiceBootstrap",
			"META-INF/services/org.spongepowered.tools.*",
			"org/spongepowered/asm/service/mojang/**",
			"org/spongepowered/asm/service/modlauncher/**",
			"org/spongepowered/tools/**",
		)
	}

val bundledKotlin = "com.github.conditioner.artemis.internal.kotlin"
val traceKotlin =
	tasks.register<JavaExec>("traceKotlin") {
		description = "List the Kotlin library members the version modules use."
		val rules = layout.buildDirectory.file("kotlin/keep.pro")
		inputs.files(gameClasses, kotlinLibrary)
		outputs.file(rules)
		classpath = configurations["shadowR8"]
		mainClass = "com.android.tools.r8.tracereferences.TraceReferences"
		argumentProviders.add {
			listOf("--keep-rules", "--map-diagnostics:MissingDefinitionsDiagnostic", "error", "none") +
				listOf("--lib", System.getProperty("java.home"), "--output", rules.get().asFile.path) +
				gameClasses.flatMap { listOf("--source", it.path) } +
				kotlinLibrary.flatMap { listOf("--target", it.path) }
		}
		doLast {
			val file = rules.get().asFile
			file.writeText(file.readText().replace(Regex("\\bkotlin\\."), "$bundledKotlin."))
		}
	}

val coreJar =
	tasks.register<ShadowJar>("coreJar") {
		inputs.files(coreClasses)
		from({ coreClasses.map(::zipTree) })
		configurations = listOf(kotlinLibrary)
		archiveFileName = "core.jar"
		relocate("kotlin", bundledKotlin)
		minimize {
			r8 {
				keepRuleFiles.from(traceKotlin)
				keepRules.addAll(
					"-keep class !$bundledKotlin.**, com.github.conditioner.artemis.** { *; }",
					"-dontwarn org.jetbrains.annotations.**",
					"-keepattributes SourceFile,LineNumberTable,InnerClasses,EnclosingMethod,Signature,Exceptions",
				)
			}
		}
		exclude(
			"module-info.class",
			"META-INF/versions/**",
			"META-INF/maven/**",
			"META-INF/*.kotlin_module",
			"**/*.kotlin_builtins",
			"org/intellij/**",
			"org/jetbrains/**",
		)
	}

tasks.jar { archiveClassifier = "bootstrap" }

val agentJar =
	tasks.register<Jar>("agentJar") {
		group = "build"
		description = "Build Artemis.jar, the Java agent for every supported setup."
		archiveFileName = "Artemis.jar"
		destinationDirectory = rootProject.layout.buildDirectory.dir("libs")
		from(sourceSets.main.get().output)
		into("artemis") { from(mixinJar, coreJar, gameJars) }
		manifest {
			attributes(
				"Premain-Class" to "com.github.conditioner.artemis.agent.ArtemisAgent",
				"Implementation-Version" to project.version,
			)
		}
	}

tasks.assemble { dependsOn(agentJar) }
tasks.shadowJar { enabled = false }

val auditJar =
	tasks.register<Jar>("auditJar") {
		from(audit.output)
		archiveFileName = "audit.jar"
	}
val auditMain = "com.github.conditioner.artemis.agent.audit.MixinAudit"

fun registerAudit(setup: String, version: String, entryPoint: String, configure: JavaExec.() -> Unit) =
	tasks.register<JavaExec>("verify$setup${version.replace(".", "")}Mixins") {
		description = "Check that every mixin applies on $setup $version without opening the game."
		val game = layout.buildDirectory.dir("audit/$setup-$version")
		val agent = agentJar.flatMap { it.archiveFile }
		dependsOn(":versions:$version:prepareClientRuntime")
		inputs.files(agent)
		mainClass = entryPoint
		workingDir(game)
		classpath(minecraftClasspath(version))
		jvmArgumentProviders.add { listOf("-javaagent:${agent.get()}=$version") }
		configure()
		doFirst { game.get().asFile.mkdirs() }
	}

fun JavaExec.useJava8() {
	javaLauncher =
		javaToolchains.launcherFor {
			languageVersion = JavaLanguageVersion.of(8)
			vendor = JvmVendorSpec.AZUL
		}
}

val audits =
	listOf(
		registerAudit("Vanilla", "1.8.9", auditMain) {
			useJava8()
			classpath(auditJar)
		},
		registerAudit("OptiFine", "1.8.9", "net.minecraft.launchwrapper.Launch") {
			val optifine = optifineJar()
			useJava8()
			classpath(auditJar, optifine, optifineRuntime)
			onlyIf("the OptiFine JAR is present") { optifine.isFile }
			args("--version", "1.8.9", "--gameDir", ".", "--assetsDir", ".")
			args("--tweakClass", "com.github.conditioner.artemis.agent.audit.OptiFineAudit")
			args("--tweakClass", "optifine.OptiFineTweaker")
		},
		registerAudit("Vanilla", "1.21.10", auditMain) { classpath(auditJar) },
		registerAudit("Fabric", "1.21.10", "net.fabricmc.loader.impl.launch.knot.KnotClient") {
			inputs.files(auditJar)
			classpath = classpath.filter { !it.name.startsWith("asm-") } + fabricRuntime
			jvmArgumentProviders.add { listOf("-Dfabric.addMods=${auditJar.get().archiveFile.get()}") }
			args("--accessToken", "0", "--version", "1.21.10")
		},
	)

tasks.register("verifyMixins") {
	group = "verification"
	description = "Check that every mixin applies in each supported setup."
	dependsOn(audits)
}
