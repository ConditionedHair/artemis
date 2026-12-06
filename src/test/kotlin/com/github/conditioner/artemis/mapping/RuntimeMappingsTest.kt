package com.github.conditioner.artemis.mapping

import java.io.ByteArrayInputStream
import org.junit.Assert.*
import org.junit.Test

class RuntimeMappingsTest {
	private val fixture =
		"""
		# Both overloads deliberately have different obfuscated names.
		PK: net/minecraft net/minecraft
		CL: a net/minecraft/example/Parent
		CL: b net/minecraft/example/Child
		CL: a${'$'}c net/minecraft/example/Parent${'$'}Nested
		FD: a/x net/minecraft/example/Parent/value
		MD: a/f (I)La; net/minecraft/example/Parent/find (I)Lnet/minecraft/example/Parent;
		MD: a/g (J)Lb; net/minecraft/example/Parent/find (J)Lnet/minecraft/example/Child;
		MD: a/h ()V net/minecraft/example/Parent/update ()V
		MD: b/h ()V net/minecraft/example/Child/update ()V
		""".trimIndent()

	private val parent = "net/minecraft/example/Parent"
	private val child = "net/minecraft/example/Child"

	@Test
	fun mapsReadableClassesIncludingDotsAndNestedClasses() {
		val mappings = RuntimeMappings.fromSrg(fixture, true)
		assertEquals("a", mappings[parent])
		assertEquals("a", mappings["net.minecraft.example.Parent"])
		assertEquals("a${'$'}c", mappings["$parent${'$'}Nested"])
		assertEquals("java/lang/String", mappings["java.lang.String"])
	}

	@Test
	fun remapsEveryReferenceInMethodAndArrayDescriptors() {
		val mappings = RuntimeMappings.fromSrg(fixture, true)
		assertEquals(
			"([[La;I[Ljava/lang/String;)[La${'$'}c;",
			mappings.descriptor("([[L$parent;I[Ljava/lang/String;)[L$parent${'$'}Nested;"),
		)
		assertEquals("[[Lb;", mappings.descriptor("[[L$child;"))
		assertEquals("(ZBCSIJFD)V", mappings.descriptor("(ZBCSIJFD)V"))
	}

	@Test
	fun matchesMethodsByReadableOwnerNameAndFullDescriptor() {
		val mappings = RuntimeMappings.fromSrg(fixture, true)
		assertEquals("f", mappings.method(parent, "find", "(I)L$parent;"))
		assertEquals("g", mappings.method(parent.replace('/', '.'), "find", "(J)L$child;"))
		assertEquals("x", mappings.field(parent.replace('/', '.'), "value"))
	}

	@Test
	fun namedResolverValidatesSymbolsButPreservesReadableNames() {
		val mappings = RuntimeMappings.fromSrg(fixture, false)
		assertEquals(parent, mappings[parent.replace('/', '.')])
		assertEquals("find", mappings.method(parent, "find", "(I)L$parent;"))
		assertEquals("value", mappings.field(parent, "value"))
		assertEquals("([L$parent;)L$child;", mappings.descriptor("([L$parent;)L$child;"))
	}

	@Test
	fun failsExplicitlyForUnknownVanillaSymbolsInEitherNamespace() {
		for (obfuscated in listOf(true, false)) {
			val mappings = RuntimeMappings.fromSrg(fixture, obfuscated)
			failsWith("Unknown vanilla class") { mappings["net/minecraft/example/Typo"] }
			failsWith("Unknown vanilla method") { mappings.method(parent, "find", "()V") }
			failsWith("Unknown vanilla field") { mappings.field(parent, "missing") }
			failsWith("Unknown vanilla class") {
				mappings.descriptor("()[Lnet/minecraft/example/Typo;")
			}
		}
	}

	@Test
	fun inheritedMembersRequireDeclaringOwnerUnlessSrgListsSubclassEntry() {
		val mappings = RuntimeMappings.fromSrg(fixture, true)
		assertEquals("h", mappings.method(child, "update", "()V"))
		assertEquals("h", mappings.method(parent, "update", "()V"))
		// SRG has no hierarchy, so matching a same-named member on another owner is unsafe.
		failsWith("Unknown vanilla field") { mappings.field(child, "value") }
		assertEquals("x", mappings.field(parent, "value"))
	}

	@Test
	fun externalSymbolsAndJvmConstructorsPassThrough() {
		val mappings = RuntimeMappings.fromSrg(fixture, true)
		assertEquals("GuiOptionSliderOF", mappings["GuiOptionSliderOF"])
		assertEquals("mouseDragged", mappings.method("GuiOptionSliderOF", "mouseDragged", "()V"))
		assertEquals("shaderOption", mappings.field("net/optifine/ShaderOption", "shaderOption"))
		assertEquals("<init>", mappings.method(parent, "<init>", "()V"))
		assertEquals("<clinit>", mappings.method(parent, "<clinit>", "()V"))
	}

