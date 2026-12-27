package com.github.conditioner.artemis.launcher.account

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.IOException
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import java.util.Base64

class Skin(val image: ByteArray, val slim: Boolean)

class SkinService {
	private val client = HttpClient.newBuilder().connectTimeout(TIMEOUT).build()

	fun find(accountId: String): Skin? =
		try {
			val profile = JsonParser.parseString(String(fetch(URI("$PROFILES/$accountId")))).asJsonObject
			val textures =
				profile.getAsJsonArray("properties").map { it.asJsonObject }.first { it.get("name").asString == "textures" }
			val decoded = String(Base64.getDecoder().decode(textures.get("value").asString))
			val skin: JsonObject? =
				JsonParser.parseString(decoded).asJsonObject.getAsJsonObject("textures").getAsJsonObject("SKIN")
			skin?.let { Skin(fetch(textureAddress(it.get("url").asString)), it.getAsJsonObject("metadata") != null) }
		} catch (_: IOException) {
			null
		} catch (_: RuntimeException) {
			null
		}

	private fun textureAddress(url: String): URI {
		val address = URI(url)
		if (address.host != TEXTURE_HOST) throw IOException("Unexpected skin host")
		return URI("https", TEXTURE_HOST, address.path, null)
	}

	private fun fetch(address: URI): ByteArray {
		val request = HttpRequest.newBuilder(address).timeout(TIMEOUT).build()
		val response = client.send(request, HttpResponse.BodyHandlers.ofByteArray())
		if (response.statusCode() != 200) throw IOException("Status ${response.statusCode()}")
		return response.body()
	}

	private companion object {
		val TIMEOUT: Duration = Duration.ofSeconds(10)
		const val PROFILES = "https://sessionserver.mojang.com/session/minecraft/profile"
		const val TEXTURE_HOST = "textures.minecraft.net"
	}
}
