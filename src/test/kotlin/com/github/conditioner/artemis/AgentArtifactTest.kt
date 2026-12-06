package com.github.conditioner.artemis

import com.github.conditioner.artemis.mapping.RuntimeMappings
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.lang.instrument.ClassFileTransformer
import java.lang.reflect.Method
import java.net.URL
import java.net.URLClassLoader
import java.security.CodeSource
import java.util.Collections
import java.util.jar.JarFile
import org.junit.Assert.*
import org.junit.Test
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.Opcodes
import org.objectweb.asm.commons.ClassRemapper
import org.objectweb.asm.commons.Remapper
import org.objectweb.asm.tree.ClassNode
import org.objectweb.asm.tree.analysis.Analyzer
import org.objectweb.asm.tree.analysis.AnalyzerException
import org.objectweb.asm.tree.analysis.BasicValue
import org.objectweb.asm.tree.analysis.BasicVerifier

/** Tests the shipped, obfuscated artifact in isolation, never the original Artemis binary. */
class AgentArtifactTest {
	private fun agent() = File(System.getProperty("artemis.agentJar"))

	private fun client() = File(System.getProperty("artemis.clientJar"))

	@Test
	fun packagesOnlyJava8AgentCodeAndOwnedDependencies() {
		JarFile(agent()).use { jar ->
			assertEquals(
				"com.github.conditioner.artemis.agent.ArtemisAgent",
				jar.manifest.mainAttributes.getValue("Premain-Class"),
			)
			assertNull(jar.manifest.mainAttributes.getValue("Main-Class"))
			assertNotNull(jar.getEntry("asciiFont.png"))
			assertNotNull(jar.getEntry("colorPicker.png"))
			assertNotNull(jar.getEntry("com/github/conditioner/artemis/mapping/obf-to-mcp.srg"))
			for (entry in Collections.list(jar.entries())) {
				val name = entry.name
				assertFalse(
					name,
					name.startsWith("net/minecraft/") ||
						name.startsWith("sun/") ||
						name.startsWith("com/sun/") ||
						name.startsWith("org/objectweb/asm/") ||
						name.startsWith("kotlin/"),
				)
				assertFalse(
					name,
					name.contains("/friends/") ||
						name.contains("/database/") ||
						name.contains("/databasehub/") ||
						name.contains("/preInject/") ||
						name.contains("/onefifteentwo/") ||
						name.contains("/oneseventen/"),
				)
				if (!name.endsWith(".class")) continue
				val bytes = read(jar.getInputStream(entry))
				val major = ((bytes[6].toInt() and 255) shl 8) or (bytes[7].toInt() and 255)
				assertTrue("$name has class version $major", major <= 52)
				ClassReader(bytes)
					.accept(
						ClassRemapper(
							ClassWriter(0),
							object : Remapper(Opcodes.ASM9) {
								override fun map(internalName: String): String {
									assertFalse(
										"Unremapped Minecraft reference in $name: $internalName",
										internalName.startsWith("net/minecraft/"),
									)
									assertFalse(
										"Unrelocated Kotlin reference in $name: $internalName",
										internalName.startsWith("kotlin/"),
									)
									return internalName
								}
							},
						),
						0,
					)
			}
		}
	}

	private fun runtimeLoader(): URLClassLoader {
		val urls = ArrayList<URL>()
		urls.add(agent().toURI().toURL())
		urls.add(client().toURI().toURL())
		for (path in System.getProperty("artemis.gameLibraries").split(File.pathSeparator)) {
			urls.add(File(path).toURI().toURL())
		}
		return URLClassLoader(urls.toTypedArray(), null)
	}

