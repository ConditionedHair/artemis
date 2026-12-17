package com.github.conditioner.artemis.mod.impl.optimizations.culling.occlusion

import java.util.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The Kotlin tracer must answer exactly as the original Java library does.
 *
 * `occlusion/original-results.txt` was recorded by running these same scenarios through
 * LogisticsCraft/OcclusionCulling at b3b6fdd73e05b179b8579b0a6205463c26f4285c: one line per scene,
 * one character per box (1 visible, 0 hidden). The scenario rules below must not change without
 * re-recording it from that commit. Scenes vary reach, block density, unloaded chunks, cache
 * resets, boxes around the camera, and cameras on block borders, which exercise the axis-aligned
 * and float-rounded ray paths.
 */
class OcclusionCullingInstanceTest {
	@Test
	fun `matches the original library`() {
		val expected = checkNotNull(javaClass.getResource("/occlusion/original-results.txt")).readText().lines().filter { it.isNotEmpty() }
		assertEquals(500, expected.size)
		val mismatches = expected.indices.filter { scene -> traceScene(scene) != expected[scene] }
		assertTrue(mismatches.isEmpty(), "Scenes differing from the original: $mismatches")
		val all = expected.joinToString("")
		assertTrue('0' in all && '1' in all, "Recorded results must cover both visible and hidden boxes")
	}

	private fun traceScene(scene: Int): String {
		val random = Random(0x0CC1L + scene)
		val reach = 8 + random.nextInt(121)
		val density = random.nextInt(70)
		val seed = random.nextInt()
		val unloadedEvery = if (random.nextInt(4) == 0) 2 + random.nextInt(6) else 0
		val snapMode = random.nextInt(4)
		val camera = Vec3d(
			snap(random.nextDouble() * 64 - 32, snapMode),
			snap(40 + random.nextDouble() * 40, snapMode),
			snap(random.nextDouble() * 64 - 32, snapMode),
		)
		val tracer = OcclusionCullingInstance(reach, NoiseWorld(seed, density, unloadedEvery))
		val span = reach - 7.0
		return buildString {
			repeat(60) {
				if (random.nextInt(8) == 0) tracer.resetCache()
				var centerX = camera.x
				var centerY = camera.y
				var centerZ = camera.z
				if (random.nextInt(10) != 0) {
					centerX += (random.nextDouble() * 2 - 1) * span
					centerY += (random.nextDouble() * 2 - 1) * span
					centerZ += (random.nextDouble() * 2 - 1) * span
				}
				val width = 0.2 + random.nextDouble() * 6
				val height = 0.2 + random.nextDouble() * 6
				val visible = tracer.isAABBVisible(
					Vec3d(centerX - width / 2, centerY, centerZ - width / 2),
					Vec3d(centerX + width / 2, centerY + height, centerZ + width / 2),
					camera,
				)
				append(if (visible) '1' else '0')
			}
		}
	}

	private fun snap(value: Double, mode: Int): Double =
		when (mode) {
			1 -> Math.floor(value) + 0.05
			2 -> Math.floor(value) + 0.5
			3 -> Math.floor(value)
			else -> value
		}

	/** Deterministic block noise; `unloadedEvery` of 0 keeps every chunk loaded. */
	private class NoiseWorld(private val seed: Int, private val density: Int, private val unloadedEvery: Int) : DataProvider {
		override fun prepareChunk(chunkX: Int, chunkZ: Int): Boolean =
			unloadedEvery == 0 || (mix(seed * 31 xor mix(chunkX * 0x632be5ab xor mix(chunkZ))) and 0x7fffffff) % unloadedEvery != 0

		override fun isOpaqueFullCube(x: Int, y: Int, z: Int): Boolean =
			(mix(seed xor mix(x * 0x1f1f1f1f xor mix(y * 0x3b9aca07 xor mix(z)))) and 0x7fffffff) % 100 < density
	}

	private companion object {
		fun mix(value: Int): Int {
			var hash = value
			hash = hash xor (hash ushr 16)
			hash *= 0x85ebca6b.toInt()
			hash = hash xor (hash ushr 13)
			hash *= 0xc2b2ae35.toInt()
			return hash xor (hash ushr 16)
		}
	}
}
