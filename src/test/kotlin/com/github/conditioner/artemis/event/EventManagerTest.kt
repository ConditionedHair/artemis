package com.github.conditioner.artemis.event

import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.*
import org.junit.Test

class EventManagerTest {
    open class Message : Event() {
        var cancelled = true
    }

    class Child : Message()

    private class Receiver {
        var calls = 0

        fun receive(event: Message) {
            calls++
        }
    }

    @Test
    fun dispatchesOnlyExactTypesWithoutImplicitCancellation() {
        val owner = Any()
        val received = mutableListOf<Message>()
        try {
            EventManager.register<Message>(owner) { received.add(it) }
            Child().call()
            assertTrue(received.isEmpty())
            val message = Message()
            message.call()
            assertSame(message, received.single())
        } finally {
            EventManager.unregister(owner)
        }
    }

    @Test
    fun supportsInferredMethodReferencesAndExplicitClassRegistration() {
        val receiver = Receiver()
        try {
            EventManager.register(receiver, receiver::receive)
            EventManager.register(Message::class.java, receiver, receiver::receive)
            Message().call()
            assertEquals(2, receiver.calls)
        } finally {
            EventManager.unregister(receiver)
        }
    }

    @Test
    fun deliversIndependentRegistrationsInOrder() {
        val owner = Any()
        val calls = mutableListOf<Int>()
        val consumer: (Message) -> Unit = { calls.add(1) }
        try {
            EventManager.register(owner, consumer)
            EventManager.register<Message>(owner) { calls.add(2) }
            EventManager.register(owner, consumer)
            Message().call()
            assertEquals(listOf(1, 2, 1), calls)
        } finally {
            EventManager.unregister(owner)
        }
    }

    @Test
    fun subscriptionClosesOnlyItsOwnRegistrationAndIsIdempotent() {
        var calls = 0
        val consumer: (Message) -> Unit = { calls++ }
        val first = EventManager.register(consumer = consumer)
        val second = EventManager.register(consumer = consumer)
        try {
            first.close()
            first.close()
            Message().call()
            assertEquals(1, calls)
        } finally {
            first.close()
            second.close()
        }
        Message().call()
        assertEquals(1, calls)
    }

    @Test
    fun unregisterUsesOwnerIdentityAndRemovesAllEventTypes() {
        val first = listOf(1)
        val equalButDistinct = listOf(1)
        assertNotSame(first, equalButDistinct)
        var firstCalls = 0
        var secondCalls = 0
        try {
            EventManager.register<Message>(first) { firstCalls++ }
            EventManager.register<Child>(first) { firstCalls++ }
            EventManager.register<Message>(equalButDistinct) { secondCalls++ }
            EventManager.unregister(first)
            EventManager.unregister(first)
            Message().call()
            Child().call()
            assertEquals(0, firstCalls)
            assertEquals(1, secondCalls)
        } finally {
            EventManager.unregister(first)
            EventManager.unregister(equalButDistinct)
        }
    }

    @Test
    fun mutationsDoNotChangeCurrentSnapshot() {
        val owner = Any()
        val calls = mutableListOf<String>()
        try {
            EventManager.register<Message>(owner) {
                calls.add("first")
                EventManager.unregister(owner)
                EventManager.register<Message>(owner) { calls.add("new") }
            }
            EventManager.register<Message>(owner) { calls.add("second") }
            Message().call()
            assertEquals(listOf("first", "second"), calls)
            Message().call()
            assertEquals(listOf("first", "second", "new"), calls)
        } finally {
            EventManager.unregister(owner)
        }
    }

    @Test
    fun nestedDispatchSeesUpdatedRegistrations() {
        val owner = Any()
        val calls = mutableListOf<String>()
        try {
            EventManager.register<Message>(owner) {
                calls.add("outer")
                EventManager.unregister(owner)
                EventManager.register<Message>(owner) { calls.add("nested") }
                Message().call()
            }
            Message().call()
            assertEquals(listOf("outer", "nested"), calls)
        } finally {
            EventManager.unregister(owner)
        }
    }

    @Test
    fun listenerFailuresAreReportedWithoutStoppingDelivery() {
        val owner = Any()
        val error = ByteArrayOutputStream()
        val original = System.err
        var calls = 0
        try {
            System.setErr(PrintStream(error))
            EventManager.register<Message>(owner) { error("listener failed") }
            EventManager.register<Message>(owner) { throw AssertionError("listener assertion") }
            EventManager.register<Message>(owner) { calls++ }
            Message().call()
            assertEquals(1, calls)
            assertTrue(error.toString().contains("listener failed"))
            assertTrue(error.toString().contains("listener assertion"))
        } finally {
            System.setErr(original)
            EventManager.unregister(owner)
        }
    }

    @Test
    fun fatalFailuresEscape() {
        val owner = Any()
        val fatal = object : VirtualMachineError("fatal") {}
        try {
            EventManager.register<Message>(owner) { throw fatal }
            try {
                Message().call()
                fail("Fatal VM failures must escape")
            } catch (actual: VirtualMachineError) {
                assertSame(fatal, actual)
            }
        } finally {
            EventManager.unregister(owner)
        }
    }

    @Test
    fun concurrentMutationDoesNotWaitForCallbackOrAlterItsSnapshot() {
        val owner = Any()
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val failure = AtomicReference<Throwable>()
        var calls = 0
        EventManager.register<Message>(owner) {
            entered.countDown()
            check(release.await(5, TimeUnit.SECONDS))
        }
        EventManager.register<Message>(owner) { calls++ }
        val dispatcher = Thread {
            try {
                Message().call()
            } catch (error: Throwable) {
                failure.set(error)
            }
        }
        val mutationDone = CountDownLatch(1)
        val mutator = Thread {
            try {
                EventManager.unregister(owner)
                EventManager.register<Message>(owner) { calls += 10 }
            } catch (error: Throwable) {
                failure.set(error)
            } finally {
                mutationDone.countDown()
            }
        }
        try {
            dispatcher.start()
            assertTrue(entered.await(5, TimeUnit.SECONDS))
            mutator.start()
            assertTrue(
                "Callback must not hold the mutation lock",
                mutationDone.await(2, TimeUnit.SECONDS),
            )
            release.countDown()
            dispatcher.join(5000)
            assertFalse(dispatcher.isAlive)
            assertNull(failure.get())
            assertEquals(1, calls)
            Message().call()
            assertEquals(11, calls)
        } finally {
            release.countDown()
            dispatcher.join(5000)
            if (mutator.state != Thread.State.NEW) mutator.join(5000)
            EventManager.unregister(owner)
        }
    }
}
