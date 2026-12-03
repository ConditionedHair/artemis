package com.github.conditioner.artemis.mod

import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import java.net.URL
import java.nio.charset.StandardCharsets
import java.util.HashMap

/** UTF-8 colon-separated metadata, validated before running external mod code. */
class ExternalModMetadata(source: URL) {
    private val infos = HashMap<String, String>()

    init {
        try {
            openReader(source).use { reader ->
                var number = 0
                while (true) {
                    val line = reader.readLine() ?: break
                    number++
                    val trimmed = line.trim { it <= ' ' }
                    if (trimmed.isEmpty() || trimmed.startsWith("#")) continue
                    val separator = line.indexOf(':')
                    require(separator > 0) { "Invalid mod metadata at $source:$number" }
                    infos[line.substring(0, separator).trim { it <= ' ' }] =
                        line.substring(separator + 1).trim { it <= ' ' }
                }
            }
        } catch (failure: IOException) {
            throw IllegalArgumentException("Cannot read mod metadata: $source", failure)
        }
        for (key in arrayOf("Name", "Main-Class", "Versions")) {
            require(!infos[key].isNullOrEmpty()) { "Missing $key in $source" }
        }
    }

    /** Returns null for an unknown key. */
    operator fun get(key: String): String? = infos[key]

    /** Returns a mutable snapshot of the validated metadata. */
    fun asMap(): HashMap<String, String> = HashMap(infos)

    private fun openReader(source: URL): BufferedReader {
        val connection = source.openConnection()
        // Closing a cached jar: stream alone does not release its backing JarFile.
        connection.useCaches = false
        return BufferedReader(
            InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8)
        )
    }
}
