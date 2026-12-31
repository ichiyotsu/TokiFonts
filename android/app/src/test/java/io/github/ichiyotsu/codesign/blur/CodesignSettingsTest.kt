package io.github.ichiyotsu.codesign.blur

import org.junit.Assert.assertEquals
import org.junit.Test

class CodesignSettingsTest {
    @Test fun rowPositionsFollowActualGroupOrder() {
        assertEquals(CodesignRowPosition.Single, codesignRowPosition(0, 1))
        assertEquals(CodesignRowPosition.First, codesignRowPosition(0, 3))
        assertEquals(CodesignRowPosition.Middle, codesignRowPosition(1, 3))
        assertEquals(CodesignRowPosition.Last, codesignRowPosition(2, 3))
    }
    @Test fun g2RadiiMatchReference() {
        assertEquals(12 to 12, codesignPreferenceRadii(CodesignRowPosition.Single))
        assertEquals(12 to 8, codesignPreferenceRadii(CodesignRowPosition.First))
        assertEquals(8 to 8, codesignPreferenceRadii(CodesignRowPosition.Middle))
        assertEquals(8 to 12, codesignPreferenceRadii(CodesignRowPosition.Last))
    }
}
