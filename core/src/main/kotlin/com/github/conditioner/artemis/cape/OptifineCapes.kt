package com.github.conditioner.artemis.cape

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

internal class OptifineCapes(private val baseUrl: String = "http://s.optifine.net/capes") : CapeFetcher {
	override fun fetch(playerName: String): ByteArray? {
		val connection = URL("$baseUrl/$playerName.png").openConnection() as HttpURLConnection
		connection.connectTimeout = CONNECT_TIMEOUT_MILLIS
		connection.readTimeout = READ_TIMEOUT_MILLIS
		try {
			return when (val status = connection.responseCode) {
				HttpURLConnection.HTTP_OK -> connection.inputStream.use(::readLimited)
				HttpURLConnection.HTTP_NOT_FOUND -> null
				else -> throw IOException("Cape server returned HTTP $status")
			}
		} finally {
			connection.disconnect()
		}
	}

	private fun readLimited(input: InputStream): ByteArray? {
		val output = ByteArrayOutputStream()
		val buffer = ByteArray(BUFFER_BYTES)
		while (true) {
			val count = input.read(buffer)
			if (count < 0) return output.toByteArray()
			if (output.size() + count > MAX_BYTES) return null
			output.write(buffer, 0, count)
		}
	}

	companion object {
		const val MAX_BYTES = 4 * 1024 * 1024
		private const val BUFFER_BYTES = 8192
		private const val CONNECT_TIMEOUT_MILLIS = 5_000
		private const val READ_TIMEOUT_MILLIS = 10_000
	}
}
