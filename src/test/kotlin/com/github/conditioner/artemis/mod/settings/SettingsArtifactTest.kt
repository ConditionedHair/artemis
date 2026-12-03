package com.github.conditioner.artemis.mod.settings

import java.awt.Color
import java.io.File
import java.lang.reflect.Proxy
import java.net.URLClassLoader
import java.nio.file.Path
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Verifies relocated serializer code AND its resource configuration in the shipped artifact. */
class SettingsArtifactTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test
    fun packagedSerializerRoundTripsSettingsWithoutUnshadedDependencies() {
        val artifact = File(System.getProperty("artemis.agentJar")).toURI().toURL()
        val previousContext = Thread.currentThread().contextClassLoader
        try {
            URLClassLoader(arrayOf(artifact), ClassLoader.getSystemClassLoader().parent).use {
                loader ->
                Thread.currentThread().contextClassLoader = loader
                val store =
                    Class.forName(
                        "com.github.conditioner.artemis.mod.settings.ModSettingsStore",
                        true,
                        loader,
                    )
                val storeInstance = store.getField("INSTANCE").get(null)
                val loadedMod = loader.loadClass("com.github.conditioner.artemis.mod.LoadedMod")
                val configurableMod =
                    loader.loadClass("com.github.conditioner.artemis.mod.ConfigurableMod")
                val values = hashMapOf<String, Any?>("color" to Color(12, 34, 56, 78), "count" to 7)
                val mod =
                    configurableMod
                        .getConstructor(Map::class.java, List::class.java)
                        .newInstance(values, emptyList<Any>())
                val loaded =
                    Proxy.newProxyInstance(loader, arrayOf(loadedMod)) { _, method, _ ->
                        when (method.name) {
                            "getMod" -> mod
                            "getId" -> "artifact"
                            else -> throw UnsupportedOperationException(method.name)
                        }
                    }
                val directory = temporary.newFolder().toPath()
                val save = store.getDeclaredMethod("saveSettings", Path::class.java, loadedMod)
                save.isAccessible = true
                save.invoke(storeInstance, directory, loaded)
                assertTrue(directory.resolve("artifact.config").toFile().isFile)
                val defaults = hashMapOf<String, Any?>("color" to Color.BLACK, "count" to 3)
                val load =
                    store.getDeclaredMethod(
                        "loadSettings",
                        Path::class.java,
                        loadedMod,
                        Map::class.java,
                    )
                load.isAccessible = true
                val restored = load.invoke(storeInstance, directory, loaded, defaults)
                assertEquals(
                    values["color"],
                    restored.javaClass
                        .getMethod("get", String::class.java)
                        .invoke(restored, "color"),
                )
                assertEquals(
                    7,
                    restored.javaClass
                        .getMethod("getInt", String::class.java)
                        .invoke(restored, "count"),
                )
            }
        } finally {
            Thread.currentThread().contextClassLoader = previousContext
        }
    }
}
