# Einstellungen

Die Datei `config/dhdtcompat-client.properties` entsteht bei der ersten Verwendung. Ändere `detail` und starte den Client neu.

```properties
detail=DETAILED
```

| Wert | Darstellung |
| --- | --- |
| `STANDARD` | Die ursprünglichen Modelle von Distant Horizons |
| `SIMPLE` | Verbundene Rindenprofile mit vereinfachten Übergängen |
| `DETAILED` | Verbundene Rindenprofile mit Verjüngungen und Schnittflächen |

Bei einer neuen Installation gilt `DETAILED`. Existiert beim ersten Start bereits `terra-video.properties`, übernimmt die Mod `trees=false` als `STANDARD` und `treeDetail=SIMPLE` als `SIMPLE`.

Die DH-Option `enableBlockModels` schaltet die Blockmodelle grundsätzlich ein oder aus. Bei deaktivierter Option verwendet DH seine normale Geometrie. DH steuert weiterhin die groben LOD-Stufen.

[Dokumentation](README.md)
