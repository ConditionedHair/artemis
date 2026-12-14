package com.github.conditioner.artemis.injection

import com.github.conditioner.artemis.injection.inject.At
import com.github.conditioner.artemis.injection.inject.Inject
import com.github.conditioner.artemis.mapping.RuntimeMappings
import java.lang.reflect.Modifier
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.Type
import org.objectweb.asm.tree.*

@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.BINARY)
private annotation class InjectionApplied

/** Applies an ordered list of injectors before the caller defines the class. */
class InjectionEngine(injectors: List<Injector>, private val symbols: RuntimeMappings) {
	private val targets = injectors.groupBy { injector ->
		val hook = requireNotNull(injector.javaClass.getDeclaredAnnotation(Hook::class.java)) {
			"Missing @Hook: ${injector.javaClass.name}"
		}
		symbols[hook.value]
	}

	fun apply(className: String, bytes: ByteArray): ByteArray {
		val injectors = targets[className.replace('.', '/')] ?: return bytes
		val reader = ClassReader(bytes)
		val node = ClassNode().also { reader.accept(it, 0) }
		val marker = Type.getDescriptor(InjectionApplied::class.java)
		if (node.invisibleAnnotations?.any { it.desc == marker } == true) return bytes
		for (injector in injectors) {
			try {
				applyInjector(node, injector)
			} catch (failure: Exception) {
				throw IllegalStateException("Could not apply ${injector.javaClass.name} to $className", failure)
			}
		}
		// One adapter applies the complete, ordered plan. Do not re-run raw edits on its output.
		node.visitAnnotation(marker, false).visitEnd()
		return ClassWriter(reader, ClassWriter.COMPUTE_MAXS).also(node::accept).toByteArray()
	}

	private fun applyInjector(node: ClassNode, injector: Injector) {
		val type = injector.javaClass
		val owner = type.getDeclaredAnnotation(Hook::class.java).value.replace('.', '/')
		val original = node.methods.toList()
		val edits = type.methods.sortedBy { it.name + Type.getMethodDescriptor(it) }
		for (edit in edits) {
			val modify = edit.getAnnotation(Modify::class.java) ?: continue
			require(edit.parameterTypes.singleOrNull() == MethodNode::class.java && edit.returnType == Void.TYPE) {
				"Expected a (MethodNode) -> Unit edit: $edit"
			}
			edit.isAccessible = true
			val methods = if (modify.name == "*") original else {
				val name = symbols.method(modify.owner.ifEmpty { owner }, modify.name, modify.desc)
				val descriptor = symbols.descriptor(modify.desc)
				original.filter { it.name == name && it.desc == descriptor }
			}
			val receiver = if (Modifier.isStatic(edit.modifiers)) null else injector
			methods.forEach { edit.invoke(receiver, it) }
		}
		for (callback in edits) {
			val inject = callback.getAnnotation(Inject::class.java) ?: continue
			require(callback.parameterCount == 0 && callback.returnType == Void.TYPE) {
				"Expected a no-argument Unit callback: $callback"
			}
			val static = Modifier.isStatic(callback.modifiers)
			val callbackOwner = Type.getInternalName(callback.declaringClass)
			val name = symbols.method(owner, inject.name, inject.desc)
			val descriptor = symbols.descriptor(inject.desc)
			for (method in original.filter { it.name == name && it.desc == descriptor }) {
				if (method.instructions.any {
						it is MethodInsnNode && it.owner == callbackOwner && it.name == callback.name && it.desc == "()V"
					}) continue
				require(static || (method.access and ACC_STATIC == 0 &&
					(method.name != "<init>" || inject.at.value == "RETURN"))) {
					"Instance callbacks require an initialized target receiver: $callback"
				}
				val sites = sites(method, inject.at)
				if (sites.isEmpty()) continue
				val accessor = if (static) null else receiverAccessor(node, Type.getInternalName(type))
				for (site in sites) {
					val call = InsnList()
					if (accessor != null) {
						call.add(VarInsnNode(ALOAD, 0))
						call.add(MethodInsnNode(INVOKESPECIAL, node.name, accessor, "()L${Type.getInternalName(type)};", false))
					}
					call.add(MethodInsnNode(if (static) INVOKESTATIC else INVOKEVIRTUAL, callbackOwner, callback.name, "()V", false))
					if (inject.at.value == "INVOKE" && inject.at.shift == At.Shift.AFTER) {
						method.instructions.insert(site, call)
					} else {
						method.instructions.insertBefore(site, call)
					}
				}
			}
		}
	}

	private fun sites(method: MethodNode, at: At): List<AbstractInsnNode> {
		val all = method.instructions.toArray().asList()
		val matches = when (at.value) {
			"HEAD" -> listOfNotNull(all.firstOrNull())
			"RETURN" -> all.filter { it.opcode in IRETURN..RETURN }
			"INVOKE" -> {
				val owner = at.target.substringBefore(';')
				val signature = at.target.substringAfter(';', "")
				val descriptor = signature.substringAfter('(', "").let { "($it" }
				require(owner.isNotEmpty() && '(' in signature && at.shift != At.Shift.NULL) {
					"INVOKE requires owner;method(descriptor) and a shift: $at"
				}
				val name = symbols.method(owner, signature.substringBefore('('), descriptor)
				val mappedOwner = symbols[owner]
				val mappedDescriptor = symbols.descriptor(descriptor)
				all.filterIsInstance<MethodInsnNode>().filter {
					it.owner == mappedOwner && it.name == name && it.desc == mappedDescriptor
				}
			}
			else -> error("Unknown injection point: ${at.value}")
		}
		return if (at.ordinal == -1) matches else listOfNotNull(matches.getOrNull(at.ordinal))
	}

	/** Keep injector state on the target, so neither the target nor its injector leaks into a cache. */
	private fun receiverAccessor(node: ClassNode, injector: String): String {
		val name = "artemis\$injector\$" + injector.replace('/', '$')
		val descriptor = "L$injector;"
		if (node.methods.any { it.name == name && it.desc == "()$descriptor" }) return name
		require(node.access and ACC_INTERFACE == 0) { "Instance injectors cannot target interfaces" }
		node.fields.add(FieldNode(ACC_PRIVATE or ACC_SYNTHETIC or ACC_TRANSIENT, name, descriptor, null, null))
		val accessor = MethodNode(ACC_PRIVATE or ACC_SYNTHETIC or ACC_SYNCHRONIZED, name, "()$descriptor", null, null)
		val ready = LabelNode()
		accessor.instructions.apply {
			add(VarInsnNode(ALOAD, 0))
			add(FieldInsnNode(GETFIELD, node.name, name, descriptor))
			add(JumpInsnNode(IFNONNULL, ready))
			add(VarInsnNode(ALOAD, 0))
			add(TypeInsnNode(NEW, injector))
			add(InsnNode(DUP))
			add(VarInsnNode(ALOAD, 0))
			add(MethodInsnNode(INVOKESPECIAL, injector, "<init>", "(L${node.name};)V", false))
			add(FieldInsnNode(PUTFIELD, node.name, name, descriptor))
			add(ready)
			add(FrameNode(F_SAME, 0, null, 0, null))
			add(VarInsnNode(ALOAD, 0))
			add(FieldInsnNode(GETFIELD, node.name, name, descriptor))
			add(InsnNode(ARETURN))
		}
		node.methods.add(accessor)
		return name
	}
}
