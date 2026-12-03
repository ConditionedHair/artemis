package com.github.conditioner.artemis.mod

import java.io.ByteArrayInputStream
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.net.URL
import java.net.URLConnection
import java.net.URLStreamHandler
import java.nio.charset.StandardCharsets
import org.junit.Assert.*
import org.junit.Test

/** Regression tests for the registry's metadata preflight and stream ownership. */
class ExternalModMetadataTest {
    @Test
    fun preservesMetadataFormatAndReturnsDefensiveCopy() {
        val source =
            Source(
                "  # comment\n\n" +
                    "Name: Old\n" +
                    " Main-Class : fixtures.Main \n" +
                    "Versions: 1.7.10/1.8.9\n" +
                    "Name: Fïxture: HUD\n" +
                    "Custom: value:with:colons\n"
            )
        val info = ExternalModMetadata(source.url)
        assertEquals("Fïxture: HUD", info.get("Name"))
        assertEquals("fixtures.Main", info.get("Main-Class"))
        assertEquals("1.7.10/1.8.9", info.get("Versions"))
        assertEquals("value:with:colons", info.get("Custom"))
        assertNull(info.get("Unknown"))
        val copy = info.asMap()
        copy.clear()
        assertEquals("Fïxture: HUD", info.get("Name"))
        assertTrue(source.closed)
        assertFalse("Metadata must not retain a cached JarFile", source.cachedAtOpen)
    }

    @Test
    fun rejectsMalformedLineWithLocationAndClosesStream() {
        val source = Source("# comment\nnot a key-value pair\n" + VALID)
        try {
            ExternalModMetadata(source.url)
            fail("Expected malformed metadata to fail")
        } catch (expected: IllegalArgumentException) {
            assertTrue(expected.message!!.contains("${source.url}:2"))
        }
        assertTrue(source.closed)
        assertFalse(source.cachedAtOpen)
    }

    @Test
    fun requiresEachNonemptyRegistryField() {
        for (key in arrayOf("Name", "Main-Class", "Versions")) {
            for (replacement in arrayOf("", "$key:   \n")) {
                val source = Source(VALID.replace(Regex("(?m)^$key:.*\\n"), replacement))
                try {
                    ExternalModMetadata(source.url)
                    fail("Expected missing $key to fail")
                } catch (expected: IllegalArgumentException) {
                    assertTrue(expected.message!!.contains("Missing $key"))
                }
                assertTrue(source.closed)
            }
        }
    }

    @Test
    fun readFailureKeepsCauseAndClosesStream() {
        val failure = IOException("fixture read failure")
        val source =
            Source(
                object : InputStream() {
                    override fun read(): Int = throw failure
                }
            )
        try {
            ExternalModMetadata(source.url)
            fail("Expected read failure")
        } catch (expected: IllegalArgumentException) {
            assertSame(failure, expected.cause)
        }
        assertTrue(source.closed)
        assertFalse(source.cachedAtOpen)
    }

    private class Source(input: InputStream) {
        var closed = false
        var cachedAtOpen = false
        val url =
            URL(
                null,
                "memory:mod.info",
                object : URLStreamHandler() {
                    override fun openConnection(address: URL): URLConnection =
                        object : URLConnection(address) {
                            override fun connect() {}

                            override fun getInputStream(): InputStream {
                                cachedAtOpen = useCaches
                                return object : FilterInputStream(input) {
                                    override fun close() {
                                        closed = true
                                        super.close()
                                    }
                                }
                            }
                        }
                },
            )

        constructor(
            content: String
        ) : this(ByteArrayInputStream(content.toByteArray(StandardCharsets.UTF_8)))
    }

    companion object {
        private const val VALID = "Name: Fixture\nMain-Class: fixtures.Main\nVersions: 1.8.9\n"
    }
}
