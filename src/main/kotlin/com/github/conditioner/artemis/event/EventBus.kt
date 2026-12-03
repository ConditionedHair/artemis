package com.github.conditioner.artemis.event

import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Method
import java.lang.reflect.Modifier

/** Exact-type dispatch. Registrations are shared between bus instances. */
open class EventBus {
    open fun addListener(listener: Any) {
        register(listener, listener.javaClass, false)
    }

    open fun addStaticListener(listener: Class<*>) {
        register(listener, listener, true)
    }

    private fun register(listener: Any, type: Class<*>, staticOnly: Boolean) {
        // Later declarations replace earlier hooks for the same owner and event.
        val methods = HashMap<Class<*>, Method>()
        for (method in type.declaredMethods) {
            if (!method.isAnnotationPresent(EventHook::class.java)) continue
            require(
                method.parameterTypes.size == 1 &&
                    Event::class.java.isAssignableFrom(method.parameterTypes[0]) &&
                    (!staticOnly || Modifier.isStatic(method.modifiers))
            ) {
                "Invalid event hook: $method"
            }
            method.isAccessible = true
            methods[method.parameterTypes[0]] = method
        }
        synchronized(LISTENERS) {
            for ((event, method) in methods) {
                LISTENERS.getOrPut(event) { HashMap() }[listener] = method
            }
        }
    }

    /** Removes all hooks registered by this owner, or by a static listener class. */
    open fun removeListener(listener: Any?) {
        synchronized(LISTENERS) {
            for (owners in LISTENERS.values) owners.remove(listener)
            LISTENERS.values.removeIf { it.isEmpty() }
        }
    }

    /** Invokes every exact-type hook, with no cancellation or superclass propagation. */
    open fun post(event: Event) {
        val snapshot =
            synchronized(LISTENERS) {
                val owners = LISTENERS[event.javaClass] ?: return
                HashMap(owners)
            }
        for ((owner, method) in snapshot) {
            try {
                method.invoke(if (Modifier.isStatic(method.modifiers)) null else owner, event)
            } catch (failure: InvocationTargetException) {
                failure.printStackTrace()
            } catch (failure: IllegalAccessException) {
                failure.printStackTrace()
            }
        }
    }

    companion object {
        private val LISTENERS = HashMap<Class<*>, MutableMap<Any, Method>>()
    }
}
