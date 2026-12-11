package app.greenstreet

import app.greenstreet.data.Building
import app.greenstreet.data.District
import app.greenstreet.data.Poly
import app.greenstreet.data.Spot
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Far from town the neighbours live in the houses around home, not kilometres away at the nearest shop. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CountryTest {
    private fun house(x: Float, y: Float) = Building(Poly(listOf(floatArrayOf(x - 5, y - 5, x + 5, y - 5, x + 5, y + 5, x - 5, y + 5, x - 5, y - 5))), 1f, "house", "")

    // 1.6 m a map pixel, home in the middle at (500, 500): a village of houses every 30 px (48 m) along a lane
    private fun village(places: List<Spot>) = District(59.95, 30.30, 59.9572, 30.3143, 1.6,
        (0 until 40).map { house(100f + it * 30f, 520f) }, emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), places)

    @Test
    fun aVillageIsTheCountry() {
        val far = (0 until 12).map { Spot(1400f, 900f + it, "shop=bakery", "Far $it") }
        assertTrue(sparse(village(far), 500f, 500f))
        val near = (0 until 12).map { Spot(520f + it * 5, 500f, "shop=bakery", "Near $it") }
        assertFalse(sparse(village(near), 500f, 500f))
    }

    @Test
    fun neighboursGetHousesNearHome() {
        val d = village(emptyList())
        val homes = countryHomes(d, null, 500f, 500f, 18, emptyList(), emptyList())
        assertTrue("${homes.size} houses", homes.size >= 12)
        for (h in homes) {
            val m = Math.hypot((h.x - 500.0), (h.y - 500.0)) * d.mpp
            assertTrue("$m m", m in 40.0..NEAR_M)
        }
        for (a in homes) for (b in homes) if (a !== b) assertTrue(Math.hypot((a.x - b.x).toDouble(), (a.y - b.y).toDouble()) * d.mpp >= 35)
    }

    /** Asked to live near (#14, #34), the neighbours' houses stay within the chosen radius. */
    @Test
    fun housesStayWithinTheChosenRadius() {
        val d = village(emptyList())
        val homes = countryHomes(d, null, 500f, 500f, 6, emptyList(), emptyList(), 300.0)
        assertTrue("${homes.size} houses", homes.isNotEmpty())
        for (h in homes) assertTrue(Math.hypot((h.x - 500.0), (h.y - 500.0)) * d.mpp <= 300.0)
    }

    /** Five neighbours of a lane village stand along all of it, not in the five houses next door (#74). */
    @Test
    fun housesSpreadOverTheVillage() {
        val d = village(emptyList())
        val homes = countryHomes(d, null, 500f, 500f, 5, emptyList(), emptyList())
        val xs = homes.map { it.x }
        assertTrue("span ${(xs.max() - xs.min()) * d.mpp} m", (xs.max() - xs.min()) * d.mpp > 500)
        assertTrue("both sides of home", xs.any { it < 500f } && xs.any { it > 500f })
    }

    /** «Another place» in the country goes where the village is empty (#74). */
    @Test
    fun anotherPlaceGoesWhereItIsEmpty() {
        val d = village(emptyList())
        val crowd = (0 until 4).map { Spot(560f + it * 30f, 520f, "", "") }
        val gap = countryGap(d, null, 500f, 500f, crowd, emptyList())!!
        assertTrue("x ${gap.x}", gap.x < 450f)
    }
}
