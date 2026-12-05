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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.launch

private val BG = Color(0xFF0F1117)
private val Panel = Color(0xFF1A1D27)
private val Ink = Color(0xFFF2F3F7)
private val Muted = Color(0xFFA4A9B8)
private val Amber = Color(0xFFFFB547)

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
            .height(52.dp)
            .tvClickable(RoundedCornerShape(26.dp), onClick)
            .background(if (primary) Amber else Color(0x33FFFFFF))
            .padding(horizontal = 28.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            color = if (primary) Color(0xFF1A1305) else Ink,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun Dot(color: Long, size: Int = 10) {
    Box(Modifier.size(size.dp).clip(CircleShape).background(Color(color)))
}

@Composable
fun NetvideoApp() {
    var screen by remember { mutableStateOf<Screen>(Screen.Home) }
    var trending by remember { mutableStateOf<List<Title>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var active by remember { mutableStateOf(Service.entries.toSet()) }
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Title>>(emptyList()) }
    var status by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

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

    BackHandler(enabled = screen !is Screen.Home) {
        val s = screen
        screen = if (s is Screen.Detail) s.from else Screen.Home
    }

    fun submit() {
        val q = query.trim()
        if (q.isEmpty()) return
        scope.launch {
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

    Box(Modifier.fillMaxSize().background(BG)) {
        if (keyMissing) {
            Text(
                "TMDB-API-Key fehlt. Beim Bauen muss das GitHub-Secret TMDB_API_KEY gesetzt sein.",
                color = Ink, fontSize = 22.sp, modifier = Modifier.padding(60.dp),
            )
        } else when (val s = screen) {
            Screen.Home -> HomeScreen(
                trending = trending,
                error = error,
                active = active,
                onToggle = { sv -> active = if (sv in active) active - sv else active + sv },
                onSearch = { screen = Screen.Search },
                onDetail = { screen = Screen.Detail(it, Screen.Home) },
            )
            Screen.Search -> SearchScreen(
                query = query,
                onQuery = { query = it },
                status = status,
                results = results,
                onSubmit = { submit() },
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
    active: Set<Service>,
    onToggle: (Service) -> Unit,
    onSearch: () -> Unit,
    onDetail: (Title) -> Unit,
) {
    val ctx = LocalContext.current
    val shown = remember(trending, active) {
        trending?.filter { t -> t.services.any { it in active } } ?: emptyList()
    }
    val hero = shown.firstOrNull()
    val heroFocus = remember { FocusRequester() }
    LaunchedEffect(hero?.key) {
        if (hero != null) runCatching { heroFocus.requestFocus() }
    }

    Column(
        Modifier.fillMaxSize().padding(40.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            Text("Netvideo", color = Amber, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Row(
                Modifier
                    .weight(1f)
                    .height(52.dp)
                    .tvClickable(RoundedCornerShape(26.dp), onSearch)
                    .background(Panel)
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Serien und Filme suchen", color = Muted, fontSize = 18.sp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Service.entries.forEach { sv ->
                    val on = sv in active
                    Row(
                        Modifier
                            .height(44.dp)
                            .tvClickable(RoundedCornerShape(22.dp)) { onToggle(sv) }
                            .background(if (on) Panel else Color(0xFF12141C))
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Dot(sv.color)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            sv.label,
                            color = if (on) Ink else Muted,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }

        when {
            error != null -> Text("Fehler beim Laden: $error", color = Ink, fontSize = 20.sp)
            trending == null -> Text("Lade Titel …", color = Muted, fontSize = 20.sp)
            hero == null -> Text("Keine Titel für die gewählten Dienste.", color = Muted, fontSize = 20.sp)
            else -> {
                val heroService = hero.services.first { it in active }
                Box(
                    Modifier.fillMaxWidth().height(290.dp)
                        .clip(RoundedCornerShape(20.dp)).background(Panel)
                ) {
                    AsyncImage(
                        model = hero.backdropUrl("w1280"),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        Modifier.fillMaxSize().background(
                            Brush.horizontalGradient(listOf(Color(0xF00F1117), Color(0x330F1117)))
                        )
                    )
                    Column(
                        Modifier.align(Alignment.BottomStart).padding(horizontal = 48.dp, vertical = 36.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Dot(heroService.color)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "Bei ${heroService.label} · ${if (hero.type == "tv") "Serie" else "Film"}" +
                                    if (hero.year.isNotBlank()) " · ${hero.year}" else "",
                                color = Color(0xFFC9CDDA), fontSize = 15.sp,
                            )
                        }
                        Text(
                            hero.name, color = Ink, fontSize = 48.sp, fontWeight = FontWeight.Bold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            PillButton("In ${heroService.label} öffnen", true, heroFocus) {
                                Launcher.open(ctx, heroService, hero.name)
                            }
                            PillButton("Details", false) { onDetail(hero) }
                        }
                    }
                }

                Column {
                    Text(
                        "Beliebt in Deutschland", color = Ink, fontSize = 22.sp,
                        fontWeight = FontWeight.Medium, modifier = Modifier.padding(bottom = 14.dp),
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        items(shown, key = { it.key }) { t -> Tile(t, active, onDetail) }
                    }
                }
            }
        }

        Spacer(Modifier.weight(1f))
        Text(
            "Dieses Produkt nutzt die TMDB-API, wird aber nicht von TMDB unterstützt oder zertifiziert. " +
                "Streaming-Verfügbarkeit: JustWatch.",
            color = Muted, fontSize = 11.sp,
        )
    }
}

@Composable
private fun Tile(t: Title, active: Set<Service>, onDetail: (Title) -> Unit) {
    val sv = t.services.firstOrNull { it in active } ?: t.services.firstOrNull()
    Box(
        Modifier.width(196.dp).height(118.dp)
            .tvClickable(RoundedCornerShape(14.dp)) { onDetail(t) }
            .background(Panel)
    ) {
        AsyncImage(
            model = t.backdropUrl("w300"),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Color(0x000F1117), Color(0xE60F1117)))
            )
        )
        if (sv != null) {
            Row(
                Modifier.align(Alignment.TopStart).padding(10.dp)
                    .clip(RoundedCornerShape(10.dp)).background(Color(0xCC0F1117))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Dot(sv.color, 8)
                Spacer(Modifier.width(6.dp))
                Text(sv.label, color = Ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        Text(
            t.name, color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold,
            maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.BottomStart).padding(12.dp),
        )
    }
}

@Composable
private fun SearchScreen(
    query: String,
    onQuery: (String) -> Unit,
    status: String,
    results: List<Title>,
    onSubmit: () -> Unit,
    onPick: (Title) -> Unit,
) {
    val fr = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { fr.requestFocus() } }
    Column(
        Modifier.fillMaxSize().padding(40.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        TextField(
            value = query,
            onValueChange = onQuery,
            singleLine = true,
            placeholder = { Text("Serien und Filme suchen", fontSize = 20.sp) },
            textStyle = androidx.compose.ui.text.TextStyle(fontSize = 22.sp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = Panel,
                unfocusedContainerColor = Panel,
                focusedTextColor = Ink,
                unfocusedTextColor = Ink,
                cursorColor = Amber,
                focusedPlaceholderColor = Muted,
                unfocusedPlaceholderColor = Muted,
            ),
            modifier = Modifier.fillMaxWidth().focusRequester(fr),
        )
        if (status.isNotEmpty()) Text(status, color = Muted, fontSize = 16.sp)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(results, key = { it.key }) { t -> ResultRow(t, onPick) }
        }
    }
}

@Composable
private fun ResultRow(t: Title, onPick: (Title) -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(110.dp)
            .tvClickable(RoundedCornerShape(14.dp)) { onPick(t) }
            .background(Panel)
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        AsyncImage(
            model = t.posterUrl("w154"),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.width(60.dp).fillMaxHeight().clip(RoundedCornerShape(8.dp)).background(BG),
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.SpaceBetween) {
            Column {
                Text(t.name, color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    (if (t.type == "tv") "Serie" else "Film") + if (t.year.isNotBlank()) " · ${t.year}" else "",
                    color = Muted, fontSize = 14.sp,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                t.services.forEach { sv ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Dot(sv.color, 8)
                        Spacer(Modifier.width(6.dp))
                        Text(sv.label, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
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
    Row(Modifier.fillMaxSize().padding(40.dp), horizontalArrangement = Arrangement.spacedBy(40.dp)) {
        AsyncImage(
            model = t.posterUrl("w500"),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.width(290.dp).height(430.dp).clip(RoundedCornerShape(16.dp)).background(Panel),
        )
        Column(Modifier.weight(1f)) {
            Text(t.name, color = Ink, fontSize = 44.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                (if (t.type == "tv") "Serie" else "Film") + if (t.year.isNotBlank()) " · ${t.year}" else "",
                color = Muted, fontSize = 17.sp, modifier = Modifier.padding(top = 8.dp),
            )
            Text(
                t.overview.ifBlank { "Keine Beschreibung vorhanden." },
                color = Ink, fontSize = 18.sp, lineHeight = 26.sp, maxLines = 6,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 16.dp),
            )
            Text(
                if (t.services.isNotEmpty()) "ÖFFNEN IN"
                else "BEI DEINEN DIENSTEN GERADE NICHT IM ABO – TROTZDEM SUCHEN IN",
                color = Muted, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 28.dp, bottom = 12.dp),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                list.forEachIndexed { i, sv ->
                    PillButton(sv.label, i == 0, if (i == 0) first else null) {
                        Launcher.open(ctx, sv, t.name)
                    }
                }
            }
            Text(
                "Hinweis: Erscheint in der App nur die Startseite, suche dort nach „${t.name}“.",
                color = Muted, fontSize = 14.sp, modifier = Modifier.padding(top = 16.dp),
            )
        }
    }
}
