package com.github.conditioner.artemis.instrumentation

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.mapping.Mappings
import java.io.File
import java.lang.instrument.ClassFileTransformer
import java.lang.instrument.Instrumentation
import java.lang.instrument.UnmodifiableClassException
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Method
import java.lang.reflect.Modifier
import java.net.MalformedURLException
import java.net.URL
import java.security.ProtectionDomain
import java.util.jar.JarFile
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.Opcodes
import org.objectweb.asm.commons.ClassRemapper
import org.objectweb.asm.commons.Remapper
import org.objectweb.asm.tree.ClassNode
import org.objectweb.asm.tree.MethodNode

/** Discovers patches once and only parses classes with a registered target. */
open class Transformer(private val mappings: Mappings?) : ClassFileTransformer {
    /** Uses the client's selected runtime namespace. Null denotes the obfuscated namespace. */
    constructor() : this(ArtemisClient.mappings)

    private class Registration(val transformer: ClassTransformer) {
        val target: String
        val patches = mutableListOf<Method>()

        init {
            val hook =
                transformer.javaClass.getDeclaredAnnotation(Hook::class.java)
                    ?: throw IllegalArgumentException(
                        "Missing @Hook: ${transformer.javaClass.name}"
                    )
            target = hook.value.replace('.', '/')
            for (method in transformer.javaClass.methods) {
                if (!method.isAnnotationPresent(Patch::class.java)) continue
                require(
                    method.parameterTypes.size == 1 &&
                        method.parameterTypes[0] == MethodNode::class.java
                ) {
                    "Invalid patch: $method"
                }
                method.isAccessible = true
                patches.add(method)
            }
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
        val node = ClassNode()
        ClassReader(bytes).accept(node, 0)
        var changed = false
        for (registration in matches) {
            val owner = mappings?.getClassMappingFromObf(registration.target)
            for (patchMethod in registration.patches) {
                val patch = patchMethod.getAnnotation(Patch::class.java)
                var name = patch.name
                var descriptor = patch.desc
                if (owner != null) {
                    owner.getMethodMappingFromObf(name, descriptor)?.let {
                        name = it.methodNameDeobf
                    }
                    descriptor = mapMethodDescriptor(descriptor, mappings)
                }
                for (method in node.methods) {
                    if (method.name != name || method.desc != descriptor) continue
                    try {
                        patchMethod.invoke(
                            if (Modifier.isStatic(patchMethod.modifiers)) null
                            else registration.transformer,
                            method,
                        )
                        changed = true
                    } catch (failure: InvocationTargetException) {
                        // Never return a partially applied patch to the VM.
                        failure.printStackTrace()
                        return bytes
                    } catch (failure: IllegalAccessException) {
                        failure.printStackTrace()
                        return bytes
                    }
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
            ArtemisClient.events.addListener(transformer)
        }

        @JvmStatic
        fun removeTransformer(transformer: ClassTransformer) {
            synchronized(TRANSFORMERS) {
                TRANSFORMERS.remove(transformer)
                snapshot = TRANSFORMERS.values.toTypedArray()
            }
            ArtemisClient.events.removeListener(transformer)
        }

        private fun targetName(registration: Registration, mappings: Mappings?): String =
            mappings?.getClassMappingFromObf(registration.target)?.classNameDeobf
                ?: registration.target

        // A class-loading callback must never take the registry monitor: its owner may be
        // loading Kotlin helpers through the very class loader currently invoking this callback.
        private fun registrations(): Array<Registration> = snapshot

        @JvmStatic
        fun applyTransformers(instrumentation: Instrumentation) {
            instrumentation.addTransformer(Transformer(), true)
            for (type in instrumentation.allLoadedClasses) {
                for (registration in registrations()) {
                    if (
                        targetName(registration, ArtemisClient.mappings) ==
                            type.name.replace('.', '/')
                    ) {
                        try {
                            instrumentation.retransformClasses(type)
                        } catch (failure: UnmodifiableClassException) {
                            failure.printStackTrace()
                        }
                        break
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
