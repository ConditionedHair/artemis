package com.github.conditioner.artemis.launcher.account

import com.github.conditioner.artemis.launcher.restrictToOwner
import java.nio.file.Path

class DevLoginProcess(storage: Path) {
	private val process: Process =
		ProcessBuilder(
			Path.of(System.getProperty("java.home"), "bin", "java").toString(),
			"-cp",
			System.getProperty("java.class.path"),
			"-Ddevlogin.storage=${restrictToOwner(storage).toAbsolutePath()}",
			"-Ddevlogin.launch_profile=$PROFILE",
			"-Ddevlogin.launch_target=${SignInReceipt::class.java.name}",
			"net.covers1624.devlogin.DevLogin",
		)
			.redirectErrorStream(true)
			.start()

	fun await(onCode: (String) -> Unit): SignInResult {
		val output = StringBuilder()
		process.inputStream.bufferedReader().useLines { lines ->
			for (line in lines) {
				output.appendLine(line)
				CODE.find(line)?.let { onCode(it.groupValues[1]) }
			}
		}
		return if (process.waitFor() == 0) SignInResult.Accepted else SignInResult.Refused(explain(output.toString()))
	}

	fun stop() {
		process.destroy()
	}

	companion object {
		const val PROFILE = "default"
		private val CODE = Regex("enter the code (\\S+) to authenticate")
		private val OFFLINE =
			listOf("UnknownHostException", "ConnectException", "HttpTimeoutException", "UnresolvedAddressException")

		fun explain(output: String): String =
			when {
				OFFLINE.any(output::contains) ->
					"Artemis can’t reach Microsoft. Check your connection, then try again."
				"not completed within" in output || "expired" in output.lowercase() && "Device flow failed" in output ->
					"The code expired before it was approved. Get a new one and try again."
				"Device flow failed" in output -> "The sign-in was declined. Try again when you’re ready."
				"don't have an XBoxLive account" in output ->
					"That account has no Xbox profile yet. Sign in once with the Minecraft Launcher, then try again."
				"child account" in output ->
					"That is a child account. An adult has to add it to a Microsoft family first."
				"adult verification" in output -> "Microsoft needs to verify that account’s age first."
				"not available or banned" in output -> "Xbox Live isn’t available in that account’s country."
				"getMinecraftProfile" in output ->
					"That account doesn’t own Minecraft: Java Edition. Try the account you bought it with."
				else -> "Sign-in didn’t finish. Try again."
			}
	}
}

sealed interface SignInResult {
	data object Accepted : SignInResult

	data class Refused(val reason: String) : SignInResult
}
