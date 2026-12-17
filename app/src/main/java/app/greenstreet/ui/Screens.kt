package app.greenstreet.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.draw.clip
import app.greenstreet.ui.components.slot
import app.greenstreet.ui.components.card
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.relocation.bringIntoViewRequester
import app.greenstreet.ui.components.pixelBox
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.setValue
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.greenstreet.container
import app.greenstreet.data.Place
import app.greenstreet.domain.Geo
import app.greenstreet.domain.metres
import app.greenstreet.ui.art.Buf
import app.greenstreet.ui.art.PixelView
import app.greenstreet.ui.art.YardScene
import app.greenstreet.ui.art.person
import app.greenstreet.ui.art.blit
import app.greenstreet.ui.art.up2
import app.greenstreet.ui.art.R
import app.greenstreet.ui.art.rp
import app.greenstreet.ui.components.BufImage
import app.greenstreet.ui.components.Kind
import app.greenstreet.ui.components.Panel
import app.greenstreet.ui.components.PixelButton
import app.greenstreet.ui.theme.C
import app.greenstreet.ui.theme.T

/** A card with a header: the section's painted icon, a thin rule, the title. */
@Composable
private fun Section(title: String, icon: String? = null, content: @Composable () -> Unit) {
    Panel(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 7.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 4.dp)) {
            if (icon != null) {
                app.greenstreet.ui.components.UiIcon(icon, 30.dp)
                Box(Modifier.padding(horizontal = 10.dp).width(1.5.dp).height(22.dp).background(C.edge))
            }
            Text(title, style = T.Heading)
        }
        content()
    }
}

