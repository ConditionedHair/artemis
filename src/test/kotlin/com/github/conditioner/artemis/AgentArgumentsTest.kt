package com.github.conditioner.artemis

import com.github.conditioner.artemis.agent.AgentArguments
import java.io.File
import org.junit.Assert.*
import org.junit.Test

class AgentArgumentsTest {
    @Test
    fun parsesDocumentedStartupArguments() {
        val options = AgentArguments.parse("1.8.9,null")
        assertEquals("1.8.9", options.version)
        assertEquals("null", options.mapping)
        assertEquals(0, options.externalMods.size)
    }

    @Test
    fun modArrayIsDefensive() {
        val options = AgentArguments.parse("1.8.9,null,mods/example.jar")
        @Suppress("UNCHECKED_CAST") val mods = options.externalMods as Array<File?>
        mods[0] = null
        assertNotNull(options.externalMods[0])
    }

    @Test
    fun rejectsUnsupportedOrMalformedArguments() {
        for (arguments in
            arrayOf(
                null,
                "",
                "1.8.9",
                "1.7.10,null",
                "1.8.9,",
                "1.8.9,../outside",
                "1.8.9,mcp",
                "1.8.9,null,",
            )) {
            try {
                AgentArguments.parse(arguments)
                fail("Accepted invalid arguments: $arguments")
            } catch (expected: IllegalArgumentException) {
                assertNotNull(expected.message)
            }
        }
    }
}
