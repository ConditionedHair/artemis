package com.github.conditioner.artemis.launcher.game

class LaunchProgress(private val version: String, private val runTask: String) {
	private var tasks = 0
	private var explaining = false

	var progress = 0.0
		private set
	var detail = "Checking your account"
		private set
	var isStarting = false
		private set
	var isOpen = false
		private set
	var failure: String? = null
		private set

	fun build() = advance(BUILD_START, "Building Artemis")

	fun read(line: String) {
		val task = line.removePrefix("> Task ").takeIf { it != line }?.substringBefore(' ')
		when {
			task == runTask -> {
				isStarting = true
				advance(GAME_START, "Starting Minecraft $version")
			}
			task != null -> {
				tasks++
				val share = tasks / (tasks + TASK_SPREAD)
				advance(
					BUILD_START + (GAME_START - BUILD_START) * share,
					if (PREPARE_TASKS.any(task::contains)) "Checking game files" else "Building Artemis",
				)
			}
			isStarting && "Setting user: " in line -> advance(GAME_LOADING, "Loading Minecraft $version")
			isStarting && READY.any { it.containsMatchIn(line) } -> {
				isOpen = true
				advance(1.0, "Minecraft $version is open")
			}
			line.startsWith("* What went wrong:") -> explaining = true
			explaining && line.isNotBlank() -> {
				failure = line.trim()
				explaining = false
			}
		}
	}

	private fun advance(to: Double, detail: String) {
		progress = maxOf(progress, to)
		this.detail = detail
	}

	private companion object {
		const val BUILD_START = 0.08
		const val GAME_START = 0.62
		const val GAME_LOADING = 0.8
		const val TASK_SPREAD = 8.0
		val PREPARE_TASKS = listOf("prepareClient", "validateClient", "downloadMinecraft", "prepareMinecraft")
		val READY = listOf(Regex("Sound engine started"), Regex("Created: \\d+x\\d+\\S* .*atlas"))
	}
}
