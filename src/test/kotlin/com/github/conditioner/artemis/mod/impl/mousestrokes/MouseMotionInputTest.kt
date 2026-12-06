package com.github.conditioner.artemis.mod.impl.mousestrokes

import java.net.URLClassLoader
import org.junit.Assert.*
import org.junit.Test

class MouseMotionInputTest {
	@Test
	fun cumulativePhysicalCountsAreNonConsumingAndInvertVerticalMotion() {
		val tracker = MouseMotionTracker()
		val source = Any()
		assertEquals(MouseMotionSample(source, 0.0, 0.0), tracker.sample(source))
		tracker.record(12, 8)
		val first = tracker.sample(source)
		assertEquals(MouseMotionSample(source, 12.0, -8.0), first)
		assertEquals(first, tracker.sample(source))
		tracker.record(-3, -5)
		assertEquals(MouseMotionSample(source, 9.0, -3.0), tracker.sample(source))
		// A stationary or pitch-clamped camera cannot suppress subsequent physical motion.
		tracker.record(0, 40)
		assertEquals(MouseMotionSample(source, 9.0, -43.0), tracker.sample(source))
	}

	@Test
	fun countsDoNotOverflowWhenAccumulatingOrNegatingIntegerDeltas() {
		val tracker = MouseMotionTracker()
		val source = Any()
		repeat(2) { tracker.record(Int.MAX_VALUE, Int.MIN_VALUE) }
		assertEquals(MouseMotionSample(source, 4294967294.0, 4294967296.0), tracker.sample(source))
	}

	@Test
	fun streamIdentityChangesForWorldPlayerSessionModeAndInactiveGaps() {
		val state = MouseMotionSession()
		var world = Any()
		var player = Any()
		var session = Any()
		var previous = state.source(world, player, session, false)
		assertSame(previous, state.source(world, player, session, false))
		world = Any()
		var next = state.source(world, player, session, false)
		assertNotSame(previous, next)
		previous = next
		player = Any()
		next = state.source(world, player, session, false)
		assertNotSame(previous, next)
		previous = next
		session = Any()
		next = state.source(world, player, session, false)
		assertNotSame(previous, next)
		previous = next
		next = state.source(world, player, session, true)
		assertNotSame(previous, next)
		assertSame(next, state.source(world, player, session, true))
		previous = next
		next = state.source(world, player, session, false)
		assertNotSame(previous, next)
		state.reset()
		assertNotSame(next, state.source(world, player, session, false))
	}

	@Test
	fun streamIdentityDoesNotUseWorldOrPlayerEquality() {
		val state = MouseMotionSession()
		val firstWorld = String(charArrayOf('w'))
		val equalWorld = String(charArrayOf('w'))
		val player = Any()
		val session = Any()
		assertEquals(firstWorld, equalWorld)
		val source = state.source(firstWorld, player, session, false)
		assertNotSame(source, state.source(equalWorld, player, session, false))
	}

	@Test
	fun initialisingAccessInputAndTransformerDoesNotResolveGameClasses() {
		val feature = "com.github.conditioner.artemis.mod.impl.mousestrokes."
		val transformer = "com.github.conditioner.artemis.platform.minecraft189.transform.MouseMotionTransformer"
		val attempted = mutableListOf<String>()
		val location = MouseMotionAccess::class.java.protectionDomain.codeSource.location
		object : URLClassLoader(arrayOf(location), javaClass.classLoader) {
			override fun loadClass(name: String, resolve: Boolean): Class<*> {
				if (name.startsWith("net.minecraft.")) {
					attempted += name
					throw ClassNotFoundException("Game access during initialisation: $name")
				}
				if (name.startsWith(feature) || name.startsWith(transformer)) {
					return (findLoadedClass(name) ?: findClass(name)).also { if (resolve) resolveClass(it) }
				}
				return super.loadClass(name, resolve)
			}
		}.use { loader ->
			for (name in listOf("MouseMotionAccess", "MouseMotionInput")) {
				val type = Class.forName(feature + name, true, loader)
				assertNotNull(type.getField("INSTANCE").get(null))
				assertTrue(type.declaredMethods.isNotEmpty())
			}
			val type = Class.forName(transformer, true, loader)
			assertNotNull(type.getDeclaredConstructor().newInstance())
			assertTrue(type.methods.isNotEmpty())
		}
		assertTrue("Unexpected eager game resolution: $attempted", attempted.isEmpty())
	}
}
