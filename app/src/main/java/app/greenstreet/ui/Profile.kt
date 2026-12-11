package app.greenstreet.ui

import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.greenstreet.AppContainer
import app.greenstreet.data.Person
import app.greenstreet.domain.Game
import app.greenstreet.domain.Schedule
import app.greenstreet.domain.Whereabouts
import app.greenstreet.ui.components.BufImage
import app.greenstreet.ui.components.Kind
import app.greenstreet.ui.components.Panel
import app.greenstreet.ui.components.PixelButton
import app.greenstreet.ui.components.Segments
import app.greenstreet.ui.components.pixelBox
import app.greenstreet.ui.theme.C
import app.greenstreet.ui.theme.T
import java.time.LocalDateTime

/** Portrait, name, trade and where they are right now: the top of a neighbour's card and of a visit. */
@Composable
fun PersonHeader(c: AppContainer, p: Person, ru: Boolean, known: Boolean = true) {
    val lt = app.greenstreet.Clock.now()
    val st = Schedule.status(p, lt)
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
        app.greenstreet.ui.components.Avatar(remember(p.id) { portrait(c, p.id) }, 64.dp)
        Column(Modifier.padding(start = 12.dp).weight(1f)) {
            Text(if (known) p.name(ru) else w(ru, "Пока незнакомы", "Not met yet"), style = T.Title)
            Text(p.role(ru), style = T.Small)
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                val dot = when (st) { Whereabouts.WORK -> C.green; Whereabouts.OUT -> C.lamp; Whereabouts.ASLEEP -> C.faint }
                Box(Modifier.size(10.dp).background(dot))
                Text("  " + Schedule.now(p, lt)(ru), style = T.Small.copy(color = if (st == Whereabouts.ASLEEP) C.muted else C.ink))
            }
        }
    }
}

/** Hearts, the bar to the next one, and what it will open. */
@Composable
fun Friendship(c: AppContainer, p: Person, ru: Boolean) {
    val s = c.state ?: return
    val pts = s.bonds[p.id]?.points ?: 0
    val h = c.game.hearts(pts)
    Panel(Modifier.fillMaxWidth().padding(top = 10.dp), fill = C.paper) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(w(ru, "дружба", "friendship"), style = T.Eyebrow, modifier = Modifier.weight(1f))
            Hearts(h)
        }
        if (h < 10) {
            val lo = Game.HEART_POINTS[h]; val hi = Game.HEART_POINTS[h + 1]
            Segments((pts - lo).toFloat() / (hi - lo), Modifier.padding(vertical = 6.dp))
            val next = p.facts.firstOrNull { it.hearts > h }
            val opens = buildList {
                if (next != null && next.hearts == h + 1) add(w(ru, "новая запись в блокноте", "a new notebook line"))
                if (h + 1 == 4) add(w(ru, "больше семян", "more seeds"))
                if (isEmpty()) add(w(ru, "новые просьбы и письма", "new requests and letters"))
            }
            Text(w(ru, "Следующее сердечко: ", "Next heart: ") + opens.joinToString(", "), style = T.Small)
        }
    }
}

