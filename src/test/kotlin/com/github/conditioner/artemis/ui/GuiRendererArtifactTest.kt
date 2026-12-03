package com.github.conditioner.artemis.ui

import java.io.File
import java.lang.reflect.InvocationTargetException
import java.net.URL
import java.net.URLClassLoader
import org.junit.Assert.assertSame
import org.junit.Test

/** Tests packaged core elements with a typed recording renderer, never an OpenGL context. */
class GuiRendererArtifactTest {
    @Test fun drawsTypedPrimitivesIncludingSubclasses() = runFixture("typedPrimitiveDrawing")

    @Test fun preservesTextureRegionAndScaledImageDimensions() = runFixture("typedImageRegion")

    @Test fun drawsAndMeasuresTextThroughTheInstalledRenderer() = runFixture("typedTextAndMetrics")

    @Test fun disablesTypedScissorAfterDrawingFails() = runFixture("typedScissorAndFailureCleanup")

    @Test fun preservesWidgetInputAndFrameState() = runFixture("widgetInputAndFrameState")

    @Test fun installsOnlyNonNullTypedRenderers() = runFixture("rendererInstallation")

    @Test fun exposesTypedWidgetValueProperties() = runFixture("typedWidgetValueContracts")

    @Test
    fun capturesAndRestoresAllWidgetStateAcrossNestedFrames() =
        runFixture("explicitFrameStateContracts")

    @Test
    fun preservesExplicitValueOverrideSemantics() =
        runFixture("explicitValuesOverrideOneStateRestore")

    @Test
    fun routesActionClicksWithoutAValueContract() = runFixture("actionsAreInteractiveNotValues")

    private fun runFixture(method: String) {
        val urls = ArrayList<URL>()
        urls.add(File(System.getProperty("artemis.agentJar")).toURI().toURL())
        urls.add(javaClass.protectionDomain.codeSource.location)
        // Provide real game bytecode for verification only, not drawing or font metrics.
        urls.add(File(System.getProperty("artemis.clientJar")).toURI().toURL())
        for (library in System.getProperty("artemis.gameLibraries", "").split(File.pathSeparator)) {
            if (library.isNotEmpty()) urls.add(File(library).toURI().toURL())
        }
        URLClassLoader(urls.toTypedArray(), null).use { loader ->
            val fixture = loader.loadClass("fixtures.gui.GuiRendererFixture")
            assertSame(loader, fixture.classLoader)
            assertSame(
                loader,
                loader
                    .loadClass("com.github.conditioner.artemis.ui.screen.ScreenController")
                    .classLoader,
            )
            try {
                fixture.getMethod(method).invoke(null)
            } catch (failure: InvocationTargetException) {
                throw failure.cause!!
            }
        }
    }
}
