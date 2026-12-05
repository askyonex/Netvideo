package de.netvideo.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class Title(
    val id: Int,
    val type: String, // "movie" oder "tv"
    val name: String,
    val year: String,
    val overview: String,
    val poster: String?,
    val backdrop: String?,
    val services: List<Service> = emptyList(),
    val providersLoaded: Boolean = false,
) {
    val key: String get() = "$type-$id"
    fun posterUrl(size: String) = poster?.let { "https://image.tmdb.org/t/p/$size$it" }
    fun backdropUrl(size: String) = (backdrop ?: poster)?.let { "https://image.tmdb.org/t/p/$size$it" }
}

private fun JSONObject.str(k: String): String? =
    if (isNull(k)) null else optString(k).ifBlank { null }

object Tmdb {
    private const val BASE = "https://api.themoviedb.org/3"
    private const val REGION = "DE"

    private suspend fun get(path: String, params: Map<String, String> = emptyMap()): JSONObject =
        withContext(Dispatchers.IO) {
            val all = params + mapOf("api_key" to BuildConfig.TMDB_KEY, "language" to "de-DE")
            val q = all.entries.joinToString("&") { "${it.key}=${URLEncoder.encode(it.value, "UTF-8")}" }
            val c = URL("$BASE$path?$q").openConnection() as HttpURLConnection
            c.connectTimeout = 10_000
            c.readTimeout = 10_000
            try {
                if (c.responseCode !in 200..299) throw IOException("TMDB-Fehler ${c.responseCode}")
                JSONObject(c.inputStream.bufferedReader().readText())
            } finally {
                c.disconnect()
            }
        }

    private fun parse(o: JSONObject, defaultType: String? = null): Title? {
        val type = o.str("media_type") ?: defaultType ?: return null
        if (type != "movie" && type != "tv") return null
        val name = o.str("title") ?: o.str("name") ?: return null
        val date = o.str("release_date") ?: o.str("first_air_date") ?: ""
        return Title(
            id = o.getInt("id"),
            type = type,
            name = name,
            year = date.take(4),
            overview = o.str("overview") ?: "",
            poster = o.str("poster_path"),
            backdrop = o.str("backdrop_path"),
        )
    }

    private suspend fun providers(t: Title): List<Service> {
        val r = get("/${t.type}/${t.id}/watch/providers")
        val flat = r.optJSONObject("results")?.optJSONObject(REGION)?.optJSONArray("flatrate")
            ?: return emptyList()
        val out = mutableSetOf<Service>()
        for (i in 0 until flat.length()) {
            val id = flat.getJSONObject(i).optInt("provider_id", -1)
            Service.fromProviderId(id)?.let { out.add(it) }
        }
        return out.sortedBy { it.ordinal }
    }

    /** Holt für jeden Titel, bei welchen deiner Dienste er im Abo läuft. */
    suspend fun withServices(list: List<Title>): List<Title> = coroutineScope {
        list.map { t ->
            async { t.copy(services = runCatching { providers(t) }.getOrDefault(emptyList()), providersLoaded = true) }
        }.map { it.await() }
    }

    private fun parseList(r: JSONObject, defaultType: String? = null): List<Title> {
        val arr = r.optJSONArray("results") ?: return emptyList()
        return (0 until arr.length()).mapNotNull { parse(arr.getJSONObject(it), defaultType) }
    }

    /** Beliebteste Titel eines Dienstes in Deutschland (Filme und Serien gemischt). */
    suspend fun discover(service: Service): List<Title> = coroutineScope {
        val params = mapOf(
            "with_watch_providers" to service.providerIds.joinToString("|"),
            "watch_region" to REGION,
            "with_watch_monetization_types" to "flatrate",
            "sort_by" to "popularity.desc",
        )
        val movies = async { runCatching { parseList(get("/discover/movie", params), "movie") }.getOrDefault(emptyList()) }
        val shows = async { runCatching { parseList(get("/discover/tv", params), "tv") }.getOrDefault(emptyList()) }
        val m = movies.await().take(12)
        val s = shows.await().take(12)
        val out = mutableListOf<Title>()
        for (i in 0 until maxOf(m.size, s.size)) {
            m.getOrNull(i)?.let { out.add(it) }
            s.getOrNull(i)?.let { out.add(it) }
        }
        out.map { it.copy(services = listOf(service), providersLoaded = true) }
    }

    suspend fun trending(): List<Title> {
        val list = parseList(get("/trending/all/week", mapOf("region" to REGION))).take(20)
        val enriched = withServices(list)
        val mine = enriched.filter { it.services.isNotEmpty() }
        return if (mine.isNotEmpty()) mine else enriched
    }

    suspend fun search(query: String): List<Title> =
        parseList(get("/search/multi", mapOf("query" to query))).take(12)
}