/** A neighbour's card: who they are, the notebook, their tastes. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Profile(c: AppContainer, id: String, go: (Sheet) -> Unit, close: () -> Unit) {
    val ru = ru()
    c.version.collectAsState().value  // repaint after every change: the container itself never changes
    val s = c.state ?: return
    val p = c.content.person.getValue(id)
    val met = s.bonds[id]?.isOpen == true
    val lt = app.greenstreet.Clock.now()
    val st = Schedule.status(p, lt)
    PersonHeader(c, p, ru, met)
    if (!met) {
        Text(when (st) {
            Whereabouts.OUT -> w(ru, "Гуляет неподалёку. Подойдите поближе — познакомитесь.", "Out for a walk nearby. Come closer to meet them.")
            Whereabouts.ASLEEP -> w(ru, "Сейчас спит. Загляните в часы работы.", "Asleep now. Look in during opening hours.")
            Whereabouts.WORK -> w(ru, "На месте. Зайдите — познакомитесь.", "In now. Drop in to meet them.")
        }, style = T.Body, modifier = Modifier.padding(top = 10.dp))
        Text(w(ru, "Часы: ", "Hours: ") + Schedule.hours(p)(ru), style = T.Small, modifier = Modifier.padding(top = 4.dp))
        // standing right by them: the way in is here, not only on the map's folded panel (#61)
        if (c.near(id)) PixelButton(if (st == Whereabouts.OUT) w(ru, "Познакомиться", "Say hello") else w(ru, "Зайти — познакомиться", "Drop in and meet them"),
            { go(Sheet.Visit(id)) }, Modifier.fillMaxWidth().padding(top = 10.dp), Kind.LAMP)
        WhereRow(c, p, ru, st, close)
        MoveRow(c, p, ru, go)
        return
    }
    Friendship(c, p, ru)
    var tab by remember(id) { mutableIntStateOf(0) }
    val h = c.game.hearts(s, id)
    val notes = p.facts.count { it.hearts <= h }
    Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(w(ru, "О соседе", "About"), w(ru, "Блокнот", "Notebook"), w(ru, "Вкусы", "Tastes")).forEachIndexed { i, t ->
            PixelButton(t, { tab = i }, Modifier.weight(1f), if (tab == i) Kind.PRIMARY else Kind.GHOST)
        }
    }
    when (tab) {
        0 -> {
            if (p.perk(ru).isNotBlank()) Text(p.perk(ru), style = T.Body, modifier = Modifier.padding(top = 10.dp))
            Text(w(ru, "Часы: ", "Hours: ") + Schedule.hours(p)(ru), style = T.Small, modifier = Modifier.padding(top = 8.dp))
            if (!p.yard) c.places[id]?.name?.takeIf { it.isNotBlank() }?.let { Text(w(ru, "Место: ", "Place: ") + it, style = T.Small) }
            c.game.request(s, id)?.let { r ->
                Panel(Modifier.fillMaxWidth().padding(top = 8.dp), fill = C.light) {
                    Text(w(ru, "просит", "asks for"), style = T.Eyebrow)
                    Text(r.needs.joinToString { "${c.content.name(it.key)(ru).lowercase()} ×${it.qty}" }, style = T.Body)
                }
            }
            if (c.near(id)) PixelButton(if (st == Whereabouts.OUT) w(ru, "Поговорить", "Talk") else w(ru, "Зайти", "Drop in"), { go(Sheet.Visit(id)) },
                Modifier.fillMaxWidth().padding(top = 10.dp), Kind.LAMP)
            WhereRow(c, p, ru, st, close)
            MoveRow(c, p, ru, go)
        }
        1 -> {
            // the player's own line about them, kept short on purpose: remembering beats writing down (#51)
            val bond = s.bond(id)
            var memo by remember(id) { mutableStateOf(bond.memo) }
            Text(w(ru, "моя заметка", "my note"), style = T.Eyebrow, modifier = Modifier.padding(top = 10.dp))
            androidx.compose.material3.OutlinedTextField(memo, { t -> memo = t.take(MEMO_MAX); bond.memo = memo.trim(); c.changed() }, Modifier.fillMaxWidth(),
                placeholder = { Text(w(ru, "Что хочется запомнить о соседе", "Something to remember about them"), style = T.Small) },
                supportingText = { Text("${memo.length}/$MEMO_MAX", style = T.Small) }, textStyle = T.Body, maxLines = 3)
            Text(w(ru, "Записей: %d из %d. Новые появляются, когда вы становитесь ближе.", "%d of %d lines. New ones come as you grow closer.").format(notes, p.facts.size), style = T.Small, modifier = Modifier.padding(top = 10.dp))
            if (p.intro(ru).isNotBlank()) FactCard(w(ru, "при знакомстве", "when you met"), p.intro(ru), quote = true)
            p.facts.forEach { f ->
                if (f.hearts <= h) Fact(f.text(ru)) else LockedCard(f.hearts, ru)
            }
        }
        else -> {
            val tastes = s.bonds[id]?.known.orEmpty()
            var picked by remember(id) { mutableStateOf<String?>(null) }
            Text(w(ru, "Узнаёте, когда дарите: по ответу видно, что по душе.", "You learn by giving: the answer shows what they like."), style = T.Small, modifier = Modifier.padding(top = 10.dp))
            // everything tried, even what left them cold, so nothing is given twice by mistake (#50)
            for ((kind, title) in listOf("love" to w(ru, "очень любит", "loves"), "like" to w(ru, "радуется", "glad of"), "plain" to w(ru, "всё равно", "doesn't mind"), "dislike" to w(ru, "не любит", "doesn't like"))) {
                val keys = tastes.filterValues { it == kind }.keys
                if (keys.isEmpty()) continue
                Text(title, style = T.Eyebrow, modifier = Modifier.padding(top = 8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                    // each thing signed, so it needn't be guessed from the picture; a tap says where to get it again (#77)
                    keys.forEach { k ->
                        Column(Modifier.width(62.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            ItemSlot(app.greenstreet.ui.art.ItemIcons.of(c.content, k), null, picked == k, mark = when (kind) { "love" -> "♥♥"; "like" -> "♥"; "plain" -> "–"; else -> "✗" }) {
                                picked = if (picked == k) null else k
                            }
                            Text(c.content.name(k)(ru), style = T.Small, maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                modifier = Modifier.padding(top = 2.dp))
                        }
                    }
                }
                picked?.takeIf { it in keys }?.let { k ->
                    Text(c.content.name(k)(ru) + ": " + app.greenstreet.domain.Sources.hint(c.game, s, c.now(), app.greenstreet.data.Need(k, 1))(ru),
                        style = T.Small.copy(color = C.green), modifier = Modifier.padding(top = 6.dp))
                }
            }
            if (tastes.isEmpty()) Text(w(ru, "Пока ничего не известно.", "Nothing known yet."), style = T.Body, modifier = Modifier.padding(top = 8.dp))
        }
    }
}

@Composable
private fun WhereRow(c: AppContainer, p: Person, ru: Boolean, st: Whereabouts, close: () -> Unit) {
    if (p.yard || st == Whereabouts.ASLEEP) return
    val g = c.spotNow(p.id)?.let { c.geoOf(it) } ?: return
    val here = c.here.collectAsState().value ?: c.state?.home ?: return
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Text(where(here, g, ru), style = T.Small.copy(color = C.green), modifier = Modifier.weight(1f))
        PixelButton(if (st == Whereabouts.OUT) w(ru, "Где сейчас", "Where now") else w(ru, "На карте", "On the map"), { c.focus.value = g; close() }, kind = Kind.GHOST)
    }
}

/** For a place you can't get to (a locked yard, behind a fence): move it a little, on the map. */
@Composable
private fun MoveRow(c: AppContainer, p: Person, ru: Boolean, go: (Sheet) -> Unit) {
    if (p.yard || c.places[p.id] == null) return
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Text(w(ru, "Не подойти к месту? Его можно передвинуть до %d м.", "Can't get to the place? It can be moved up to %d m.").format(c.moveLimit().toInt()),
            style = T.Small, modifier = Modifier.weight(1f))
        PixelButton(w(ru, "Передвинуть", "Move it"), {
            c.moving.value = p.id
            c.origin(p.id)?.let { c.focus.value = it }
            go(Sheet.Tab(0))
        }, kind = Kind.GHOST)
    }
    // Not even nearby (a closed yard): as in Postround, choose another place altogether (#41).
    var shutDone by remember(p.id) { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
        Text(if (shutDone) w(ru, "Готово: место сменилось, загляните на карту.", "Done: the place has changed, look at the map.")
            else w(ru, "Совсем не подойти? Сосед переберётся в другое открытое место.", "No way in at all? The neighbour will move to another open place."), style = T.Small, modifier = Modifier.weight(1f))
        if (!shutDone) PixelButton(w(ru, "Другое место", "Another place"), { shutDone = c.shutPlace(p.id) }, kind = Kind.GHOST)
    }
}

