package com.github.conditioner.artemis.launcher.web

import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.JsonParseException
import com.google.gson.JsonParser
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import com.github.conditioner.artemis.launcher.LauncherState
import com.github.conditioner.artemis.launcher.Snapshot
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.security.SecureRandom
import java.util.concurrent.Executors
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class LauncherServer(
	private val state: LauncherState,
	private val catalogue: () -> Any,
	private val skin: () -> ByteArray?,
	private val actions: Map<String, (JsonObject) -> Unit>,
) {
	private val gson = Gson()
	private val secret = ByteArray(24).also(SecureRandom()::nextBytes).joinToString("") { "%02x".format(it) }
	private val server = HttpServer.create(InetSocketAddress(InetAddress.getByAddress(LOOPBACK), 0), 0)
	private val origin = "127.0.0.1:${server.address.port}"
	private val windows = AtomicInteger()

	val address = "http://$origin/$secret/"

	val openWindows: Int
		get() = windows.get()

	fun start() {
		server.executor = Executors.newCachedThreadPool { Thread(it, "web").apply { isDaemon = true } }
		server.createContext("/") { exchange -> exchange.use(::handle) }
		server.start()
	}

	private fun handle(exchange: HttpExchange) {
		val path = exchange.requestURI.path.removePrefix("/$secret/")
		val trusted = exchange.requestHeaders.getFirst("Host") == origin && path != exchange.requestURI.path
		exchange.responseHeaders.apply {
			set("Cache-Control", "no-store")
			set("Referrer-Policy", "no-referrer")
			set("X-Content-Type-Options", "nosniff")
			set("Content-Security-Policy", CONTENT_POLICY)
		}
		when {
			!trusted -> respond(exchange, 404)
			exchange.requestMethod == "POST" -> act(exchange, path)
			exchange.requestMethod != "GET" -> respond(exchange, 405)
			path == "events" -> stream(exchange)
			path == "catalogue" -> respond(exchange, 200, "application/json", gson.toJson(catalogue()).toByteArray())
			path == "skin" -> skin()?.let { respond(exchange, 200, "image/png", it) } ?: respond(exchange, 404)
			else -> serveFile(exchange, path.ifEmpty { "index.html" })
		}
	}

	private fun act(exchange: HttpExchange, path: String) {
		val action = actions[path] ?: return respond(exchange, 404)
		try {
			val body = exchange.requestBody.readNBytes(MAX_REQUEST).decodeToString()
			action(if (body.isEmpty()) JsonObject() else JsonParser.parseString(body).asJsonObject)
			respond(exchange, 204)
		} catch (failure: JsonParseException) {
			reject(exchange, failure)
		} catch (failure: IllegalArgumentException) {
			reject(exchange, failure)
		} catch (failure: IllegalStateException) {
			reject(exchange, failure)
		} catch (failure: IOException) {
			reject(exchange, failure)
		}
	}

	private fun reject(exchange: HttpExchange, failure: Exception) =
		respond(exchange, 400, "text/plain; charset=utf-8", failure.message.orEmpty().toByteArray())

	private fun stream(exchange: HttpExchange) {
		val updates = LinkedBlockingQueue<Snapshot>()
		exchange.responseHeaders.set("Content-Type", "text/event-stream")
		exchange.sendResponseHeaders(200, 0)
		windows.incrementAndGet()
		try {
			state.listen(updates::add).use {
				while (true) {
					val update = updates.poll(HEARTBEAT_SECONDS, TimeUnit.SECONDS)
					val message = if (update == null) ": alive\n\n" else "data: ${gson.toJson(update)}\n\n"
					exchange.responseBody.write(message.toByteArray())
					exchange.responseBody.flush()
				}
			}
		} catch (_: IOException) {
			return
		} finally {
			windows.decrementAndGet()
		}
	}

	private fun serveFile(exchange: HttpExchange, name: String) {
		val type = PAGE_FILES[name] ?: return respond(exchange, 404)
		val content = checkNotNull(javaClass.getResourceAsStream("/web/$name")) { "Missing $name" }.use { it.readBytes() }
		respond(exchange, 200, type, content)
	}

	private fun respond(exchange: HttpExchange, status: Int, type: String? = null, body: ByteArray = ByteArray(0)) {
		type?.let { exchange.responseHeaders.set("Content-Type", it) }
		exchange.sendResponseHeaders(status, if (body.isEmpty()) -1 else body.size.toLong())
		if (body.isNotEmpty()) exchange.responseBody.write(body)
	}

	private companion object {
		val LOOPBACK = byteArrayOf(127, 0, 0, 1)
		const val MAX_REQUEST = 4096
		const val HEARTBEAT_SECONDS = 2L
		const val SCRIPT = "text/javascript; charset=utf-8"
		const val CONTENT_POLICY =
			"default-src 'none'; script-src 'self'; connect-src 'self'; img-src 'self' blob:; " +
				"style-src 'self' https://fonts.googleapis.com; font-src https://fonts.gstatic.com; " +
				"base-uri 'none'; form-action 'none'; frame-ancestors 'none'"
		val PAGE_FILES =
			mapOf(
				"index.html" to "text/html; charset=utf-8",
				"launcher.css" to "text/css; charset=utf-8",
				"launcher.js" to SCRIPT,
				"view.js" to SCRIPT,
				"scene.js" to SCRIPT,
				"icons.js" to SCRIPT,
			)
	}
}
