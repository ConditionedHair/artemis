package com.github.conditioner.artemis.event

fun interface Subscription : AutoCloseable {
	override fun close()
}

object EventManager {
	private class Registration(val consumer: (Event) -> Unit)

	private val lock = Any()
	@Volatile private var listeners = emptyMap<Class<out Event>, List<Registration>>()

	inline fun <reified T : Event> register(noinline consumer: (T) -> Unit): Subscription =
		register(T::class.java, consumer)

	fun <T : Event> register(type: Class<T>, consumer: (T) -> Unit): Subscription {
		val registration = Registration { consumer(type.cast(it)) }
		synchronized(lock) {
			listeners = listeners + (type to (listeners[type].orEmpty() + registration))
		}
		return Subscription { remove(registration) }
	}

	private fun remove(registration: Registration) {
		synchronized(lock) {
			listeners = listeners.mapValues { (_, registrations) -> registrations - registration }
		}
	}

	fun call(event: Event) {
		val snapshot = listeners[event.javaClass] ?: return
		for (registration in snapshot) {
			try {
				registration.consumer(event)
			} catch (failure: VirtualMachineError) {
				throw failure
			} catch (failure: Throwable) {
				failure.printStackTrace()
			}
		}
	}
}
