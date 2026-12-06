package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.instrumentation.Transformer
import com.github.conditioner.artemis.mapping.RuntimeMappings
import com.github.conditioner.artemis.platform.minecraft189.transform.NametagInventoryTransformer
import com.github.conditioner.artemis.platform.minecraft189.transform.NametagLivingTransformer
import com.github.conditioner.artemis.platform.minecraft189.transform.NametagRenderTransformer
import java.io.File
import java.net.URLClassLoader
import java.lang.reflect.Proxy
import java.util.jar.JarFile
import java.util.zip.ZipFile
import org.junit.Assert.*
import org.junit.Test
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*
import org.objectweb.asm.tree.analysis.Analyzer
import org.objectweb.asm.tree.analysis.BasicVerifier

class NativeNametagTransformersTest {
	private val hooks = "com/github/conditioner/artemis/platform/minecraft189/nametag/NativeNametagHooks"
	private val render = "net/minecraft/client/renderer/entity/Render"
	private val living = "net/minecraft/client/renderer/entity/RendererLivingEntity"
	private val inventory = "net/minecraft/client/gui/inventory/GuiInventory"
	private val symbols = RuntimeMappings.obfuscated

	@Test
	fun officialAndNamedGameBytesVerifyAndPatchesAreIdempotent() {
		for (named in listOf(false, true)) {
			val mappings = if (named) RuntimeMappings.named else symbols
			for (owner in listOf(render, living, inventory)) {
				val type = gameClass(owner, named)
				val originalCalls = calls(type).filterNot { it.owner == hooks }.map { it.owner + "/" + it.name + it.desc }
				patch(type, mappings)
				val once = bytes(type)
				patch(type, mappings)
				assertArrayEquals("$named $owner", once, bytes(type))
				val preserved = calls(type).filterNot { it.owner == hooks }.map { it.owner + "/" + it.name + it.desc }
				if (owner != inventory) assertEquals(originalCalls, preserved)
				else assertEquals(originalCalls.filterNot { it.endsWith(mappings.method("net/minecraft/client/renderer/entity/RenderManager", "renderEntityWithPosYaw", "(Lnet/minecraft/entity/Entity;DDDFF)Z") + mappings.descriptor("(Lnet/minecraft/entity/Entity;DDDFF)Z")) }, preserved)
				for (method in type.methods) Analyzer(BasicVerifier()).analyze(type.name, method)
			}
		}
	}

	@Test
	fun officialRegistrationTargetsOnlyTheIntendedMethods() {
		val registrations = listOf(NametagRenderTransformer(), NametagLivingTransformer(), NametagInventoryTransformer())
		registrations.forEach(Transformer::addTransformer)
		try {
			for (owner in listOf(render, living, inventory)) {
				val original = gameClass(owner, false)
				val result = ClassNode().also { ClassReader(Transformer(null).transform(null, original.name, null, null, bytes(original))).accept(it, 0) }
				assertEquals(owner, if (owner == living) 3 else 1, calls(result).count { it.owner == hooks })
			}
		} finally {
			registrations.forEach(Transformer::removeTransformer)
		}
	}

	@Test
	fun sneakingAndOrdinaryPaintStayAfterVanillaRangeAndEligibilityGates() {
		for (named in listOf(false, true)) {
			val mappings = if (named) RuntimeMappings.named else symbols
			val type = gameClass(living, named)
			patch(type, mappings)
			val method = type.methods.single { it.desc == mappings.descriptor("(Lnet/minecraft/entity/EntityLivingBase;DDD)V") && it.name == mappings.method(living, "renderName", "(Lnet/minecraft/entity/EntityLivingBase;DDD)V") }
			val instructions = method.instructions.toArray().toList()
			val hook = instructions.filterIsInstance<MethodInsnNode>().single { it.owner == hooks }
			assertTrue(instructions.indexOf(hook) > instructions.indexOf(instructions.filterIsInstance<MethodInsnNode>().first { RuntimeMappings.matchesMethod(living, "canRenderName", "(Lnet/minecraft/entity/EntityLivingBase;)Z", it.name) }))
			assertTrue(instructions.take(instructions.indexOf(hook)).any { it.opcode == DCMPL || it.opcode == DCMPG })
			// The original range constants, invisibility and team checks are not replaced.
			assertEquals(listOf(32f, 64f), instructions.filterIsInstance<LdcInsnNode>().mapNotNull { it.cst as? Float }.filter { it == 32f || it == 64f })
			val eligibility = type.methods.single { it.desc == mappings.descriptor("(Lnet/minecraft/entity/EntityLivingBase;)Z") && it.name == mappings.method(living, "canRenderName", "(Lnet/minecraft/entity/EntityLivingBase;)Z") }
			assertTrue(eligibility.instructions.toArray().filterIsInstance<MethodInsnNode>().any { RuntimeMappings.matchesMethod("net/minecraft/entity/Entity", "isInvisibleToPlayer", "(Lnet/minecraft/entity/player/EntityPlayer;)Z", it.name) })
			assertTrue(eligibility.instructions.toArray().filterIsInstance<TableSwitchInsnNode>().isNotEmpty())
		}
	}

