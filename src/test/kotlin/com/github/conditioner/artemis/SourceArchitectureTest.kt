package com.github.conditioner.artemis

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.ui.control.InputControl
import com.github.conditioner.artemis.ui.render.GuiRenderer
import java.io.File
import java.lang.instrument.Instrumentation
import java.lang.reflect.Modifier
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.util.regex.Pattern
import java.util.stream.Collectors
import org.junit.Assert.*
import org.junit.Test

/** Keeps the source conventions that motivated the structural refactor from regressing. */
class SourceArchitectureTest {
    @Test
    fun productionHasNoDecompilerNamesOrDeprecatedCompatibilityAliases() {
        val placeholder = Pattern.compile("\\bvar\\d+\\b|@Deprecated")
        val files = productionFiles()
        assertFalse("Production Kotlin sources must be present", files.isEmpty())
        for (file in files) {
            val source = String(Files.readAllBytes(file), StandardCharsets.UTF_8)
            assertFalse("Obsolete identifier in $file", placeholder.matcher(source).find())
        }
    }

    @Test
    fun productionUsesNativePropertyAndSingletonDeclarations() {
        // Match declarations, including abstract/override fun, but not parameterised operations.
        val getters =
            Pattern.compile(
                "\\bfun\\s+get(?:X|Y|Anchor|Width|Height|Settings|DisplayName|Id|SupportedVersions|Value|Values|FontHeight|Renderer|Version|Mappings)\\s*\\(\\s*\\)"
            )
        for (declaration in
            listOf("fun getX()", "abstract fun getWidth(): Double", "override fun getValue(): T")) {
            assertTrue("Getter guard missed $declaration", getters.matcher(declaration).find())
        }
        for (declaration in
            listOf(
                "abstract val width: Double",
                "fun getWidth(text: String): Int",
                "override fun getInputStream(): InputStream",
            )) {
            assertFalse("Getter guard rejected $declaration", getters.matcher(declaration).find())
        }
        // These namespaces have no per-instance state. Real factories/classes may keep companions.
        val singletonClasses =
            Pattern.compile(
                "\\bclass\\s+(?:ArtemisClient|ModRegistry|ModSettingsStore|ImageResources|HudElements|ScreenController|InputCodes|Palette|ColorMath|ListOperations|Maths|TextFilters)\\s+private\\s+constructor\\s*\\(\\s*\\)\\s*\\{\\s*companion\\s+object\\b"
            )
        for (file in productionFiles()) {
            val source = String(Files.readAllBytes(file), StandardCharsets.UTF_8)
            assertFalse(
                "Use val/var instead of handwritten getters in $file",
                getters.matcher(source).find(),
            )
            assertFalse(
                "Use object instead of singleton companion boilerplate in $file",
                singletonClasses.matcher(source).find(),
            )
        }
    }

    @Test
    fun obsoleteNamespacesAndBootstrapWrapperAreGone() {
        for (obsolete in
            arrayOf(
                "gui",
                "minecraft/gameInterface",
                "minecraft/gameInterface2",
                "mod/modsettings",
                "mod/mods",
                "Artemis.kt",
                "ArtemisStartRunnable.kt",
                "Artemis.java",
                "ArtemisStartRunnable.java",
            )) {
            assertFalse(
                "Obsolete source path: $obsolete",
                Files.exists(PRODUCTION.resolve(obsolete)),
            )
        }
    }

    @Test
    fun clientHasOneDocumentedLifecycleEntryAndPrivateRuntimeConfiguration() {
        assertNotNull(
            ArtemisClient::class
                .java
                .getMethod(
                    "initialize",
                    Instrumentation::class.java,
                    String::class.java,
                    String::class.java,
                    Array<File>::class.java,
                )
        )
        for (field in ArtemisClient::class.java.fields) {
            assertTrue(
                "Mutable public runtime field: ${field.name}",
                Modifier.isFinal(field.modifiers),
            )
        }
    }

    @Test
    fun drawingAndInputHaveTypedContracts() {
        for (method in GuiRenderer::class.java.declaredMethods) {
            assertFalse("Untyped rendering dispatcher: $method", method.isVarArgs)
        }
        assertEquals(
            "Widgets must declare their value type",
            1,
            InputControl::class.java.typeParameters.size,
        )
    }

    @Test
    fun featurePackagesDoNotOwnBytecodeTransformers() {
        for (file in productionFiles().filter { it.startsWith(PRODUCTION.resolve("feature")) }) {
            val source = String(Files.readAllBytes(file), StandardCharsets.UTF_8)
            assertFalse(
                "Move ASM integration to minecraft189.transform: $file",
                source.contains("import org.objectweb.asm"),
            )
            assertFalse(
                "Move game transformers to minecraft189.transform: $file",
                source.contains(": ClassTransformer("),
            )
            assertFalse(
                "Move game hooks to minecraft189.transform: $file",
                source.contains("@Hook("),
            )
        }
    }

    private fun productionFiles(): List<Path> =
        Files.walk(PRODUCTION).use { files ->
            files.filter { it.toString().endsWith(".kt") }.collect(Collectors.toList())
        }

    companion object {
        private val PRODUCTION = Paths.get("src/main/kotlin/com/github/conditioner/artemis")
    }
}
