package app.leftover.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class SplitExampleTest {
    @Test fun `three people pay four hundred each`() = assertEquals(rupees(400), SplitExample.each(3))
    @Test fun `a share that isn't whole keeps its paise`() = assertEquals(17_142L, SplitExample.each(7))
    @Test fun `never fewer than two`() = assertEquals(rupees(600), SplitExample.each(0))
}
