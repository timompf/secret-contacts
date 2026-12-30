# Doppelte Kontakte Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task.

**Goal:** Doppelte Kontakte finden, vergleichen und auf Wunsch zusammenführen.

**Architecture:** Erkennung und Zusammenführen als reine Funktionen in `core`, geprüft mit JUnit. Das Repository hält die Vergleichsschlüssel je Kontakt im Speicher und führt in einer Transaktion zusammen. Zwei neue Ansichten in `app/ui/duplicates`.

**Tech Stack:** Kotlin, ez-vcard, Room, Compose Material 3

**Spec:** `docs/superpowers/specs/2026-12-30-doppelte-kontakte-design.md`

## Global Constraints

- Keine neue Datenbankversion. Ausgeblendete Paare liegen in `Prefs`.
- Farben, Maße und Bausteine nach `DESIGN.md`, Tippflächen mindestens 48 dp, Texte Deutsch in `strings.xml`.
- Ein versteckter Kontakt wird durch Zusammenführen nie sichtbar.

## Review Focus

- Familie mit gemeinsamem Festnetz: höchstens „Vielleicht“, ein echter Doppelter darin bleibt „Sehr wahrscheinlich“.
- Derselbe Kontakt mit gleicher UID in zwei Büchern: wird gefunden und lässt sich ausblenden.
- Kontakt ändert sich während des Vergleichs: kein Zusammenführen mit altem Stand.
- Unbekannte Felder und beschriftete Nummern (`item1.X-ABLabel`) aus beiden Karten: bleiben richtig zugeordnet.
- Tausende Kontakte: Erkennung bleibt unter einer Sekunde.

### Task 1: Erkennung

**Files:** Create `core/.../duplicates/DuplicateFinder.kt`, Test `core/.../duplicates/DuplicateFinderTest.kt`

**Produces:** `DuplicateFinder.keys(id: Long, data: ContactData, region: String): DuplicateKeys`, `groups(contacts: List<DuplicateKeys>, dismissed: Set<String>): List<DuplicateGroup>`, `matches(candidate: DuplicateKeys, others: List<DuplicateKeys>): List<DuplicateMatch>`, `pairKey(a: String, b: String): String`

- [x] Tests für jede Regel aus der Spec und die Punkte 1, 2 und 5 oben. Fehlschlag ansehen, umsetzen, `:core:test` grün.

### Task 2: Zusammenführen

**Files:** Create `core/.../duplicates/ContactMerger.kt`, Modify `VCardMapper.kt`, `ContactData.kt`, Test `ContactMergerTest.kt`

**Produces:** `ContactMerger.merge(contacts: List<ContactData>, nameFrom: Int, region: String): ContactData` (der erste ist der behaltene), `VCardMapper.merge(data: ContactData, original: String, others: List<String>): String`, `Visibility.merged(keptVisibility: String?, bookVisible: Boolean, members: List<Pair<String?, Boolean>>): String?`

- [x] Tests: Werte einmal, Firma und Geburtstag in der Notiz, unbekannte Felder, Gruppen, Sichtbarkeit in allen Kombinationen.

### Task 3: Repository

**Files:** Modify `ContactRepository.kt`, `Daos.kt`, `Entities.kt`, `Prefs.kt`

**Produces:** `duplicates: Flow<List<DuplicateGroup>>`, `duplicatesOf(data: ContactData): List<LoadedContact>`, `similarCount(cards: List<ParsedCard>): Int`, `mergeContacts(kept: LoadedContact, others: List<LoadedContact>, nameFrom: Long): Long?` (null, wenn sich etwas geändert hat), `dismissDuplicates(uids: List<String>)`, `restoreDismissed()`

- [x] Umsetzen, mit Robolectric in einer Kopie prüfen: SIM, Sichtbarkeit, Löschen, geänderter Stand, Ausblenden.

### Task 4: Oberfläche

**Files:** Create `ui/duplicates/DuplicatesScreen.kt`, `ui/duplicates/DuplicateReviewScreen.kt`; Modify `AppNav.kt`, `SettingsScreen.kt`, `ContactDetailScreen.kt`, `ContactEditScreen.kt`, `ImportScreen.kt`, `strings.xml`, `DESIGN.md`, `README.md`, `docs/pruefliste-geraet.md`

- [x] Ansichten und Einstiege bauen, in hell, dunkel und doppelter Schrift rendern.

### Task 5: Prüfung der gesamten Oberfläche

- [x] Design-Kritik, Design-Review und Barrierefreiheit über alle Ansichten, Ergebnis in `docs/`, Mängel beheben.
