package com.github.conditioner.artemis.mapping

open class ClassMapping(
    open val classNameObf: String,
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
        for (mapping in methodMappings) {
            if (mapping.methodNameObf == name && mapping.methodDesc == descriptor) return mapping
        }
        for (parent in superClasses) {
            parent.findMethod(name, descriptor, visited)?.let {
                return it
            }
        }
        return null
    }

    open fun getFieldMappingFromObf(name: String): FieldMapping? = findField(name, mutableSetOf())

    private fun findField(name: String, visited: MutableSet<ClassMapping>): FieldMapping? {
        if (!visited.add(this)) return null
        for (mapping in fieldMappings) {
            if (mapping.fieldNameObf == name) return mapping
        }
        for (parent in superClasses) {
            parent.findField(name, visited)?.let {
                return it
            }
        }
        return null
    }

    open fun getFieldMappingFromDeobf(name: String, descriptor: String): FieldMapping? =
        fieldMappings.firstOrNull {
            it.fieldNameDeobf == name
        }

    open fun getMethodMappingFromDeobf(name: String): MethodMapping? = methodMappings.firstOrNull {
        it.methodNameDeobf == name
    }

    open fun addSuperClass(parent: ClassMapping?) {
        if (parent != null && !superClasses.contains(parent)) superClasses.add(parent)
    }
}
