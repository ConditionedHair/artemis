package com.github.conditioner.artemis.mod.settings

import com.cedarsoftware.io.ClassFactory
import com.cedarsoftware.io.JsonClassWriter
import com.cedarsoftware.io.JsonGenerator
import com.cedarsoftware.io.JsonIo
import com.cedarsoftware.io.JsonObject
import com.cedarsoftware.io.ReadOptionsBuilder
import com.cedarsoftware.io.Resolver
import com.cedarsoftware.io.WriteOptionsBuilder
import com.cedarsoftware.io.WriterContext
import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.mod.LoadedMod
import com.github.conditioner.artemis.mod.Mod
import com.github.conditioner.artemis.mod.ModSettings
import com.github.conditioner.artemis.mod.ScreenPosition
import java.awt.Color
import java.io.IOException
import java.nio.charset.Charset
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.nio.file.StandardCopyOption
import java.util.HashMap

/** Owns the legacy json-io settings format, validation and file resources. */
object ModSettingsStore {
    /** Uses Color's public contract, never reflective JDK implementation fields. */
    private object ColorJsonAdapter : ClassFactory, JsonClassWriter<Color> {
        override fun newInstance(type: Class<*>, obj: JsonObject, resolver: Resolver): Any =
            Color((obj.get("value") as Number).toInt(), true)

        override fun isObjectFinal(): Boolean = true

        @Throws(IOException::class)
        override fun write(
            color: Color,
            showType: Boolean,
            generator: JsonGenerator,
            context: WriterContext,
        ) {
            generator.writeFieldName("value").writeNumber(color.rgb)
        }

        override fun toData(color: Color): Any = mapOf("value" to color.rgb)
    }

    // json-io defaults to its headless DTO; this client deliberately requires AWT Color.
    private val READ_OPTIONS =
        ReadOptionsBuilder()
            .classLoader(ModSettingsStore::class.java.classLoader)
            .allowNanAndInfinity(true)
            .coerceClass("java.awt.Color", Color::class.java)
            // Existing configs retain JVM type names from before the package rename.
            .aliasTypeName(ScreenPosition::class.java, "me.danterus.artemis.mod.ScreenPosition")
            .aliasTypeName(
                ScreenPosition.Anchor::class.java,
                "me.danterus.artemis.mod.ScreenPosition\$Anchor",
            )
            .aliasTypeName(
                ScreenPosition::class.java,
                "com.github.conditoner.artemis.mod.ScreenPosition",
            )
            .aliasTypeName(
                ScreenPosition.Anchor::class.java,
                "com.github.conditoner.artemis.mod.ScreenPosition\$Anchor",
            )
            .addClassFactory(Color::class.java, ColorJsonAdapter)
            .build()
    private val WRITE_OPTIONS =
        WriteOptionsBuilder()
            .prettyPrint(true)
            .showTypeInfoMinimalLegacy()
            .aliasTypeName(Color::class.java, "java.awt.Color")
            .addCustomWrittenClass(Color::class.java, ColorJsonAdapter)
            .build()

    /**
     * Fills missing/invalid known values from defaults, preserving unknown keys. Corrupt files are
     * logged and treated as empty. Values are shallow-copied, including mutable positions. Files
     * use trusted json-io type metadata and must not come from untrusted sources.
     */
    @JvmStatic
    fun loadSettings(mod: LoadedMod<out Mod>, defaults: Map<String, Any?>): ModSettings =
        loadSettings(Paths.get("Artemis", "settings"), mod, defaults)