	@Test
	fun recoveredHooksMatchAndTransformActualClientBytecode() {
		runtimeLoader().use { loader ->
			JarFile(client()).use { game ->
				val artemis =
					loader.loadClass("com.github.conditioner.artemis.client.ArtemisClient")
				val versions =
					loader.loadClass("com.github.conditioner.artemis.platform.GameVersion")
				val version = versions.enumConstants[0]
				val selectedVersion = artemis.getDeclaredField("version")
				selectedVersion.isAccessible = true
				selectedVersion.set(null, version)
				val adapter = versions.getMethod("getPlatform").invoke(version)
				val transformerType =
					loader.loadClass("com.github.conditioner.artemis.instrumentation.Transformer")
				val classTransformer =
					loader.loadClass(
						"com.github.conditioner.artemis.instrumentation.ClassTransformer"
					)
				val register = transformerType.getMethod("addTransformer", classTransformer)
				for (hook in
				adapter.javaClass.getMethod("getTransformers").invoke(adapter) as List<*>) {
					register.invoke(null, hook)
				}
				val mods = loader.loadClass("com.github.conditioner.artemis.mod.ModRegistry")
				mods.getMethod("registerBuiltIns").invoke(mods.getField("INSTANCE").get(null))
				val registry = transformerType.getDeclaredField("TRANSFORMERS")
				registry.isAccessible = true
				val registrations = registry.get(null) as Map<*, *>
				assertTrue("Missing recovered hooks", registrations.size >= 10)
				val transformer =
					transformerType.getConstructor().newInstance() as ClassFileTransformer
				val targets = LinkedHashSet<String>()
				var patches = 0
				for (registration in registrations.values) {
					val targetField = registration!!.javaClass.getDeclaredField("obfuscatedTarget")
					targetField.isAccessible = true
					val target = targetField.get(registration) as String
					// This suite's fixture is the official Minecraft JAR, without optional
					// OptiFine classes. NativeControlTransformersTest verifies the shader
					// patch against a locally supplied OptiFine JAR when available.
					if (target == "net/optifine/shaders/gui/GuiSliderShaderOption") continue
					targets.add(target)
					val patchField = registration.javaClass.getDeclaredField("patches")
					patchField.isAccessible = true
					val original = ClassNode()
					val entry = game.getJarEntry("$target.class")
					assertNotNull("Hook target absent: $target", entry)
					ClassReader(read(game.getInputStream(entry))).accept(original, 0)
					@Suppress("UNCHECKED_CAST")
					val annotationType =
						loader.loadClass("com.github.conditioner.artemis.instrumentation.Patch")
							as Class<out Annotation>
					@Suppress("UNCHECKED_CAST")
					val methods = patchField.get(registration) as List<Method>
					for (patch in methods) {
						val annotation = patch.getAnnotation(annotationType)
						val readableName = annotationType.getMethod("name").invoke(annotation) as String
						val readableDesc = annotationType.getMethod("desc").invoke(annotation) as String
						val explicitOwner = annotationType.getMethod("owner").invoke(annotation) as String
						val readableTarget = registration.javaClass.getDeclaredField("target").apply { isAccessible = true }.get(registration) as String
						val name = RuntimeMappings.obfuscated.method(explicitOwner.ifEmpty { readableTarget }, readableName, readableDesc)
						val desc = RuntimeMappings.obfuscated.descriptor(readableDesc)
						assertTrue(
							"Patch target absent: $target.$name$desc",
							original.methods.any { it.name == name && it.desc == desc },
						)
						patches++
					}
				}
				val transformed = LinkedHashMap<String, ByteArray>()
				for (target in targets) {
					val original = read(game.getInputStream(game.getJarEntry("$target.class")))
					val changed = transformer.transform(loader, target, null, null, original)!!
					assertFalse("No patch changed target $target", original.contentEquals(changed))
					transformed[target] = changed
					val retransformed = transformer.transform(loader, target, null, null, original)
					assertArrayEquals(
						"Retransformation must be repeatable for $target",
						changed,
						retransformed,
					)
					val node = ClassNode()
					ClassReader(changed).accept(node, 0)
					for (method in node.methods) {
						try {
							Analyzer<BasicValue>(BasicVerifier()).analyze(node.name, method)
						} catch (invalid: AnalyzerException) {
							throw AssertionError(
								"Invalid transformed method $target.${method.name}${method.desc}",
								invalid,
							)
						}
					}
				}
				// JVM linking checks emitted stack-map frames in addition to ASM data flow.
				val verifyingLoader =
					object : URLClassLoader(loader.getURLs(), null) {
						override fun findClass(name: String): Class<*> {
							val bytes =
								transformed[name.replace('.', '/')] ?: return super.findClass(name)
							try {
								val entry = game.getJarEntry(name.replace('.', '/') + ".class")
								read(
									game.getInputStream(entry)
								) // Populate original Mojang signer certificates.
								val source =
									CodeSource(client().toURI().toURL(), entry.certificates)
								return defineClass(name, bytes, 0, bytes.size, source)
							} catch (failure: IOException) {
								throw ClassNotFoundException(name, failure)
							}
						}
					}
				verifyingLoader.use {
					for (target in targets) {
						Class.forName(target.replace('/', '.'), false, it).declaredMethods
					}
				}
				println("Verified $patches patches across ${targets.size} Minecraft targets")
			}
		}
	}

	private fun read(input: InputStream): ByteArray = input.use { it.readBytes() }
}
