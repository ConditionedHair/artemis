package com.github.conditioner.artemis.util

import java.util.Collections
import org.junit.Assert.*
import org.junit.Test

class UtilityContractsTest {
    @Test
    fun combiningListsDoesNotMutateInputs() {
        val first = Collections.singletonList("first")
        val second = Collections.singletonList("second")
        val combined = ListOperations.combine(first, second)
        combined.add("third")
        assertEquals(listOf("first", "second", "third"), combined)
        assertEquals(Collections.singletonList("first"), first)
        assertEquals(Collections.singletonList("second"), second)
    }

    @Test
    fun numericHelpersPreserveEmptyAndNonFiniteSemantics() {
        val values = listOf(1.5, 3.0, 6.0)
        assertEquals(10.5, ListOperations.sum(values), 0.0)
        assertEquals(3.5, ListOperations.average(values), 0.0)
        assertEquals(0.0, ListOperations.sum(emptyList()), 0.0)
        assertTrue(ListOperations.average(emptyList()).isNaN())
        assertEquals(2.0, Maths.clamp(4.0, 1.0, 2.0), 0.0)
        assertEquals(7.0, Maths.clampPosition(9.0, 3.0, 0.0, 10.0), 0.0)
        assertEquals(0.0, Maths.clampPosition(9.0, 20.0, 0.0, 10.0), 0.0)
        assertTrue(Maths.clamp(Double.NaN, 0.0, 1.0).isNaN())
        assertFalse(Maths.isInBounds(Double.NaN, 0.0, 1.0))
    }

    @Test
    fun characterFilteringIsLiteralAndPreservesOrder() {
        assertEquals(".1.1", TextFilters.retainCharacters("a.1b.1", ".1"))
        assertEquals("", TextFilters.retainCharacters("abc", ""))
        assertEquals("21", TextFilters.retainCharacters("a2b1", TextFilters.NUMBERS))
    }
}