	@Test
	fun locallySuppliedOptiFineGameBytesVerifyAndRetainForgeNotificationsAndRanges() {
		org.junit.Assume.assumeTrue(File(".cache/optifine/OptiFine-1.8.9.jar").isFile)
		for (owner in listOf(render, living, inventory)) {
			val type = optifineClass(owner)
			val notifications = calls(type).filter { it.name == "postForgeBusEvent" }.size
			patch(type, symbols)
			assertEquals(notifications, calls(type).count { it.name == "postForgeBusEvent" })
			for (method in type.methods) Analyzer(BasicVerifier()).analyze(type.name, method)
			if (owner == living) {
				assertTrue(type.methods.flatMap { it.instructions.toArray().toList() }.filterIsInstance<FieldInsnNode>().any { it.name == "NAME_TAG_RANGE_SNEAK" })
			}
		}
		loader(optifine = true).use { loader ->
			for (owner in listOf(render, living, inventory)) assertTrue(loader.loadClass(symbols[owner]).declaredMethods.isNotEmpty())
		}
	}

	@Test
	fun packagedHooksLinkAndRealVanillaEligibilityKeepsHiddenEnemiesHidden() {
		loader().use { loader ->
			val entity = loader.loadClass(symbols["net/minecraft/entity/Entity"])
			val livingType = loader.loadClass(symbols[living])
			val playerType = loader.loadClass("fixtures.NativeNametagPlayer")
			val local = allocate(playerType)
			val enemy = allocate(playerType)
			val clientType = loader.loadClass(symbols["net/minecraft/client/Minecraft"])
			val client = allocate(clientType)
			set(clientType, "net/minecraft/client/Minecraft", "theMinecraft", null, client)
			set(clientType, "net/minecraft/client/Minecraft", "thePlayer", client, local)
			val optionsType = loader.loadClass(symbols["net/minecraft/client/settings/GameSettings"])
			val options = allocate(optionsType)
			set(clientType, "net/minecraft/client/Minecraft", "gameSettings", client, options)
			val managerType = loader.loadClass(symbols["net/minecraft/client/renderer/entity/RenderManager"])
			val manager = allocate(managerType)
			set(managerType, "net/minecraft/client/renderer/entity/RenderManager", "livingPlayer", manager, local)
			val renderer = allocate(loader.loadClass(symbols["net/minecraft/client/renderer/entity/RenderPlayer"]))
			set(loader.loadClass(symbols[render]), render, "renderManager", renderer, manager)
			val canRender = livingType.getDeclaredMethod(symbols.method(living, "canRenderName", "(Lnet/minecraft/entity/EntityLivingBase;)Z"), loader.loadClass(symbols["net/minecraft/entity/EntityLivingBase"])).apply { isAccessible = true }
			fun eligible(target: Any) = canRender.invoke(renderer, target) as Boolean
			assertFalse(eligible(local))
			assertTrue(eligible(enemy))
			playerType.getField("hidden").setBoolean(enemy, true)
			assertFalse(eligible(enemy))
			val modType = loader.loadClass("com.github.conditioner.artemis.mod.impl.nametag.NametagsMod")
			val mod = modType.getConstructor().newInstance()
			val settings = modType.getMethod("getSettings").invoke(mod)
			fun setting(key: String, value: Any) { settings.javaClass.getMethod("set", String::class.java, Any::class.java).invoke(settings, key, value) }
			val hookType = loader.loadClass(hooks.replace('/', '.'))
			val paint = hookType.getMethod("renderLabel", loader.loadClass(symbols[render]), entity, String::class.java, Double::class.javaPrimitiveType, Double::class.javaPrimitiveType, Double::class.javaPrimitiveType)
			assertEquals(false, paint.invoke(null, renderer, enemy, "Enemy", 0.0, 0.0, 0.0))
			setting("enabled", true)
			val cameraComparison = hookType.getMethod("isCameraEntity", entity, entity)
			val preview = allocate(loader.loadClass("fixtures.NativeNametagManager"))
			val inventoryCall = hookType.getMethod("renderInventoryEntity", managerType, entity, Double::class.javaPrimitiveType, Double::class.javaPrimitiveType, Double::class.javaPrimitiveType, Float::class.javaPrimitiveType, Float::class.javaPrimitiveType)
			assertEquals(true, inventoryCall.invoke(null, preview, local, 0.0, 0.0, 0.0, 0f, 1f))
			setting("showInInventory", true)
			assertEquals(false, inventoryCall.invoke(null, preview, local, 0.0, 0.0, 0.0, 0f, 1f))
			assertEquals(true, cameraComparison.invoke(null, local, local))
			preview.javaClass.getField("fail").setBoolean(preview, true)
			try {
				inventoryCall.invoke(null, preview, local, 0.0, 0.0, 0.0, 0f, 1f)
				fail("Expected the preview fixture to throw")
			} catch (failure: java.lang.reflect.InvocationTargetException) {
				assertTrue(failure.cause is IllegalStateException)
			}
			assertEquals(true, cameraComparison.invoke(null, local, local))
			set(optionsType, "net/minecraft/client/settings/GameSettings", "thirdPersonView", options, 1)
			assertTrue(eligible(local))
			assertFalse(eligible(enemy))
			playerType.getField("hidden").setBoolean(local, true)
			assertFalse(eligible(local))
			playerType.getField("hidden").setBoolean(local, false)
			set(entity, "net/minecraft/entity/Entity", "riddenByEntity", local, enemy)
			assertFalse(eligible(local))
			set(entity, "net/minecraft/entity/Entity", "riddenByEntity", local, null)
			set(optionsType, "net/minecraft/client/settings/GameSettings", "hideGUI", options, true)
			assertFalse(eligible(local))
			setting("showPlayersWithHiddenHud", true)
			assertTrue(eligible(local))
			assertFalse(eligible(enemy))
			playerType.getField("hidden").setBoolean(enemy, false)
			assertTrue(eligible(enemy))
			// Team NEVER must still reject, even with F1 explicitly enabled.
			val boardType = loader.loadClass(symbols["net/minecraft/scoreboard/Scoreboard"])
			val board = boardType.getConstructor().newInstance()
			val team = boardType.getMethod(symbols.method("net/minecraft/scoreboard/Scoreboard", "createTeam", "(Ljava/lang/String;)Lnet/minecraft/scoreboard/ScorePlayerTeam;"), String::class.java).invoke(board, "hidden")
			val visibilityType = loader.loadClass(symbols["net/minecraft/scoreboard/Team\$EnumVisible"])
			val never = visibilityType.getField(symbols.field("net/minecraft/scoreboard/Team\$EnumVisible", "NEVER")).get(null)
			team.javaClass.getMethod(symbols.method("net/minecraft/scoreboard/ScorePlayerTeam", "setNameTagVisibility", "(Lnet/minecraft/scoreboard/Team\$EnumVisible;)V"), visibilityType).invoke(team, never)
			playerType.getField("team").set(enemy, team)
			assertFalse(eligible(enemy))
			val localTeam = boardType.getMethod(symbols.method("net/minecraft/scoreboard/Scoreboard", "createTeam", "(Ljava/lang/String;)Lnet/minecraft/scoreboard/ScorePlayerTeam;"), String::class.java).invoke(board, "local")
			val setVisibility = team.javaClass.getMethod(symbols.method("net/minecraft/scoreboard/ScorePlayerTeam", "setNameTagVisibility", "(Lnet/minecraft/scoreboard/Team\$EnumVisible;)V"), visibilityType)
			fun teamVisibility(name: String) { setVisibility.invoke(team, visibilityType.getField(symbols.field("net/minecraft/scoreboard/Team\$EnumVisible", name)).get(null)) }
			playerType.getField("team").set(local, localTeam)
			teamVisibility("HIDE_FOR_OTHER_TEAMS")
			assertFalse(eligible(enemy))
			playerType.getField("team").set(local, team)
			assertTrue(eligible(enemy))
			teamVisibility("HIDE_FOR_OWN_TEAM")
			assertFalse(eligible(enemy))
			playerType.getField("team").set(local, localTeam)
			assertTrue(eligible(enemy))
			teamVisibility("NEVER")
			setting("hideAll", true)
			assertEquals(true, paint.invoke(null, renderer, enemy, "Enemy", 0.0, 0.0, 0.0))
			setting("enabled", false)
			assertFalse(eligible(local))
			assertFalse(eligible(enemy))
			// Force JVM verification/linkage without a window or GL renderer initialisation.
			for (owner in listOf(render, living, inventory)) assertTrue(loader.loadClass(symbols[owner]).declaredMethods.isNotEmpty())
		}
	}

