package com.github.conditioner.artemis.launcher.game

import com.github.conditioner.artemis.launcher.GameInstallation
import com.github.conditioner.artemis.launcher.LaunchStage
import com.github.conditioner.artemis.launcher.LaunchState
import com.github.conditioner.artemis.launcher.LauncherFiles
import com.github.conditioner.artemis.launcher.LauncherState
import com.github.conditioner.artemis.launcher.account.AccountService
import com.github.conditioner.artemis.launcher.account.DevLoginProcess
import java.io.IOException
import java.nio.file.Files
import kotlin.concurrent.thread

class GameLauncher(
	private val files: LauncherFiles,
	private val state: LauncherState,
	private val accounts: AccountService,
) {
	private class Session(val game: GameInstallation) {
		var stop: () -> Unit = {}
		var cancelled = false
	}

	private var session: Session? = null

	val isActive: Boolean
		@Synchronized get() = session != null

	@Synchronized
	fun play(game: GameInstallation) {
		if (session != null) return
		val started = Session(game)
		session = started
		state.launch { LaunchState(LaunchStage.LAUNCHING, game.version, detail = "Checking your account") }
		thread(name = "game") { run(started) }
	}

	@Synchronized
	fun cancel() {
		val active = session ?: return
		if (state.snapshot.launch.stage == LaunchStage.RUNNING) return
		active.cancelled = true
		active.stop()
	}

	private fun run(session: Session) {
		val error =
			try {
				checkAccount(session) ?: runGame(session)
			} catch (failure: IOException) {
				"Artemis couldn’t start the build: ${failure.message}"
			}
		synchronized(this) {
			this.session = null
			state.launch { LaunchState(error = error.takeUnless { session.cancelled }) }
		}
	}

	private fun checkAccount(session: Session): String? {
		val error = accounts.refresh { login: DevLoginProcess -> onStop(session, login::stop) } ?: return null
		if (!session.cancelled) accounts.restore(error)
		return error
	}

	@Synchronized
	private fun onStop(session: Session, stop: () -> Unit) {
		session.stop = stop
		if (session.cancelled) stop()
	}

	private fun runGame(session: Session): String? {
		if (session.cancelled) return null
		val game = session.game
		val progress = LaunchProgress(game.version, game.runTask).apply { build() }
		report(progress)
		val process =
			ProcessBuilder(
				files.root.resolve(if (isWindows) "gradlew.bat" else "gradlew").toString(),
				game.runTask,
				"-PclientLogin=microsoft",
				"-PclientProfile=${DevLoginProcess.PROFILE}",
				"--console=plain",
			)
				.directory(files.root.toFile())
				.redirectErrorStream(true)
				.start()
		onStop(session) { (process.descendants().toList() + process.toHandle()).forEach { it.destroy() } }
		val log = files.launchLog(game.version)
		Files.createDirectories(log.parent)
		Files.newBufferedWriter(log).use { writer ->
			process.inputStream.bufferedReader().forEachLine { line ->
				if ("Session ID is" !in line) {
					writer.write("$line\n")
					writer.flush()
				}
				progress.read(line)
				report(progress)
			}
		}
		if (process.waitFor() == 0) return null
		val outcome = if (progress.isOpen) "closed unexpectedly" else "didn’t start"
		return listOfNotNull(
			"Minecraft ${game.version} $outcome.",
			progress.failure.takeUnless { progress.isOpen },
			"The full log is in ${files.root.relativize(log)}.",
		).joinToString(" ")
	}

	private fun report(progress: LaunchProgress) =
		state.launch {
			it.copy(
				stage = if (progress.isOpen) LaunchStage.RUNNING else LaunchStage.LAUNCHING,
				progress = progress.progress,
				detail = progress.detail,
			)
		}

	private companion object {
		val isWindows = System.getProperty("os.name").startsWith("Windows")
	}
}
