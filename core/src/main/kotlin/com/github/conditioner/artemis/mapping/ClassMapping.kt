package com.github.conditioner.artemis.mapping

class ClassMapping(
	val classNameDeobf: String,
	val methodMappings: MutableList<MethodMapping>,
	val fieldMappings: MutableList<FieldMapping>,
) {
	private val superClasses = mutableListOf<ClassMapping>()

	fun getMethodMappingFromObf(name: String, descriptor: String): MethodMapping? =
		findMethod(name, descriptor, mutableSetOf())

	private fun findMethod(
		name: String,
		descriptor: String,
		visited: MutableSet<ClassMapping>,
	): MethodMapping? {
		if (!visited.add(this)) return null
		return methodMappings.firstOrNull { it.methodNameObf == name && it.methodDesc == descriptor }
			?: superClasses.firstNotNullOfOrNull { it.findMethod(name, descriptor, visited) }
	}

	fun getFieldMappingFromObf(name: String): FieldMapping? = findField(name, mutableSetOf())

	private fun findField(name: String, visited: MutableSet<ClassMapping>): FieldMapping? {
		if (!visited.add(this)) return null
		return fieldMappings.firstOrNull { it.fieldNameObf == name }
			?: superClasses.firstNotNullOfOrNull { it.findField(name, visited) }
	}

	fun addSuperClass(parent: ClassMapping?) {
		if (parent != null && parent !in superClasses) superClasses.add(parent)
	}
}
