package com.github.conditioner.artemis.mapping

import java.io.ByteArrayInputStream
import java.nio.charset.StandardCharsets
import org.junit.Assert.*
import org.junit.Test

class MappingsTest {
    private fun parse(text: String) =
        Mappings(ByteArrayInputStream(text.toByteArray(StandardCharsets.UTF_8)))

    @Test
    fun parsesMembersAndSearchesAllParentsWithoutCycles() {
        val mappings =
            parse(
                "# fixture\n\n" +
                    "a: named/A;b;c\n" +
                    "     x(I)V -> one\n" +
                    "     x(J)V -> two\n" +
                    "b: named/B;a\n" +
                    "c: named/C\n" +
                    "     y()V -> inherited\n" +
                    "     f -> field\n"
            )
        val a = mappings.getClassMappingFromObf("a")!!
        assertSame(a, mappings.getClassMappingFromDeobf("named/A"))
        assertEquals("one", a.getMethodMappingFromObf("x", "(I)V")!!.methodNameDeobf)
        assertEquals("two", a.getMethodMappingFromObf("x", "(J)V")!!.methodNameDeobf)
        assertEquals("inherited", a.getMethodMappingFromObf("y", "()V")!!.methodNameDeobf)
        assertEquals("field", a.getFieldMappingFromObf("f")!!.fieldNameDeobf)
        assertNull(a.getMethodMappingFromObf("missing", "()V"))
        assertNull(a.getFieldMappingFromObf("missing"))
    }

    @Test
    fun emptyInputHasNoPhantomClass() {
        assertNull(parse("").getClassMappingFromObf(""))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsMemberWithoutClass() {
        parse("     x -> y\n")
    }
}