/** The courtyard in three parts: the yard itself (people, hens, pots), the kitchen and cellar, and the household. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun YardScreen(open: (Sheet) -> Unit) {
    val c = LocalContext.current.container
    val ver by c.version.collectAsState()
    val ru = ru()
    val s = c.state ?: return
    val now = c.now()
    // watched, not read once (#69, #72): the first fix often comes a few seconds after the yard is open
    val at by c.here.collectAsState()
    val acc by c.hereAcc.collectAsState()
    val home = remember(at, acc, ver) { c.atHome(at) }
    LaunchedEffect(ver, home) { if (home && c.game.tendHome(s, now) > 0) c.changed() }
    var part by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(0) }
    val ripeHome = s.beds.count { c.content.variety[it.variety]?.place != Place.VERGE && c.game.ripe(it) }
    val canCook = c.game.known(s).count { r -> c.game.canFulfil(s, r.needs) }
    Column(Modifier.fillMaxSize()) {
        app.greenstreet.ui.components.PlaqueTabs(listOf(
            w(ru, "Двор", "Yard") + if (s.eggs > 0 || ripeHome > 0) " •" else "",
            w(ru, "Кухня", "Kitchen") + if (canCook > 0) " $canCook" else "",
            w(ru, "Хозяйство", "Household"),
        ), part, Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) { part = it }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 8.dp)) {
            if (!home && at == null) Text(w(ru, "Ищем, где вы… Дома можно будет готовить, собирать яйца и сеять в горшки.", "Finding where you are… At home you can cook, collect eggs and pot up."),
                style = T.Small.copy(color = C.ink), modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)
                    .background(C.lamp, app.greenstreet.ui.components.ChipShape).padding(horizontal = 10.dp, vertical = 6.dp))
            else if (!home) Text(w(ru, "Вы не дома: готовить, собирать яйца и сеять в горшки можно только во дворе.", "You're not home: cooking, collecting eggs and potting up happen only in the courtyard."),
                style = T.Small.copy(color = C.ink), modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)
                    .background(C.lamp, app.greenstreet.ui.components.ChipShape).padding(horizontal = 10.dp, vertical = 6.dp))
            when (part) {
                0 -> YardPart(c, ver, ru, home, open)
                1 -> {
                    Section(w(ru, "Кухня", "The kitchen"), "kitchen") { Kitchen(c, home) }
                    Section(w(ru, "Погреб и кладовка", "Cellar and pantry"), "cellar") {
                        val products = s.bag.keys.filter { it in c.content.products }
                        if (products.isEmpty()) Text(w(ru, "Полки пока пустые. Всё, что приготовите, встанет сюда.", "The shelves are empty. Whatever you cook goes here."), style = T.Small)
                        else FlowRow(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            products.forEach { k -> ItemSlot(app.greenstreet.ui.art.ItemIcons.of(c.content, k), s.bag[k], false) {} }
                        }
                    }
                }
                else -> HouseholdPart(c, ru, open)
            }
        }
    }
}

/** The yard itself: the picture, who's about, the hens, the pots. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun YardPart(c: app.greenstreet.AppContainer, ver: Int, ru: Boolean, home: Boolean, open: (Sheet) -> Unit) {
    val s = c.state ?: return
    val now = c.now()
    YardWithLabels(c, ver, ru)
    Section(w(ru, "Соседи по двору", "The yard's people"), "people") {
        Text(if (home) w(ru, "Нажмите на соседа, чтобы поговорить.", "Tap a neighbour to talk.") else w(ru, "Поговорить можно, когда вы дома.", "You can talk to them when you're home."), style = T.Small)
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            c.content.people.filter { it.yard }.forEach { p ->
                val asks = c.game.request(s, p.id) != null
                val awake = c.whereabouts(p.id) != app.greenstreet.domain.Whereabouts.ASLEEP
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    app.greenstreet.ui.components.Avatar(portrait(c, p.id), 58.dp, dim = !home || !awake, mark = if (!awake) "z" else if (asks) "!" else null) {
                        if (home && awake) open(Sheet.Visit(p.id)) else open(Sheet.Place(p.id))
                    }
                    Text(shortName(p.name(ru)), style = T.Small.copy(color = if (awake) C.ink else C.muted), maxLines = 1, modifier = Modifier.padding(top = 2.dp))
                }
            }
        }
    }
    Section(w(ru, "Курятник", "The hen house"), "hen") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BufImage(app.greenstreet.ui.art.ItemIcons.of(c.content, "egg"), Modifier, 1.25.dp)
            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                Text(if (s.eggs > 0) w(ru, "В гнёздах %d яиц", "%d eggs in the nests").format(s.eggs) else w(ru, "Гнёзда пусты", "The nests are empty"), style = T.Body)
                Text(w(ru, "Куры несутся каждое утро.", "The hens lay every morning."), style = T.Small)
            }
            if (s.eggs > 0) PixelButton(w(ru, "Собрать", "Collect"), { c.game.collectEggs(s); c.changed() }, enabled = home)
        }
    }
    VergeBeds(c, ru, open)
    for (place in listOf(Place.SILL, Place.BALCONY, Place.GARDEN)) {
        if (!c.game.placeOpen(s, now, place)) continue
        val title = when (place) { Place.SILL -> w(ru, "Подоконник", "The windowsill"); Place.BALCONY -> w(ru, "Балкон-теплица", "The balcony greenhouse"); else -> w(ru, "Общий сад", "The shared garden") }
        val pots = s.beds.filter { c.content.variety[it.variety]?.place == place }
        Section(title + if (pots.isNotEmpty()) " · ${pots.size}/${c.game.capacity(s, now, place)}" else "", when (place) { Place.SILL -> "sill"; Place.BALCONY -> "balcony"; else -> "garden" }) {
            // what grows: the crop's picture, its name and state, and Pick when it's ripe
            pots.forEach { b ->
                val v = c.content.variety.getValue(b.variety)
                val ripe = c.game.ripe(b)
                Row(Modifier.fillMaxWidth().padding(top = 6.dp).clickable { open(Sheet.BedInfo(b.id)) }, verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(44.dp).slot(gold = ripe), contentAlignment = Alignment.Center) { BufImage(app.greenstreet.ui.art.ItemIcons.of(c.content, v.key), Modifier, 1.1.dp) }
                    Column(Modifier.weight(1f).padding(start = 10.dp)) {
                        Text(v.name(ru), style = T.Body, maxLines = 1)
                        Text(bedState(c, b, now, ru), style = T.Small.copy(color = if (ripe) C.green else C.muted), maxLines = 1)
                    }
                    if (ripe) PixelButton(w(ru, "Собрать", "Pick"), {
                        val h = c.game.harvest(s, now, b.id); c.changed()
                        // a pot that grows back asks whether to keep it (#70)
                        if (h != null && s.beds.any { it.id == b.id }) open(Sheet.Letter("harvest:${h.variety}:${h.n}:${h.seedBack}:${h.first}:${b.id}"))
                    }, kind = Kind.LAMP, enabled = home)
                }
            }
            val sowable = s.seeds.keys.mapNotNull { c.content.variety[it] }.filter { it.place == place && c.game.canSow(s, now, it) }
            if (sowable.isNotEmpty() && home) {
                Text(w(ru, "Посеять — нажмите на пакетик:", "To sow, tap a packet:"), style = T.Small, modifier = Modifier.padding(top = 10.dp))
                FlowRow(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    sowable.forEach { v -> SeedPacket(c, v, s.seeds[v.key], ru) { c.game.sow(s, now, v.key, s.home ?: Geo(0.0, 0.0)); c.changed() } }
                }
            }
            if (sowable.isNotEmpty() && !home) Text(w(ru, "Семена есть — посеять можно, когда вы дома.", "You have seeds: sow them when you're home."), style = T.Small, modifier = Modifier.padding(top = 6.dp))
            if (pots.isEmpty() && sowable.isEmpty()) Text(
                if (place == Place.SILL) w(ru, "Пусто. Семена для подоконника — ростки, зелень, луковицы — круглый год продаёт рынок. Растут в любой месяц.",
                    "Empty. The market sells windowsill seeds — shoots, greens, bulbs — all year. They grow in any month.")
                else w(ru, "Пусто. Семена для этого места дают соседи.", "Empty. Neighbours give seeds for this spot."), style = T.Small)
        }
    }
}

/**
 * Every bed on the street in one list: what grows, when it ripens, whether it has had water today and how far it is,
 * so nobody has to find each one on the map and hit it with a finger. A tap opens the bed's card; "Show" finds it on the map.
 */
