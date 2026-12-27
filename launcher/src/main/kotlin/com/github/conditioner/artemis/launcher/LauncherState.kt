package com.github.conditioner.artemis.launcher

import java.util.concurrent.CopyOnWriteArrayList

enum class AccountStatus { SIGNED_OUT, CONNECTING, WAITING, SIGNED_IN }

data class AccountState(
	val status: AccountStatus = AccountStatus.SIGNED_OUT,
	val name: String? = null,
	val code: String? = null,
	val error: String? = null,
	val slim: Boolean = false,
	val skinRevision: Int = 0,
)

enum class LaunchStage { IDLE, LAUNCHING, RUNNING }

data class LaunchState(
	val stage: LaunchStage = LaunchStage.IDLE,
	val version: String? = null,
	val progress: Double = 0.0,
	val detail: String = "",
	val error: String? = null,
)

data class Snapshot(
	val account: AccountState = AccountState(),
	val launch: LaunchState = LaunchState(),
	val enabledMods: Map<String, List<String>> = emptyMap(),
	val preferences: Preferences = Preferences(),
)

class LauncherState(initial: Snapshot) {
	private val listeners = CopyOnWriteArrayList<(Snapshot) -> Unit>()

	@Volatile
	var snapshot = initial
		private set

	@Synchronized
	fun update(change: (Snapshot) -> Snapshot) {
		val next = change(snapshot)
		if (next == snapshot) return
		snapshot = next
		listeners.forEach { it(next) }
	}

	fun account(change: (AccountState) -> AccountState) = update { it.copy(account = change(it.account)) }

	fun launch(change: (LaunchState) -> LaunchState) = update { it.copy(launch = change(it.launch)) }

	@Synchronized
	fun listen(listener: (Snapshot) -> Unit): AutoCloseable {
		listeners += listener
		listener(snapshot)
		return AutoCloseable { listeners -= listener }
	}
}
