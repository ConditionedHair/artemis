package com.github.conditioner.artemis.cape

import java.awt.image.BufferedImage
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.Executor
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

class Cape internal constructor(val texture: Any, val hasElytra: Boolean)

internal interface CapeTextures {
	fun upload(name: String, image: BufferedImage): Any

	fun release(name: String)
}

internal class CapeStore(
	private val fetcher: CapeFetcher,
	private val textures: CapeTextures,
	private val executor: Executor = backgroundExecutor(),
	private val clock: () -> Long = System::nanoTime,
) {
	private sealed class Entry {
		class Loading(val generation: Int) : Entry()

		class Ready(val cape: Cape, val textureName: String) : Entry()

		object Absent : Entry()

		class Failed(val at: Long) : Entry()
	}

	private sealed class Outcome {
		class Found(val image: CapeImage) : Outcome()

		object Missing : Outcome()

		object Failed : Outcome()
	}

	private class Download(val png: ByteArray?)

	private class Loaded(val name: String, val generation: Int, val outcome: Outcome)

	private val entries = HashMap<String, Entry>()
	private val downloads = ConcurrentHashMap<String, Download>()
	private val loaded = ConcurrentLinkedQueue<Loaded>()
	private var uploads = 0

	@Volatile
	private var generation = 0

	fun cape(playerName: String): Cape? {
		when (val entry = entries[playerName]) {
			is Entry.Ready -> return entry.cape
			is Entry.Loading, Entry.Absent -> return null
			is Entry.Failed -> if (clock() - entry.at < RETRY_DELAY_NANOS) return null
			null -> if (!PLAYER_NAME.matches(playerName)) return null
		}
		request(playerName)
		return null
	}

	fun uploadLoaded() {
		while (true) {
			val result = loaded.poll() ?: return
			val entry = entries[result.name] as? Entry.Loading ?: continue
			if (entry.generation != result.generation) continue
			entries[result.name] = when (val outcome = result.outcome) {
				is Outcome.Found -> upload(result.name, outcome.image)
				Outcome.Missing -> Entry.Absent
				Outcome.Failed -> Entry.Failed(clock())
			}
		}
	}

	fun clear() {
		if (entries.isEmpty()) return
		generation++
		val iterator = entries.values.iterator()
		while (iterator.hasNext()) {
			val entry = iterator.next()
			if (entry is Entry.Ready) textures.release(entry.textureName)
			if (entry is Entry.Ready || entry is Entry.Loading) iterator.remove()
		}
	}

	private fun request(name: String) {
		val requested = generation
		entries[name] = Entry.Loading(requested)
		executor.execute {
			if (requested == generation) loaded += Loaded(name, requested, load(name))
		}
	}

	private fun load(name: String): Outcome =
		try {
			val download = downloads[name] ?: Download(fetcher.fetch(name)).also { downloads[name] = it }
			download.png?.let(CapeImage::decode)?.let(Outcome::Found) ?: Outcome.Missing
		} catch (_: IOException) {
			Outcome.Failed
		} catch (failure: RuntimeException) {
			System.err.println("[Artemis] Cannot load a cape: $failure")
			Outcome.Failed
		}

	private fun upload(name: String, cape: CapeImage): Entry {
		val textureName = "cape/${uploads++}"
		return try {
			Entry.Ready(Cape(textures.upload(textureName, cape.image), cape.hasElytra), textureName)
		} catch (failure: RuntimeException) {
			System.err.println("[Artemis] Cannot upload the cape of $name: $failure")
			Entry.Absent
		}
	}

	companion object {
		val RETRY_DELAY_NANOS: Long = TimeUnit.MINUTES.toNanos(1)
		private const val THREADS = 2
		private const val IDLE_SECONDS = 30L
		private val PLAYER_NAME = Regex("[A-Za-z0-9_]{1,16}")

		private fun backgroundExecutor(): Executor =
			ThreadPoolExecutor(THREADS, THREADS, IDLE_SECONDS, TimeUnit.SECONDS, LinkedBlockingQueue()) { task ->
				Thread(task, "Artemis Capes").apply { isDaemon = true }
			}.apply { allowCoreThreadTimeOut(true) }
	}
}
