package com.github.conditioner.artemis.launch

import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.InjectionEngine
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.platform.minecraft12110.injector.hookSymbols
import com.github.conditioner.artemis.platform.minecraft12110.injector.injectors
import java.lang.reflect.Modifier
import org.objectweb.asm.ClassReader
import org.objectweb.asm.Type
import org.objectweb.asm.tree.ClassNode
import org.objectweb.asm.tree.MethodInsnNode
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.jar.JarEntry
import java.util.jar.JarFile
import java.util.jar.JarOutputStream
import java.util.jar.Manifest
import kotlin.io.path.Path

/** Build-time entry point only. The launcher still runs Mojang's main class. */
internal object PatchClient {
	@JvmStatic
	fun main(args: Array<String>) {
		require(args.size == 3) { "Usage: PatchClient <vanilla.jar> <artemis-runtime.jar> <output.jar>" }
		val (vanilla, runtime, output) = args.map { Path(it).toAbsolutePath().normalize() }
		require(output != vanilla && output != runtime) { "The patched client must have a separate output path" }
		Files.createDirectories(output.parent)
		val staged = Files.createTempFile(output.parent, ".artemis-", ".jar")
		try {
			assemble(vanilla, runtime, staged)
			Files.move(staged, output, StandardCopyOption.REPLACE_EXISTING)
		} finally {
			Files.deleteIfExists(staged)
		}
	}

	private fun assemble(vanilla: Path, runtime: Path, output: Path) {
		val engine = InjectionEngine(injectors, hookSymbols)
		// Target class entry -> each injector for it, with the callbacks it must leave behind.
		val expected = injectors.groupBy { hookSymbols[it.javaClass.getAnnotation(Hook::class.java).value] + ".class" }
		val patched = mutableSetOf<String>()
		val written = mutableSetOf(JarFile.MANIFEST_NAME)
		JarFile(vanilla.toFile()).use { game ->
			// Modifying classes invalidates Mojang's signatures. Preserve only main manifest attributes.
			val manifest = Manifest().apply { mainAttributes.putAll(requireNotNull(game.manifest).mainAttributes) }
			JarOutputStream(Files.newOutputStream(output), manifest).use { destination ->
				fun copy(source: JarFile, patch: Boolean) {
					for (entry in source.entries().asSequence()) {
						val name = entry.name
						if (entry.isDirectory || name == JarFile.MANIFEST_NAME || isSignature(name)) continue
						check(written.add(name)) { "Duplicate client entry: $name" }
						destination.putNextEntry(JarEntry(name).apply { time = 0L })
						source.getInputStream(entry).use { data ->
							val calls = expected[name].takeIf { patch }
							if (calls == null) {
								data.copyTo(destination)
							} else {
								val bytes = engine.apply(name.removeSuffix(".class"), data.readBytes())
								calls.forEach { checkCallbacks(name, bytes, it) }
								destination.write(bytes)
								patched.add(name)
							}
						}
						destination.closeEntry()
					}
				}
				copy(game, patch = true)
				check(patched == expected.keys) { "Missing patch targets: ${expected.keys - patched}" }
				JarFile(runtime.toFile()).use { copy(it, patch = false) }
			}
		}
	}

	/** Every public static method of an injector that is not a @Modify edit is a callback it inserts. */
	private fun checkCallbacks(target: String, bytes: ByteArray, injector: Injector) {
		val callbacks = injector.javaClass.declaredMethods
			.filter { Modifier.isStatic(it.modifiers) && Modifier.isPublic(it.modifiers) && !it.isSynthetic && !it.isAnnotationPresent(Modify::class.java) }
			.map { it.name }.toSet()
		check(callbacks.isNotEmpty()) { "${injector.javaClass.name} declares no callbacks" }
		val owner = Type.getInternalName(injector.javaClass)
		val node = ClassNode().also { ClassReader(bytes).accept(it, 0) }
		val found = node.methods.flatMap { it.instructions.toArray().filterIsInstance<MethodInsnNode>() }
			.filter { it.owner == owner }.map { it.name }.toSet()
		check(found.containsAll(callbacks)) { "Missing ${injector.javaClass.simpleName} callbacks in $target: ${callbacks - found}" }
	}

	private fun isSignature(name: String): Boolean =
		name.startsWith("META-INF/") && (name.endsWith(".SF") || name.endsWith(".RSA") || name.endsWith(".DSA"))
}
