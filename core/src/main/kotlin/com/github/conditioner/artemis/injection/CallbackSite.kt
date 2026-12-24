package com.github.conditioner.artemis.injection

import java.lang.reflect.Method
import java.lang.reflect.Modifier
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.Type
import org.objectweb.asm.tree.*

internal class CallbackSite(
	private val callback: Method,
	owner: String,
	private val target: String,
	private val method: MethodNode,
	private val inject: Inject,
) {
	private val static = method.access and ACC_STATIC != 0
	private val arguments = Type.getArgumentTypes(method.desc).asList()
	private val result = Type.getReturnType(method.desc)
	private val parameters = Type.getArgumentTypes(callback).asList()
	private val answer = Type.getReturnType(callback)
	private val at = inject.at.value
	private val receiver = if (static) emptyList() else listOf(Type.getObjectType(owner))
	private val replaced = if (inject.effect == Effect.REPLACE_RESULT) listOf(result) else emptyList()

	init {
		when (inject.effect) {
			Effect.NOTIFY -> fits(answer == Type.VOID_TYPE) { "NOTIFY returns nothing" }
			Effect.SKIP -> {
				fits(at == "HEAD" && result == Type.VOID_TYPE) { "SKIP needs the HEAD of a void method" }
				fits(answer == Type.BOOLEAN_TYPE) { "SKIP returns a Boolean" }
				fits(method.name != "<init>") { "SKIP cannot leave a constructor early" }
				fits(method.startsWithInstruction()) { "it starts with a frame or has no code" }
			}
			Effect.REPLACE_ARGUMENT -> {
				fits(at == "HEAD" && inject.argument in 1..arguments.size) {
					"REPLACE_ARGUMENT needs HEAD and an argument from 1 to ${arguments.size}"
				}
				fits(answer accepts arguments[inject.argument - 1]) { "it returns ${answer.className}" }
			}
			Effect.REPLACE_RESULT -> {
				fits(at == "RETURN" && result != Type.VOID_TYPE) { "REPLACE_RESULT needs the RETURN of a method with a result" }
				fits(answer accepts result) { "it returns ${answer.className}" }
			}
		}
		fits(Modifier.isStatic(callback.modifiers) || (parameters.isEmpty() && inject.effect == Effect.NOTIFY)) {
			"instance callbacks take no parameters and only notify"
		}
		if (parameters.isNotEmpty()) {
			fits(at != "INVOKE") { "INVOKE callbacks take no parameters" }
			fits(static || method.name != "<init>" || at == "RETURN") { "the receiver is not initialized yet" }
			val available = replaced + receiver + arguments
			fits(parameters.size >= replaced.size && parameters.size <= available.size) {
				"it takes ${parameters.size} parameters, expected ${replaced.size} to ${available.size}"
			}
			parameters.zip(available).forEachIndexed { index, (parameter, value) ->
				fits(parameter accepts value) { "parameter ${index + 1} is ${parameter.className}, expected ${value.className}" }
			}
		} else {
			fits(replaced.isEmpty()) { "REPLACE_RESULT takes the result first" }
		}
	}

	fun instructions(): InsnList {
		val call = MethodInsnNode(
			INVOKESTATIC, Type.getInternalName(callback.declaringClass), callback.name, Type.getMethodDescriptor(callback), false,
		)
		if (inject.effect == Effect.SKIP) return returnIf { loadParameters(); add(call) }
		return InsnList().apply {
			loadParameters()
			add(call)
			when (inject.effect) {
				Effect.REPLACE_ARGUMENT -> {
					val type = arguments[inject.argument - 1]
					castTo(type)
					add(VarInsnNode(type.getOpcode(ISTORE), slots()[receiver.size + inject.argument - 1]))
				}
				Effect.REPLACE_RESULT -> castTo(result)
				else -> Unit
			}
		}
	}

	private fun InsnList.loadParameters() {
		val locals = receiver + arguments
		val slots = slots()
		for (index in 0 until parameters.size - replaced.size) {
			add(VarInsnNode(locals[index].getOpcode(ILOAD), slots[index]))
		}
	}

	private fun slots(): List<Int> = (receiver + arguments).runningFold(0) { slot, type -> slot + type.size }

	private fun InsnList.castTo(type: Type) {
		if (answer != type) add(TypeInsnNode(CHECKCAST, type.internalName))
	}

	private infix fun Type.accepts(value: Type): Boolean =
		this == value || (this == ANY && value.sort >= Type.ARRAY)

	private inline fun fits(condition: Boolean, reason: () -> String) =
		require(condition) { "$description: ${reason()}" }

	private val description: String
		get() = "${callback.declaringClass.simpleName}.${callback.name} does not fit $target"

	private companion object {
		val ANY: Type = Type.getType(Any::class.java)
	}
}
