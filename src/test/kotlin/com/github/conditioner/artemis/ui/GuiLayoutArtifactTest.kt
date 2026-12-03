package com.github.conditioner.artemis.ui

import java.io.File
import java.lang.reflect.InvocationTargetException
import java.net.URLClassLoader
import org.junit.Assert.assertSame
import org.junit.Test

/** Exercises the shipped GUI layout in isolation, without a game or GL context. */
class GuiLayoutArtifactTest {
    @Test fun composesNestedCoordinatesScaleColourAndNames() = runFixture("layoutComposition")

    @Test fun preservesCacheOrderingAndBindingRules() = runFixture("cacheAndBindingCompatibility")

    @Test fun preservesEmptyNegativeBoundsAndExclusiveHoverEdges() = runFixture("boundsAndHover")

    @Test fun preservesRawValueAndLegacyNameQueries() = runFixture("typedLayoutProperties")

    @Test
    fun filtersChildrenAndRestoresAdjustmentsOnDrawFailure() = runFixture("renderingAndCleanup")

    @Test
    fun preservesSerializedFieldNames() = runFixture("chromaCopyPreservesLocalIdentityAndLayout")

    @Test
    fun rejectsNullChildrenBeforeMutatingTheGroup() = runFixture("nullChildDoesNotPoisonLayout")

    private fun runFixture(method: String) {
        val agent = File(System.getProperty("artemis.agentJar")).toURI().toURL()
        val fixtures = javaClass.protectionDomain.codeSource.location
        // Only the Kotlin fixture needs unshaded stdlib; production uses its relocated runtime.
        val fixtureRuntime = Unit::class.java.protectionDomain.codeSource.location
        // No main-output or game URL can mask missing GUI classes in the packaged artifact.
        URLClassLoader(arrayOf(agent, fixtures, fixtureRuntime), null).use { loader ->
            val fixture = loader.loadClass("fixtures.gui.GuiLayoutFixture")
            assertSame(loader, fixture.classLoader)
            assertSame(
                loader,
                loader
                    .loadClass("com.github.conditioner.artemis.ui.element.DrawableElement")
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
