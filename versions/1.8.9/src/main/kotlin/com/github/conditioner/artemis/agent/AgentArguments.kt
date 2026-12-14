package com.github.conditioner.artemis.agent

/** Parsed startup arguments: version,null. */
class AgentArguments
	private constructor(
		val version: String,
		val mapping: String,
	) {

		companion object {
			fun parse(arguments: String?): AgentArguments {
				require(!arguments.isNullOrBlank()) { "Expected -javaagent:Artemis.jar=1.8.9,null" }
				val parts = arguments.split(',')
				require(parts.size == 2) { "Expected -javaagent:Artemis.jar=1.8.9,null with no extra arguments" }
				require(parts[0].trim() == "1.8.9") {
					"Only OptiFine Minecraft 1.8.9 is supported; expected 1.8.9,null"
				}
				val mapping = parts[1].trim()
				require(mapping == "null") {
					"Only the production obfuscated namespace is supported; use 1.8.9,null"
				}
				return AgentArguments("1.8.9", mapping)
			}
		}
	}
