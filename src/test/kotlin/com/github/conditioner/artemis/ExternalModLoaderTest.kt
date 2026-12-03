package com.github.conditioner.artemis

import java.io.File
import java.io.FileOutputStream
import java.lang.instrument.Instrumentation
import java.net.URL
import java.net.URLClassLoader
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.util.jar.JarEntry
import java.util.jar.JarFile
import java.util.jar.JarOutputStream
import org.junit.Assert.*
import org.junit.Test

class ExternalModLoaderTest {
    /** Matches LaunchWrapper's isolated runtime and public addURL interface. */
    class GameLoader(urls: Array<URL>) : URLClassLoader(urls, null) {
        public override fun addURL(url: URL) {
            super.addURL(url)
        }
    }

    @Test
    fun externalModSharesGameRuntimeClassIdentity() {
        val directory = Files.createTempDirectory("artemis-external-test")
        val external = directory.resolve("fixture.jar").toFile()
        val urls = ArrayList<URL>()
        urls.add(File(System.getProperty("artemis.agentJar")).toURI().toURL())
        urls.add(File(System.getProperty("artemis.clientJar")).toURI().toURL())
        for (path in System.getProperty("artemis.gameLibraries").split(File.pathSeparator)) {
            urls.add(File(path).toURI().toURL())
        }
        try {
            JarOutputStream(FileOutputStream(external)).use { jar ->
                jar.putNextEntry(JarEntry("fixtures/ExternalFixture.class"))
                javaClass.getResourceAsStream("/fixtures/ExternalFixture.class").use { fixture ->
                    assertNotNull(fixture)
                    fixture!!.copyTo(jar)
                }
                jar.closeEntry()
                jar.putNextEntry(JarEntry("mod.info"))
                jar.write(
                    "Name: Fixture\nMain-Class: fixtures.ExternalFixture\nVersions: 1.8.9\n"
                        .toByteArray(StandardCharsets.UTF_8)
                )
                jar.closeEntry()
            }
            GameLoader(urls.toTypedArray()).use { loader ->
                val artemis =
                    loader.loadClass("com.github.conditioner.artemis.client.ArtemisClient")
                val versions =
                    loader.loadClass("com.github.conditioner.artemis.platform.GameVersion")
                val selectedVersion = artemis.getDeclaredField("version")
                selectedVersion.isAccessible = true
                selectedVersion.set(null, versions.enumConstants[0])
                val manager = loader.loadClass("com.github.conditioner.artemis.mod.ModRegistry")
                val managerInstance = manager.getField("INSTANCE").get(null)
                // No system-loader instrumentation fallback is available in this test.
                manager
                    .getMethod("loadExternalMods", Instrumentation::class.java, List::class.java)
                    .invoke(managerInstance, null, listOf(external))
                val modType = loader.loadClass("com.github.conditioner.artemis.mod.Mod")
                val mods =
                    manager
                        .getMethod("findMods", Class::class.java)
                        .invoke(managerInstance, modType) as List<*>
                assertEquals(1, mods.size)
                assertSame(loader, mods[0]!!.javaClass.classLoader)
                assertTrue(modType.isInstance(mods[0]))
                val wrappers =
                    manager
                        .getMethod("findLoadedMods", Class::class.java)
                        .invoke(managerInstance, modType) as List<*>
                for (wrapper in wrappers) {
                    (wrapper!!.javaClass.getMethod("getJar").invoke(wrapper) as JarFile).close()
                }
            }
        } finally {
            Files.deleteIfExists(external.toPath())
            Files.deleteIfExists(directory)
        }
    }
}