	private fun patch(type: ClassNode, mappings: RuntimeMappings) {
		for (method in type.methods) when {
			type.name == mappings[render] && method.name == mappings.method(render, "renderLivingLabel", "(Lnet/minecraft/entity/Entity;Ljava/lang/String;DDDI)V") && method.desc == mappings.descriptor("(Lnet/minecraft/entity/Entity;Ljava/lang/String;DDDI)V") -> NametagRenderTransformer().renderLivingLabel(method)
			type.name == mappings[living] && method.name == mappings.method(living, "canRenderName", "(Lnet/minecraft/entity/EntityLivingBase;)Z") && method.desc == mappings.descriptor("(Lnet/minecraft/entity/EntityLivingBase;)Z") -> NametagLivingTransformer().canRenderName(method)
			type.name == mappings[living] && method.name == mappings.method(living, "renderName", "(Lnet/minecraft/entity/EntityLivingBase;DDD)V") && method.desc == mappings.descriptor("(Lnet/minecraft/entity/EntityLivingBase;DDD)V") -> NametagLivingTransformer().renderName(method)
			type.name == mappings[inventory] && method.name == mappings.method(inventory, "drawEntityOnScreen", "(IIIFFLnet/minecraft/entity/EntityLivingBase;)V") && method.desc == mappings.descriptor("(IIIFFLnet/minecraft/entity/EntityLivingBase;)V") -> NametagInventoryTransformer().drawEntityOnScreen(method)
		}
	}