@Composable
private fun VergeBeds(c: app.greenstreet.AppContainer, ru: Boolean, open: (Sheet) -> Unit) {
    val s = c.state ?: return
    val now = c.now()
    val me = c.here.collectAsState().value ?: s.home ?: return
    val beds = s.beds.filter { c.content.variety[it.variety]?.place == Place.VERGE }
    if (beds.isEmpty()) return
    // ripe first, then the thirsty ones, then the rest by distance
    val order = beds.sortedWith(compareBy<app.greenstreet.domain.Bed>({ !c.game.ripe(it) }, { c.game.outlook(s, it, now).watered || c.game.outlook(s, it, now).rain }, { Geo(it.lat, it.lon).metres(me) }))
    Section(w(ru, "Грядки у дороги", "Verge beds") + " · ${beds.size}/${c.game.capacity(s, now, Place.VERGE)}", "tab_street") {
        order.forEach { b ->
            val v = c.content.variety.getValue(b.variety)
            val ripe = c.game.ripe(b)
            val o = c.game.outlook(s, b, now)
            val dry = !ripe && !o.watered && !o.rain
            val g = Geo(b.lat, b.lon)
            Row(Modifier.fillMaxWidth().padding(top = 6.dp).clickable { open(Sheet.BedInfo(b.id)) }, verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).slot(gold = ripe), contentAlignment = Alignment.Center) { BufImage(app.greenstreet.ui.art.ItemIcons.of(c.content, v.key), Modifier, 1.1.dp) }
                Column(Modifier.weight(1f).padding(start = 10.dp)) {
                    Text(v.name(ru), style = T.Body, maxLines = 2)
                    Text(bedState(c, b, now, ru), style = T.Small.copy(color = if (ripe) C.green else if (dry || b.wild) C.red else C.muted), maxLines = 2)
                    Text(where(me, g, ru), style = T.Small, maxLines = 1)
                }
                PixelButton(w(ru, "Показать", "Show"), { c.focus.value = g; open(Sheet.Tab(0)) }, kind = Kind.GHOST)
            }
        }
    }
}

/** What the groats are for, the tools in hand, the board by the door. */
@Composable
private fun HouseholdPart(c: app.greenstreet.AppContainer, ru: Boolean, open: (Sheet) -> Unit) {
    val s = c.state ?: return
    val now = c.now()
    Section(w(ru, "Хозяйство", "Household"), "household") {
        Text(w(ru, "Каждое улучшение меняет одно правило — выбирайте, что вам нужнее.", "Each upgrade changes one rule — pick what you need most."), style = T.Small)
        // affordable first, then the dearer ones, the finished ones last
        val ups = app.greenstreet.domain.Upgrades.all.sortedBy { u -> c.game.nextPrice(s, u.key)?.let { if (it <= s.coins) 0 else 1 } ?: 2 }
        for (row in ups.chunked(2)) Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (u in row) {
                val lvl = c.game.up(s, u.key)
                val price = c.game.nextPrice(s, u.key)
                Column(Modifier.weight(1f).slot(fill = if (price == null) C.paper2 else C.light).padding(10.dp)) {
                    Text(u.name(ru), style = T.Body, maxLines = 2)
                    if (u.max > 1) Text("●".repeat(lvl) + "○".repeat(u.max - lvl), style = T.Small.copy(color = C.accent))
                    Text(u.effect(if (price == null) lvl else lvl + 1)(ru).replaceFirstChar { it.uppercase() }, style = T.Small, modifier = Modifier.padding(top = 2.dp).heightIn(min = 54.dp))
                    if (price != null) PixelButton(money(price, ru), { if (c.game.buyUpgrade(s, u.key)) c.changed() }, Modifier.fillMaxWidth().padding(top = 6.dp),
                        kind = if (s.coins >= price) Kind.LAMP else Kind.GHOST, enabled = s.coins >= price)
                    else Text(w(ru, "✓ готово", "✓ done"), style = T.Body.copy(color = C.green), modifier = Modifier.padding(top = 6.dp))
                }
            }
            if (row.size == 1) Spacer(Modifier.weight(1f))
        }
    }
    Section(w(ru, "Инструменты", "Tools"), "tools") {
        val tools = listOf(
            w(ru, "Лейка", "Watering can") to listOf("", w(ru, "жестяная, 10 м", "tin, 10 m"), w(ru, "медная, 20 м", "copper, 20 m"), w(ru, "лужёная, 30 м", "tinned, 30 m"))[s.tool("can")],
            w(ru, "Корзина", "Basket") to listOf("", w(ru, "плетёная", "wicker"), w(ru, "большая, +1", "big, +1"), w(ru, "короб, +2", "a pack basket, +2"))[s.tool("basket")],
            w(ru, "Удочка", "Rod") to listOf("", w(ru, "ореховая", "hazel"), w(ru, "бамбуковая", "bamboo"), w(ru, "с катушкой", "with a reel"))[s.tool("rod")],
            w(ru, "Мест под грядки", "Bed places") to "${c.game.maxBeds(s, now)}",
        )
        for ((k, v) in tools) Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            Text(k, style = T.Body.copy(color = C.muted), modifier = Modifier.weight(1f))
            Text(v, style = T.Body)
        }
        Text(w(ru, "Инструменты улучшает Михалыч из хозтоваров — за помощь.", "Mikhalych at the hardware shop improves tools — for a helping hand."), style = T.Small, modifier = Modifier.padding(top = 6.dp))
    }
    Section(w(ru, "Доска объявлений", "The notice board"), "board") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(w(ru, "Объявлений: %d", "Notices: %d").format(s.board.count { c.now().day <= it.day + app.greenstreet.domain.Game.BOARD_DAYS }), style = T.Body, modifier = Modifier.weight(1f))
            PixelButton(w(ru, "Посмотреть", "Read them"), { open(Sheet.Board) }, kind = Kind.GHOST)
        }
    }
}

