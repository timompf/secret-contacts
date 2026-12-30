# Doppelte Kontakte: Entwurf

**Wunsch (Timon, 30.12.2026):** Die App soll auf doppelte Kontakte prüfen.

**Lesart (Claudes Festlegung, noch nicht von Timon bestätigt):** Vorhandene Doppelte finden und zum Zusammenführen anbieten, beim Anlegen und Importieren warnen. Nie etwas ohne Nachfrage ändern.

## Was als doppelt gilt

| Einstufung | Regel |
|---|---|
| Sehr wahrscheinlich | Namen passen zueinander **und** eine Nummer oder E-Mail-Adresse ist gleich |
| Vielleicht | Nur der Name ist gleich, oder nur eine Nummer oder E-Mail-Adresse (Familie mit gemeinsamem Festnetz) |

- Namen passen, wenn sie gleich sind, einer Teil des anderen ist („Anna“, „Anna Albers“) oder einer fehlt. Reihenfolge, Groß- und Kleinschreibung, Akzente, „ue“ statt „ü“ und Titel spielen keine Rolle.
- Nummern werden in internationaler Form verglichen. Kürzere als fünf Zeichen zählen nicht.
- Gleicher Name, aber zwei verschiedene Geburtstage und keine gemeinsame Nummer oder Adresse: nicht doppelt.
- Geprüft wird über alle Bücher, sichtbare und versteckte.

## Verhalten

- **Einstellungen:** Zeile „Doppelte Kontakte“ mit der Zahl der Treffer. Sie öffnet die Liste, geteilt nach den zwei Einstufungen. Jeder Eintrag liegt in seiner Welt.
- **Kontakt:** Hat er einen Treffer, steht dort eine Zeile, die direkt zum Vergleich führt.
- **Vergleich:** Alle Einträge nebeneinander, ab drei einzeln abwählbar. Darunter die Wahl von Name und Buch, falls sie sich unterscheiden, und eine Vorschau des Ergebnisses.
- **„Kein doppelter Kontakt“** blendet den Treffer auf diesem Gerät aus. In der Liste lassen sich ausgeblendete zurückholen.
- **Anlegen:** Gibt es den Kontakt vermutlich schon, fragt die App vor dem Speichern.
- **Import:** Nennt, wie viele neue Kontakte einem vorhandenen in irgendeinem Buch ähneln.

## Zusammenführen

- **Nichts geht still verloren:** Alle Nummern, E-Mail-Adressen, Anschriften und Notizen bleiben, gleiche nur einmal. Eine abweichende Firma und ein abweichender Geburtstag wandern in die Notiz. Felder, die die App nicht kennt, werden übernommen. Nur ein Foto bleibt, das steht vorher da.
- **Sichtbarkeit:** War ein Eintrag versteckt, ist das Ergebnis versteckt, auch in einem sichtbaren Buch. Vorgeschlagen wird dann das Buch des versteckten Eintrags. Verschwindet dadurch ein bisher sichtbarer Kontakt aus anderen Apps, steht das vorher da.
- **Favorit und SIM** bleiben. Bei verschiedenen SIM-Karten gilt die des behaltenen Eintrags, die Nummern der anderen behalten ihre eigene.
- **Abgleich:** Das Ergebnis ist ein neuer Kontakt, die alten werden gelöscht. Hat sich ein alter Eintrag inzwischen auf dem Server geändert, kommt er zurück, statt Daten zu verlieren.
- Hat sich ein Eintrag seit dem Öffnen des Vergleichs geändert, bricht die App ab und zeigt den neuen Stand.

## Wege

| Weg | Vorteil | Nachteil |
|---|---|---|
| **Vorschläge mit Vergleich (gewählt)** | Du siehst jedes Ergebnis vorher | Ein Schritt je Treffer |
| Automatisch zusammenführen | Keine Arbeit | Fehler landen ungefragt auf dem Server, Versteckte könnten sichtbar werden |
| Nur beim Import und Anlegen warnen | Klein | Vorhandene Doppelte bleiben |

Technisch: Ein neuer Kontakt statt einer Änderung am behaltenen, weil beim Abgleich die Version des Servers gewinnt. Eine Änderung könnte dort verloren gehen, während die anderen schon gelöscht sind.

## Grenzen

- Kein Zusammenführen aller Treffer auf einmal und kein Rückgängig.
- Ausgeblendete Treffer gelten nur auf diesem Gerät.
