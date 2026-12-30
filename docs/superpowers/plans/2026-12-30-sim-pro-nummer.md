# SIM pro Nummer Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task.

**Goal:** Jeder Nummer eines Kontakts optional eine eigene SIM geben.

**Architecture:** Neue Tabelle `number_sims`, Auflösung in `SimResolver`, Auswahl in den Nummernzeilen des Kontakts.

**Tech Stack:** Kotlin, Room, Compose Material 3

**Spec:** `docs/superpowers/specs/2026-12-30-favoriten-und-sim-design.md`

## Global Constraints

- Datenbankversion 3 ist noch nicht veröffentlicht, die Tabelle kommt in `MIGRATION_2_3`.
- Farben, Maße und Bausteine nach `DESIGN.md`, Tippflächen mindestens 48 dp, Texte Deutsch in `strings.xml`.

## Review Focus

- Kontakt in ein anderes Buch verschieben: Die SIM pro Nummer bleibt.
- Kontakt bearbeiten oder vom Server aktualisieren: Die SIM pro Nummer bleibt.
- Gewählte Karte entfernt: Die App fragt und zeigt das an.
- Zwei Karten mit gleichem Namen: Die Auswahl unterscheidet sie.
- Update von Version 2 mit vorhandenen Daten: Nichts geht verloren.

### Task 1: Auflösung

**Files:** `core/.../sim/SimResolver.kt`, Test `ImportMirrorSimTest.kt`

**Produces:** `SimResolver.resolve(numberSim: String?, contactSim: String?, bookSim: String?, available: List<String>): String?`

- [x] Test `numberSimWinsOverContactAndBook`: Nummer vor Kontakt vor Buch; entfernte Karte der Nummer ergibt null; eine einzige Karte gewinnt immer. Fehlschlag ansehen, umsetzen, `:core:test` grün.

### Task 2: Speichern und Anrufen

**Files:** `data/db/*`, `data/ContactRepository.kt`, `ui/common/Caller.kt`, `ui/contacts/ContactListScreen.kt`, `ui/calls/CallLogScreen.kt`

**Produces:** `ContactRepository.setNumberSim(contactId: Long, number: String, sim: String?)`, `observeNumberSims(contactId: Long): Flow<Map<String, String>>` (Schlüssel aus `matchKey`), `LoadedContact.numberSims`, `NumberOwner.numberSim`, `Caller.call(number, numberSim, contactSim, bookSim, forcePicker)`

- [x] Tabelle, Migration, Repository; `move` übernimmt die Einträge; Liste und Verlauf übergeben die SIM der Nummer.

### Task 3: Oberfläche

**Files:** `ui/contacts/ContactDetailScreen.kt`, `strings.xml`, `DESIGN.md`, `README.md`, `docs/pruefliste-geraet.md`

- [x] SIM-Symbol pro Nummer, zweite Zeile mit der Wahl, Auswahl mit „Wie beim Kontakt“.
- [x] Mit Robolectric in einer Kopie prüfen: Auswahl, Verschieben, Bearbeiten, Migration, Ansichten.