/** A neighbour's face, 40×40 art pixels: head and shoulders of their painted figure, or drawn in code and doubled. */
fun portrait(c: app.greenstreet.AppContainer, id: String): Buf {
    val cat = c.content.person[id]?.look?.containsKey("cat") == true
    val painted = app.greenstreet.ui.art.Pictures.person(id)
    if (painted == null) {
        val b = Buf(20, 20)
        for (y in 0 until 20) for (x in 0 until 20) b.p(x, y, rp(R.paper, .55 + y / 20.0 * .2, x, y))
        if (cat) catFace(b) else b.person(10, 34, lookOf(c, id))
        return b.up2()
    }
    val b = Buf(40, 40)
    for (y in 0 until 40) for (x in 0 until 40) b.p(x, y, rp(R.paper, .55 + y / 40.0 * .2, x, y))
    if (cat) b.blit(painted, (40 - painted.w) / 2, 40 - painted.h - 6) else b.blit(painted, 20 - painted.w / 2, 3)
    return b
}

/** Pryanik: a ginger tom, round-faced and well fed, looking at you as if you owe him sausage. */
private fun catFace(b: Buf) {
    val g = R.ginger
    // the body and a white chest
    for (y in 14 until 20) for (x in 2 until 18) { val dx = (x - 9.5) / 8.0; val dy = (y - 20.0) / 6.5; if (dx * dx + dy * dy < 1) b.p(x, y, rp(g, .55 - dx * .2, x, y)) }
    for (y in 15 until 20) for (x in 8 until 12) b.p(x, y, g[6])
    // ears with pink insides
    for (k in 0 until 4) for (i in 0..k) { b.p(4 + i, 3 + k, g[3]); b.p(15 - i, 3 + k, g[3]) }
    b.p(5, 5, 0xFFE89A9A.toInt()); b.p(14, 5, 0xFFE89A9A.toInt()); b.p(5, 6, 0xFFE89A9A.toInt()); b.p(14, 6, 0xFFE89A9A.toInt())
    // the round head, lit from the left
    for (y in 4 until 17) for (x in 3 until 17) { val dx = (x - 9.5) / 6.6; val dy = (y - 10.5) / 6.0; if (dx * dx + dy * dy < 1) b.p(x, y, rp(g, .62 - dx * .18 - dy * .1, x, y)) }
    // tabby stripes on the forehead and cheeks
    b.p(9, 5, g[2]); b.p(10, 5, g[2]); b.p(9, 6, g[2]); b.p(10, 6, g[2]); b.p(7, 6, g[2]); b.p(12, 6, g[2])
    b.p(4, 11, g[2]); b.p(5, 12, g[2]); b.p(15, 11, g[2]); b.p(14, 12, g[2])
    // a pale muzzle, green eyes, a pink nose
    for (y in 12 until 15) for (x in 7 until 13) b.p(x, y, g[5])
    for ((ex, pupil) in listOf(6 to 7, 12 to 12)) { b.p(ex, 9, 0xFF7FD05A.toInt()); b.p(ex + 1, 9, 0xFF7FD05A.toInt()); b.p(pupil, 9, R.INK); b.p(ex, 8, g[2]); b.p(ex + 1, 8, g[2]) }
    b.p(9, 12, 0xFFE07A80.toInt()); b.p(10, 12, 0xFFE07A80.toInt()); b.p(9, 13, R.INK); b.p(10, 13, R.INK)
    // whiskers
    for (k in 0 until 2) { b.p(4 - k, 13 + k, g[6]); b.p(15 + k, 13 + k, g[6]); b.p(5 - k, 13, g[6]); b.p(14 + k, 13, g[6]) }
}

