package de.netvideo.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast

/**
 * Die vier Streaming-Dienste. providerIds = TMDB-Anbieter-IDs (Region DE),
 * packages = Paketnamen der Apps auf dem Fire TV.
 */
enum class Service(
    val label: String,
    val providerIds: Set<Int>,
    val packages: List<String>,
    val searchUrl: String,
    val color: Long,
) {
    NETFLIX("Netflix", setOf(8), listOf("com.netflix.ninja"),
        "https://www.netflix.com/search?q={q}", 0xFFE5484D),
    PRIME("Prime Video", setOf(9, 119), listOf("com.amazon.firebat", "com.amazon.avod"),
        "https://www.primevideo.com/search?phrase={q}", 0xFF4DA3FF),
    DISNEY("Disney+", setOf(337), listOf("com.disney.disneyplus"),
        "https://www.disneyplus.com/search?q={q}", 0xFF9AA6FF),
    PARAMOUNT("Paramount+", setOf(531), listOf("com.cbs.ott"),
        "https://www.paramountplus.com/search/?q={q}", 0xFF3DD6C6);

    companion object {
        fun fromProviderId(id: Int): Service? = entries.firstOrNull { id in it.providerIds }
    }
}

object Launcher {
    /**
     * Öffnet die Streaming-App des Dienstes. Reihenfolge:
     * 1. Such-Link direkt an die App schicken
     * 2. Fallback: App normal starten
     */
    fun open(ctx: Context, service: Service, title: String) {
        val pm = ctx.packageManager
        val installed = service.packages.filter { pkg ->
            runCatching { pm.getPackageInfo(pkg, 0) }.isSuccess
        }
        if (installed.isEmpty()) {
            Toast.makeText(ctx, "${service.label}-App ist nicht installiert", Toast.LENGTH_LONG).show()
            return
        }
        val url = service.searchUrl.replace("{q}", Uri.encode(title))
        for (pkg in installed) {
            try {
                val i = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                    .setPackage(pkg)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                ctx.startActivity(i)
                hint(ctx, service, title)
                return
            } catch (e: Exception) {
            }
        }
        for (pkg in installed) {
            val i = pm.getLeanbackLaunchIntentForPackage(pkg) ?: pm.getLaunchIntentForPackage(pkg)
            if (i != null) {
                try {
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    ctx.startActivity(i)
                    hint(ctx, service, title)
                    return
                } catch (e: Exception) {
                }
            }
        }
        Toast.makeText(ctx, "${service.label} konnte nicht geöffnet werden", Toast.LENGTH_LONG).show()
    }

    private fun hint(ctx: Context, service: Service, title: String) {
        Toast.makeText(
            ctx,
            "Öffne ${service.label}. Falls nur die Startseite erscheint: suche nach „$title“",
            Toast.LENGTH_LONG
        ).show()
    }
}
