# RankSign

Signiert Items mit dem Rang des Spielers. Der Tooltip bekommt die Farbe des Rangs
(Hintergrund und Rahmen). Gebaut fuer Paper 26.2, Java 25.

## Befehle

| Befehl | Wirkung | Permission |
|---|---|---|
| `/sign [Nachricht]` | Signiert das Item in der Hand | `ranksign.use` (Standard: alle) |
| `/unsign` | Entfernt die eigene Signatur (Admins auch fremde) | `ranksign.use` / `ranksign.admin` |
| `/ranksign reload` | Laedt die config.yml neu | `ranksign.admin` |

Ein signiertes Item kann nicht ueberschrieben werden. Bei einem Stack wird der ganze Stack signiert.

## Einrichten

1. **Plugin bauen** (siehe unten) und `RankSign-1.0.0.jar` in den Ordner `plugins/` legen.
2. **Resource Pack** `RankSign-Tooltips.zip` irgendwo oeffentlich erreichbar hosten (direkter Download-Link),
   den SHA-1 berechnen (`sha1sum RankSign-Tooltips.zip`) und in der `server.properties` eintragen:
   ```
   resource-pack=https://dein-link/RankSign-Tooltips.zip
   resource-pack-sha1=<sha1>
   require-resource-pack=true
   ```
   Ohne Pack bleibt der Tooltip normal, nur die Zeile "Signed by ..." erscheint.
3. **Raenge** in `plugins/RankSign/config.yml` eintragen. `group` ist der Gruppenname im Rechte-Plugin
   (LuckPerms: `/lp listgroups`), `style` eine Farbe aus dem Pack. Danach `/ranksign reload`.
   Der Rang wird ueber die Permission `group.<name>` erkannt; das setzt LuckPerms automatisch.

## Bauen

Der Build braucht Java 25. Zwei Wege:

- **Lokal:** Java 25 und Gradle installieren, dann im Projektordner `gradle build`.
  Das Jar liegt danach in `build/libs/`. In IntelliJ geht es auch ueber "Open" und die Gradle-Aufgabe `build`.
- **Ohne Installation:** Projekt in ein GitHub-Repository hochladen. Die Datei `.github/workflows/build.yml`
  baut das Jar bei jedem Push. Du findest es unter "Actions", im letzten Lauf, als Artifact "RankSign".

## Eigene Farben

Das Pack enthaelt die 16 Minecraft-Chatfarben. Fuer andere Farben `tools/generate_pack.py` oeffnen,
unter `COLORS` eine Zeile ergaenzen (`"mein_name": "#RRGGBB"`), `python3 tools/generate_pack.py` ausfuehren
und den Namen als `style` in die config.yml schreiben. Die Staerke der Einfaerbung steht oben im Skript
(`BG_STRENGTH`).

## Grenzen

- Der Tooltip-Style ist eine Java-Funktion. Bedrock-Spieler (Geyser) sehen die Signatur-Zeile, aber keine Farben.
- Wenn jemand die Beschreibung eines signierten Items nachtraeglich aendert, kann `/unsign` die falschen Zeilen entfernen.