/** Neighbours met so far, their requests and the letterbox. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PeopleScreen(open: (Sheet) -> Unit) {
    val c = LocalContext.current.container
    val ver by c.version.collectAsState()
    ver.let { }
    val ru = ru()
    val s = c.state ?: return
    val now = c.now()
    val asks = s.bonds.keys.mapNotNull { id -> c.game.request(s, id)?.let { id to it } }
        .sortedWith(compareByDescending<Pair<String, app.greenstreet.data.Request>> { c.game.canFulfil(s, it.second.needs) }.thenBy { s.bonds[it.first]?.reqShown ?: 0 })
    val ready = asks.count { c.game.canFulfil(s, it.second.needs) }
    val unread = s.inbox.count { !it.read }
    var part by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        app.greenstreet.ui.components.PlaqueTabs(listOf(
            w(ru, "Соседи", "People"),
            w(ru, "Просьбы", "Requests") + if (asks.isNotEmpty()) " ${asks.size}" else "",
            w(ru, "Письма", "Letters") + if (unread > 0) " $unread" else "",
        ), part, Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) { part = it }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 8.dp)) {
            when (part) {
                0 -> {
                    // a nudge to what's waiting, so the other tabs are found
                    if (ready > 0 || unread > 0) Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp).background(C.lamp, app.greenstreet.ui.components.ChipShape)
                        .clickable { part = if (ready > 0) 1 else 2 }.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(listOfNotNull(
                            if (ready > 0) w(ru, "Можно отнести: %d", "Ready to take: %d").format(ready) else null,
                            if (unread > 0) w(ru, "новых писем: %d", "new letters: %d").format(unread) else null,
                        ).joinToString(" · ").replaceFirstChar { it.uppercase() }, style = T.Body, modifier = Modifier.weight(1f))
                        Text("›", style = T.Heading)
                    }
                    val all = c.content.people.sortedWith(compareByDescending<app.greenstreet.data.Person> { s.bonds[it.id]?.isOpen == true }.thenByDescending { s.bonds[it.id]?.points ?: -1 })
                    // who has been seen today, to know whom to catch on the street (#49)
                    val today = all.filter { s.bonds[it.id]?.visited == now.day }
                    val todo = all.filter { s.bonds[it.id]?.isOpen == true && s.bonds[it.id]?.visited != now.day }
                    if (today.isNotEmpty() || todo.isNotEmpty()) Panel(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), fill = C.paper) {
                        Text(w(ru, "сегодня", "today"), style = T.Eyebrow)
                        Text(if (today.isEmpty()) w(ru, "Сегодня ещё ни у кого не были.", "No visits yet today.") else w(ru, "Обошли: ", "Seen: ") + today.joinToString(", ") { shortName(it.name(ru)) }, style = T.Body)
                        if (todo.isNotEmpty()) Text(w(ru, "Ещё не заходили: ", "Not yet: ") + todo.joinToString(", ") { shortName(it.name(ru)) }, style = T.Small)
                    }
                    PeopleGrid(c, ru, all.filter { s.bonds[it.id]?.isOpen == true }, w(ru, "Знакомые", "Friends"), open)
                    PeopleGrid(c, ru, all.filter { s.bonds[it.id]?.isOpen != true }, w(ru, "Ещё не знакомы", "Not met yet"), open)
                }
                1 -> Section(w(ru, "Что нужно соседям", "What the neighbours need"), "asks") {
                    if (asks.isEmpty()) Text(w(ru, "Сейчас никто ни о чём не просит. Просьбы появляются, когда соседи узнают вас получше.", "Nobody needs anything right now. Requests come once neighbours know you better."), style = T.Small)
                    for ((id, r) in asks) RequestRow(c, ru, now, id, r, open)
                }
                else -> Letters(c, ru, open)
            }
        }
    }
}

/** Neighbours as a grid of faces: name, trade, whether they're in, the hearts; tap for the full card. */
@Composable
private fun PeopleGrid(c: app.greenstreet.AppContainer, ru: Boolean, people: List<app.greenstreet.data.Person>, title: String, open: (Sheet) -> Unit) {
    if (people.isEmpty()) return
    val s = c.state ?: return
    Text(title.uppercase(), style = T.Eyebrow, modifier = Modifier.padding(start = 16.dp, top = 10.dp, bottom = 2.dp))
    // the cards of a row are as tall as the tallest, and every line keeps to one line, so nothing drifts
    for (row in people.chunked(3)) Row(Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min).padding(horizontal = 12.dp, vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (p in row) {
            val opened = s.bonds[p.id]?.isOpen == true
            val st = c.whereabouts(p.id)
            val asks = opened && c.game.request(s, p.id) != null
            val mark = when { !opened -> "?"; st == app.greenstreet.domain.Whereabouts.ASLEEP -> "z"; asks -> "!"; else -> null }
            val one = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            Column(Modifier.weight(1f).fillMaxHeight().card().clip(app.greenstreet.ui.components.CardShape).clickable { open(Sheet.Place(p.id)) }.padding(vertical = 10.dp, horizontal = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                app.greenstreet.ui.components.Avatar(remember(p.id) { portrait(c, p.id) }, 62.dp, dim = !opened, mark = mark)
                Text(if (opened) shortName(p.name(ru)) else "???", style = T.Body, maxLines = 1, overflow = one, modifier = Modifier.padding(top = 4.dp))
                Text(p.role(ru), style = T.Small, maxLines = 1, overflow = one, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                val (dot, word) = when (st) {
                    app.greenstreet.domain.Whereabouts.WORK -> C.green to w(ru, "на месте", "in")
                    app.greenstreet.domain.Whereabouts.OUT -> C.ochre to w(ru, "гуляет", "out")
                    else -> C.faint to w(ru, "спит", "asleep")
                }
                Spacer(Modifier.weight(1f))
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                    Box(Modifier.size(7.dp).background(dot, androidx.compose.foundation.shape.CircleShape))
                    Text(word, style = T.Small.copy(color = C.ink), maxLines = 1, overflow = one, modifier = Modifier.padding(start = 4.dp))
                }
                if (opened) Text("♥ ${c.game.hearts(s, p.id)}", style = T.Small.copy(color = C.accent), maxLines = 1)
            }
        }
        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
    }
}

/** One request: the face, the name, each thing asked with its picture and how far along; ready ones say so. */
@Composable
private fun RequestRow(c: app.greenstreet.AppContainer, ru: Boolean, now: app.greenstreet.domain.Now, id: String, r: app.greenstreet.data.Request, open: (Sheet) -> Unit) {
    val s = c.state ?: return
    val ready = c.game.canFulfil(s, r.needs)
    Row(Modifier.fillMaxWidth().padding(top = 8.dp).slot(gold = ready).clip(app.greenstreet.ui.components.ChipShape).clickable { open(Sheet.Place(id)) }.padding(10.dp),
        verticalAlignment = Alignment.CenterVertically) {
        app.greenstreet.ui.components.Avatar(remember(id) { portrait(c, id) }, 46.dp)
        Column(Modifier.weight(1f).padding(start = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(c.content.person[id]?.name?.invoke(ru) ?: id, style = T.Body, modifier = Modifier.weight(1f), maxLines = 1)
                if (ready) Text(w(ru, "можно отнести", "ready"), style = T.Small.copy(color = C.light), modifier = Modifier.background(C.green, app.greenstreet.ui.components.ChipShape).padding(horizontal = 7.dp, vertical = 2.dp))
            }
            for (n in r.needs) {
                val have = app.greenstreet.domain.Sources.have(c.content, s, n.key).coerceAtMost(n.qty)
                val known = n.key in c.content.good || n.key in c.content.variety || n.key in c.content.crops || n.key in c.content.products
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 3.dp)) {
                    if (known) BufImage(app.greenstreet.ui.art.ItemIcons.of(c.content, n.key), Modifier.padding(end = 6.dp), .7.dp)
                    Text("${c.content.name(n.key)(ru).replaceFirstChar { it.uppercase() }} $have/${n.qty}" + if (have >= n.qty) " ✓" else "",
                        style = T.Small.copy(color = if (have >= n.qty) C.green else C.ink))
                }
                if (have < n.qty) Text(app.greenstreet.domain.Sources.hint(c.game, s, now, n)(ru).replaceFirstChar { it.uppercase() }, style = T.Small, maxLines = 2)
            }
        }
    }
}

