package de.netvideo.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.delay

private val BG = Color(0xFF0F1117)
private val Panel = Color(0xFF1A1D27)
private val Ink = Color(0xFFF2F3F7)
private val Muted = Color(0xFFA4A9B8)
private val Amber = Color(0xFFFFB547)
private val Dark = Color(0xFF0F1117)

sealed interface Screen {
    object Home : Screen
    object Search : Screen
    data class Detail(val title: Title, val from: Screen) : Screen
}

/** Fokus-Rahmen für die Fernbedienung + Klick (OK-Taste). */
@Composable
private fun Modifier.tvClickable(shape: Shape, onClick: () -> Unit): Modifier {
    var focused by remember { mutableStateOf(false) }
    return this
        .onFocusChanged { focused = it.isFocused }
        .then(if (focused) Modifier.border(3.dp, Color.White, shape) else Modifier)
        .clip(shape)
        .clickable(onClick = onClick)
}

@Composable
private fun PillButton(
    text: String,
    primary: Boolean,
    focusRequester: FocusRequester? = null,
    onClick: () -> Unit,
) {
    val base = if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier
    Box(
        modifier = base
            .height(44.dp)
            .tvClickable(RoundedCornerShape(22.dp), onClick)
            .background(if (primary) Amber else Color(0x44FFFFFF))
            .padding(horizontal = 22.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            color = if (primary) Dark else Ink,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun Dot(color: Long, size: Int = 8) {
    Box(Modifier.size(size.dp).clip(CircleShape).background(Color(color)))
}

/** Kleine Zeile: farbiger Punkt + Dienstname. */
@Composable
private fun ServiceTag(sv: Service, fontSize: Int = 11) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Dot(sv.color)
        Spacer(Modifier.width(5.dp))
        Text(sv.label, color = Ink, fontSize = fontSize.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun TabChip(label: String, accent: Long, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .height(36.dp)
            .tvClickable(RoundedCornerShape(18.dp), onClick)
            .background(if (selected) Color(accent) else Panel)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            color = if (selected) Dark else Ink,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
fun NetvideoApp() {
    var screen by remember { mutableStateOf<Screen>(Screen.Home) }
    var trending by remember { mutableStateOf<List<Title>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var tab by remember { mutableStateOf<Service?>(null) }
    var discover by remember { mutableStateOf<Map<Service, List<Title>>>(emptyMap()) }
    var tabError by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Title>>(emptyList()) }
    var status by remember { mutableStateOf("") }

    val keyMissing = BuildConfig.TMDB_KEY.isBlank()

    LaunchedEffect(Unit) {
        if (!keyMissing) {
            try {
                trending = Tmdb.trending()
            } catch (e: Exception) {
                error = e.message ?: "Unbekannter Fehler"
            }
        }
    }

    // Dienst-Tab: beliebte Titel dieses Dienstes nachladen
    LaunchedEffect(tab) {
        val sv = tab
        if (sv != null && !keyMissing && !discover.containsKey(sv)) {
            tabError = null
            try {
                discover = discover + (sv to Tmdb.discover(sv))
            } catch (e: Exception) {
                tabError = e.message ?: "Unbekannter Fehler"
                discover = discover + (sv to emptyList())
            }
        }
    }

    // Live-Suche: beim Tippen automatisch suchen
    LaunchedEffect(query) {
        val q = query.trim()
        if (q.length < 2) {
            results = emptyList()
            status = ""
        } else {
            delay(300)
            status = "Suche …"
            try {
                val r = Tmdb.search(q)
                results = r
                status = if (r.isEmpty()) "Keine Treffer" else "${r.size} Treffer"
                results = Tmdb.withServices(r)
            } catch (e: Exception) {
                status = "Fehler: ${e.message}"
            }
        }
    }

    BackHandler(enabled = screen !is Screen.Home) {
        val s = screen
        screen = if (s is Screen.Detail) s.from else Screen.Home
    }

    Box(Modifier.fillMaxSize().background(BG)) {
        if (keyMissing) {
            Text(
                "TMDB-API-Key fehlt. Beim Bauen muss das GitHub-Secret TMDB_API_KEY gesetzt sein.",
                color = Ink, fontSize = 20.sp, modifier = Modifier.padding(48.dp),
            )
        } else when (val s = screen) {
            Screen.Home -> HomeScreen(
                trending = trending,
                error = error,
                tab = tab,
                discover = discover,
                tabError = tabError,
                onTab = { tab = it },
                onSearch = { screen = Screen.Search },
                onDetail = { screen = Screen.Detail(it, Screen.Home) },
            )
            Screen.Search -> SearchScreen(
                query = query,
                onQuery = { query = it },
                status = status,
                results = results,
                onPick = { screen = Screen.Detail(it, Screen.Search) },
            )
            is Screen.Detail -> DetailScreen(s.title)
        }
    }
}

@Composable
private fun HomeScreen(
    trending: List<Title>?,
    error: String?,
    tab: Service?,
    discover: Map<Service, List<Title>>,
    tabError: String?,
    onTab: (Service?) -> Unit,
    onSearch: () -> Unit,
    onDetail: (Title) -> Unit,
) {
    val ctx = LocalContext.current
    val hero = if (tab == null) trending?.firstOrNull { it.services.isNotEmpty() } else null
    val heroFocus = remember { FocusRequester() }
    LaunchedEffect(hero?.key) {
        if (hero != null) runCatching { heroFocus.requestFocus() }
    }

    Column(
        Modifier.fillMaxSize().padding(horizontal = 32.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Kopfzeile
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            Text("Netvideo", color = Amber, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Row(
                Modifier
                    .weight(1f)
                    .height(40.dp)
                    .tvClickable(RoundedCornerShape(20.dp), onSearch)
                    .background(Panel)
                    .padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Serien und Filme suchen", color = Muted, fontSize = 16.sp)
            }
        }

        // Dienst-Tabs
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TabChip("Alle", 0xFFF2F3F7, tab == null) { onTab(null) }
            Service.entries.forEach { sv ->
                TabChip(sv.label, sv.color, tab == sv) { onTab(sv) }
            }
        }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (tab == null) {
                AllContent(trending, error, hero, heroFocus, onDetail) { sv, t -> Launcher.open(ctx, sv, t.name) }
            } else {
                ServiceContent(tab, discover[tab], tabError, onDetail)
            }
        }

        Text(
            "Dieses Produkt nutzt die TMDB-API, wird aber nicht von TMDB unterstützt oder zertifiziert. " +
                "Streaming-Verfügbarkeit: JustWatch.",
            color = Muted, fontSize = 10.sp,
        )
    }
}

@Composable
private fun AllContent(
    trending: List<Title>?,
    error: String?,
    hero: Title?,
    heroFocus: FocusRequester,
    onDetail: (Title) -> Unit,
    onOpen: (Service, Title) -> Unit,
) {
    when {
        error != null -> Text("Fehler beim Laden: $error", color = Ink, fontSize = 18.sp)
        trending == null -> Text("Lade Titel …", color = Muted, fontSize = 18.sp)
        hero == null -> Text("Keine Titel gefunden.", color = Muted, fontSize = 18.sp)
        else -> {
            val heroService = hero.services.first()
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    Modifier.weight(1f).fillMaxWidth().heightIn(min = 120.dp)
                        .clip(RoundedCornerShape(18.dp)).background(Panel)
                ) {
                    AsyncImage(
                        model = hero.backdropUrl("w1280"),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        Modifier.fillMaxSize().background(
                            Brush.horizontalGradient(listOf(Color(0xF20F1117), Color(0x330F1117)))
                        )
                    )
                    Column(
                        Modifier.align(Alignment.BottomStart)
                            .fillMaxWidth(0.62f)
                            .padding(horizontal = 32.dp, vertical = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Dot(heroService.color, 10)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "Bei ${heroService.label} · ${if (hero.type == "tv") "Serie" else "Film"}" +
                                    if (hero.year.isNotBlank()) " · ${hero.year}" else "",
                                color = Color(0xFFD5D8E3), fontSize = 14.sp,
                            )
                        }
                        Text(
                            hero.name, color = Ink, fontSize = 32.sp, fontWeight = FontWeight.Bold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        if (hero.overview.isNotBlank()) {
                            Text(
                                hero.overview, color = Color(0xFFD5D8E3), fontSize = 13.sp,
                                maxLines = 2, overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 4.dp)) {
                            PillButton("In ${heroService.label} öffnen", true, heroFocus) { onOpen(heroService, hero) }
                            PillButton("Details", false) { onDetail(hero) }
                        }
                    }
                }
                Column {
                    Text(
                        "Beliebt in Deutschland", color = Ink, fontSize = 18.sp,
                        fontWeight = FontWeight.Medium, modifier = Modifier.padding(bottom = 8.dp),
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(trending, key = { it.key }) { t -> Tile(t, onDetail, Modifier.width(188.dp)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ServiceContent(
    service: Service,
    list: List<Title>?,
    tabError: String?,
    onDetail: (Title) -> Unit,
) {
    when {
        list == null -> Text("Lade ${service.label} …", color = Muted, fontSize = 18.sp)
        list.isEmpty() -> Text(
            tabError?.let { "Fehler beim Laden: $it" } ?: "Keine Titel gefunden.",
            color = Ink, fontSize = 18.sp,
        )
        else -> Column {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 10.dp)) {
                Dot(service.color, 12)
                Spacer(Modifier.width(8.dp))
                Text(
                    "Beliebt bei ${service.label}", color = Ink, fontSize = 18.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
            LazyVerticalGrid(
                columns = GridCells.Adaptive(188.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(list, key = { it.key }) { t -> Tile(t, onDetail, Modifier.fillMaxWidth()) }
            }
        }
    }
}

/** Kachel: Bild, Titel (2 Zeilen) und darunter die Dienste. */
@Composable
private fun Tile(t: Title, onDetail: (Title) -> Unit, modifier: Modifier) {
    Column(
        modifier
            .tvClickable(RoundedCornerShape(14.dp)) { onDetail(t) }
            .background(Panel)
            .padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        AsyncImage(
            model = t.backdropUrl("w300"),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(10.dp)).background(BG),
        )
        Text(
            t.name, color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold,
            minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        Row(
            Modifier.padding(horizontal = 4.dp).padding(bottom = 2.dp).heightIn(min = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            t.services.take(2).forEach { ServiceTag(it) }
            if (t.services.size > 2) Text("+${t.services.size - 2}", color = Muted, fontSize = 11.sp)
        }
    }
}

private val keyRows = listOf("ABCDEFGH", "IJKLMNOP", "QRSTUVWX", "YZÄÖÜ012", "3456789-")

@Composable
private fun SearchScreen(
    query: String,
    onQuery: (String) -> Unit,
    status: String,
    results: List<Title>,
    onPick: (Title) -> Unit,
) {
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { first.requestFocus() } }
    Row(
        Modifier.fillMaxSize().padding(horizontal = 32.dp, vertical = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(28.dp),
    ) {
        // Links: Eingabe + Bildschirmtastatur
        Column(Modifier.width(380.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(12.dp)).background(Panel)
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    if (query.isEmpty()) "Titel eingeben" else query,
                    color = if (query.isEmpty()) Muted else Ink,
                    fontSize = 22.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            keyRows.forEachIndexed { r, row ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEachIndexed { c, ch ->
                        val base = if (r == 0 && c == 0) Modifier.focusRequester(first) else Modifier
                        Box(
                            base.weight(1f).height(40.dp)
                                .tvClickable(RoundedCornerShape(10.dp)) { onQuery(query + ch.lowercaseChar()) }
                                .background(Panel),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(ch.toString(), color = Ink, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    Modifier.weight(1f).height(40.dp)
                        .tvClickable(RoundedCornerShape(10.dp)) { onQuery(query + " ") }
                        .background(Panel),
                    contentAlignment = Alignment.Center,
                ) { Text("Leerzeichen", color = Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold) }
                Box(
                    Modifier.weight(1f).height(40.dp)
                        .tvClickable(RoundedCornerShape(10.dp)) { onQuery(query.dropLast(1)) }
                        .background(Panel),
                    contentAlignment = Alignment.Center,
                ) { Text("Löschen", color = Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold) }
            }
        }

        // Rechts: Treffer
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                if (status.isEmpty()) "Treffer erscheinen beim Tippen" else status,
                color = Muted, fontSize = 15.sp,
            )
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(results, key = { it.key }) { t -> ResultRow(t, onPick) }
            }
        }
    }
}

@Composable
private fun ResultRow(t: Title, onPick: (Title) -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(88.dp)
            .tvClickable(RoundedCornerShape(12.dp)) { onPick(t) }
            .background(Panel)
            .padding(8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AsyncImage(
            model = t.posterUrl("w154"),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.width(48.dp).fillMaxHeight().clip(RoundedCornerShape(6.dp)).background(BG),
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.SpaceBetween) {
            Column {
                Text(
                    t.name, color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(
                    (if (t.type == "tv") "Serie" else "Film") + if (t.year.isNotBlank()) " · ${t.year}" else "",
                    color = Muted, fontSize = 12.sp,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                when {
                    !t.providersLoaded -> Text("…", color = Muted, fontSize = 12.sp)
                    t.services.isEmpty() -> Text("Nicht in deinen Abos", color = Muted, fontSize = 12.sp)
                    else -> t.services.forEach { ServiceTag(it, 12) }
                }
            }
        }
    }
}

@Composable
private fun DetailScreen(t: Title) {
    val ctx = LocalContext.current
    val first = remember { FocusRequester() }
    LaunchedEffect(t.key) { runCatching { first.requestFocus() } }
    val list = if (t.services.isNotEmpty()) t.services else Service.entries.toList()
    Row(
        Modifier.fillMaxSize().padding(horizontal = 32.dp, vertical = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(32.dp),
    ) {
        AsyncImage(
            model = t.posterUrl("w500"),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.width(210.dp).height(315.dp).clip(RoundedCornerShape(14.dp)).background(Panel),
        )
        Column(Modifier.weight(1f)) {
            Text(
                t.name, color = Ink, fontSize = 32.sp, fontWeight = FontWeight.Bold,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            Text(
                (if (t.type == "tv") "Serie" else "Film") + if (t.year.isNotBlank()) " · ${t.year}" else "",
                color = Muted, fontSize = 15.sp, modifier = Modifier.padding(top = 6.dp),
            )
            Text(
                t.overview.ifBlank { "Keine Beschreibung vorhanden." },
                color = Ink, fontSize = 16.sp, lineHeight = 23.sp, maxLines = 7,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 14.dp),
            )
            Text(
                if (t.services.isNotEmpty()) "ÖFFNEN IN"
                else "BEI DEINEN DIENSTEN GERADE NICHT IM ABO – TROTZDEM SUCHEN IN",
                color = Muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 22.dp, bottom = 10.dp),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                list.forEachIndexed { i, sv ->
                    PillButton(sv.label, i == 0, if (i == 0) first else null) {
                        Launcher.open(ctx, sv, t.name)
                    }
                }
            }
            Text(
                "Hinweis: Erscheint in der App nur die Startseite, suche dort nach „${t.name}“.",
                color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 14.dp),
            )
        }
    }
}
