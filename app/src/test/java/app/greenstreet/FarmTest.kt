package app.greenstreet

import app.greenstreet.data.Content
import app.greenstreet.domain.Game
import app.greenstreet.domain.Geo
import app.greenstreet.domain.Now
import app.greenstreet.domain.Sky
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

/** #67 a perch keeps hens laying in winter, #65 plant food helps slow crops more, #64 spare seeds make it, #42 a long day brings more finds. */
class FarmTest {
    private val dir = File("src/main/assets/content")
    private val content = Content.read({ p -> File(dir, p).takeIf { it.exists() }?.inputStream() })
    private val game = Game(content)
    private val home = Geo(59.95, 30.31)

    private fun eggsOn(date: LocalDate, perch: Int): Int {
        val s = game.newGame(Now(date), home)
        if (perch > 0) s.tools["up.coop"] = perch
        s.eggs = 0
        return game.catchUp(s, Now(date.plusDays(1))) { Sky() to Sky() }.eggs
    }

    @Test
    fun aPerchKeepsTheHensLayingInWinter() {
        assertEquals(1, eggsOn(LocalDate.of(2026, 12, 4), 0))
        assertEquals(3, eggsOn(LocalDate.of(2026, 12, 4), 1))
        assertEquals(3, eggsOn(LocalDate.of(2026, 7, 4), 1))
    }

    @Test
    fun plantFoodHelpsSlowCropsMore() {
        val slow = content.varieties.maxBy { it.days }
        val quick = content.varieties.minBy { it.days }
        assertTrue(game.feedDays(quick) in 1..maxOf(1, quick.days / 2))
        assertTrue(game.feedDays(slow) > 2)
        // a usual crop gets two days at once (#78)
        assertEquals(2, game.feedDays(content.variety.getValue("lettuce_redoak")))
    }

    @Test
    fun spareSeedsMakePlantFood() {
        val s = game.newGame(Now(LocalDate.of(2026, 12, 4)), home)
        val k = s.seeds.keys.first()
        s.seeds[k] = Game.SEEDS_PER_FEED
        assertTrue(game.compost(s, k))
        assertEquals(1, game.stock(s, "feed"))
        assertFalse(game.compost(s, k))
    }

    @Test
    fun aLongDayBringsMoreFinds() {
        val s = game.newGame(Now(LocalDate.of(2026, 12, 4)), home)
        s.kmToday = 1.0
        assertEquals(Game.FIND_CAP, game.findCap(s))
        s.kmToday = 6.5
        assertEquals(Game.FIND_CAP + 3, game.findCap(s))
        s.kmToday = 40.0
        assertEquals(Game.FIND_CAP_MAX, game.findCap(s))
    }
}
