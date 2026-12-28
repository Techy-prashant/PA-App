package `in`.prashant.paapp.core.design

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdaptiveLayoutTest {

    @Test
    fun computeAdaptiveSpec_coversPhonesLandscapeFoldablesAndTablets() {
        // Compact phone portrait (360 x 800)
        val compact = computeAdaptiveSpec(maxWidth = 360.dp, maxHeight = 800.dp)
        assertEquals(PAAppWidthClass.COMPACT, compact.widthClass)
        assertFalse(compact.isTwoPane)
        assertFalse(compact.isShortLandscape)

        // Foldable unfolded square (673 x 841)
        val foldableCoverToInner = computeAdaptiveSpec(maxWidth = 673.dp, maxHeight = 841.dp)
        assertEquals(PAAppWidthClass.MEDIUM, foldableCoverToInner.widthClass)
        assertFalse(foldableCoverToInner.isTwoPane)
        assertEquals(760.dp, foldableCoverToInner.maxContentWidth)

        // Unfolded foldable landscape / 700dp+ medium width
        val foldableWide = computeAdaptiveSpec(maxWidth = 740.dp, maxHeight = 680.dp)
        assertEquals(PAAppWidthClass.MEDIUM, foldableWide.widthClass)
        assertTrue(foldableWide.isTwoPane)

        // Standard phone landscape (800 x 380)
        val phoneLandscape = computeAdaptiveSpec(maxWidth = 800.dp, maxHeight = 380.dp)
        assertEquals(PAAppWidthClass.MEDIUM, phoneLandscape.widthClass)
        assertTrue(phoneLandscape.isShortLandscape)
        assertTrue(phoneLandscape.isTwoPane)

        // Expanded tablet (1280 x 800)
        val tablet = computeAdaptiveSpec(maxWidth = 1280.dp, maxHeight = 800.dp)
        assertEquals(PAAppWidthClass.EXPANDED, tablet.widthClass)
        assertTrue(tablet.isTwoPane)
        assertEquals(1120.dp, tablet.maxContentWidth)
        assertEquals(460.dp, tablet.dockMaxWidth)
    }
}
