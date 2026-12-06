package com.github.conditioner.artemis.perf

import java.nio.file.Files
import java.nio.file.Path
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class FramePhaseCsvTest {
	@get:Rule val temporary = TemporaryFolder()

	@Before
	@After
	fun resetCapture() {
		FramePhaseCsv.reset()
		System.clearProperty("artemis.perf.dir")
	}

	@Test
	fun rowCarriesEveryBucketAndTheDerivedTotal() {
		assertEquals(
			"1000,3,8,4,2,14,214,7\n",
			FramePhaseCsv.row(1_000, FramePhaseData(8, 4, 2, 3), 214, 7),
		)
	}

	@Test
	fun captureWritesOneHeaderAndOneRowPerSecond() {
		val directory = temporary.newFolder().toPath()
		System.setProperty("artemis.perf.dir", directory.toString())
		val data = FramePhaseData(8, 4, 2, 3)
		FramePhaseCsv.append(1_000_000_000, data, 10, 0)
		FramePhaseCsv.append(1_500_000_000, data, 11, 0)
		FramePhaseCsv.append(2_000_000_000, data, 12, 1)
		FramePhaseCsv.close()
		val path = requireNotNull(FramePhaseCsv.file) { "capture path" }
		assertEquals(directory, path.parent)
		val lines = read(path)
		assertEquals(3, lines.size)
		assertEquals(
			"nanos,samples,render_ns,overlay_ns,client_ns,total_ns,gui_calls,discarded",
			lines[0],
		)
		assertEquals("1000000000,3,8,4,2,14,10,0", lines[1])
		assertEquals("2000000000,3,8,4,2,14,12,1", lines[2])
	}

	@Test
	fun aSecondCaptureStartsItsOwnFile() {
		val directory = temporary.newFolder().toPath()
		System.setProperty("artemis.perf.dir", directory.toString())
		val data = FramePhaseData(1, 1, 1, 1)
		FramePhaseCsv.append(0, data, 0, 0)
		val first = requireNotNull(FramePhaseCsv.file)
		FramePhaseCsv.reset()
		FramePhaseCsv.append(0, data, 0, 0)
		val second = requireNotNull(FramePhaseCsv.file)
		assertEquals(2, Files.newDirectoryStream(directory).use { it.count() })
		assertEquals(first.parent, second.parent)
	}

	private fun read(path: Path): List<String> = Files.readAllLines(path)
}
