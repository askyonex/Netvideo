# Netvideo

Eigene Such-App für den Fire TV Cube: sucht Filme und Serien (TMDB), zeigt, bei welchem
deiner Dienste (Netflix, Prime Video, Disney+, Paramount+) sie laufen, und öffnet die
passende App.

## Einrichtung (einmalig)
1. Auf GitHub ein neues **öffentliches** Repository anlegen (z. B. `netvideo`).
2. Alle Dateien aus diesem Ordner hochladen (inkl. dem versteckten Ordner `.github`).
3. Im Repo: Settings > Secrets and variables > Actions > New repository secret
   Name: `TMDB_API_KEY`, Wert: dein TMDB-API-Schlüssel (v3, kurz).
4. Reiter Actions > "APK bauen" > Run workflow. Nach ca. 3-5 Minuten erscheint unter
   Releases ein neuer Eintrag mit `netvideo.apk`.

## Auf den Fire TV Cube
- Einstellungen > Mein Fire TV > Entwickleroptionen > "Apps unbekannter Herkunft" für Downloader erlauben.
- In Downloader eingeben:
  `https://github.com/DEIN-NAME/netvideo/releases/latest/download/netvideo.apk`

## Hinweise
- Der TMDB-Key steckt im gebauten APK. Er ist kostenlos und lässt sich bei TMDB jederzeit erneuern.
- Dieses Produkt nutzt die TMDB-API, wird aber nicht von TMDB unterstützt oder zertifiziert.
  Streaming-Verfügbarkeit stammt von JustWatch.
