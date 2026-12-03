package com.github.conditioner.artemis.mod

import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.lang.instrument.Instrumentation
import java.lang.reflect.Proxy
import java.net.URL
import java.net.URLClassLoader
import java.nio.charset.StandardCharsets
import java.util.jar.JarEntry
import java.util.jar.JarFile
import java.util.jar.JarOutputStream
import javax.imageio.ImageIO
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Exercises the public registry interface in a fresh game loader per test. */
class ModRegistryTest {
    @get:Rule val temporary = TemporaryFolder()
    private var loader: GameLoader? = null
    private var manager: Class<*>? = null
    private lateinit var managerInstance: Any
    private lateinit var modType: Class<*>
    private lateinit var loadedType: Class<*>

    /** The external JAR contains only this class, not the enclosing test class. */
    class Fixture : Mod()

    class GameLoader(urls: Array<URL>) : URLClassLoader(urls, null) {
        var appended = 0
        var incompatibleMainRequests = 0

        public override fun addURL(url: URL) {
            appended++
            super.addURL(url)
        }

        override fun loadClass(name: String, resolve: Boolean): Class<*> {
            if (name == "missing.ShouldNotLoad") incompatibleMainRequests++
            return super.loadClass(name, resolve)
        }
    }

    @Before
    fun openRuntime() {
        val urls = ArrayList<URL>()
        urls.add(File(System.getProperty("artemis.agentJar")).toURI().toURL())
        urls.add(File(System.getProperty("artemis.clientJar")).toURI().toURL())
        for (path in System.getProperty("artemis.gameLibraries").split(File.pathSeparator)) {
            urls.add(File(path).toURI().toURL())
        }
        val runtime = GameLoader(urls.toTypedArray())
        loader = runtime
        val artemis = runtime.loadClass("com.github.conditioner.artemis.client.ArtemisClient")
        val version = runtime.loadClass("com.github.conditioner.artemis.platform.GameVersion")
        val selectedVersion = artemis.getDeclaredField("version")
        selectedVersion.isAccessible = true
        selectedVersion.set(null, version.enumConstants[0])
        manager = runtime.loadClass("com.github.conditioner.artemis.mod.ModRegistry")
        managerInstance = manager!!.getField("INSTANCE").get(null)
        modType = runtime.loadClass("com.github.conditioner.artemis.mod.Mod")
        loadedType = runtime.loadClass("com.github.conditioner.artemis.mod.LoadedMod")
    }

    @After
    fun closeRuntime() {
        val runtime = loader ?: return
        try {
            if (manager != null) {
                val external = runtime.loadClass("com.github.conditioner.artemis.mod.ExternalMod")
                for (wrapper in wrappers()) {
                    if (external.isInstance(wrapper)) {
                        (external.getMethod("getJar").invoke(wrapper) as JarFile).close()
                    }
                }
            }
        } finally {
            runtime.close()
        }
    }

    @Test
    fun preservesCompatibilityOrderDuplicatesAndClassBasedLookup() {
        val first = modType.getDeclaredConstructor().newInstance()
        val second = modType.getDeclaredConstructor().newInstance()
        val customizable = loader!!.loadClass("com.github.conditioner.artemis.mod.ConfigurableMod")
        val hud =
            customizable
                .getConstructor(Map::class.java, List::class.java)
                .newInstance(HashMap<String, Any?>(), emptyList<Any>())
        val firstWrapper = wrapper(first, "1.8.9")
        val secondWrapper = wrapper(second, "1.7.10", "1.8.9")
        val hudWrapper = wrapper(hud, "1.8.9")
        assertFalse(register(wrapper(first, "1.7.10")))
        assertFalse(register(wrapper(first, " 1.8.9 "))) // Matching remains exact.
        assertTrue(mods(modType).isEmpty())
        assertTrue(register(firstWrapper))
        assertTrue(register(hudWrapper))
        assertTrue(register(secondWrapper))
        assertTrue(register(firstWrapper)) // Deliberately not deduplicated.
        assertEquals(listOf(first, hud, second, first), mods(modType))
        assertEquals(listOf(hud), mods(customizable))
        assertEquals(
            listOf(hudWrapper),
            manager!!
                .getMethod("findLoadedMods", Class::class.java)
                .invoke(managerInstance, customizable),
        )
        assertEquals(listOf(firstWrapper, hudWrapper, secondWrapper, firstWrapper), wrappers())
        assertSame(
            firstWrapper,
            manager!!.getMethod("findRegistration", modType).invoke(managerInstance, second),
        )
        assertSame(
            hudWrapper,
            manager!!.getMethod("findRegistration", modType).invoke(managerInstance, hud),
        )
        mods(modType).clear()
        wrappers().clear()
        assertEquals(4, mods(modType).size)
    }

