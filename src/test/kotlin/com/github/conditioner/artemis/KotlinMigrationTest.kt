package com.github.conditioner.artemis

import com.github.conditioner.artemis.event.input.keyboard.KeyPressEvent
import com.github.conditioner.artemis.event.input.keyboard.KeyReleaseEvent
import com.github.conditioner.artemis.input.InputCodes
import java.nio.file.Files
import java.nio.file.Paths
import java.util.jar.JarFile
import org.junit.Assert.*
import org.junit.Test

/** Guards the source migration and Kotlin runtime isolation in the actual installable JAR. */
class KotlinMigrationTest {
    @Test
    fun activeSourcesAreKotlinAndPackagesMatchDirectories() {
        for (sourceSet in listOf("main", "test", "smoke")) {
            val root = Paths.get("src", sourceSet, "kotlin")
            assertTrue("Missing Kotlin source root: $root", Files.isDirectory(root))
            Files.walk(Paths.get("src", sourceSet)).use { paths ->
                paths
                    .filter { Files.isRegularFile(it) }
                    .forEach { file ->
                        assertFalse(
                            "Active Java source remains: $file",
                            file.toString().endsWith(".java"),
                        )
                        if (file.toString().endsWith(".kt")) {
                            assertTrue(
                                "Kotlin source outside its source root: $file",
                                file.startsWith(root),
                            )
                            val source = String(Files.readAllBytes(file), Charsets.UTF_8)
                            val packageName =
                                Regex("(?m)^package ([a-zA-Z0-9_.]+)$")
                                    .find(source)
                                    ?.groupValues
                                    ?.get(1)
                            assertNotNull("Missing package declaration: $file", packageName)
                            assertEquals(
                                "Package path mismatch: $file",
                                packageName!!.replace('.', '/'),
                                root.relativize(file.parent).toString().replace('\\', '/'),
                            )
                            assertTrue(
                                "Non-conventional Kotlin file name: $file",
                                file.fileName.toString().matches(Regex("[A-Z][A-Za-z0-9]*\\.kt")),
                            )
                        }
                    }
            }
        }
        assertTrue(Files.isRegularFile(Paths.get("build.gradle.kts")))
        assertTrue(Files.isRegularFile(Paths.get("settings.gradle.kts")))
        assertFalse(Files.exists(Paths.get("build.gradle")))
        assertFalse(Files.exists(Paths.get("settings.gradle")))
    }

    @Test
    fun keyboardEventsAndCodeNamesAreConsistent() {
        val key = InputCodes.KeyMapping.KEY_A
        assertSame(key, KeyPressEvent(key, 'a', false).key)
        assertSame(key, KeyReleaseEvent(key).key)
        assertEquals("KEY_A", key.displayName)
        assertEquals("BUTTON_ZERO", InputCodes.MouseMapping.BUTTON_ZERO.displayName)
        assertSame(key, InputCodes.KeyMapping.getKeyMapping(30, InputCodes.LwjglVersion.LWJGL2))
        assertSame(key, InputCodes.KeyMapping.getKeyMapping(65, InputCodes.LwjglVersion.LWJGL3))
        assertNull(
            InputCodes.KeyMapping.getKeyMapping(Int.MIN_VALUE, InputCodes.LwjglVersion.LWJGL2)
        )
    }

    @Test
    fun shippedKotlinRuntimeIsBundledAndRelocated() {
        JarFile(System.getProperty("artemis.agentJar")).use { jar ->
            assertNotNull(
                jar.getEntry(
                    "com/github/conditioner/artemis/internal/kotlin/jvm/internal/Intrinsics.class"
                )
            )
            assertNull(
                "Do not expose unrelocated Kotlin classes to other mods",
                jar.getEntry("kotlin/jvm/internal/Intrinsics.class"),
            )
            assertNull(
                "kotlin-reflect is not an agent runtime dependency",
                jar.getEntry(
                    "com/github/conditioner/artemis/internal/kotlin/reflect/jvm/internal/ReflectionFactoryImpl.class"
                ),
            )
        }
    }
}