    /** Directory seam for persistence tests independent of the game and working directory. */
    @JvmStatic
    fun loadSettings(
        directory: Path,
        mod: LoadedMod<out Mod>,
        defaults: Map<String, Any?>,
    ): ModSettings {
        var settings = HashMap<String, Any?>()
        try {
            val file = settingsFile(directory, mod.id)
            Files.createDirectories(directory)
            if (Files.exists(file)) settings = readSettings(file)
        } catch (failure: IOException) {
            reportFailure("load", failure)
        } catch (failure: RuntimeException) {
            reportFailure("load", failure)
        }
        for ((key, fallback) in defaults) {
            val saved = settings[key]
            if (!settings.containsKey(key) || !isValid(saved, fallback)) settings[key] = fallback
        }
        return ModSettings(settings)
    }

    /**
     * Serializes before touching the destination, then replaces via a temporary file, atomically
     * where supported. Failures are logged. Call on the game thread without concurrent mutation.
     */
    @JvmStatic
    fun saveSettings(mod: LoadedMod<out Mod>) {
        saveSettings(Paths.get("Artemis", "settings"), mod)
    }

    @JvmStatic
    fun saveSettings(directory: Path, mod: LoadedMod<out Mod>) {
        var temporary: Path? = null
        try {
            val file = settingsFile(directory, mod.id)
            Files.createDirectories(directory)
            val instance = mod.mod
            if (instance !is ConfigurableMod) return
            val snapshot = HashMap(instance.settings.asMap())
            val json = JsonIo.toJson(snapshot, WRITE_OPTIONS)
            val pending = Files.createTempFile(directory, ".artemis-settings-", ".tmp")
            temporary = pending
            // Preserve the platform encoding of the original Scanner/FileWriter pair.
            Files.newBufferedWriter(pending, Charset.defaultCharset()).use { it.write(json) }
            try {
                Files.move(
                    pending,
                    file,
                    StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING,
                )
            } catch (unsupported: AtomicMoveNotSupportedException) {
                Files.move(pending, file, StandardCopyOption.REPLACE_EXISTING)
            }
        } catch (failure: IOException) {
            reportFailure("save", failure)
        } catch (failure: RuntimeException) {
            reportFailure("save", failure)
        } finally {
            if (temporary != null) {
                try {
                    Files.deleteIfExists(temporary)
                } catch (failure: IOException) {
                    reportFailure("remove temporary settings file", failure)
                } catch (failure: RuntimeException) {
                    reportFailure("remove temporary settings file", failure)
                }
            }
        }
    }

    private fun settingsFile(directory: Path, name: String?): Path {
        require(
            !name.isNullOrEmpty() && name != "." && name != ".." && '/' !in name && '\\' !in name
        ) {
            "Mod name must be a single settings filename"
        }
        val root = directory.toAbsolutePath().normalize()
        val file = root.resolve("$name.config").normalize()
        require(root == file.parent) { "Settings file must stay in the settings directory" }
        return file
    }

    private fun readSettings(file: Path): HashMap<String, Any?> {
        val json = StringBuilder()
        Files.newBufferedReader(file, Charset.defaultCharset()).use { reader ->
            val buffer = CharArray(4096)
            while (true) {
                val count = reader.read(buffer)
                if (count == -1) break
                json.append(buffer, 0, count)
            }
        }
        val decoded = JsonIo.toJava(json.toString(), READ_OPTIONS).asClass(Any::class.java)
        require(decoded is Map<*, *>) { "Settings must contain a map" }
        val settings = HashMap<String, Any?>()
        for ((key, value) in decoded) {
            require(key is String) { "Settings keys must be strings" }
            settings[key] = value
        }
        return settings
    }

    private fun isValid(saved: Any?, fallback: Any?): Boolean {
        if (fallback == null) return true
        if (saved == null || !fallback.javaClass.isInstance(saved)) return false
        return when (saved) {
            is Double -> saved.isFinite()
            is Float -> saved.isFinite()
            is ScreenPosition -> saved.anchor != null && saved.x.isFinite() && saved.y.isFinite()
            else -> true
        }
    }

    private fun reportFailure(operation: String, failure: Exception) {
        System.err.println("[Artemis] Cannot $operation: $failure")
    }
}
