# Fehlerdiagnose

**Die Bäume sehen wie mit Distant Horizons allein aus.** Prüfe zuerst `enableBlockModels` und `detail`. Bei unterstützten Originalversionen meldet `latest.log` beim Laden `Dynamic Trees LOD compatibility enabled for Distant Horizons …`. Wenn die Meldung `could not verify the installed classes` erscheint, verwendet der Client die DH-Originalmodelle. Vergleiche dann die installierten Versionen mit der [Installationsliste](Installation.md).

**Stammsegmente fehlen in älteren LODs.** DH verwendet vorhandene Cache-Daten weiter. Wenn darin einzelne Astzustände fehlen, lade die betroffenen Chunks regulär und gib DH Zeit, die LODs zu aktualisieren. Vergleiche anschließend denselben Baum an der Sichtweitengrenze und weiter entfernt.

**Rinde oder Schnittflächen sehen mit einem Ressourcenpaket anders aus.** Die Mod verwendet gebackene Modelle des aktiven Ressourcenpakets. Fehlt eine passende Textur, verwendet sie das Holz der Baumfamilie und danach dessen Materialfarbe. Lade die Ressourcen neu und vergleiche die betreffende Baumart an derselben Stelle.

**Der Client bricht beim Start ab.** Suche im Log nach der ersten Fehlermeldung im Ladeablauf. Für einen Fehlerbericht helfen die Mod-Versionen, `latest.log`, der aktive Detailmodus und die verwendeten Ressourcenpakete. Bei einem Darstellungsfehler ergänze die Baumart, Koordinaten und ein Bild aus dem Nahbereich und der DH-Fernsicht.

[Fehler melden](https://github.com/TeutonStudio/DistantHorizonDynamicTreeCompat/issues)

[Dokumentation](README.md)
