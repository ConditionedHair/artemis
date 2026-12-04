package com.github.conditioner.artemis.event

/** A single registration. Closing it repeatedly is harmless. */
fun interface Subscription : AutoCloseable {
    override fun close()
}

/** Synchronous, exact-type dispatch in registration order, without reflective discovery. */
object EventManager {
    private class Registration(val owner: Any?, val consumer: (Event) -> Unit)

    private val lock = Any()
    @Volatile private var listeners = emptyMap<Class<out Event>, List<Registration>>()

    /** Each call adds an independent registration, optionally grouped by owner identity. */
    inline fun <reified T : Event> register(
        owner: Any? = null,
        noinline consumer: (T) -> Unit,
    ): Subscription = register(T::class.java, owner, consumer)

    /** Explicit event type overload, also usable by Java callers. */
    fun <T : Event> register(
        type: Class<T>,
        owner: Any? = null,
        consumer: (T) -> Unit,
    ): Subscription {
        val registration = Registration(owner) { consumer(type.cast(it)) }
        synchronized(lock) {
            listeners = listeners + (type to (listeners[type].orEmpty() + registration))
        }
        return Subscription { remove { it === registration } }
    }

    /** Removes every registration belonging to this exact owner, not an equal owner. */
    fun unregister(owner: Any) {
        remove { it.owner === owner }
    }

    private fun remove(matches: (Registration) -> Boolean) {
        synchronized(lock) {
            listeners =
                listeners
                    .mapValues { (_, registrations) -> registrations.filterNot(matches) }
                    .filterValues { it.isNotEmpty() }
        }
    }

    /**
     * Uses one immutable snapshot. Mutations affect subsequent calls, including nested calls, but
     * never change the current delivery. Callbacks run outside the registration lock. Ordinary
     * listener failures are reported and delivery continues. Fatal VM failures escape.
     */
    fun call(event: Event) {
        val snapshot = listeners[event.javaClass] ?: return
        for (registration in snapshot) {
            try {
                registration.consumer(event)
            } catch (failure: VirtualMachineError) {
                throw failure
            } catch (failure: ThreadDeath) {
                throw failure
            } catch (failure: Throwable) {
                failure.printStackTrace()
            }
        }
    }
}
