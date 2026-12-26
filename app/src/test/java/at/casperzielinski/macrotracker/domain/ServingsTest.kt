package at.casperzielinski.macrotracker.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class ServingsTest {
    @Test
    fun minusStepsDownToATenth() {
        val steps = generateSequence(3.0, ::previousServings).take(7).toList()
        assertEquals(listOf(3.0, 2.0, 1.0, 0.5, 0.25, 0.1, 0.1), steps)
    }

    @Test
    fun plusStepsBackUp() {
        val steps = generateSequence(0.1, ::nextServings).take(6).toList()
        assertEquals(listOf(0.1, 0.25, 0.5, 1.0, 2.0, 3.0), steps)
    }

    @Test
    fun gramsStepBy25AndStayPositive() {
        assertEquals(105.0, nextGrams(80.0), 1e-9)
        assertEquals(55.0, previousGrams(80.0), 1e-9)
        assertEquals(25.0, previousGrams(25.0), 1e-9)
        assertEquals(5.0, previousGrams(30.0), 1e-9)
    }

    @Test
    fun manualValuesMoveToTheNextStep() {
        assertEquals(0.5, nextServings(0.3), 1e-9)
        assertEquals(0.25, previousServings(0.3), 1e-9)
        assertEquals(2.5, nextServings(1.5), 1e-9)
        assertEquals(1.0, previousServings(1.5), 1e-9)
    }
}
