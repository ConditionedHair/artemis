package com.github.conditioner.artemis.agent

import java.io.File

/** Parsed startup arguments: version,null[,external-mod.jar...]. */
class AgentArguments
private constructor(
    val version: String,
    val mapping: String,
    private val mods: Array<File>,
) {
    val externalMods: Array<File>
        get() = mods.copyOf()

    companion object {
        fun parse(arguments: String?): AgentArguments {
            require(!arguments.isNullOrBlank()) { "Expected -javaagent:Artemis.jar=1.8.9,null" }
            val parts = arguments.split(',')
            require(parts.size >= 2 && parts[0].trim() == "1.8.9") {
                "Only OptiFine Minecraft 1.8.9 is supported; expected 1.8.9,null"
            }
            val mapping = parts[1].trim()
            require(mapping == "null") {
                "Only the production obfuscated namespace is supported; use 1.8.9,null"
            }
            val mods =
                parts
                    .drop(2)
                    .map { path ->
                        require(path.isNotBlank()) { "External mod paths cannot be empty" }
                        File(path.trim())
                    }
                    .toTypedArray()
            return AgentArguments("1.8.9", mapping, mods)
        }
    }
}
