package com.github.conditioner.artemis.launcher.account

import com.github.conditioner.artemis.launcher.AccountState
import com.github.conditioner.artemis.launcher.AccountStatus
import com.github.conditioner.artemis.launcher.LauncherFiles
import com.github.conditioner.artemis.launcher.LauncherState
import com.github.conditioner.artemis.launcher.web.Browser
import java.io.IOException
import java.nio.file.Path
import kotlin.concurrent.thread
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.deleteRecursively

class AccountService(private val files: LauncherFiles, private val state: LauncherState) {
	private val store = AccountStore(files.accounts)
	private val skins = SkinService()
	private var attempt: DevLoginProcess? = null

	@Volatile
	var skin: Skin? = null
		private set

	fun restore(error: String? = null) {
		val account = store.current()
		skin = null
		state.account {
			if (account == null) {
				AccountState(error = error, skinRevision = it.skinRevision + 1)
			} else {
				AccountState(AccountStatus.SIGNED_IN, account.name, error = error, skinRevision = it.skinRevision + 1)
			}
		}
		if (account != null) thread(name = "skin", isDaemon = true) { loadSkin(account) }
	}

	private fun loadSkin(account: SavedAccount) {
		val found = skins.find(account.id) ?: return
		if (store.current() != account) return
		skin = found
		state.account { it.copy(slim = found.slim, skinRevision = it.skinRevision + 1) }
	}

	@Synchronized
	fun signIn() {
		if (attempt != null) return
		deletePending()
		val login = DevLoginProcess(files.pendingSignIn)
		attempt = login
		state.account { it.copy(status = AccountStatus.CONNECTING, code = null, error = null) }
		thread(name = "sign-in", isDaemon = true) { finish(login, login.await { code -> showCode(login, code) }) }
	}

	@Synchronized
	private fun showCode(login: DevLoginProcess, code: String) {
		if (attempt !== login) return
		state.account { it.copy(status = AccountStatus.WAITING, code = code) }
		openSignInPage()
	}

	@Synchronized
	private fun finish(login: DevLoginProcess, result: SignInResult) {
		if (attempt !== login) return
		attempt = null
		val error =
			when (result) {
				is SignInResult.Refused -> result.reason
				SignInResult.Accepted ->
					try {
						store.adopt(AccountStore(files.pendingSignIn))
						null
					} catch (_: IOException) {
						"Artemis couldn’t save that login. Check that ${files.accounts} is writable."
					}
			}
		deletePending()
		restore(error)
	}

	@Synchronized
	fun cancelSignIn() {
		val login = attempt ?: return
		attempt = null
		login.stop()
		deletePending()
		restore()
	}

	@Synchronized
	fun signOut() {
		if (attempt != null) return
		store.forget()
		restore()
	}

	fun openSignInPage() = Browser.openPage("https://www.microsoft.com/link")

	fun refresh(onStart: (DevLoginProcess) -> Unit): String? {
		var expired = false
		val login = DevLoginProcess(files.accounts)
		onStart(login)
		val result =
			login.await {
				expired = true
				login.stop()
			}
		return when {
			expired -> "Your sign-in ran out. Sign in again to play."
			result is SignInResult.Refused -> result.reason
			else -> null
		}
	}

	@OptIn(ExperimentalPathApi::class)
	private fun deletePending() {
		val pending: Path = files.pendingSignIn
		pending.deleteRecursively()
	}
}
