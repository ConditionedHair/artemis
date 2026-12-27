package com.github.conditioner.artemis.launcher.web

import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path

object Browser {
	private val os = System.getProperty("os.name").lowercase()

	private val candidates: List<Path> =
		when {
			"mac" in os ->
				listOf("Google Chrome", "Chromium", "Microsoft Edge", "Brave Browser")
					.map { Path.of("/Applications/$it.app/Contents/MacOS/$it") }
			"win" in os ->
				listOf("ProgramFiles", "ProgramFiles(x86)", "LocalAppData").mapNotNull(System::getenv).flatMap {
					listOf(
						Path.of(it, "Google/Chrome/Application/chrome.exe"),
						Path.of(it, "Microsoft/Edge/Application/msedge.exe"),
					)
				}
			else ->
				System.getenv("PATH").orEmpty().split(':').filter { it.isNotEmpty() }.flatMap { folder ->
					listOf("google-chrome", "google-chrome-stable", "chromium", "chromium-browser").map { Path.of(folder, it) }
				}
		}

	fun openWindow(address: String, profile: Path): Process? {
		val browser = candidates.firstOrNull(Files::isExecutable) ?: return null
		return start(
			browser.toString(),
			"--app=$address",
			"--user-data-dir=${profile.toAbsolutePath()}",
			"--window-size=1440,900",
			"--no-first-run",
			"--no-default-browser-check",
			"--disable-extensions",
		)
	}

	fun openPage(address: String): Boolean =
		when {
			"mac" in os -> start("open", address)
			"win" in os -> start("rundll32", "url.dll,FileProtocolHandler", address)
			else -> start("xdg-open", address)
		} != null

	private fun start(vararg command: String): Process? =
		try {
			ProcessBuilder(*command)
				.redirectOutput(ProcessBuilder.Redirect.DISCARD)
				.redirectError(ProcessBuilder.Redirect.DISCARD)
				.start()
		} catch (_: IOException) {
			null
		}
}