	private fun calls(type: ClassNode) = type.methods.flatMap { it.instructions.toArray().filterIsInstance<MethodInsnNode>() }
	private fun bytes(type: ClassNode) = ClassWriter(ClassWriter.COMPUTE_MAXS).also { type.accept(it) }.toByteArray()
	private fun gameClass(owner: String, named: Boolean): ClassNode = JarFile(System.getProperty(if (named) "artemis.namedClientJar" else "artemis.clientJar")).use { jar ->
		val name = if (named) owner else symbols[owner]
		ClassNode().also { type -> jar.getInputStream(jar.getJarEntry("$name.class")).use { ClassReader(it).accept(type, 0) } }
	}

	private fun loader(optifine: Boolean = false): URLClassLoader {
		val patched = listOf(render, living, inventory).associate { owner ->
			val type = if (optifine) optifineClass(owner) else gameClass(owner, false)
			patch(type, symbols)
			// The living renderer's unrelated static DynamicTexture requires an OpenGL context.
			// Omit only that initializer in this execution fixture, not in production patches.
			if (owner == living) type.methods.removeAll { it.name == "<clinit>" }
			type.name.replace('/', '.') to bytes(type)
		} + mapOf("fixtures.NativeNametagPlayer" to playerFixture(), "fixtures.NativeNametagManager" to managerFixture())
		val paths = listOf(System.getProperty("artemis.agentJar"), System.getProperty("artemis.clientJar"), ".cache/optifine/OptiFine-1.8.9.jar") + System.getProperty("artemis.gameLibraries").split(File.pathSeparator)
		return object : URLClassLoader(paths.filter { it.isNotEmpty() }.map { File(it).toURI().toURL() }.toTypedArray(), null) {
			override fun findClass(name: String): Class<*> {
				val content = patched[name] ?: if ('.' !in name) getResourceAsStream("$name.class")?.use { it.readBytes() } else null
				return content?.let { defineClass(name, it, 0, it.size) } ?: super.findClass(name)
			}
		}
	}

	/** Apply only the locally supplied OptiFine deltas with its own patch API. */
	private fun optifineClass(owner: String): ClassNode {
		val file = File(".cache/optifine/OptiFine-1.8.9.jar")
		val name = symbols[owner] + ".class"
		URLClassLoader(arrayOf(file.toURI().toURL()), null).use { loader ->
			JarFile(file).use { optifine ->
				val delta = optifine.getJarEntry("patch/$name.xdelta") ?: return gameClass(owner, false)
				JarFile(System.getProperty("artemis.clientJar")).use { game ->
					val patcher = loader.loadClass("optifine.Patcher")
					val providerType = loader.loadClass("optifine.IResourceProvider")
					val configuration = patcher.getMethod("getConfigurationMap", ZipFile::class.java).invoke(null, optifine)
					val patterns = patcher.getMethod("getConfigurationPatterns", Map::class.java).invoke(null, configuration)
					val provider = Proxy.newProxyInstance(loader, arrayOf(providerType)) { _, _, args -> game.getInputStream(game.getJarEntry((args[0] as String).removePrefix("/"))) }
					val bytes = patcher.getMethod("applyPatch", String::class.java, ByteArray::class.java, patterns.javaClass, Map::class.java, providerType).invoke(null, name, optifine.getInputStream(delta).use { it.readBytes() }, patterns, configuration, provider) as ByteArray
					return ClassNode().also { ClassReader(bytes).accept(it, 0) }
				}
			}
		}
	}

