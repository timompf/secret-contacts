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
- **Kontakte:** Suche oben, darunter die Bücher als Karteireiter, sichtbare zuerst. Zwei Bücher teilen sich die Breite, ab drei lassen sich die Reiter schieben. Die Suche geht über alle Bücher, Treffer liegen als Zeilen in ihrer Welt auf neutralem Grund. Schwebender Knopf „Neu in …“ nennt das Buch.
- **Kontakt:** Avatar, Name und Buch oben, drei große Aktionen, dann Zeilen mit Haarlinien. Unten eine Fläche in der Gegenwelt: „Wer sieht diesen Kontakt?“ mit drei Möglichkeiten. Sichtbar machen wird immer bestätigt.
- **Bearbeiten:** Reiter wie in der Liste. Ein anderer Reiter verschiebt den Kontakt beim Speichern.
- **Anrufe:** Nach Tagen gruppiert, jede Zeile in der Welt des Kontakts. Unbekannte Nummern haben einen Knopf zum Anlegen.
- **Einstellungen:** Jedes Buch als Karte in seiner Welt, darunter Zeilen. „Konto und Adressbücher“ und „Anrufer mit Namen anzeigen“ klappen auf, letzteres von selbst, solange Berechtigungen fehlen.
- **Einrichtung:** Beginnt mit beiden Welten nebeneinander, dann drei Schritte.
- **Leere Zustände:** Symbol, ein Satz, ein Knopf für den nächsten Schritt.

## Farben

Feste Palette, hell und dunkel folgen dem System. Auch im dunklen Systemdesign ist die sichtbare Welt deutlich heller als die versteckte.

| Rolle | Sichtbar | Versteckt | Sichtbar, dunkles System | Versteckt, dunkles System |
|---|---|---|---|---|
| background | `#EAF3F0` | `#0E2B2A` | `#28514D` | `#0B1A19` |
| surface (Karten, Felder, Leiste) | `#FFFFFF` | `#1A3B39` | `#386560` | `#172B29` |
| outlineVariant (Linien) | `#C3D6D1` | `#2B4B49` | `#456C68` | `#263B39` |
| onSurface (Text) | `#0E2B2A` | `#EAF3F0` | `#F0F7F5` | `#E3EDEA` |
| onSurfaceVariant (Nebentext) | `#46605D` | `#A6C2BD` | `#D3E4E0` | `#9DB5B0` |
| primary (Text-Knöpfe) | `#0E2B2A` | `#FF8A66` | `#F0F7F5` | `#FF8A66` |
| error | `#A3261C` | `#FFC2B3` | `#FFC2B3` | `#FFC2B3` |

- **Rahmen** hinter den Reitern: `#BFD6CF`, im dunklen System `#050D0C`.
- **Koralle** `#FF8A66` mit Text `#2B0F06` (`primaryContainer`) ist die Fläche der Hauptaktion und des eingeschalteten Schalters. Als Textfarbe nur auf den beiden dunklen Gründen, sonst reicht der Kontrast nicht.
- Text auf Fläche erreicht mindestens 4,5:1.
- Avatare: Anfangsbuchstaben auf `surface`, ohne eigene Farben.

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
- Symbole: Material Symbols, Umriss-Variante.

## Sprache

Deutsch, Du-Form, kurze Sätze. Knöpfe nennen die Handlung („Abgleichen“, „Importieren“). Fehlermeldungen sagen, was passiert ist und was man tun kann.