    @Test
    fun incompatibleMetadataDoesNotAppendJarOrResolveMainClass() {
        val unsupported =
            metadataJar(
                "unsupported.jar",
                "Name: Unsupported\n" + "Main-Class: missing.ShouldNotLoad\nVersions: 1.7.10\n",
                false,
                null,
            )
        loadFiles(null)
        loadFiles(listOf(unsupported))
        assertEquals(0, loader!!.appended)
        assertEquals(0, loader!!.incompatibleMainRequests)
        assertTrue(mods(modType).isEmpty())
        val absent = modType.getDeclaredConstructor().newInstance()
        assertNull(manager!!.getMethod("findRegistration", modType).invoke(managerInstance, absent))
    }

    @Test
    fun invalidMetadataDoesNotBlockLaterModAndPngRegistration() {
        val invalid = metadataJar("invalid.jar", "Name: Invalid\nVersions: 1.8.9\n", false, null)
        val png = ByteArrayOutputStream()
        assertTrue(ImageIO.write(BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB), "png", png))
        val valid =
            metadataJar("registry.jar.fixture.jar", validMetadata(), true, png.toByteArray())
        loadFiles(listOf(invalid, valid))
        assertEquals(1, loader!!.appended)
        assertEquals(1, mods(modType).size)
        val mod = mods(modType)[0]!!
        assertSame(loader, mod.javaClass.classLoader)
        assertTrue(modType.isInstance(mod))
        val external = wrappers()[0]!!
        assertEquals("Fïxture", loadedType.getMethod("getDisplayName").invoke(external))
        assertEquals("registry.fixture", loadedType.getMethod("getId").invoke(external))
        @Suppress("UNCHECKED_CAST")
        val supported =
            loadedType.getMethod("getSupportedVersions").invoke(external) as Array<String>
        assertArrayEquals(arrayOf("1.8.9"), supported)
        val resources = loader!!.loadClass("com.github.conditioner.artemis.resource.ImageResources")
        val image =
            resources
                .getMethod("getBufferedImage", String::class.java)
                .invoke(resources.getField("INSTANCE").get(null), "registry/icon.png")
                as BufferedImage?
        assertNotNull(image)
        assertEquals(1, image!!.width)
        assertNotNull(retainedJar(external).getJarEntry("mod.info"))
    }

    @Test
    fun pngFailureDoesNotCloseAlreadyRegisteredModJar() {
        val valid = metadataJar("bad-image.jar", validMetadata(), true, byteArrayOf(1, 2, 3))
        loadFiles(listOf(valid))
        assertEquals(1, loader!!.appended)
        assertEquals(1, mods(modType).size)
        assertNotNull(retainedJar(wrappers()[0]!!).getJarEntry("mod.info"))
    }

    private fun wrapper(mod: Any, vararg versions: String): Any =
        Proxy.newProxyInstance(loader, arrayOf(loadedType)) { proxy, method, args ->
            when (method.name) {
                "getMod" -> mod
                "getSupportedVersions" -> versions
                "getDisplayName" -> "Fixture"
                "getId" -> "fixture"
                "equals" -> proxy === args!![0]
                "hashCode" -> System.identityHashCode(proxy)
                "toString" -> "Fixture wrapper"
                else -> throw UnsupportedOperationException(method.name)
            }
        }

    private fun register(wrapper: Any) =
        manager!!.getMethod("register", loadedType).invoke(managerInstance, wrapper) as Boolean

    @Suppress("UNCHECKED_CAST")
    private fun mods(type: Class<*>): MutableList<Any?> =
        manager!!.getMethod("findMods", Class::class.java).invoke(managerInstance, type)
            as MutableList<Any?>

    @Suppress("UNCHECKED_CAST")
    private fun wrappers(): MutableList<Any?> =
        manager!!.getMethod("findLoadedMods", Class::class.java).invoke(managerInstance, modType)
            as MutableList<Any?>

    private fun loadFiles(files: List<File>?) {
        manager!!
            .getMethod("loadExternalMods", Instrumentation::class.java, List::class.java)
            .invoke(managerInstance, null, files)
    }

    private fun retainedJar(wrapper: Any) =
        wrapper.javaClass.getMethod("getJar").invoke(wrapper) as JarFile

    private fun validMetadata() =
        "Name: Fïxture\nMain-Class: ${Fixture::class.java.name}\nVersions: 1.8.9\n"

    private fun metadataJar(
        name: String,
        metadata: String,
        includeFixture: Boolean,
        png: ByteArray?,
    ): File {
        val file = temporary.newFile(name)
        JarOutputStream(FileOutputStream(file)).use { jar ->
            jar.putNextEntry(JarEntry("mod.info"))
            jar.write(metadata.toByteArray(StandardCharsets.UTF_8))
            jar.closeEntry()
            if (includeFixture) {
                val path = Fixture::class.java.name.replace('.', '/') + ".class"
                jar.putNextEntry(JarEntry(path))
                javaClass.getResourceAsStream("/$path").use { input ->
                    assertNotNull(input)
                    input!!.copyTo(jar)
                }
                jar.closeEntry()
            }
            if (png != null) {
                jar.putNextEntry(JarEntry("registry/icon.png"))
                jar.write(png)
                jar.closeEntry()
            }
        }
        return file
    }
}
