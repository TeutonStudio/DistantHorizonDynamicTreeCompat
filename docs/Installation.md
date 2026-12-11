# Installation

| Komponente | Unterstützte Version |
| --- | --- |
| Minecraft | 1.21.1 |
| Modloader | NeoForge |
| Java | 21 |
| Distant Horizons | 3.4.0 oder 3.4.1 |
| Dynamic Trees | 1.7.0 oder 1.7.2 |

1. Installiere Distant Horizons und Dynamic Trees in der Client-Instanz.
2. Baue die Compat-JAR mit `./gradlew build` oder verwende die JAR aus deinem Modpack. Lege genau eine Version der Compat-JAR in den `mods`-Ordner der Instanz.
3. Starte den Client. Aktiviere in Distant Horizons die Blockmodelle unter `enableBlockModels`.

TerrArchitecture ist optional. Bei Mehrspieler-Installationen kommt die Compat-JAR nur auf die Clients, die diese LOD-Darstellung verwenden sollen. Der Server behält seine bestehenden Welt- und Mod-Abhängigkeiten.

Dynamic Trees Plus liefert die zusätzlichen Kakteen und Pilze. Baumarten aus Biomes O’ Plenty, Terralith und Let’s Do verwenden ihre registrierten Familienmodelle, wenn das zugehörige Dynamic-Trees-Add-on installiert ist.

[Build-Anleitung im Repository](https://github.com/TeutonStudio/DistantHorizonDynamicTreeCompat#build)

[Dokumentation](README.md)