	private fun playerFixture(): ByteArray = ClassWriter(ClassWriter.COMPUTE_MAXS).apply {
		val name = "fixtures/NativeNametagPlayer"
		visit(V1_8, ACC_PUBLIC, name, null, symbols["net/minecraft/client/entity/EntityPlayerSP"], null)
		visitField(ACC_PUBLIC, "hidden", "Z", null, null).visitEnd()
		visitField(ACC_PUBLIC, "team", symbols.descriptor("Lnet/minecraft/scoreboard/Team;"), null, null).visitEnd()
		for ((member, descriptor, field) in listOf(
			Triple(symbols.method("net/minecraft/entity/Entity", "isInvisibleToPlayer", "(Lnet/minecraft/entity/player/EntityPlayer;)Z"), symbols.descriptor("(Lnet/minecraft/entity/player/EntityPlayer;)Z"), "hidden"),
			Triple(symbols.method("net/minecraft/entity/EntityLivingBase", "getTeam", "()Lnet/minecraft/scoreboard/Team;"), symbols.descriptor("()Lnet/minecraft/scoreboard/Team;"), "team"),
		)) {
			visitMethod(ACC_PUBLIC, member, descriptor, null, null).apply {
				visitCode()
				visitVarInsn(ALOAD, 0)
				visitFieldInsn(GETFIELD, name, field, if (field == "hidden") "Z" else symbols.descriptor("Lnet/minecraft/scoreboard/Team;"))
				visitInsn(if (field == "hidden") IRETURN else ARETURN)
				visitMaxs(0, 0)
				visitEnd()
			}
		}
		visitEnd()
	}.toByteArray()

	private fun managerFixture(): ByteArray = ClassWriter(ClassWriter.COMPUTE_MAXS).apply {
		val name = "fixtures/NativeNametagManager"
		visit(V1_8, ACC_PUBLIC, name, null, symbols["net/minecraft/client/renderer/entity/RenderManager"], null)
		visitField(ACC_PUBLIC, "fail", "Z", null, null).visitEnd()
		visitMethod(ACC_PUBLIC, symbols.method("net/minecraft/client/renderer/entity/RenderManager", "renderEntityWithPosYaw", "(Lnet/minecraft/entity/Entity;DDDFF)Z"), symbols.descriptor("(Lnet/minecraft/entity/Entity;DDDFF)Z"), null, null).apply {
			visitCode()
			visitVarInsn(ALOAD, 0)
			visitFieldInsn(GETFIELD, name, "fail", "Z")
			val success = org.objectweb.asm.Label()
			visitJumpInsn(IFEQ, success)
			visitTypeInsn(NEW, "java/lang/IllegalStateException")
			visitInsn(DUP)
			visitMethodInsn(INVOKESPECIAL, "java/lang/IllegalStateException", "<init>", "()V", false)
			visitInsn(ATHROW)
			visitLabel(success)
			visitFrame(F_SAME, 0, null, 0, null)
			visitVarInsn(ALOAD, 1)
			visitVarInsn(ALOAD, 1)
			visitMethodInsn(INVOKESTATIC, hooks, "isCameraEntity", symbols.descriptor("(Lnet/minecraft/entity/Entity;Lnet/minecraft/entity/Entity;)Z"), false)
			visitInsn(IRETURN)
			visitMaxs(0, 0)
			visitEnd()
		}
		visitEnd()
	}.toByteArray()

	private fun allocate(type: Class<*>): Any {
		val unsafeType = Class.forName("sun.misc.Unsafe")
		val unsafe = unsafeType.getDeclaredField("theUnsafe").apply { isAccessible = true }.get(null)
		return unsafeType.getMethod("allocateInstance", Class::class.java).invoke(unsafe, type)
	}

	private fun set(type: Class<*>, owner: String, field: String, target: Any?, value: Any?) {
		type.getDeclaredField(symbols.field(owner, field)).apply { isAccessible = true }.set(target, value)
	}
}
