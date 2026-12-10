package com.uydubulucu.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SatMathTest {

    @Test
    fun ankara_turksat42() {
        val a = SatMath.lookAngles(39.93, 32.86, 42.0)
        assertEquals(165.93, a.azimuth, 0.05)
        assertEquals(42.84, a.elevation, 0.05)
        assertEquals(10.75, a.skew, 0.05)
        assertTrue(a.isVisible)
    }

    @Test
    fun istanbul_hotbird13() {
        val a = SatMath.lookAngles(41.01, 28.98, 13.0)
        assertEquals(203.58, a.azimuth, 0.05)
        assertEquals(39.83, a.elevation, 0.05)
        assertEquals(-17.57, a.skew, 0.05)
    }

    @Test
    fun farSideIsNotVisible() {
        val a = SatMath.lookAngles(39.93, 32.86, -120.0)
        assertTrue(!a.isVisible)
    }

    @Test
    fun angleHelpers() {
        assertEquals(350.0, SatMath.normalize360(-10.0), 1e-9)
        assertEquals(-20.0, SatMath.signedDelta(350.0, 10.0), 1e-9)
        assertEquals(20.0, SatMath.signedDelta(10.0, 350.0), 1e-9)
    }

    @Test
    fun angularSeparation() {
        assertEquals(90.0, SatMath.angularSeparation(0.0, 0.0, 90.0, 0.0), 1e-6)
        assertEquals(0.0, SatMath.angularSeparation(10.0, 45.0, 10.0, 45.0), 1e-6)
        assertEquals(90.0, SatMath.angularSeparation(0.0, 0.0, 0.0, 90.0), 1e-6)
        assertEquals(10.0, SatMath.angularSeparation(355.0, 0.0, 5.0, 0.0), 1e-6)
    }
}