/** The letterbox: new letters first and bright, the read ones folded after the latest few. */
@Composable
private fun Letters(c: app.greenstreet.AppContainer, ru: Boolean, open: (Sheet) -> Unit) {
    val s = c.state ?: return
    var all by remember { mutableStateOf(false) }
    val mail = s.inbox.sortedWith(compareBy<app.greenstreet.domain.Mail> { it.read }.thenByDescending { it.day })
    Section(w(ru, "Почтовый ящик", "The letterbox"), "letterbox") {
        if (mail.isEmpty()) Text(w(ru, "Пока пусто. Соседи пишут, когда узнают вас получше.", "Empty so far. Neighbours write once they know you better."), style = T.Small)
        val unread = mail.count { !it.read }
        val shown = if (all) mail else mail.take(maxOf(unread, 6))
        shown.forEach { m ->
            val n = c.game.note(m.key) ?: return@forEach
            Row(Modifier.fillMaxWidth().padding(top = 8.dp).then(if (!m.read) Modifier.slot(gold = true) else Modifier).clip(app.greenstreet.ui.components.ChipShape)
                .clickable { open(Sheet.Letter(m.key)) }.padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (c.content.person.containsKey(n.who)) app.greenstreet.ui.components.Avatar(remember(n.who) { portrait(c, n.who) }, 42.dp)
                else BufImage(envelope(!m.read), Modifier.width(40.dp), 2.5.dp)
                Column(Modifier.padding(start = 10.dp).weight(1f)) {
                    Text(c.content.person[n.who]?.name?.invoke(ru) ?: "", style = T.Body.copy(color = if (m.read) C.muted else C.ink), maxLines = 1)
                    Text(n.text(ru), style = T.Small, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                }
                if (!m.read) Box(Modifier.size(9.dp).background(C.accent, androidx.compose.foundation.shape.CircleShape))
            }
        }
        if (!all && mail.size > shown.size) PixelButton(w(ru, "Показать все (%d)", "Show all (%d)").format(mail.size), { all = true }, Modifier.fillMaxWidth().padding(top = 8.dp), Kind.GHOST)
        // what was opened can be folded back (#20)
        else if (all && mail.size > maxOf(unread, 6)) PixelButton(w(ru, "Свернуть", "Show fewer"), { all = false }, Modifier.fillMaxWidth().padding(top = 8.dp), Kind.GHOST)
    }
}

fun where(from: Geo, to: Geo, ru: Boolean): String {
    val m = from.metres(to)
    val dx = (to.lon - from.lon) * Math.cos(Math.toRadians(from.lat)); val dy = to.lat - from.lat
    val a = (Math.toDegrees(Math.atan2(dx, dy)) + 360 + 22.5) % 360
    val dirs = if (ru) listOf("к северу", "к северо-востоку", "к востоку", "к юго-востоку", "к югу", "к юго-западу", "к западу", "к северо-западу")
    else listOf("north", "north-east", "east", "south-east", "south", "south-west", "west", "north-west")
    val dist = if (m < 1000) "${(m / 10).toInt() * 10} " + (if (ru) "м" else "m") else "%.1f ".format(m / 1000).replace('.', if (ru) ',' else '.') + (if (ru) "км" else "km")
    return if (m < 40) (if (ru) "совсем рядом" else "right here") else "$dist ${dirs[(a / 45).toInt() % 8]}"
}

/**
 * The kitchen as a shelf of dishes: what can be cooked now comes first and bright. A tap opens the dish's card
 * right under the shelf (and scrolls to it): what the dish is and what it takes first, the "Cook" button last.
 */
@OptIn(ExperimentalLayoutApi::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun Kitchen(c: app.greenstreet.AppContainer, home: Boolean) {
    val ru = ru()
    val s = c.state ?: return
    val now = c.now()
    var picked by remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
    var cooked by remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
    val card = remember { androidx.compose.foundation.relocation.BringIntoViewRequester() }
    val known = c.game.known(s).sortedBy { !c.game.canFulfil(s, it.needs) }
    val ready = known.count { c.game.canFulfil(s, it.needs) }
    Text(if (ready > 0) w(ru, "Можно приготовить: %d. Нажмите на блюдо — покажу, что это и что нужно.", "Ready to cook: %d. Tap a dish to see what it is and what it takes.").format(ready) else w(ru, "Пока ни на что не хватает продуктов. Нажмите на блюдо — покажу, чего не хватает.", "Nothing has all its ingredients yet. Tap a dish to see what's missing."), style = T.Small)
    FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        known.forEach { r -> ItemSlot(app.greenstreet.ui.art.ItemIcons.of(c.content, r.makes), null, picked == r.key, dim = !c.game.canFulfil(s, r.needs)) { picked = if (picked == r.key) null else r.key; cooked = null } }
    }
    picked?.let { key ->
        val r = c.content.recipes.firstOrNull { it.key == key } ?: return@let
        LaunchedEffect(key) { card.bringIntoView() }
        Panel(Modifier.fillMaxWidth().padding(top = 6.dp).bringIntoViewRequester(card), fill = C.paper) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ItemSlot(app.greenstreet.ui.art.ItemIcons.of(c.content, r.makes), r.qty, false) {}
                Column(Modifier.padding(start = 8.dp)) {
                    Text(r.name(ru), style = T.Heading)
                    Text(w(ru, "Выйдет: %s × %d", "Makes: %s × %d").format(c.content.name(r.makes)(ru), r.qty), style = T.Small)
                }
            }
            Text(r.about(ru), style = T.Small, modifier = Modifier.padding(top = 4.dp))
            Text(w(ru, "Что нужно:", "What it takes:"), style = T.Small, modifier = Modifier.padding(top = 4.dp))
            r.needs.forEach { n ->
                val have = c.game.run { s.bag.entries.filter { c.content.matches(n.key, it.key) }.sumOf { it.value } }
                Text("${c.content.name(n.key)(ru)} — $have / ${n.qty}", style = T.Body.copy(color = if (have >= n.qty) C.green else C.red))
            }
            val station = c.game.stationOpen(s, now, r.station)
            if (!station) Text(w(ru, "Для этого нужен погреб — он появится на второй год.", "This needs the cellar — it comes in the second year."), style = T.Small.copy(color = C.red))
            if (!home) Text(w(ru, "Готовить можно только дома.", "You can only cook at home."), style = T.Small.copy(color = C.red))
            if (cooked == r.key) Text(w(ru, "Готово: %s × %d — уже в погребе.", "Done: %s × %d, now in the pantry.").format(c.content.name(r.makes)(ru), r.qty), style = T.Small.copy(color = C.green), modifier = Modifier.padding(top = 4.dp))
            PixelButton(w(ru, "Приготовить: %s", "Cook: %s").format(r.name(ru)), { if (c.game.cook(s, now, r.key)) { cooked = r.key; c.changed() } }, Modifier.padding(top = 6.dp), enabled = home && station && c.game.canFulfil(s, r.needs))
        }
    }
    val unknown = c.content.recipes.size - known.size
    if (unknown > 0) Text(w(ru, "Ещё %d рецептов знают соседи.", "Neighbours know %d more recipes.").format(unknown), style = T.Small, modifier = Modifier.padding(top = 6.dp))
}

