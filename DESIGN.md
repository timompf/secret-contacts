# DESIGN.md: Gestaltung der Oberfläche

Von Timon am 25.12.2026 aus drei Entwürfen gewählt: „Hell sichtbar, dunkel versteckt“. [Entwürfe ansehen](https://claude.ai/artifact/LiYbrAJuHcUX6QzCUEUEtP) (nur mit Zugriff).

## Leitbild

**Zwei Seiten einer Kartei.** Was andere Apps sehen dürfen, liegt auf der hellen Seite. Was versteckt ist, liegt auf der dunklen. Die Farbe der Fläche beantwortet die wichtigste Frage der App, bevor man liest.

| Eigenschaft | Bedeutet konkret |
|---|---|
| Eindeutig | Dunkel heißt versteckt, überall: Liste, Kontakt, Anrufe, Einstellungen, Anruffenster |
| Ehrlich | Sichtbarkeit steht immer auch als Symbol **und** Wort da, nie nur als Farbe |
| Ruhig | Flache Flächen ohne Schatten, eine Akzentfarbe für die eine Hauptaktion |

## Welten

`World(hidden)` in `ui/theme/Theme.kt` setzt die passenden Farben. Bausteine lesen nur `MaterialTheme.colorScheme` und passen dadurch in beide Welten. Neue Ansichten legen Inhalte eines Kontakts oder Buchs immer in dessen Welt. Neutrale Ansichten (Anrufe, Einstellungen, Import, Einrichtung) nutzen die helle Welt als Grund.

Maßgeblich ist die **wirksame** Sichtbarkeit (`Visibility.effective`). Weicht ein Kontakt von seinem Buch ab, bleibt er in dessen Reiter und trägt dort „Sichtbar“ oder „Versteckt“ unter dem Namen.

## Aufbau

- **Untere Leiste:** Kontakte, Anrufe, Einstellungen. Folgt in der Kontaktliste der Welt des Buchs.
- **Kontakte:** Suche oben, darunter die Bücher als Karteireiter, sichtbare zuerst. Der gewählte Reiter geht mit einer Rundung in die Seite über, die anderen liegen als eigene Karten mit 8 dp Abstand darüber. Zwei Bücher teilen sich die Breite, ab drei lassen sich die Reiter schieben. Seitliches Wischen über die Liste blättert zum Nachbarbuch, außer während einer Auswahl. Dabei hängt alles am Finger: Der alte Reiter löst sich von der Seite, der neue wächst hinein, die Reihe schiebt sich mit, Suchfeld und untere Leiste sind an der Kante der Seite in hell und dunkel geteilt. Nichts springt um. Die Suche geht über alle Bücher, Treffer liegen als Zeilen in ihrer Welt auf neutralem Grund. Favoriten stehen oben im Buch, mit einem Stern an der Stelle des Buchstabens. Schwebender Knopf „Neu in …“ nennt das Buch.
- **Kontakt:** Avatar, Name und Buch oben, drei große Aktionen, dann Zeilen mit Haarlinien. Bei mehreren Nummern hat jede ein SIM-Symbol, gefüllt, sobald sie eine eigene SIM hat, die dann auch in der zweiten Zeile steht. Die SIM des Kontakts folgt direkt unter den Nummern, der Stern für Favoriten in der oberen Leiste. Unten eine Fläche in der Gegenwelt: „Wer sieht diesen Kontakt?“ mit drei Möglichkeiten. Sichtbar machen wird immer bestätigt.
- **Bearbeiten:** Reiter wie in der Liste. Ein anderer Reiter verschiebt den Kontakt beim Speichern.
- **Anrufe:** Nach Tagen gruppiert, jede Zeile in der Welt des Kontakts. Unbekannte Nummern haben einen Knopf zum Anlegen.
- **Einstellungen:** Jedes Buch als Karte in seiner Welt, darunter Zeilen. „Konto und Adressbücher“ und „Anrufer mit Namen anzeigen“ klappen auf, letzteres von selbst, solange Berechtigungen fehlen.
- **Doppelte Kontakte:** Eine Karte pro Gruppe, darin jeder Eintrag als Streifen in seiner Welt und der Grund als letzte Zeile. Sichere und mögliche Treffer sind getrennt. Der Vergleich zeigt erst die Einträge, dann das Ergebnis in der Welt, zu der es gehören wird, darunter die Hauptaktion. War ein Eintrag versteckt, ist auch das Ergebnis versteckt, und das steht dort als Satz.
- **Einrichtung:** Beginnt mit beiden Welten nebeneinander, dann drei Schritte.
- **Leere Zustände:** Symbol, ein Satz, ein Knopf für den nächsten Schritt.

## Farben

Feste Palette, hell und dunkel folgen dem System. Auch im dunklen Systemdesign ist die sichtbare Welt deutlich heller als die versteckte.

| Rolle | Sichtbar | Versteckt | Sichtbar, dunkles System | Versteckt, dunkles System |
|---|---|---|---|---|
| background | `#EAF3F0` | `#0E2B2A` | `#28514D` | `#0B1A19` |
| surface (Karten, Felder, Leiste) | `#FFFFFF` | `#1A3B39` | `#386560` | `#172B29` |
| outlineVariant (Linien) | `#C3D6D1` | `#2B4B49` | `#426864` | `#263B39` |
| onSurface (Text) | `#0E2B2A` | `#EAF3F0` | `#F0F7F5` | `#E3EDEA` |
| onSurfaceVariant (Nebentext) | `#445E5B` | `#A6C2BD` | `#D3E4E0` | `#9DB5B0` |
| primary (Text-Knöpfe) | `#0E2B2A` | `#FF8A66` | `#F0F7F5` | `#FF8A66` |
| error | `#A3261C` | `#FFD0C4` | `#FFD0C4` | `#FFD0C4` |

- **Rahmen** hinter den Reitern: `#BFD6CF`, im dunklen System `#050D0C`.
- **Koralle** `#FF8A66` mit Text `#2B0F06` (`primaryContainer`) ist die Fläche der Hauptaktion und des eingeschalteten Schalters. Als Textfarbe nur auf den beiden dunklen Gründen, sonst reicht der Kontrast nicht.
- Text auf Fläche erreicht mindestens 4,5:1.
- Avatare: Anfangsbuchstaben auf `surface`, ohne eigene Farben.

## App-Symbol

**Person, halb sichtbar und halb versteckt.** Ein gerader Schnitt teilt Kopf und Schultern in zwei Hälften: links der Kontakt, den andere Apps sehen, rechts der versteckte.

| Teil | Farbe |
|---|---|
| Hintergrund | `#FFC93C` |
| Sichtbare Hälfte (links) | `#1F1B16` |
| Versteckte Hälfte (rechts) | `#A8620A` |

- Sonnengelb ist nur die Farbe des Symbols, von Timon gewählt. Die Oberfläche bleibt bei der Palette oben.
- Flach, gerade Schnittkanten, ohne Verlauf und Schatten.
- Der Spalt zwischen den Hälften ist ausgespart, damit dieselbe Datei auch als einfarbiges Symbol (Android 13+) funktioniert.
- Alle Teile liegen im sicheren Bereich (66 dp Durchmesser), also in jeder Symbolform vollständig sichtbar.
- Das Benachrichtigungssymbol nutzt dieselbe Form einfarbig in 24 dp.

## Schrift

**Instrument Sans**, eingebettet in den Schnitten 400, 500, 600 und 700 (SIL Open Font License, Text in `app/src/main/assets/licenses/`).

| Rolle | Größe / Zeilenhöhe | Schnitt | Verwendung |
|---|---|---|---|
| headlineMedium | 32 / 38 sp | 700 | Titel der Ansicht, Name im Kontakt |
| titleLarge | 21 / 26 sp | 700 | Buch in den Einstellungen, Titel beim Bearbeiten |
| titleMedium | 17 / 22 sp | 600 | Zeilen, Feldwerte, Reiter |
| titleSmall | 15 / 20 sp | 700 | Tage, Buchstaben, Abschnitte |
| bodyLarge | 16 / 24 sp | 400 | Fließtext, Suche |
| bodyMedium | 14 / 20 sp | 400 | Nebenzeile, Erklärtexte |
| labelLarge | 15 / 20 sp | 700 | Knöpfe |
| labelSmall | 13 / 16 sp | 500 | Zweite Zeile im Reiter |

In der Liste steht der Name in 18 / 24 sp, der Nachname fett.

## Maße

- Raster 4 dp. Seitenrand 20 dp für Zeilen, 8 dp für Karten.
- Listenzeile mindestens 60 dp mit 42-dp-Avatar. Tippflächen mindestens 48 dp.
- Ecken: Reiter und Aktionen 22 dp, Felder und Zeilenkarten 18 dp, Buchkarten 26 dp, Fläche der Gegenwelt 28 dp, Knöpfe und Suche voll gerundet.
- Ab 1,5-facher Schriftgröße stehen Bedienelemente unter dem Text statt daneben, wo er sonst zu schmal würde.
- Symbole: Material Symbols, Umriss-Variante.

## Sprache

Deutsch, Du-Form, kurze Sätze. Knöpfe nennen die Handlung („Abgleichen“, „Importieren“). Fehlermeldungen sagen, was passiert ist und was man tun kann.
