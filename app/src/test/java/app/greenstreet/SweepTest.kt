package app.greenstreet

import app.greenstreet.data.Content
import app.greenstreet.data.Need
import app.greenstreet.domain.Game
import app.greenstreet.domain.Geo
import app.greenstreet.domain.Now
import app.greenstreet.domain.Pinned
import app.greenstreet.domain.Sky
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

/** The December sweep: notices come down on time, bought tea is tea, annuals are spent, fish feed the beds. */
class SweepTest {
    private val dir = File("src/main/assets/content")
    private val content = Content.read({ p -> File(dir, p).takeIf { it.exists() }?.inputStream() })
    private val game = Game(content)
    private val start = LocalDate.of(2026, 12, 1)

    @Test
    fun aNoticeComesDownTheNightItsLastDayEnds() {
        val s = game.newGame(Now(start), Geo(59.95, 30.31))
        game.catchUp(s, Now(start)) { Sky() to Sky() }
        val key = content.board.first().key
        s.board.clear(); s.board += Pinned(key, start.toEpochDay())
        val last = start.plusDays(Game.BOARD_DAYS.toLong())
        game.catchUp(s, Now(last)) { Sky() to Sky() }
        assertTrue("still up on its last day", s.board.any { it.key == key })
        game.catchUp(s, Now(last.plusDays(1))) { Sky() to Sky() }
        assertFalse("gone the day after (#80)", s.board.any { it.key == key })
    }

    @Test
    fun boughtBlackTeaAnswersAnyTea() {
        val s = game.newGame(Now(start), Geo(59.95, 30.31))
        s.bag.clear(); s.bag["tea_black"] = 2
        assertTrue("#79", game.canFulfil(s, listOf(Need("anytea", 2))))
    }

    @Test
    fun anAnnualIsSpentAPerennialKeepsOn() {
        val s = game.newGame(Now(start), Geo(59.95, 30.31))
        fun pickAll(variety: String): Int {
            val v = content.variety.getValue(variety)
            val b = app.greenstreet.domain.Bed(s.nextId++, variety, 59.95, 30.31, start.toEpochDay(), lastTend = start.toEpochDay(), tended = 0)
            s.beds += b
            var n = 0
            while (n < 10 && s.beds.contains(b)) { b.grown = v.days.toDouble(); b.tended = v.tends; game.harvest(s, Now(start), b.id) ?: break; n++ }
            return n
        }
        assertEquals("lettuce: 3 harvests (#83)", 3, pickAll("lettuce_redoak"))
        assertEquals("mint goes on", 10, pickAll("mint_pepper"))
        assertEquals("radish-like crops: once", 1, pickAll(content.variety.values.first { it.regrow == 0 && it.place == app.greenstreet.data.Place.VERGE }.key))
    }

    @Test
    fun fishFeedTheBeds() {
        val s = game.newGame(Now(start), Geo(59.95, 30.31))
        val fish = content.goods.first { it.kind == app.greenstreet.data.GoodKind.FISH }.key
        s.bag[fish] = 3
        val before = game.stock(s, "feed")
        assertTrue(game.compostFish(s, fish))
        assertEquals(before + 1, game.stock(s, "feed"))
        assertEquals(1, s.bag[fish])
        assertFalse("one fish isn't enough", game.compostFish(s, fish))
    }
}
