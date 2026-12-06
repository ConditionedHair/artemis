package com.github.conditioner.artemis.instrumentation

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.event.EventManager
import com.github.conditioner.artemis.mapping.Mappings
import com.github.conditioner.artemis.mapping.RuntimeMappings
import java.io.File
import java.lang.instrument.ClassFileTransformer
import java.lang.instrument.Instrumentation
import java.lang.instrument.UnmodifiableClassException
import java.lang.reflect.Method
import java.lang.reflect.Modifier
import java.net.MalformedURLException
import java.net.URL
import java.security.ProtectionDomain
import java.util.jar.JarFile
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.Opcodes
import org.objectweb.asm.Type
import org.objectweb.asm.commons.ClassRemapper
import org.objectweb.asm.commons.Remapper
import org.objectweb.asm.tree.ClassNode
import org.objectweb.asm.tree.MethodNode

/** Discovers patches once and only parses classes with a registered target. */
open class Transformer(private val mappings: Mappings?) : ClassFileTransformer {
	/** Uses the client's selected runtime namespace. Null denotes the obfuscated namespace. */
	constructor() : this(ArtemisClient.mappings)

	private class Registration(val transformer: ClassTransformer) {
		val target: String =
			transformer.javaClass.getDeclaredAnnotation(Hook::class.java)?.value?.replace('.', '/')
				?: throw IllegalArgumentException("Missing @Hook: ${transformer.javaClass.name}")
		val obfuscatedTarget: String = RuntimeMappings.obfuscated[target]
		val patches: List<Method> =
			transformer.javaClass.methods
				.filter { it.isAnnotationPresent(Patch::class.java) }
				.onEach { method ->
					require(method.parameterTypes.singleOrNull() == MethodNode::class.java) {
						"Invalid patch: $method"
					}
					method.isAccessible = true
				}
	}

	override fun transform(
		loader: ClassLoader?,
		className: String?,
		redefining: Class<*>?,
		domain: ProtectionDomain?,
		bytes: ByteArray,
	): ByteArray {
		val matches = registrations().filter { targetName(it, mappings) == className }
		if (matches.isEmpty()) return bytes
		val node = ClassNode().also { ClassReader(bytes).accept(it, 0) }
		var changed = false
		for (registration in matches) {
			for (patchMethod in registration.patches) {
				val patch = requireNotNull(patchMethod.getAnnotation(Patch::class.java))
				val (name, descriptor) = patchTarget(registration, patch, mappings)
				val receiver =
					if (Modifier.isStatic(patchMethod.modifiers)) null else registration.transformer
				for (method in node.methods.filter { it.name == name && it.desc == descriptor }) {
					try {
						patchMethod.invoke(receiver, method)
					} catch (failure: ReflectiveOperationException) {
						// Never return a partially applied patch to the VM.
						failure.printStackTrace()
						return bytes
					}
					changed = true
				}
			}
		}
		if (!changed) return bytes
		// Existing control-flow frames are preserved; avoid loading game classes to compute them.
		val writer = ClassWriter(ClassWriter.COMPUTE_MAXS)
		node.accept(writer)
		return writer.toByteArray()
	}

	/** Maps symbolic references, descriptors and frames, never arbitrary string constants. */
	open fun applyMappings(node: ClassNode, mappings: Mappings) {
		val mapped = ClassNode()
		node.accept(ClassRemapper(mapped, remapper(mappings)))
		node.name = mapped.name
		node.signature = mapped.signature
		node.superName = mapped.superName
		node.interfaces = mapped.interfaces
		node.outerClass = mapped.outerClass
		node.outerMethod = mapped.outerMethod
		node.outerMethodDesc = mapped.outerMethodDesc
		node.visibleAnnotations = mapped.visibleAnnotations
		node.invisibleAnnotations = mapped.invisibleAnnotations
		node.visibleTypeAnnotations = mapped.visibleTypeAnnotations
		node.invisibleTypeAnnotations = mapped.invisibleTypeAnnotations
		node.innerClasses = mapped.innerClasses
		node.fields = mapped.fields
		node.methods = mapped.methods
		node.nestHostClass = mapped.nestHostClass
		node.nestMembers = mapped.nestMembers
		node.permittedSubclasses = mapped.permittedSubclasses
		node.recordComponents = mapped.recordComponents
	}

