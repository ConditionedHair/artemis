package com.github.conditioner.artemis

import java.util.Collections
import java.util.jar.JarFile
import org.junit.Assert.*
import org.junit.Test
import org.objectweb.asm.ClassReader
import org.objectweb.asm.tree.ClassNode
import org.objectweb.asm.tree.FieldInsnNode
import org.objectweb.asm.tree.MethodInsnNode

/** Resolves typed game references against real client bytecode, including inherited members. */
class GameLinkageTest {
    @Test
    fun shippedGameReferencesResolveAfterReverseRemapping() {
        JarFile(System.getProperty("artemis.agentJar")).use { agent ->
            JarFile(System.getProperty("artemis.clientJar")).use { game ->
                val types = HashMap<String, ClassNode>()
                load(game, types)
                val gameTypes = HashSet(types.keys)
                load(agent, types)
                var references = 0
                for (entry in Collections.list(agent.entries())) {
                    if (!entry.name.endsWith(".class") || entry.name.contains("/internal/"))
                        continue
                    val caller = types[entry.name.substring(0, entry.name.length - 6)]!!
                    for (method in caller.methods) {
                        for (instruction in method.instructions) {
                            if (instruction is MethodInsnNode) {
                                if (
                                    instruction.owner !in gameTypes &&
                                        !extendsGame(instruction.owner, gameTypes, types)
                                )
                                    continue
                                assertTrue(
                                    "${caller.name} calls missing game method ${instruction.owner}.${instruction.name}${instruction.desc}",
                                    resolves(
                                        instruction.owner,
                                        instruction.name,
                                        instruction.desc,
                                        true,
                                        types,
                                        HashSet(),
                                    ),
                                )
                                references++
                            } else if (instruction is FieldInsnNode) {
                                if (
                                    instruction.owner !in gameTypes &&
                                        !extendsGame(instruction.owner, gameTypes, types)
                                )
                                    continue
                                assertTrue(
                                    "${caller.name} accesses missing game field ${instruction.owner}.${instruction.name}${instruction.desc}",
                                    resolves(
                                        instruction.owner,
                                        instruction.name,
                                        instruction.desc,
                                        false,
                                        types,
                                        HashSet(),
                                    ),
                                )
                                references++
                            }
                        }
                    }
                }
                assertTrue("Expected substantial game integration", references > 100)
                println("Resolved $references typed game member references")
            }
        }
    }

    private fun extendsGame(
        name: String,
        gameTypes: Set<String>,
        types: Map<String, ClassNode>,
    ): Boolean {
        val node = types[name] ?: return false
        return node.superName != null &&
            (node.superName in gameTypes || extendsGame(node.superName, gameTypes, types))
    }

    private fun resolves(
        owner: String?,
        name: String,
        desc: String,
        method: Boolean,
        types: Map<String, ClassNode>,
        visited: MutableSet<String>,
    ): Boolean {
        if (owner == null || !visited.add(owner)) return false
        val node = types[owner]
        if (node == null) {
            // Ordinary JDK members do not require copied game classes.
            if (method && owner == "java/lang/Object") {
                return (name == "toString" && desc == "()Ljava/lang/String;") ||
                    (name == "hashCode" && desc == "()I") ||
                    (name == "equals" && desc == "(Ljava/lang/Object;)Z")
            }
            return false
        }
        if (method) {
            for (candidate in node.methods) {
                if (candidate.name == name && candidate.desc == desc) return true
            }
        } else {
            for (candidate in node.fields) {
                if (candidate.name == name && candidate.desc == desc) return true
            }
        }
        if (name == "<init>") return false
        if (resolves(node.superName, name, desc, method, types, visited)) return true
        for (implemented in node.interfaces) {
            if (resolves(implemented, name, desc, method, types, visited)) return true
        }
        return false
    }

    private fun load(jar: JarFile, types: MutableMap<String, ClassNode>) {
        for (entry in Collections.list(jar.entries())) {
            if (!entry.name.endsWith(".class")) continue
            val node = ClassNode()
            jar.getInputStream(entry).use { stream -> ClassReader(stream).accept(node, 0) }
            types[node.name] = node
        }
    }
}
