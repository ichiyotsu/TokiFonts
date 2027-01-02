package io.github.ichiyotsu.codesign.blur

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class CodesignDropdownTest {
    @Test fun canvasGeometry() {
        assertEquals(25.dp, CodesignDropdownCorner)
        assertEquals(200.dp, CodesignDropdownWidth)
        assertEquals(48.dp, CodesignDropdownRowHeight)
    }
    @Test fun boundedViewportKeepsImeAndSystemBarsClear() {
        assertEquals(580, dropdownAvailableHeightPx(1000, 30, 320, 70))
        assertEquals(1, dropdownAvailableHeightPx(100, 50, 50, 24))
        assertEquals(976, dropdownAvailableWidthPx(1080, 20, 24, 60))
        assertEquals(1, dropdownAvailableWidthPx(16, 10, 10, 12))
    }
}
