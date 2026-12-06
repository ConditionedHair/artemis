package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.instrumentation.Transformer
import com.github.conditioner.artemis.mapping.RuntimeMappings
import com.github.conditioner.artemis.platform.minecraft189.transform.EntityLivingBaseTransformer
import java.util.jar.JarFile
import org.junit.Assert.*
import org.junit.Test
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

class MouseDelayFixTest {
	private val mappings = RuntimeMappings.obfuscated
	private val entity = mappings["net/minecraft/entity/Entity"]
	private val living = mappings["net/minecraft/entity/EntityLivingBase"]
	private val player = mappings["net/minecraft/client/entity/EntityPlayerSP"]
	private val vector = mappings["net/minecraft/util/Vec3"]
	private val descriptor = "(F)L$vector;"
	private val look = mappings.method("net/minecraft/entity/EntityLivingBase", "getLook", "(F)Lnet/minecraft/util/Vec3;")

	@Test
	fun platformInstallsFixWithoutConstructingAnyMods() {
		assertEquals(1, Minecraft189Platform().transformers.count { it is EntityLivingBaseTransformer })
	}

	@Test
	fun actualVanillaLookMethodsUseCameraYawForLocalPlayerAndHeadYawForOtherEntities() {
		val patch = EntityLivingBaseTransformer()
		Transformer.addTransformer(patch)
		val patched = try {
			Transformer(null).transform(null, living, null, null, clientBytes(living))
		} finally {
			Transformer.removeTransformer(patch)
		}
		assertLookRotations(patched, localUsesCamera = true)
	}

	@Test
	fun vanillaLocalPlayerUsesStaleHeadYawInsteadOfCameraYaw() {
		assertLookRotations(clientBytes(living), localUsesCamera = false)
	}

	@Test
	fun removedModIsNotPackagedOrConstructedByTheRegistry() {
		JarFile(System.getProperty("artemis.agentJar")).use { jar ->
			assertFalse(jar.entries().asSequence().any { it.name.startsWith("com/github/conditioner/artemis/feature/attackdelay/") })
			assertFalse(jar.entries().asSequence().any { it.name.startsWith("com/github/conditioner/artemis/mod/impl/attackdelay/") })
			val registry = jar.getInputStream(jar.getJarEntry("com/github/conditioner/artemis/mod/ModRegistry.class")).use { read(it.readBytes()) }
			assertFalse(registry.methods.flatMap { it.instructions.toArray().toList() }.filterIsInstance<TypeInsnNode>().any { it.desc.contains("MouseDelayFix") || it.desc.contains("AttackDelayFixMod") })
		}
	}

	private fun assertLookRotations(bytes: ByteArray, localUsesCamera: Boolean) {
		val loader = lookMethodLoader(bytes)
		val base = loader.loadClass(entity.replace('/', '.'))
		val livingType = loader.loadClass(living.replace('/', '.'))
		val local = loader.loadClass(player.replace('/', '.')).getDeclaredConstructor().newInstance()
		val other = livingType.getDeclaredConstructor().newInstance()
		fun set(instance: Any, owner: Class<*>, readableOwner: String, name: String, value: Float) {
			owner.getField(mappings.field(readableOwner, name)).setFloat(instance, value)
		}
		for (instance in listOf(local, other)) {
			for ((name, value) in mapOf("rotationYaw" to 90f, "prevRotationYaw" to 30f, "rotationPitch" to 20f, "prevRotationPitch" to 0f)) {
				set(instance, base, "net/minecraft/entity/Entity", name, value)
			}
			set(instance, livingType, "net/minecraft/entity/EntityLivingBase", "rotationYawHead", -60f)
			set(instance, livingType, "net/minecraft/entity/EntityLivingBase", "prevRotationYawHead", -120f)
		}
		val getLook = livingType.getMethod(look, Float::class.javaPrimitiveType)
		for (partial in listOf(0f, 0.5f, 1f)) {
			val localVector = getLook.invoke(local, partial)
			val otherVector = getLook.invoke(other, partial)
			assertEquals((if (localUsesCamera) 30f else -120f) + 60f * partial, localVector.javaClass.getField("yaw").getFloat(localVector), 0f)
			assertEquals(-120f + 60f * partial, otherVector.javaClass.getField("yaw").getFloat(otherVector), 0f)
			assertEquals(20f * partial, localVector.javaClass.getField("pitch").getFloat(localVector), 0f)
			assertEquals(20f * partial, otherVector.javaClass.getField("pitch").getFloat(otherVector), 0f)
		}
	}

