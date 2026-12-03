package com.github.conditioner.artemis.ui.hud

import com.github.conditioner.artemis.ui.screen.ClientScreenBridge
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HudScreenPolicyTest {
    @Test
    fun gameplayAllowsHud() {
        assertTrue(HudVisibilityController.allowsHud(null))
    }

    @Test
    fun clientScreenBridgeAllowsHudWithoutDependingOnNativeGameClasses() {
        assertTrue(HudVisibilityController.allowsHud(object : ClientScreenBridge {}))
    }

    @Test
    fun nativeMenuDoesNotAllowHud() {
        assertFalse(HudVisibilityController.allowsHud(Any()))
    }

    @Test
    fun unrelatedDummyGuiNameDoesNotImpersonateClientScreen() {
        assertFalse(HudVisibilityController.allowsHud(UnrelatedDummyGui()))
    }

    private class UnrelatedDummyGui
}
