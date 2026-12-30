# Prüfung der Oberfläche, 30.12.2026

Geprüft nach Design-Kritik, Design-Review (Heuristiken, Gestaltung nach `DESIGN.md`, Bewegung) und WCAG 2.1 AA. Grundlage: der Code und gerenderte Ansichten (Liste, Auswahl, Kontakt, Bearbeiten, Anrufe, Einstellungen, Import, erste Einrichtung), hell und dunkel, mit normaler und doppelter Schriftgröße. Kein Test mit TalkBack und keiner auf einem Gerät.

## Behoben

| Schwere | Ansicht | Mangel | Lösung |
|---|---|---|---|
| Hoch | Bearbeiten | Schließen und Zurück verwarfen Änderungen ohne Nachfrage | Rückfrage, sobald etwas geändert ist. Während des Speicherns bleibt die Ansicht offen |
| Hoch | Bearbeiten | Fehlermeldung stand oben im Formular, beim Speichern oft außerhalb des Bildes | Bleibt über dem Formular stehen |
| Hoch | SIM-Auswahl, Import, Einrichtung | Screenreader erfuhr nicht, welche Möglichkeit gewählt ist (4.1.2) | Rolle und Zustand gesetzt |
| Hoch | Einstellungen | Schalter „Name direkt in der Telefon-App“ ohne Namen (4.1.2) | Ganze Zeile ist der Schalter |
| Mittel | Alle | Fehlermeldungen wurden nicht vorgelesen (4.1.3) | Werden beim Erscheinen angesagt |
| Mittel | Bearbeiten, Anrufe, Einstellungen | Gleich lautende Knöpfe („Entfernen“, „Zurückrufen“, „Erlauben“) | Nennen, worauf sie sich beziehen |
| Mittel | Kontakt | Bei großer Schrift war „Sichtbar“ oder „Versteckt“ abgeschnitten (1.4.4) | Umbruch in zweite Zeile |
| Mittel | Bearbeiten, Import | Titel bei großer Schrift abgeschnitten (1.4.4) | Wächst nur so weit, wie Platz ist |
| Mittel | Import | Die Schritte der Anleitung liefen in einem Absatz zusammen | Ein Schritt pro Zeile |
| Mittel | Einstellungen | „Jedes Mal fragen“ ohne Bezug zur SIM | „SIM: Jedes Mal fragen“ |
| Klein | Einstellungen, Import | „1 Kontakte“ | Einzahl und Mehrzahl |
| Klein | Kontakt, Liste, Anrufe | Tippen und langes Drücken ohne Ansage der Handlung | Benannt |
| Klein | Anruffenster | 12 sp, kleiner als die kleinste Schrift in `DESIGN.md` | 14 sp |
| Klein | Liste | Initialen stießen bei großer Schrift an den Rand | Wachsen nur begrenzt mit |

## In Ordnung

- **Kontrast:** Text auf Hintergrund und Karten erreicht in allen vier Farbwelten mindestens 4,7:1.
- **Tippflächen:** Alle geprüften, voll sichtbaren Bedienelemente messen mindestens 48 dp und haben einen Namen.
- **Farbe nie allein:** Sichtbarkeit steht immer auch als Symbol und Wort da, verpasste Anrufe ebenso.
- **Bewegung:** Nur der Wechsel der Reiter ist bewegt und folgt dem Finger.

## Offen

- Bei doppelter Schriftgröße bleibt in den Feldern für Nummer und E-Mail wenig Platz neben Art und Entfernen. Der Text lässt sich im Feld schieben.
- Löschen wird bestätigt, lässt sich aber nicht rückgängig machen.
