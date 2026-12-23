package com.github.conditioner.artemis.cape

import java.io.IOException

internal fun interface CapeFetcher {
	@Throws(IOException::class)
	fun fetch(playerName: String): ByteArray?
}
