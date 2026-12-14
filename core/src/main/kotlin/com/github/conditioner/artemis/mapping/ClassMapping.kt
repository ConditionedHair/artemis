package com.github.conditioner.artemis.mapping

open class ClassMapping(
	open val classNameDeobf: String,
	open val methodMappings: MutableList<MethodMapping>,
	open val fieldMappings: MutableList<FieldMapping>,
) {
	private val superClasses = mutableListOf<ClassMapping>()

	open fun getMethodMappingFromObf(name: String, descriptor: String): MethodMapping? =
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

	open fun getFieldMappingFromObf(name: String): FieldMapping? = findField(name, mutableSetOf())

	private fun findField(name: String, visited: MutableSet<ClassMapping>): FieldMapping? {
		if (!visited.add(this)) return null
		return fieldMappings.firstOrNull { it.fieldNameObf == name }
			?: superClasses.firstNotNullOfOrNull { it.findField(name, visited) }
	}

	open fun addSuperClass(parent: ClassMapping?) {
		if (parent != null && parent !in superClasses) superClasses.add(parent)
	}
}
