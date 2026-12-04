package com.github.conditioner.artemis.event

import com.github.conditioner.artemis.event.game.CloseGameEvent
import com.github.conditioner.artemis.event.game.RenderGuiEvent
import com.github.conditioner.artemis.event.game.StartGameEvent
import com.github.conditioner.artemis.event.input.mouse.MouseClickEvent
import com.github.conditioner.artemis.event.input.mouse.MouseReleaseEvent
import com.github.conditioner.artemis.feature.reach.PlayerAttackEvent
import com.github.conditioner.artemis.instrumentation.ClassTransformer
import com.github.conditioner.artemis.instrumentation.Hook
import com.github.conditioner.artemis.instrumentation.Transformer
import com.github.conditioner.artemis.platform.minecraft189.input.MouseEventDispatcher
import com.github.conditioner.artemis.platform.minecraft189.transform.AttackDistanceTransformer
import com.github.conditioner.artemis.platform.minecraft189.transform.ClientLifecycleTransformer
import com.github.conditioner.artemis.platform.minecraft189.transform.WorldRendererTransformer
import org.junit.Assert.*
import org.junit.Test

class EventDispatchTest {
    @Hook("example/Unused") private class ListenerTransformer : ClassTransformer()

    @Test
    fun injectedLifecycleAndRenderEntryPointsReachTypedListeners() {
        val owner = Any()
        val calls = mutableListOf<String>()
        try {
            EventManager.register<StartGameEvent>(owner) { calls.add("start") }
            EventManager.register<RenderGuiEvent>(owner) { calls.add("render") }
            EventManager.register<CloseGameEvent>(owner) { calls.add("close") }
            ClientLifecycleTransformer.callStartGameEvent()
            WorldRendererTransformer.callRenderGuiEvent()
            ClientLifecycleTransformer.callCloseGameEvent()
            assertEquals(listOf("start", "render", "close"), calls)
        } finally {
            EventManager.unregister(owner)
        }
    }

    @Test
    fun attackEntryPointPreservesPayloadIdentity() {
        val owner = Any()
        val victim = Any()
        val attacker = Any()
        var received: PlayerAttackEvent? = null
        try {
            EventManager.register<PlayerAttackEvent>(owner) { received = it }
            AttackDistanceTransformer.onHitByEntity(victim, attacker)
            val event = checkNotNull(received)
            assertSame(victim, event.victim)
            assertSame(attacker, event.attacker)
        } finally {
            EventManager.unregister(owner)
        }
    }

    @Test
    fun mouseEntryPointDispatchesPressAndRelease() {
        val owner = Any()
        val calls = mutableListOf<Int>()
        try {
            EventManager.register<MouseClickEvent>(owner) { calls.add(it.button) }
            EventManager.register<MouseReleaseEvent>(owner) { calls.add(-it.button) }
            MouseEventDispatcher.handleMouse(2, true)
            MouseEventDispatcher.handleMouse(2, false)
            assertEquals(listOf(2, -2), calls)
        } finally {
            EventManager.unregister(owner)
        }
    }

    @Test
    fun removingTransformerUnregistersItsExplicitCallbacks() {
        val transformer = ListenerTransformer()
        var calls = 0
        try {
            EventManager.register<StartGameEvent>(transformer) { calls++ }
            Transformer.addTransformer(transformer)
            StartGameEvent().call()
            assertEquals(1, calls)
            Transformer.removeTransformer(transformer)
            StartGameEvent().call()
            assertEquals(1, calls)
        } finally {
            Transformer.removeTransformer(transformer)
        }
    }
}