/** A small envelope, sealed with red wax while unread. */
fun envelope(unread: Boolean): Buf {
    val b = Buf(16, 12)
    for (y in 1 until 11) for (x in 1 until 15) b.p(x, y, rp(R.paper, .8 - y * .01, x, y))
    for (i in 0 until 7) { b.p(1 + i, 1 + i * 6 / 7, R.paper[2]); b.p(14 - i, 1 + i * 6 / 7, R.paper[2]) }
    for (x in 0 until 16) { b.p(x, 0, R.INK); b.p(x, 11, R.INK) }; for (y in 0 until 12) { b.p(0, y, R.INK); b.p(15, y, R.INK) }
    if (unread) { b.p(7, 6, R.red[3]); b.p(8, 6, R.red[4]); b.p(7, 7, R.red[2]); b.p(8, 7, R.red[3]) }
    return b
}


/** The yard picture with small signs on what is what: the hen house, your window, the boxes, the bench. Tap the picture to hide them. */
@Composable
private fun YardWithLabels(c: app.greenstreet.AppContainer, ver: Int, ru: Boolean) {
    val now = c.now()
    val life = remember(ver, now.day) { yardLife(c) }
    var labels by remember { mutableStateOf(true) }
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.padding(horizontal = 12.dp).clickable { labels = !labels }) {
        val scene = remember(ver, now.day) { YardScene(moment(c), life) }
        val k = maxWidth.value / scene.w
        PixelView(scene)
        if (labels) {
            val window = scene.window()
            fun at(x: Float, y: Float, t: String) = scene.spot(x, y).let { (sx, sy) -> Triple(sx, sy, t) }
            val spots = buildList {
                add(at(15f, 66f, w(ru, "Курятник · яиц: %d", "Hen house · eggs: %d").format(c.state?.eggs ?: 0)))
                add(Triple(window.first, window.second, if (life.balcony) w(ru, "Ваш балкон", "Your balcony") else w(ru, "Ваше окно", "Your window")))
                add(at(74f, 78f, if (life.garden) w(ru, "Общий сад", "The shared garden") else w(ru, "Ящики с зеленью", "Herb boxes")))
                add(at(107f, 101f, w(ru, "Скамейка", "The bench")))
            }
            for ((x, y, t) in spots) {
                val tw = t.length * 7.2f + 8f
                val lx = (x * k - tw / 2).coerceIn(0f, maxWidth.value - tw)
                Text(t, style = T.Small.copy(color = C.ink, fontSize = 13.sp), maxLines = 1,
                    modifier = Modifier.offset(x = lx.dp, y = (y * k - 18).dp).pixelBox(C.light.copy(alpha = .9f), bevel = null, lip = null).padding(horizontal = 7.dp, vertical = 2.dp))
            }
        }
    }
    Text(if (labels) w(ru, "Нажмите на двор, чтобы скрыть подписи.", "Tap the yard to hide the labels.") else w(ru, "Нажмите на двор, чтобы показать подписи.", "Tap the yard to show the labels."),
        style = T.Small, modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp))
}

/** A neighbour's painted head and shoulders, [size] pixels square, for small places like a ribbon's middle. */
fun portraitFace(c: app.greenstreet.AppContainer, id: String, size: Int): Buf? {
    val p = app.greenstreet.ui.art.Pictures.person(id) ?: return null
    val side = minOf(p.w, 26)
    val x0 = (p.w - side) / 2
    val o = Buf(size, size)
    for (y in 0 until size) for (x in 0 until size) o.d[y * size + x] = p.get(x0 + x * side / size, y * side / size)
    return o
}

/** A neighbour's name for a small card, without «тётя», «доктор» and the like: the others show only a name (#52). */
fun shortName(full: String): String {
    val titles = setOf("тётя", "тетя", "дядя", "доктор", "бабушка", "дедушка", "баба", "дед", "тренер", "кот", "aunt", "auntie", "uncle", "dr", "doctor", "coach", "granny", "grandpa")
    val words = full.replace(Regex("\\(.*?\\)"), " ").split(' ').filter { it.isNotBlank() }
    return words.firstOrNull { it.lowercase().trimEnd('.') !in titles } ?: words.firstOrNull() ?: full
}
