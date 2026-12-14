package com.github.conditioner.artemis.perf

import java.io.BufferedWriter
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.nio.file.StandardOpenOption
import java.util.Locale

/**
 * Appends one row per second so a baseline run can be compared numerically rather than by eye.
 *
 * The destination is `-Dartemis.perf.dir`, defaulting to `.cache/perf` in the working directory.
 * Capture is opt-in through the FPS HUD and stops permanently after the first write failure.
 */
internal object FramePhaseCsv {
	private const val INTERVAL = 1_000_000_000L
	private const val HEADER =
		"nanos,samples,render_ns,overlay_ns,client_ns,total_ns,gui_calls,discarded\n"

	private var writer: BufferedWriter? = null
	private var lastWrite = Long.MIN_VALUE
	private var failed = false
	private var sequence = 0

	/** Destination of the current capture, or null when no capture has started. */
	var file: Path? = null
		private set

	fun row(now: Long, data: FramePhaseData, calls: Long, discarded: Long): String =
		String.format(
			Locale.ROOT,
			"%d,%d,%d,%d,%d,%d,%d,%d\n",
			now,
			data.samples,
			data.renderNanos,
			data.overlayNanos,
			data.clientNanos,
			data.totalNanos,
			calls,
			discarded,
		)

	fun append(now: Long, data: FramePhaseData, calls: Long, discarded: Long) {
		if (failed) return
		if (lastWrite != Long.MIN_VALUE && now - lastWrite < INTERVAL) return
		val out = writer ?: open() ?: return
		lastWrite = now
		try {
			out.write(row(now, data, calls, discarded))
			out.flush()
		} catch (failure: IOException) {
			failure.printStackTrace()
			failed = true
			close()
		}
	}

	fun close() {
		try {
			writer?.close()
		} catch (failure: IOException) {
			failure.printStackTrace()
		} finally {
			writer = null
		}
	}

	fun reset() {
		close()
		lastWrite = Long.MIN_VALUE
		failed = false
		file = null
	}

	private fun open(): BufferedWriter? {
		try {
			val directory = Paths.get(System.getProperty("artemis.perf.dir", ".cache/perf"))
			Files.createDirectories(directory)
			// The sequence keeps two captures opened in the same millisecond apart.
			val name = "frame-phases-${System.currentTimeMillis()}-${sequence++}.csv"
			val destination = directory.resolve(name)
			val out =
				Files.newBufferedWriter(
					destination,
					StandardOpenOption.CREATE,
					StandardOpenOption.TRUNCATE_EXISTING,
					StandardOpenOption.WRITE,
				)
			out.write(HEADER)
			out.flush()
			writer = out
			file = destination
			return out
		} catch (failure: IOException) {
			failure.printStackTrace()
			failed = true
			return null
		}
	}
}
