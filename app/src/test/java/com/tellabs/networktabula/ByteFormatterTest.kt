package com.tellabs.networktabula

import com.tellabs.networktabula.domain.util.ByteFormatter
import org.junit.Assert.assertEquals
import org.junit.Test

class ByteFormatterTest {
    @Test
    fun formatsBoundariesInDecimalUnits() {
        assertEquals("0 B", ByteFormatter.format(-10L))
        assertEquals("0 B", ByteFormatter.format(0L))
        assertEquals("999 B", ByteFormatter.format(999L))
        assertEquals("1.0 KB", ByteFormatter.format(1_000L))
        assertEquals("999.9 KB", ByteFormatter.format(999_900L))
        assertEquals("1.00 MB", ByteFormatter.format(1_000_000L))
        assertEquals("12.35 MB", ByteFormatter.format(12_345_678L))
        assertEquals("1.00 GB", ByteFormatter.format(1_000_000_000L))
        assertEquals("2.50 GB", ByteFormatter.format(2_500_000_000L))
    }
}
