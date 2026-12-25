# DESIGN.md: Gestaltung der Oberfläche

Ausgangslage: Es gab noch keine Gestaltungssprache (Neuanfang). Alle Festlegungen hier stammen von Claude, auf Timons Auftrag „gut strukturierte und übersichtliche Oberfläche“.

## Leitbild

**Ruhiges, präzises Adressbuch.** Die App ist ein Werkzeug, das man dutzende Male am Tag kurz öffnet. Inhalt zuerst, keine Dekoration, jede Ansicht hat eine Hauptaufgabe.

| Eigenschaft | Bedeutet konkret |
|---|---|
| Ruhig | Helle, fast weiße Flächen, eine Akzentfarbe, keine Schatten außer bei schwebenden Elementen |
| Präzise | Festes 4/8-dp-Raster, einheitliche Zeilenhöhen, Ziffern in Tabellenform |
| Ehrlich | „Versteckt“ und „sichtbar“ sind immer durch Symbol **und** Text erkennbar, nie nur durch Farbe |

## Aufbau

- **Untere Leiste mit drei Zielen:** Kontakte, Anrufe, Einstellungen. Immer sichtbar auf den drei Hauptansichten.
- **Kontakte:** Suchfeld oben, darunter Filter-Chips (Alle, je Buch), dann alphabetische Liste mit Buchstaben-Überschriften. Schwebender Knopf „Neuer Kontakt“ unten rechts.
- **Kontakt:** Kopf mit großem Avatar, Name, Buch-Kennzeichen. Darunter eine Zeile Hauptaktionen (Anrufen, SMS). Dann Karten je Abschnitt: Telefon, E-Mail, Adresse, Weiteres. Bearbeiten, Verschieben, Löschen oben rechts.
- **Anrufe:** Liste nach Tagen gruppiert (Heute, Gestern, Datum). Pro Zeile Richtungssymbol, Name oder Nummer, Zeit, SIM-Kennzeichen.
- **Einstellungen:** Abschnitte Konto, Kontaktbücher, Anrufe, Import, Über. Kontaktbücher als Karten mit Schalter „Für andere Apps sichtbar“ und SIM-Auswahl.
- **Einrichtung:** Drei Schritte mit Fortschrittsanzeige: Server, Bücher wählen, Fertig.
- **Leere Zustände:** Symbol, ein Satz, ein Knopf für den nächsten Schritt.

## Farben

Feste Palette, hell und dunkel folgen dem System. Keine dynamischen Systemfarben, damit „versteckt“ überall gleich aussieht.

| Rolle | Hell | Dunkel | Verwendung |
|---|---|---|---|
| primary | `#0B6B66` | `#7FD6CE` | Hauptaktionen, aktive Navigation |
| onPrimary | `#FFFFFF` | `#003734` | |
| primaryContainer | `#CDEBE7` | `#00504C` | Gewählte Chips, schwebender Knopf |
| onPrimaryContainer | `#00201E` | `#CDEBE7` | |
| secondary | `#5B4FCF` | `#C5BFFF` | Kennzeichen „versteckt“ |
| onSecondary | `#FFFFFF` | `#2A2380` | |
| secondaryContainer | `#E4E0FF` | `#413A99` | Fläche des Kennzeichens „versteckt“ |
| onSecondaryContainer | `#17124D` | `#E4E0FF` | |
| background | `#FAFAF7` | `#101413` | |
| surface | `#FFFFFF` | `#171C1B` | Karten, Leisten |
| surfaceVariant | `#EEF1EE` | `#232928` | Suchfeld, Abschnittsflächen |
| onSurface | `#1A1C1B` | `#E1E3E1` | Text |
| onSurfaceVariant | `#5A605E` | `#A9B0AD` | Nebentext, Symbole |
| outline | `#C4C9C6` | `#3F4745` | Trennlinien, Kartenränder |
| error | `#B3261E` | `#F2B8B5` | Löschen, Fehler |

Text auf Fläche erreicht überall mindestens 4,5:1. Verpasste Anrufe nutzen `error` plus eigenes Symbol.

Avatare: Anfangsbuchstaben auf einer von sechs gedeckten Flächen, fest aus dem Namen abgeleitet. Kontaktbücher bekommen eine von acht wählbaren Farben als kleinen Punkt.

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

Systemschrift (Roboto), keine eingebetteten Schriften. Material-3-Skala mit diesen Rollen:

| Rolle | Größe / Zeilenhöhe | Verwendung |
|---|---|---|
| headlineSmall | 24 / 32 sp | Name im Kontakt |
| titleLarge | 22 / 28 sp | Titel der Ansicht |
| titleMedium | 16 / 24 sp, mittel | Kartentitel, Listenzeile Hauptzeile |
| bodyLarge | 16 / 24 sp | Feldwerte |
| bodyMedium | 14 / 20 sp | Nebenzeile, Erklärtexte |
| labelLarge | 14 / 20 sp, mittel | Knöpfe, Chips |
| labelSmall | 11 / 16 sp | Kennzeichen, Buchstaben-Überschrift |

## Maße

- Raster 4 dp. Seitenrand 16 dp, Abstand zwischen Karten 12 dp, Innenabstand Karte 16 dp.
- Listenzeile 64 dp hoch mit 40-dp-Avatar. Tippflächen mindestens 48 dp.
- Ecken: Karten 16 dp, Chips und Suchfeld voll gerundet, Kennzeichen 8 dp.
- Karten haben einen 1-dp-Rand in `outline` statt Schatten.

## Sprache

Deutsch, Du-Form, kurze Sätze. Knöpfe nennen die Handlung („Abgleichen“, „Importieren“). Fehlermeldungen sagen, was passiert ist und was man tun kann.
