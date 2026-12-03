package com.github.conditioner.artemis.event

import org.junit.Assert.*
import org.junit.Test

class EventBusTest {
    open class Message : Event() {
        @JvmField var cancelled = true
    }

    class Child : Message()

    class Listener {
        @JvmField var calls = 0

        @EventHook
        fun receive(event: Message) {
            calls++
        }
    }

    class StaticListener {
        companion object {
            @JvmField var calls = 0

            @JvmStatic
            @EventHook
            fun receive(event: Message) {
                calls++
            }
        }
    }

    @Test
    fun exactTypeDuplicateRegistrationAndRemoval() {
        val bus = EventBus()
        val listener = Listener()
        try {
            bus.addListener(listener)
            bus.addListener(listener)
            bus.post(Child())
            assertEquals(0, listener.calls)
            EventBus().post(Message())
            assertEquals(1, listener.calls)
            bus.removeListener(listener)
            bus.post(Message())
            assertEquals(1, listener.calls)
        } finally {
            bus.removeListener(listener)
        }
    }

    @Test
    fun staticListenerAndNoImplicitCancellation() {
        val bus = EventBus()
        val listener = Listener()
        StaticListener.calls = 0
        try {
            bus.addListener(listener)
            bus.addStaticListener(StaticListener::class.java)
            bus.post(Message())
            assertEquals(1, listener.calls)
            assertEquals(1, StaticListener.calls)
            bus.removeListener(StaticListener::class.java)
            bus.post(Message())
            assertEquals(2, listener.calls)
            assertEquals(1, StaticListener.calls)
        } finally {
            bus.removeListener(listener)
            bus.removeListener(StaticListener::class.java)
        }
    }

    @Test
    fun listenerMayRemoveItselfDuringDispatch() {
        val bus = EventBus()
        val listener =
            object {
                @EventHook
                fun receive(event: Message) {
                    bus.removeListener(this)
                }
            }
        val other = Listener()
        try {
            bus.addListener(listener)
            bus.addListener(other)
            bus.post(Message())
            bus.post(Message())
            assertEquals(2, other.calls)
        } finally {
            bus.removeListener(listener)
            bus.removeListener(other)
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun invalidHookRejectedAtRegistration() {
        EventBus()
            .addListener(
                object {
                    @EventHook fun invalid() {}
                }
            )
    }
}
