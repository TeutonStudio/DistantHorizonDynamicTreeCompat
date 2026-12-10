# DistantHorizon DynamicTree Compat

DistantHorizon DynamicTree Compat stellt Stämme, Äste und Wurzeln von Dynamic Trees in den Fernansichten von Distant Horizons dar. Die Mod ist für Minecraft 1.21.1 mit NeoForge und Java 21 ausgelegt.

[Wiki](https://github.com/TeutonStudio/DistantHorizonDynamicTreeCompat/wiki) · [Fehler melden](https://github.com/TeutonStudio/DistantHorizonDynamicTreeCompat/issues)

## Installation

1. Installiere auf dem Client Distant Horizons **3.4.0** oder **3.4.1** und Dynamic Trees **1.7.0** oder **1.7.2**.
2. Lege eine Version der Compat-JAR in den `mods`-Ordner des Clients.
3. Aktiviere in Distant Horizons die Verwendung von Blockmodellen (`enableBlockModels`).

TerrArchitecture ist optional. Auf einem Dedicated Server wird die Compat-JAR für diese Darstellung nicht benötigt.

## Darstellung

Mit DH-Blockmodellen verwendet die Mod die Astzustände benachbarter DH-Spalten für zusammenhängende Rindenprofile. Distant Horizons liest die Welt und seinen vorhandenen LOD-Cache wie gewohnt. In älteren oder bereits gröber gespeicherten DH-Daten fehlende Astzustände stehen erst nach einer normalen Aktualisierung des entsprechenden Chunks zur Verfügung.

Baumarten aus Biomes O’ Plenty, Terralith und Let’s Do behalten ihre registrierten
Baumfamilien und Rindentexturen. Für Kakteen aus Dynamic Trees Plus und freiliegende
Wurzeln setzt die Mod die von den Originalmodellen erwarteten Nachbardaten aus
DH-Spalten zusammen. Dazu gehören die Wachstumsrichtung von Kakteen, die
Höhenversätze von Oberflächenwurzeln und wassergefüllte Wurzelbereiche.
Pilzstiele schließen an die Kappen an. Bei aktiviertem DH-Blockmodell-Rendering
werden auch Palmenwedel und Fruchtzustände über die gebackenen Modelle dargestellt.

Im DH-Mesh können gerade, zusammenhängende Stammabschnitte vier durchgehende
Seitenflächen nutzen. An freien Enden kommt jeweils eine Abschlussfläche hinzu.
Die Reduktion prüft Radien, seitliche Anschlüsse sowie Material und Beleuchtung,
damit sichtbare Lücken oder starke Silhouettenwechsel erhalten bleiben. Bei
detailreichen DH-Bereichen mit Dynamic Trees erhöht die Mod das vertikale
Budget bei Bedarf, damit DH die unteren Stammsegmente bei der Aufbereitung
erhält.

## Einstellungen

Setze in `config/dhdtcompat-client.properties` den Wert `detail` auf den gewünschten Modus und starte den Client neu.

| Modus | Darstellung |
| --- | --- |
| `STANDARD` | Ursprünglicher DH-Pfad |
| `SIMPLE` | Verbundene Rindenprofile mit einfachen Übergängen |
| `DETAILED` | Verbundene Rindenprofile mit Verjüngungen und Schnittflächen |

`DETAILED` ist die Voreinstellung. Beim ersten Start werden vorhandene TerrA-Einstellungen für Baumdetails übernommen. Die normale DH-Option `enableBlockModels` steuert, ob DH Blockmodelle verwendet.

## Build

Voraussetzung ist ein JDK 21. Der Wrapper verwendet Gradle 9.2.1.

```bash
./gradlew build
```

Die JAR liegt unter `build/libs/`. Für Builds mit lokalen Originaldateien können `-PdhJar=/pfad/dh.jar` und `-PdynamicTreesJar=/pfad/dynamictrees.jar` gesetzt werden. `./gradlew test` führt die Tests aus.