	/** Execute the actual client getLook bytecode in a minimal hierarchy, without starting Minecraft.
	 * The vector factory records its inputs so the assertion measures which rotation was selected.
	 */
	private fun lookMethodLoader(patched: ByteArray): ClassLoader {
		val entityNode = read(clientBytes(entity))
		val livingNode = read(patched)
		val factory = entityNode.methods.single { it.name == mappings.method("net/minecraft/entity/Entity", "getVectorForRotation", "(FF)Lnet/minecraft/util/Vec3;") && it.desc == "(FF)L$vector;" }
		val classes = mutableMapOf<String, ByteArray>()
		fun type(name: String, parent: String, body: (ClassWriter) -> Unit) {
			val writer = ClassWriter(ClassWriter.COMPUTE_MAXS)
			writer.visit(V1_6, ACC_PUBLIC, name, null, parent, null)
			val constructor = writer.visitMethod(ACC_PUBLIC, "<init>", "()V", null, null)
			constructor.visitCode()
			constructor.visitVarInsn(ALOAD, 0)
			constructor.visitMethodInsn(INVOKESPECIAL, parent, "<init>", "()V", false)
			constructor.visitInsn(RETURN)
			constructor.visitMaxs(0, 0)
			constructor.visitEnd()
			body(writer)
			writer.visitEnd()
			classes[name.replace('/', '.')] = writer.toByteArray()
		}
		type(vector, "java/lang/Object") { writer ->
			for (name in listOf("pitch", "yaw")) writer.visitField(ACC_PUBLIC, name, "F", null, null).visitEnd()
		}
		type(entity, "java/lang/Object") { writer ->
			for (name in listOf("rotationYaw", "prevRotationYaw", "rotationPitch", "prevRotationPitch")) {
				writer.visitField(ACC_PUBLIC, mappings.field("net/minecraft/entity/Entity", name), "F", null, null).visitEnd()
			}
			entityNode.methods.single { it.name == look && it.desc == descriptor }.accept(writer)
			val method = writer.visitMethod(ACC_PUBLIC, factory.name, factory.desc, null, null)
			method.visitCode()
			method.visitTypeInsn(NEW, vector)
			method.visitInsn(DUP)
			method.visitMethodInsn(INVOKESPECIAL, vector, "<init>", "()V", false)
			for ((index, name) in listOf("pitch", "yaw").withIndex()) {
				method.visitInsn(DUP)
				method.visitVarInsn(FLOAD, index + 1)
				method.visitFieldInsn(PUTFIELD, vector, name, "F")
			}
			method.visitInsn(ARETURN)
			method.visitMaxs(0, 0)
			method.visitEnd()
		}
		type(living, entity) { writer ->
			for (name in listOf("rotationYawHead", "prevRotationYawHead")) {
				writer.visitField(ACC_PUBLIC, mappings.field("net/minecraft/entity/EntityLivingBase", name), "F", null, null).visitEnd()
			}
			livingNode.methods.single { it.name == look && it.desc == descriptor }.accept(writer)
		}
		type(player, living) {}
		return object : ClassLoader(javaClass.classLoader) {
			override fun loadClass(name: String, resolve: Boolean): Class<*> {
				val bytes = classes[name] ?: return super.loadClass(name, resolve)
				val type = findLoadedClass(name) ?: defineClass(name, bytes, 0, bytes.size)
				if (resolve) resolveClass(type)
				return type
			}
		}
	}

	private fun read(bytes: ByteArray) = ClassNode().also { ClassReader(bytes).accept(it, 0) }

	private fun clientBytes(owner: String): ByteArray = JarFile(System.getProperty("artemis.clientJar")).use { jar ->
		jar.getInputStream(jar.getJarEntry("$owner.class")).use { it.readBytes() }
	}
}
