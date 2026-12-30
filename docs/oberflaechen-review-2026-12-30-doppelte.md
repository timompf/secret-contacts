# Prüfung der Oberfläche mit „Doppelte Kontakte“, 30.12.2026

Geprüft nach Design-Kritik, Design-Review (Heuristiken, Gestaltung nach `DESIGN.md`, Bewegung) und WCAG 2.1 AA. Grundlage: der Code und gerenderte Ansichten der ganzen App, hell und dunkel, mit normaler und doppelter Schriftgröße (360 dp breit). Kein Test mit TalkBack und keiner auf einem Gerät. Setzt auf [die vorige Prüfung](oberflaechen-review-2026-12-30.md) auf.

## Behoben

| Schwere | Ansicht | Mangel | Lösung |
|---|---|---|---|
| Hoch | Vergleich | Wurde das Zusammenführen abgelehnt, stand die Meldung oben außerhalb des Bildes | Steht direkt über dem Knopf |
| Hoch | Bearbeiten | Bei falschem Geburtstag war das Feld selbst nicht als fehlerhaft erkennbar (3.3.1) | Roter Rahmen, Screenreader nennt den Fehler am Feld, beides verschwindet beim Ändern |
| Mittel | Bearbeiten | Bei großer Schrift blieb neben Art und Entfernen kaum Platz für Nummer und E-Mail (1.4.4, offen aus der vorigen Prüfung) | Art und Entfernen stehen dann unter dem Feld |
| Mittel | Anrufe | Bei großer Schrift waren unbekannte Nummern und die Dauer abgeschnitten (1.4.4) | Umbruch |
| Mittel | Einstellungen | Bei großer Schrift drückte „Erlauben“ den Text der Berechtigung zusammen | Knopf steht dann darunter |
| Mittel | Doppelte Kontakte | Gleichnamige Einträge ließen sich in der Übersicht nicht unterscheiden | Firma steht dabei |
| Mittel | Löschen | „Auch auf dem Server“ stimmte nicht für Bücher ohne Server, und dass es endgültig ist, fehlte | Neuer Text nennt beides |
| Mittel | Vergleich | „Wähle mindestens zwei Einträge aus“ wurde nicht vorgelesen (4.1.3) | Wird angesagt |
| Klein | Vergleich | Einträge ohne Auswahl wurden in Einzelteilen vorgelesen | Ein Element pro Eintrag |
| Klein | Bearbeiten | Titel bei großer Schrift abgeschnitten | Zwei Zeilen |
| Klein | Import | Einleitung versprach den Weg zum Server auch ohne Server | Text angepasst |

## In Ordnung

- **Hierarchie:** Übersicht trennt sichere von möglichen Treffern, der Vergleich hat eine Hauptaktion, und das Ergebnis steht direkt darüber.
- **Sichtbarkeit:** Welt, Symbol und Wort stehen an jedem Eintrag und am Ergebnis. Wird ein sichtbarer Eintrag versteckt, sagt es ein eigener Satz.
- **Kontrast:** Die neuen Ansichten nutzen nur die geprüften Farbpaare aus `DESIGN.md`.
- **Tippflächen:** Alle geprüften, voll sichtbaren Bedienelemente messen mindestens 48 dp und haben einen Namen.
- **Bewegung:** Die neuen Ansichten bringen keine eigene Bewegung mit.

## Offen

- Zusammenführen und Löschen lassen sich nicht rückgängig machen. Die Vorschau ist die Bestätigung.
- Bei doppelter Schriftgröße brechen in den Einstellungen lange Wörter wie „Kontakte-Berechtigung“ ohne Trennstrich um, und der Hinweis im Suchfeld ist gekürzt.
- TalkBack und Bedienung auf dem Gerät sind ungeprüft, siehe `pruefliste-geraet.md`.