	companion object {
		private val TRANSFORMERS = linkedMapOf<ClassTransformer, Registration>()
		@Volatile private var snapshot = emptyArray<Registration>()

		@JvmStatic
		fun addTransformer(transformer: ClassTransformer) {
			val registration = Registration(transformer)
			synchronized(TRANSFORMERS) {
				TRANSFORMERS[transformer] = registration
				snapshot = TRANSFORMERS.values.toTypedArray()
			}
		}

		@JvmStatic
		fun removeTransformer(transformer: ClassTransformer) {
			synchronized(TRANSFORMERS) {
				TRANSFORMERS.remove(transformer)
				snapshot = TRANSFORMERS.values.toTypedArray()
			}
			EventManager.unregister(transformer)
		}

		private fun targetName(registration: Registration, mappings: Mappings?): String =
			if (mappings == null) registration.obfuscatedTarget
			else mappings.getClassMappingFromObf(registration.obfuscatedTarget)?.classNameDeobf
				?: registration.target

		private fun patchTarget(
			registration: Registration,
			patch: Patch,
			mappings: Mappings?,
		): Pair<String, String> {
			val runtime = RuntimeMappings.obfuscated
			val memberOwner = patch.owner.ifEmpty { registration.target }
			val obfuscatedOwner = runtime[memberOwner]
			val name = runtime.method(memberOwner, patch.name, patch.desc)
			val descriptor = runtime.descriptor(patch.desc)
			if (mappings == null) return name to descriptor
			val owner = mappings.getClassMappingFromObf(obfuscatedOwner)
			val namedMethod = owner?.getMethodMappingFromObf(name, descriptor)?.methodNameDeobf
			// An explicitly mapped owner follows the custom mapping, including unchanged
			// obfuscated members and descriptor types when that mapping is only partial.
			val readable = memberOwner != obfuscatedOwner || patch.desc != descriptor
			val namedDescriptor =
				if (owner != null) mapMethodDescriptor(descriptor, mappings)
				else if (readable) {
					object : Remapper(Opcodes.ASM9) {
						override fun map(internalName: String): String =
							mappings.getClassMappingFromObf(runtime[internalName])?.classNameDeobf
								?: internalName
					}.mapMethodDesc(patch.desc)
				} else patch.desc
			return (namedMethod ?: if (owner != null) name else patch.name) to namedDescriptor
		}

		// A class-loading callback must never take the registry monitor: its owner may be
		// loading Kotlin helpers through the very class loader currently invoking this callback.
		private fun registrations(): Array<Registration> = snapshot

		@JvmStatic
		fun applyTransformers(instrumentation: Instrumentation) {
			instrumentation.addTransformer(Transformer(), true)
			val active = registrations()
			for (type in instrumentation.allLoadedClasses) {
				val internalName = Type.getInternalName(type)
				if (active.any { targetName(it, ArtemisClient.mappings) == internalName }) {
					try {
						instrumentation.retransformClasses(type)
					} catch (failure: UnmodifiableClassException) {
						failure.printStackTrace()
					}
				}
			}
		}

		@JvmStatic
		fun appendJar(instrumentation: Instrumentation?, jar: JarFile) {
			val loader = Transformer::class.java.classLoader
			try {
				// LaunchWrapper loads mods and the runtime, rather than the system loader.
				val addURL = loader.javaClass.getMethod("addURL", URL::class.java)
				addURL.invoke(loader, File(jar.name).toURI().toURL())
			} catch (missingPublicAddURL: NoSuchMethodException) {
				if (loader != ClassLoader.getSystemClassLoader()) {
					throw IllegalStateException(
						"Cannot add external mod to game loader $loader",
						missingPublicAddURL,
					)
				}
				checkNotNull(instrumentation) { "System-loader append requires instrumentation" }
					.appendToSystemClassLoaderSearch(jar)
			} catch (failure: ReflectiveOperationException) {
				throw IllegalStateException("Cannot load external mod ${jar.name}", failure)
			} catch (failure: MalformedURLException) {
				throw IllegalStateException("Cannot load external mod ${jar.name}", failure)
			}
		}

		private fun remapper(mappings: Mappings): Remapper =
			object : Remapper(Opcodes.ASM9) {
				override fun map(internalName: String): String =
					mappings.getClassMappingFromObf(internalName)?.classNameDeobf ?: internalName

				override fun mapMethodName(
					owner: String,
					name: String,
					descriptor: String,
				): String =
					mappings
						.getClassMappingFromObf(owner)
						?.getMethodMappingFromObf(name, descriptor)
						?.methodNameDeobf ?: name

				override fun mapFieldName(owner: String, name: String, descriptor: String): String =
					mappings
						.getClassMappingFromObf(owner)
						?.getFieldMappingFromObf(name)
						?.fieldNameDeobf ?: name
			}

		/** Historical name: maps obfuscated descriptors to the configured readable namespace. */
		@JvmStatic
		fun mapMethodDescriptor(descriptor: String, mappings: Mappings?): String =
			if (mappings == null) descriptor else remapper(mappings).mapMethodDesc(descriptor)
	}
}
