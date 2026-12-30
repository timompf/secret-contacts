# Favoriten und SIM pro Nummer: Entwurf

**Wunsch (Timon, 30.12.2026):** Favoriten anlegen. Für einzelne Kontakte die SIM zum Anrufen ändern. Bei Kontakten mit mehreren Nummern optional jeder Nummer eine SIM hinterlegen.

## Verhalten

- **Favoriten:** Stern im Kontakt und in der Mehrfachauswahl. Favoriten stehen oben in ihrem Buch, mit Stern statt Buchstabe, in der gewählten Sortierung. Die Suche ändert ihre Reihenfolge nicht. Gespeichert in der vCard (`X-SECRETCONTACTS-FAVORITE:1`), also mit abgeglichen. Sichtbare Favoriten sind auch im Android-Kontaktspeicher markiert.
- **SIM pro Kontakt:** Zeile direkt unter den Nummern. Ohne Telefon-Berechtigung bietet sie auf Handys mit zwei SIM-Plätzen an, diese zu erteilen.
- **SIM pro Nummer:** Nur bei mindestens zwei Nummern und zwei SIM-Karten. Jede Nummer hat ein SIM-Symbol, das die Auswahl öffnet. Eine gewählte SIM steht in der zweiten Zeile („Arbeit, über o2“). „Wie beim Kontakt“ entfernt sie.
- **Reihenfolge:** Nummer, dann Kontakt, dann Buch, sonst fragen. Ist die gewählte Karte nicht im Handy, fragt die App, statt still eine andere zu nehmen.
- **Gilt** im Kontakt, in der Liste und im Anrufverlauf. Langes Drücken fragt weiterhin immer.

## Grenzen

- Die SIM bleibt nur auf diesem Gerät: Android vergibt die Kennungen pro Gerät.
- Die Wahl hängt an der Nummer, nicht an ihrer Schreibweise oder Position. Wird die Ziffernfolge geändert, gilt wieder die SIM des Kontakts.
- Anrufe aus der Telefon-App beachten die Einstellung nicht.

## Wege

| Weg | Vorteil | Nachteil |
|---|---|---|
| **Eigene Tabelle, Schlüssel Kontakt + Nummer (gewählt)** | Übersteht Abgleich und Neuaufbau der Suchspalten | Eine Tabelle mehr |
| Spalte an der vorhandenen Nummerntabelle | Keine neue Tabelle | Die Zeilen werden bei jeder Änderung neu geschrieben, die Wahl ginge verloren |
| In der vCard | Übersteht Neuinstallation | Kennungen gelten auf keinem anderen Gerät, landen aber auf dem Server |