/** A notebook line as a card: where it came from on top, what was learned below. */
@Composable
fun Fact(t: String) {
    val i = t.indexOf(':')
    if (i in 1..42) FactCard(t.substring(0, i).lowercase(), t.substring(i + 1).trim().replaceFirstChar { it.uppercase() })
    else FactCard(null, t)
}

/** A speech bubble: what a neighbour says, without doubled quotes. */
@Composable
fun Says(text: String) {
    Panel(Modifier.fillMaxWidth().padding(vertical = 8.dp), fill = C.light) {
        Text(if (text.startsWith("«") || text.startsWith("—")) text else "«$text»", style = T.Letter)
    }
}

@Composable
private fun FactCard(source: String?, text: String, quote: Boolean = false) {
    Panel(Modifier.fillMaxWidth().padding(top = 8.dp), fill = C.light) {
        if (source != null) Text(source, style = T.Eyebrow)
        Text(if (quote) "«$text»" else text, style = T.Body.copy(color = C.blue), modifier = Modifier.padding(top = 2.dp))
    }
}

@Composable
private fun LockedCard(hearts: Int, ru: Boolean) {
    Panel(Modifier.fillMaxWidth().padding(top = 8.dp), fill = C.paper2) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(w(ru, "? ? ?   откроется на %d ", "? ? ?   opens at %d ").format(hearts), style = T.Small.copy(color = C.muted))
            BufImage(FULL, Modifier, 2.dp)
        }
    }
}

/** Ten small hearts, as many filled as the friendship has (text, for plain lines). */
fun heartRow(h: Int): String = "♥".repeat(h.coerceIn(0, 10)) + "♡".repeat(10 - h.coerceIn(0, 10))

private val HEART = listOf(".##.##.", "#######", "#######", ".#####.", "..###..", "...#...")

/** One pixel heart, filled or an outline. */
private fun heartBuf(full: Boolean): app.greenstreet.ui.art.Buf {
    val b = app.greenstreet.ui.art.Buf(9, 8)
    val ink = 0xFF2B1A14.toInt(); val red = 0xFFD8402E.toInt(); val lit = 0xFFF58A6A.toInt(); val empty = 0xFFE6CFA0.toInt()
    for (y in HEART.indices) for (x in 0 until 7) if (HEART[y][x] == '#') b.p(x + 1, y + 1, if (!full) empty else if (x < 3 && y < 3) lit else red)
    for (y in 0 until 8) for (x in 0 until 9) if (b.get(x, y) == 0) {
        val n = listOf(x - 1 to y, x + 1 to y, x to y - 1, x to y + 1).any { (i, j) -> i in 0..8 && j in 0..7 && b.get(i, j) != 0 && b.get(i, j) != ink }
        if (n) b.p(x, y, ink)
    }
    return b
}
private val FULL by lazy { heartBuf(true) }
private val EMPTY by lazy { heartBuf(false) }

/** The friendship as ten pixel hearts. */
@Composable
fun Hearts(h: Int, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(1.dp)) {
        for (i in 0 until 10) BufImage(if (i < h) FULL else EMPTY, Modifier, 2.dp)
    }
}

/** How long the player's own note about a neighbour may be (#51). */
private const val MEMO_MAX = 120
