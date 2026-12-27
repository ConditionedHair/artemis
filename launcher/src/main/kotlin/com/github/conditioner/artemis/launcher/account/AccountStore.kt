package com.github.conditioner.artemis.launcher.account

import com.github.conditioner.artemis.launcher.replaceFile
import com.github.conditioner.artemis.launcher.restrictToOwner
import com.google.gson.GsonBuilder
import com.google.gson.JsonObject
import com.google.gson.JsonParseException
import com.google.gson.JsonParser
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path

data class SavedAccount(val name: String, val id: String)

class AccountStore(private val directory: Path) {
	private val gson = GsonBuilder().serializeNulls().disableHtmlEscaping().create()
	private val file = directory.resolve("accounts.json")

	fun current(): SavedAccount? {
		val account =
			try {
				read().get(DevLoginProcess.PROFILE) as? JsonObject
			} catch (_: IOException) {
				null
			} ?: return null
		val name = account.get("username")?.asString ?: return null
		val id = account.get("uuid")?.asString ?: return null
		return SavedAccount(name, id.replace("-", ""))
	}

	fun adopt(pending: AccountStore) {
		val account = pending.read().get(DevLoginProcess.PROFILE) ?: throw IOException("DevLogin saved no account")
		change { it.add(DevLoginProcess.PROFILE, account) }
	}

	fun forget() = change { it.remove(DevLoginProcess.PROFILE) }

	private fun change(edit: (JsonObject) -> Unit) {
		val accounts = read()
		edit(accounts)
		restrictToOwner(directory)
		replaceFile(file, gson.toJson(accounts))
	}

	private fun read(): JsonObject {
		if (!Files.exists(file)) return JsonObject()
		return try {
			JsonParser.parseString(Files.readString(file)).asJsonObject
		} catch (failure: JsonParseException) {
			throw IOException("The saved login is unreadable", failure)
		} catch (failure: IllegalStateException) {
			throw IOException("The saved login is unreadable", failure)
		}
	}
}
