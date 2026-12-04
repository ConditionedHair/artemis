package com.github.conditioner.artemis.platform.minecraft189

import org.junit.Assert.*
import org.junit.Test

class EnderChestSessionTest {
	private data class Stack(var count: Int)

	private val world = Any()
	private val player = Any()
	private val connection = Any()

	private fun session() =
		EnderChestSession<Stack> { it.copy() }.also {
			it.retainSession(world, player, connection)
		}

	private fun window(
		identity: Any = Any(),
		title: Boolean = true,
		actual: Boolean = false,
		slots: List<Stack?> = List(27) { null },
	) = EnderChestWindow(identity, slots.size, actual, title) { slots }

	@Test
	fun unknownDiffersFromKnownEmptyAndClosingRetainsTheObservation() {
		val state = session()
		assertNull(state.contents)
		state.observe(true, null)
		state.observe(null, window())
		assertEquals(List<Stack?>(27) { null }, state.contents)
		state.observe(null, null)
		assertEquals(27, state.contents!!.size)
	}

	@Test
	fun titleAloneIncludingARenamedChestNeverQualifies() {
		val state = session()
		state.observe(null, window())
		assertNull(state.contents)
		state.observe(false, null)
		state.observe(null, window())
		assertNull(state.contents)
	}

	@Test
	fun recentEnderInteractionRequiresBothExpectedTitleAndSize() {
		for (invalid in listOf(window(title = false), window(slots = List(54) { null }))) {
			val state = session()
			state.observe(true, null)
			state.observe(null, invalid)
			assertNull(state.contents)
			state.observe(null, window())
			assertNull("Rejected windows must consume the candidate", state.contents)
		}
	}

	@Test
	fun anotherUseOrExpiredCandidateCannotAuthorizeAChest() {
		val state = session()
		state.observe(true, null)
		state.observe(false, null)
		state.observe(null, window())
		assertNull(state.contents)
		state.observe(true, null)
		repeat(20) { state.observe(null, null) }
		state.observe(null, window())
		assertNull(state.contents)
	}

	@Test
	fun actualEnderInventoryDoesNotDependOnTitleOrInteraction() {
		val state = session()
		state.observe(null, window(actual = true, title = false))
		assertEquals(27, state.contents!!.size)
	}

	@Test
	fun liveWindowUpdatesAndCopiesProtectBothSourceAndCachedSnapshot() {
		val state = session()
		val source = Stack(3)
		val slots = MutableList<Stack?>(27) { null }.apply { this[9] = source }
		val chest = window(slots = slots)
		state.observe(true, chest)
		source.count = 8
		assertEquals(3, state.contents!![9]!!.count)
		state.contents!![9]!!.count = 99
		assertEquals(3, state.contents!![9]!!.count)
		state.observe(null, chest)
		assertEquals(8, state.contents!![9]!!.count)
		slots[9] = null
		state.observe(null, chest)
		assertNull(state.contents!![9])
	}

	@Test
	fun closeCapturesFinalMutationsAfterTheLastTickAndRetainsACopy() {
		val state = session()
		val slots = MutableList<Stack?>(27) { null }.apply { this[0] = Stack(3) }
		val chest = window(slots = slots)
		state.observe(true, chest)
		slots[0] = null
		val moved = Stack(8)
		slots[26] = moved
		state.close(chest)
		moved.count = 99
		state.observe(null, null)
		assertNull(state.contents!![0])
		assertEquals(8, state.contents!![26]!!.count)
		state.contents!![26]!!.count = 42
		assertEquals(8, state.contents!![26]!!.count)
	}

	@Test
	fun openingAndClosingBeforeFirstTickStillCapturesAnAuthorizedChest() {
		val state = session()
		state.useTarget(true)
		state.close(window(slots = List(27) { Stack(4) }))
		assertEquals(4, state.contents!![0]!!.count)
		state.close(window(slots = List(27) { Stack(9) }))
		assertEquals("Closing consumes the interaction candidate", 4, state.contents!![0]!!.count)
	}

	@Test
	fun closingDoesNotAdvanceCandidateExpiryAndActualInventoryNeedsNoCandidate() {
		val state = session()
		state.useTarget(true)
		repeat(19) { state.observe(null, null) }
		state.close(window())
		assertNotNull(state.contents)
		val actual = session()
		actual.close(window(actual = true, title = false))
		assertNotNull(actual.contents)
	}

	@Test
	fun closeRejectsUncorrelatedAndInvalidWindows() {
		for (invalid in listOf(window(title = false), window(slots = List(54) { null }))) {
			val state = session()
			state.useTarget(true)
			state.close(invalid)
			assertNull(state.contents)
			state.close(window())
			assertNull(state.contents)
		}
		val state = session()
		state.close(window())
		assertNull(state.contents)
	}

	@Test
	fun closeAfterSessionChangeCannotReuseAuthorizationOrPreviousSnapshot() {
		val state = session()
		state.observe(true, window())
		state.useTarget(true)
		state.retainSession(Any(), player, connection)
		state.close(window())
		assertNull(state.contents)
		state.retainSession(null, null, null)
		state.close(window(actual = true))
		assertNull(state.contents)
	}

	@Test
	fun genericWindowsCannotOverwriteAKnownSnapshotEvenAfterPriorEnderUse() {
		val state = session()
		state.observe(true, window(slots = List(27) { Stack(1) }))
		state.observe(null, null)
		state.observe(null, window(slots = List(27) { Stack(2) }))
		assertEquals(1, state.contents!![0]!!.count)
	}

	@Test
	fun sessionChangesAndDisconnectInvalidateBothSnapshotAndPendingInteraction() {
		for (change in 0..5) {
			val state = session()
			state.observe(true, window())
			state.observe(true, null)
			state.retainSession(
				when (change) { 0 -> Any(); 3 -> null; else -> world },
				when (change) { 1 -> Any(); 4 -> null; else -> player },
				when (change) { 2 -> Any(); 5 -> null; else -> connection },
			)
			assertNull(state.contents)
			state.observe(null, window())
			assertNull(state.contents)
		}
	}

	@Test
	fun identicalSessionPreservesContentsAndResetDropsThem() {
		val state = session()
		state.observe(true, window())
		state.retainSession(world, player, connection)
		assertNotNull(state.contents)
		state.reset()
		assertNull(state.contents)
	}
}
