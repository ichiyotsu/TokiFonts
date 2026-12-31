package io.github.ichiyotsu.codesign.blur

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CodesignIconDockTest {
    @Test fun normalizedSlotsClampAndMirror() {
        assertEquals(.5f, dockSlotAt(-30f, 64f, 3, false), .0001f)
        assertEquals(1.5f, dockSlotAt(96f, 64f, 3, false), .0001f)
        assertEquals(2.5f, dockSlotAt(999f, 64f, 3, false), .0001f)
        assertEquals(2.5f, dockSlotAt(-30f, 64f, 3, true), .0001f)
        assertEquals(.5f, dockSlotAt(999f, 64f, 3, true), .0001f)
    }
    @Test fun onlyRealDestinationsOwnIndicator() {
        assertNull(dockSelectedSlot(-1, 3))
        assertNull(dockSelectedSlot(3, 3))
        assertEquals(2.5f, dockSelectedSlot(2, 3)!!, .0001f)
    }
}
