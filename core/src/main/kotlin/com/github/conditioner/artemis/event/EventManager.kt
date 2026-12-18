package com.github.conditioner.artemis.event

fun interface Subscription : AutoCloseable {
	override fun close()
}

object EventManager {
	private class Registration(val owner: Any?, val consumer: (Event) -> Unit)

	private val lock = Any()
	@Volatile private var listeners = emptyMap<Class<out Event>, List<Registration>>()

	inline fun <reified T : Event> register(
		owner: Any? = null,
		noinline consumer: (T) -> Unit,
	): Subscription = register(T::class.java, owner, consumer)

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