	@Test
	fun parsesStreamsAndClosesThem() {
		var closed = false
		val stream = object : ByteArrayInputStream(fixture.toByteArray(Charsets.UTF_8)) {
			override fun close() {
				closed = true
				super.close()
			}
		}
		assertEquals("a", RuntimeMappings.fromSrg(stream, true)[parent])
		assertTrue(closed)
	}

	@Test
	fun rejectsMalformedSrgWithLineNumber() {
		failsWith("line 2") { RuntimeMappings.fromSrg("# comment\nFD: missing", true) }
		failsWith("line 1") { RuntimeMappings.fromSrg("MD: a ()V missing ()V", true) }
		failsWith("line 1") { RuntimeMappings.fromSrg("UNKNOWN: a b", true) }
	}

	@Test
	fun bundledMappingsResolveRealSymbolsWithoutGameClasses() {
		val obfuscated = RuntimeMappings.obfuscated
		val named = RuntimeMappings.named
		assertSame(obfuscated, RuntimeMappings.forClass("ave"))
		assertSame(named, RuntimeMappings.forClass("net/minecraft/client/Minecraft"))
		assertSame(named, RuntimeMappings.forClass("net.optifine.shaders.gui.GuiSliderShaderOption"))
		assertSame(named, RuntimeMappings.forClass("GuiOptionSliderOF"))
		assertEquals("ave", obfuscated["net.minecraft.client.Minecraft"])
		assertEquals("axu", obfuscated["net/minecraft/client/gui/GuiScreen"])
		assertEquals(
			"A",
			obfuscated.method(
				"net/minecraft/client/Minecraft",
				"getMinecraft",
				"()Lnet/minecraft/client/Minecraft;",
			),
		)
		assertEquals("l", obfuscated.field("net/minecraft/client/gui/GuiScreen", "width"))
		assertEquals("ae", obfuscated.field("net/minecraft/client/settings/GameSettings", "keyBindSprint"))
		assertEquals("width", named.field("net/minecraft/client/gui/GuiScreen", "width"))
		assertEquals("(Lave;II)V", obfuscated.descriptor("(Lnet/minecraft/client/Minecraft;II)V"))
	}

	@Test
	fun configuredResolverBridgesReadableSymbolsThroughCustomAndPartialMappings() {
		val custom = Mappings(("ave: custom/Client\n A()Lave; -> instance\n" +
			"bfk: custom/Renderer\n x -> customFov\n" +
			"bfn: custom/ItemRenderer\n b(FF)V -> transform\n").byteInputStream())
		val mappings = RuntimeMappings.configured(custom)
		assertEquals("custom/Client", mappings["net/minecraft/client/Minecraft"])
		assertEquals("instance", mappings.method("net/minecraft/client/Minecraft", "getMinecraft", "()Lnet/minecraft/client/Minecraft;"))
		assertEquals("transform", mappings.method("net/minecraft/client/renderer/ItemRenderer", "transformFirstPersonItem", "(FF)V"))
		assertEquals("customFov", mappings.field("net/minecraft/client/renderer/EntityRenderer", "fovModifierHand"))
		assertEquals("y", mappings.field("net/minecraft/client/renderer/EntityRenderer", "fovModifierHandPrev"))
		assertEquals("(Lcustom/Client;Laxu;)V", mappings.descriptor("(Lnet/minecraft/client/Minecraft;Lnet/minecraft/client/gui/GuiScreen;)V"))
		assertSame(RuntimeMappings.obfuscated, RuntimeMappings.configured(null))
	}

	@Test
	fun matchesPartiallyMappedMembersIndependentlyOfOwnerNamespace() {
		val button = "net/minecraft/client/gui/GuiButton"
		for (name in listOf("displayString", "j")) assertTrue(RuntimeMappings.matchesField(button, "displayString", name))
		assertFalse(RuntimeMappings.matchesField(button, "displayString", "missing"))
		val descriptor = "(Lnet/minecraft/client/Minecraft;II)V"
		for (name in listOf("mouseDragged", "b")) assertTrue(RuntimeMappings.matchesMethod(button, "mouseDragged", descriptor, name))
		assertSame(RuntimeMappings.obfuscated, RuntimeMappings.forField(button, "width", "f"))
		assertSame(RuntimeMappings.named, RuntimeMappings.forField(button, "width", "width"))
		failsWith("Unknown field spelling") { RuntimeMappings.forField(button, "width", "missing") }
	}

	private fun failsWith(message: String, action: () -> Unit) {
		try {
			action()
			fail("Expected IllegalArgumentException containing '$message'")
		} catch (failure: IllegalArgumentException) {
			assertTrue(failure.message, failure.message!!.contains(message))
		}
	}
}
