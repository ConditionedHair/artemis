package com.github.conditioner.artemis.launcher

import com.github.conditioner.artemis.launcher.account.AccountService
import com.github.conditioner.artemis.launcher.game.GameLauncher
import com.github.conditioner.artemis.launcher.mods.ModSwitches
import com.github.conditioner.artemis.launcher.web.Browser
import com.github.conditioner.artemis.launcher.web.LauncherServer
import com.google.gson.JsonObject
import java.nio.file.Path
import kotlin.system.exitProcess

private const val FIRST_WINDOW_SECONDS = 60
private const val CLOSED_WINDOW_SECONDS = 5

fun main() {
	val files = LauncherFiles(Path.of(System.getProperty("artemis.root", "")).toAbsolutePath())
	restrictToOwner(files.cache)
	val mods = ModSwitches(files.root)
	val preferences = PreferencesStore(files.preferences)
	val state = LauncherState(Snapshot(enabledMods = mods.enabled(), preferences = preferences.load()))
	val accounts = AccountService(files, state)
	val launcher = GameLauncher(files, state, accounts)

	fun requireIdle() = check(!launcher.isActive) { "Close Minecraft first." }

	fun savePreferences(change: (Preferences) -> Preferences) {
		state.update { it.copy(preferences = change(it.preferences)) }
		preferences.save(state.snapshot.preferences)
	}

	val actions =
		mapOf<String, (JsonObject) -> Unit>(
			"sign-in" to {
				requireIdle()
				accounts.signIn()
			},
			"cancel-sign-in" to { accounts.cancelSignIn() },
			"open-sign-in-page" to { accounts.openSignInPage() },
			"sign-out" to {
				requireIdle()
				accounts.signOut()
			},
			"play" to {
				check(state.snapshot.account.status == AccountStatus.SIGNED_IN) { "Sign in first." }
				launcher.play(it.game())
			},
			"cancel-launch" to { launcher.cancel() },
			"dismiss-error" to { state.launch { launch -> launch.copy(error = null) } },
			"set-mod" to { request ->
				requireIdle()
				mods.set(request.game(), request.get("id").asString, request.get("enabled").asBoolean)
				state.update { it.copy(enabledMods = mods.enabled()) }
			},
			"refresh-mods" to { state.update { it.copy(enabledMods = mods.enabled()) } },
			"set-version" to { request -> savePreferences { it.copy(version = request.game().version) } },
			"set-reduce-motion" to { request ->
				savePreferences { it.copy(reduceMotion = request.get("enabled").asBoolean) }
			},
		)
	val server = LauncherServer(state, { mods.catalogue }, { accounts.skin?.image }, actions)
	server.start()
	accounts.restore()

	val window = openWindow(server, files)
	Runtime.getRuntime().addShutdownHook(
		Thread {
			accounts.cancelSignIn()
			window?.destroy()
		},
	)
	waitUntilClosed(server, launcher)
	exitProcess(0)
}

private fun JsonObject.game(): GameInstallation =
	requireNotNull(GameInstallation.find(get("version")?.asString)) { "Unknown Minecraft version" }

private fun openWindow(server: LauncherServer, files: LauncherFiles): Process? {
	if (System.getProperty("artemis.launcher.window") == "none") {
		println(server.address)
		return null
	}
	val window = Browser.openWindow(server.address, files.browserProfile)
	if (window == null && !Browser.openPage(server.address)) println("Open ${server.address} in your browser.")
	return window
}

private fun waitUntilClosed(server: LauncherServer, launcher: GameLauncher) {
	var closedSeconds = CLOSED_WINDOW_SECONDS - FIRST_WINDOW_SECONDS
	while (closedSeconds < CLOSED_WINDOW_SECONDS) {
		Thread.sleep(1000)
		closedSeconds = if (server.openWindows > 0 || launcher.isActive) 0 else closedSeconds + 1
	}
}
