package com.github.conditioner.artemis.mod.impl.latency

import java.awt.Color
import org.junit.Assert.*
import org.junit.Test

class LatencyStateTest {
	private class Request : PingRequest {
		override var complete = false
		override var result: Long? = null
		var closed = false
		var ticks = 0
		override fun tick() { ticks++ }
		override fun close() { closed = true }
		fun finish(value: Long?) { result = value; complete = true }
	}

	private class Fixture {
		val requests = mutableListOf<Request>()
		val addresses = mutableListOf<String>()
		val state = LatencyState { address ->
			addresses += address
			Request().also { requests += it }
		}
		var session: Any? = Any()
		var address: String? = "example.org"
		fun tick(now: Long, enabled: Boolean = true, interval: Long = 1000) =
			state.tick(now, session, address, enabled, interval)
	}

	@Test fun unknownAndSingleplayerAndPreviewUseReferencePlaceholders() {
		val fixture = Fixture()
		assertEquals("-1ms / -1 / -1", fixture.state.text("#pingms / #avg / #high"))
		assertEquals("0 0 0", fixture.state.text("#ping #avg #high", singleplayer = true))
		fixture.tick(0)
		fixture.requests.last().finish(35)
		fixture.tick(1)
		assertEquals("-1 -1 -1", fixture.state.text("#ping #avg #high", preview = true))
	}

	@Test fun recordsOnlyCompletedMeasurementsAndWaitsIntervalAfterCompletion() {
		val fixture = Fixture()
		fixture.tick(0)
		fixture.tick(500)
		assertEquals(1, fixture.requests.size)
		fixture.requests.last().finish(31)
		fixture.tick(600)
		assertTrue(fixture.requests.last().closed)
		fixture.tick(1599)
		assertEquals(1, fixture.requests.size)
		fixture.tick(1600)
		assertEquals(2, fixture.requests.size)
		fixture.requests.last().finish(80)
		fixture.tick(1700)
		repeat(10) { fixture.tick(1701L + it) }
		assertEquals("80 55 80 / 80 #other", fixture.state.text("#ping #avg #high / #ping #other"))
	}

	@Test fun failureKeepsLastGoodSampleAndDoesNotPolluteAverage() {
		val fixture = Fixture()
		fixture.tick(0)
		fixture.requests.last().finish(25)
		fixture.tick(100)
		fixture.tick(1100)
		fixture.requests.last().finish(null)
		fixture.tick(1200)
		assertEquals("25 25 25", fixture.state.text("#ping #avg #high"))
		fixture.tick(2200)
		fixture.requests.last().finish(45)
		fixture.tick(2300)
		assertEquals(35L, fixture.state.average)
	}

	@Test fun timeoutClosesRequestAndLateResultsAreNeverSampled() {
		val fixture = Fixture()
		fixture.tick(0)
		val expired = fixture.requests.single()
		fixture.tick(4999)
		assertFalse(expired.closed)
		fixture.tick(5000)
		assertTrue(expired.closed)
		expired.finish(900)
		fixture.tick(5999)
		assertNull(fixture.state.ping)
		fixture.tick(6000)
		assertEquals(2, fixture.requests.size)
	}

	@Test fun changingAddressOrReconnectingSameServerResetsStatisticsAndCancelsOldRequests() {
		val fixture = Fixture()
		fixture.tick(0)
		fixture.requests.last().finish(75)
		fixture.tick(100)
		fixture.tick(1100)
		val old = fixture.requests.last()
		fixture.session = Any()
		fixture.tick(1200)
		assertTrue(old.closed)
		assertNull(fixture.state.ping)
		assertEquals(0L, fixture.state.average)
		assertEquals(0L, fixture.state.highest)
		old.finish(1000)
		fixture.requests.last().finish(20)
		fixture.tick(1300)
		assertEquals("20 20 20", fixture.state.text("#ping #avg #high"))
		fixture.address = "other.org:25566"
		fixture.tick(1400)
		assertEquals("other.org:25566", fixture.addresses.last())
		assertNull(fixture.state.ping)
	}

	@Test fun disablingAndDisconnectingReleaseRequestsWithoutStartingMore() {
		val fixture = Fixture()
		fixture.tick(0)
		fixture.tick(100, enabled = false)
		assertTrue(fixture.requests.single().closed)
		fixture.tick(6000, enabled = false)
		assertEquals(1, fixture.requests.size)
		fixture.tick(6100)
		assertEquals(2, fixture.requests.size)
		fixture.session = null
		fixture.address = null
		fixture.tick(6200)
		assertTrue(fixture.requests.last().closed)
		fixture.tick(10000)
		assertEquals(2, fixture.requests.size)
	}

	@Test fun singleplayerNeverRequestsAndIntervalIsClamped() {
		val fixture = Fixture()
		fixture.address = null
		fixture.tick(0)
		assertTrue(fixture.requests.isEmpty())
		fixture.address = "server"
		fixture.tick(1)
		fixture.requests.last().finish(1)
		fixture.tick(2, interval = 0)
		fixture.tick(1001)
		assertEquals(1, fixture.requests.size)
		fixture.tick(1002)
		fixture.requests.last().finish(2)
		fixture.tick(1003, interval = Long.MAX_VALUE)
		fixture.tick(6002)
		assertEquals(2, fixture.requests.size)
		fixture.tick(6003)
		assertEquals(3, fixture.requests.size)
	}

	@Test fun qualityMatchesGreenToRedThresholdsAndRetainsOpacity() {
		assertEquals(Color(0x1B, 0x7F, 0x3B, 123), LatencyColor.forPing(30, 123))
		assertEquals(LatencyColor.forPing(30, 123), LatencyColor.forPing(0, 123))
		assertEquals(Color(0xFF, 0x55, 0x55, 123), LatencyColor.forPing(200, 123))
		assertEquals(LatencyColor.forPing(200, 123), LatencyColor.forPing(999, 123))
		assertEquals(123, LatencyColor.forPing(100, 123).alpha)
	}
}
