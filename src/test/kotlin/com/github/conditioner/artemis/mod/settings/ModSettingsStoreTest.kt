package com.github.conditioner.artemis.mod.settings

import com.cedarsoftware.io.JsonIo
import com.cedarsoftware.io.ReadOptionsBuilder
import com.cedarsoftware.io.WriteOptionsBuilder
import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.mod.LoadedMod
import com.github.conditioner.artemis.mod.Mod
import com.github.conditioner.artemis.mod.ScreenPosition
import java.awt.Color
import java.lang.reflect.Proxy
import java.nio.charset.Charset
import java.nio.file.Files
import java.nio.file.Path
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ModSettingsStoreTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test
    fun missingFileUsesIndependentDefaultsAndCreatesDirectory() {
        val directory = temporary.root.toPath().resolve("settings")
        val defaults = defaults()
        val result = ModSettingsStore.loadSettings(directory, loaded("Example", null), defaults)
        assertEquals(defaults, result.asMap())
        assertNotSame(defaults, result.asMap())
        result.set("enabled", true)
        assertEquals(false, defaults["enabled"])
        assertTrue(Files.isDirectory(directory))
        assertFalse(Files.exists(directory.resolve("Example.config")))
    }

    @Test
    fun readsLegacyTypedMapAndRetainsUnknownSettings() {
        val directory = directory()
        val saved =
            hashMapOf<String, Any?>(
                "enabled" to true,
                "count" to 9,
                "scale" to 1.5,
                "unknown" to "retained",
                "nullableUnknown" to null,
            )
        writeLegacy(directory, saved)
        val result = ModSettingsStore.loadSettings(directory, loaded("Example", null), defaults())
        assertTrue(result.getBoolean("enabled"))
        assertEquals(9, result.getInt("count"))
        assertEquals(1.5, result.getDouble("scale"), 0.0)
        assertEquals("retained", result.get("unknown"))
        assertTrue(result.asMap().containsKey("nullableUnknown"))
        assertEquals("default", result.get("newSetting"))
    }

    @Test
    fun repairsOnlyMissingNullOrWronglyTypedKnownSettings() {
        val directory = directory()
        val saved =
            hashMapOf<String, Any?>(
                "enabled" to "true",
                "count" to null,
                "scale" to 2,
                "newSetting" to "saved",
                "unknown" to 42,
            )
        // Integer scale is not safe for ModSettings.getDouble().
        writeLegacy(directory, saved)
        val defaults = defaults()
        val result = ModSettingsStore.loadSettings(directory, loaded("Example", null), defaults)
        assertFalse(result.getBoolean("enabled"))
        assertEquals(3, result.getInt("count"))
        assertEquals(1.0, result.getDouble("scale"), 0.0)
        assertEquals("saved", result.get("newSetting"))
        assertEquals(42, result.get("unknown"))
        assertEquals("default", defaults["newSetting"])
    }

    @Test
    fun corruptEmptyNullAndNonMapDocumentsFallBackWithoutRewriting() {
        val directory = directory()
        for (document in arrayOf("{not json", "", "null", "[]", "42", "\"text\"")) {
            writeRaw(directory.resolve("Example.config"), document)
            val result =
                ModSettingsStore.loadSettings(directory, loaded("Example", null), defaults())
            assertEquals(document, defaults(), result.asMap())
            assertEquals(document, readRaw(directory.resolve("Example.config")))
        }
    }

    @Test
    fun rejectsNonStringMapKeysWithoutLeakingPartiallyReadSettings() {
        val directory = directory()
        val saved = hashMapOf<Any, Any?>("unknown" to "must not leak", 7 to "invalid key")
        writeRaw(directory.resolve("Example.config"), JsonIo.toJson(saved))
        assertEquals(
            defaults(),
            ModSettingsStore.loadSettings(directory, loaded("Example", null), defaults()).asMap(),
        )
    }

    @Test
    fun ioFailureFallsBackToDefaults() {
        val directory = directory()
        Files.createDirectory(directory.resolve("Example.config"))
        assertEquals(
            defaults(),
            ModSettingsStore.loadSettings(directory, loaded("Example", null), defaults()).asMap(),
        )
    }

    @Test
    fun roundTripsRuntimeTypesAndReplacesExistingFile() {
        val directory = directory()
        writeRaw(directory.resolve("Example.config"), "old content")
        val values = defaults()
        values["enabled"] = true
        values["position"] = ScreenPosition(0.25, 0.75, ScreenPosition.Anchor.BOTTOM_RIGHT)
        values["text"] = "line one\nline two é"
        val mod = ConfigurableMod(values, emptyList())
        val loaded = loaded("Example", mod)
        ModSettingsStore.saveSettings(directory, loaded)
        val json = readRaw(directory.resolve("Example.config"))
        val legacyDecoded = JsonIo.toJava(json).asClass(Any::class.java)
        assertTrue(legacyDecoded is HashMap<*, *>)
        assertTrue((legacyDecoded as Map<*, *>)["count"] is Int)
        assertTrue(legacyDecoded["scale"] is Double)
        val result = ModSettingsStore.loadSettings(directory, loaded, values)
        assertTrue(result.getBoolean("enabled"))
        assertEquals(values["text"], result.get("text"))
        val position = result.get("position", ScreenPosition::class.java)
        assertEquals(0.25, position.x, 0.0)
        assertEquals(0.75, position.y, 0.0)
        assertEquals(ScreenPosition.Anchor.BOTTOM_RIGHT, position.anchor)
        assertNoTemporaryFiles(directory)
    }

    @Test
    fun readsPreRenamePositionsAndWritesCurrentTypeNames() {
        val directory = directory()
        for (namespace in listOf("me.danterus.artemis", "com.github.conditoner.artemis")) {
            val document =
                """
                {
                  "@type": "java.util.HashMap",
                  "enabled": true,
                  "position": {
                    "@type": "$namespace.mod.ScreenPosition",
                    "x": 0.8683333333333333,
                    "y": 1.0,
                    "anchor": "BOTTOM_RIGHT"
                  },
                  "unknown": "$namespace.mod.ScreenPosition"
                }
                """
                    .trimIndent()
            writeRaw(directory.resolve("Example.config"), document)
            val values = defaults()
            values["position"] = ScreenPosition(0.0, 0.0, ScreenPosition.Anchor.TOP_LEFT)
            val entry = loaded("Example", ConfigurableMod(values, emptyList()))
            val restored = ModSettingsStore.loadSettings(directory, entry, values)
            assertTrue(namespace, restored.getBoolean("enabled"))
            val position = restored.get("position", ScreenPosition::class.java)
            assertEquals(0.8683333333333333, position.x, 0.0)
            assertEquals(1.0, position.y, 0.0)
            assertEquals(ScreenPosition.Anchor.BOTTOM_RIGHT, position.anchor)
            assertEquals("$namespace.mod.ScreenPosition", restored.get("unknown"))
            assertEquals(document, readRaw(directory.resolve("Example.config")))
            (entry.mod as ConfigurableMod).settings = restored
            ModSettingsStore.saveSettings(directory, entry)
            val saved = readRaw(directory.resolve("Example.config"))
            assertTrue(saved.contains("com.github.conditioner.artemis.mod.ScreenPosition"))
            assertFalse(saved.contains("\"@type\": \"$namespace.mod.ScreenPosition\""))
            val reloaded = ModSettingsStore.loadSettings(directory, entry, values)
            assertEquals(
                position.x,
                reloaded.get("position", ScreenPosition::class.java).x,
                0.0,
            )
        }
    }

    @Test
    fun roundTripsLegacyColor() {
        val directory = directory()
        val values = defaults()
        val color = Color(12, 34, 56, 78)
        values["color"] = color
        val mod = loaded("Example", ConfigurableMod(values, emptyList()))
        ModSettingsStore.saveSettings(directory, mod)
        assertTrue(Files.exists(directory.resolve("Example.config")))
        val result = ModSettingsStore.loadSettings(directory, mod, defaults())
        assertEquals(color, result.get("color"))
    }

    @Test
    fun readsOriginalPackedColorAndTypedMapFormat() {
        val directory = directory()
        val document =
            "{\"@type\":\"java.util.HashMap\",\"@keys\":[\"count\",\"color\"]," +
                "\"@items\":[{\"@type\":\"int\",\"value\":9}," +
                "{\"@type\":\"java.awt.Color\",\"value\":1309418040}]}"
        writeRaw(directory.resolve("Example.config"), document)
        val defaults = defaults()
        defaults["color"] = Color.BLACK
        val restored = ModSettingsStore.loadSettings(directory, loaded("Example", null), defaults)
        assertEquals(9, restored.getInt("count"))
        assertEquals(Color(12, 34, 56, 78), restored.get("color"))
        assertEquals(document, readRaw(directory.resolve("Example.config")))
    }

    @Test
    fun repairsNonFiniteNumbers() {
        val directory = directory()
        val json =
            "{\"@type\":\"java.util.HashMap\",\"@keys\":[\"scale\",\"opacity\"]," +
                "\"@items\":[{\"@type\":\"double\",\"value\":\"NaN\"},{\"@type\":\"float\",\"value\":\"Infinity\"}]}"
        val decoded =
            JsonIo.toJava(json, ReadOptionsBuilder().allowNanAndInfinity(true).build())
                .asClass(Map::class.java)
        assertTrue((decoded["scale"] as Double).isNaN())
        assertTrue((decoded["opacity"] as Float).isInfinite())
        writeRaw(directory.resolve("Example.config"), json)
        val defaults = defaults()
        defaults["opacity"] = 0.5f
        val result = ModSettingsStore.loadSettings(directory, loaded("Example", null), defaults)
        assertEquals(1.0, result.getDouble("scale"), 0.0)
        assertEquals(0.5f, result.get("opacity"))
    }

    @Test
    fun repairsInvalidScreenPositionWithoutRejectingOtherValues() {
        val directory = directory()
        val values = defaults()
        values["enabled"] = true
        values["position"] = ScreenPosition(0.2, 0.4, null)
        writeLegacy(directory, values)
        val defaults = defaults()
        val fallback = ScreenPosition(0.0, 0.0, ScreenPosition.Anchor.TOP_LEFT)
        defaults["position"] = fallback
        val result = ModSettingsStore.loadSettings(directory, loaded("Example", null), defaults)
        assertTrue(result.getBoolean("enabled"))
        assertSame(fallback, result.get("position"))
    }

    @Test
    fun nullDefaultDoesNotInventATypeConstraint() {
        val directory = directory()
        val values = hashMapOf<String, Any?>("optional" to "saved")
        writeLegacy(directory, values)
        val defaults = defaults()
        defaults["optional"] = null
        assertEquals(
            "saved",
            ModSettingsStore.loadSettings(directory, loaded("Example", null), defaults)
                .get("optional"),
        )
    }

    @Test
    fun failedReplacementRetainsDestinationAndRemovesTemporaryFile() {
        val directory = directory()
        val destination = Files.createDirectory(directory.resolve("Example.config"))
        val marker = destination.resolve("original")
        writeRaw(marker, "untouched")
        ModSettingsStore.saveSettings(
            directory,
            loaded("Example", ConfigurableMod(defaults(), emptyList())),
        )
        assertEquals("untouched", readRaw(marker))
        assertNoTemporaryFiles(directory)
    }

    @Test
    fun nonCustomizableModCreatesDirectoryButDoesNotWriteSettings() {
        val directory = temporary.root.toPath().resolve("settings")
        ModSettingsStore.saveSettings(directory, loaded("Example", Mod()))
        assertTrue(Files.isDirectory(directory))
        assertFalse(Files.exists(directory.resolve("Example.config")))
        assertNoTemporaryFiles(directory)
    }

    @Test
    fun rejectsTraversalNamesOnReadAndWrite() {
        val directory = directory()
        val outside = directory.parent.resolve("outside.config")
        writeRaw(outside, "untouched")
        for (name in
            arrayOf(
                "../outside",
                "..\\outside",
                "nested/name",
                "nested\\name",
                "",
                ".",
                "..",
                null,
            )) {
            val mod = loaded(name, ConfigurableMod(defaults(), emptyList()))
            assertEquals(
                defaults(),
                ModSettingsStore.loadSettings(directory, mod, defaults()).asMap(),
            )
            ModSettingsStore.saveSettings(directory, mod)
            assertEquals("untouched", readRaw(outside))
        }
        Files.list(directory).use { files -> assertEquals(0L, files.count()) }
    }

    @Test
    fun armorLegacySettingsResetOnceThroughRealLoadSavePipeline() {
        val directory = directory()
        writeLegacy(
            directory,
            hashMapOf(
                "enabled" to true,
                "scale" to 2.0,
                "actualdurability" to 1,
                "backgroundalpha" to 180,
            ),
        )
        val armor = com.github.conditioner.artemis.feature.armor.ArmorHud()
        val entry = loaded("Example", armor)
        armor.settings = ModSettingsStore.loadSettings(directory, entry, armor.settings.asMap())
        assertEquals(1, armor.settings.getInt("armorschema"))
        assertEquals(50, armor.settings.getInt("backgroundalpha"))
        assertEquals(1.0, armor.settings.getDouble("scale"), 0.0)
        assertFalse(armor.settings.getBoolean("enabled"))
        assertFalse(armor.settings.asMap().containsKey("actualdurability"))
        armor.settings["direction"] = 1
        armor.settings["enabled"] = true
        ModSettingsStore.saveSettings(directory, entry)
        val fresh = com.github.conditioner.artemis.feature.armor.ArmorHud()
        fresh.settings =
            ModSettingsStore.loadSettings(
                directory,
                loaded("Example", fresh),
                fresh.settings.asMap(),
            )
        assertEquals(1, fresh.settings.getInt("direction"))
        assertTrue(fresh.settings.getBoolean("enabled"))
        assertEquals(1, fresh.settings.getInt("armorschema"))
    }

    private fun directory(): Path = temporary.newFolder().toPath()

    private fun defaults() =
        hashMapOf<String, Any?>(
            "enabled" to false,
            "count" to 3,
            "scale" to 1.0,
            "newSetting" to "default",
        )

    /** A JVM proxy deliberately permits the null values supplied by legacy Java extensions. */
    @Suppress("UNCHECKED_CAST")
    private fun loaded(name: String?, mod: Mod?): LoadedMod<Mod> =
        Proxy.newProxyInstance(
            LoadedMod::class.java.classLoader,
            arrayOf(LoadedMod::class.java),
        ) { _, method, _ ->
            when (method.name) {
                "getDisplayName",
                "getId" -> name
                "getMod" -> mod
                "getSupportedVersions" -> arrayOf("1.8.9")
                else -> throw UnsupportedOperationException(method.name)
            }
        } as LoadedMod<Mod>

    private fun writeLegacy(directory: Path, settings: HashMap<String, Any?>) {
        writeRaw(
            directory.resolve("Example.config"),
            JsonIo.toJson(
                settings,
                WriteOptionsBuilder().prettyPrint(true).showTypeInfoMinimalLegacy().build(),
            ),
        )
    }

    private fun writeRaw(file: Path, content: String) {
        Files.write(file, content.toByteArray(Charset.defaultCharset()))
    }

    private fun readRaw(file: Path) = String(Files.readAllBytes(file), Charset.defaultCharset())

    private fun assertNoTemporaryFiles(directory: Path) {
        Files.list(directory).use { files ->
            assertFalse(files.anyMatch { it.fileName.toString().endsWith(".tmp") })
        }
    }
}
