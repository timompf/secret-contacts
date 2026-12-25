# Kontakt-App für Android mit Baïkal-Abgleich: Design

Stand: 2026-12-25. Status: zur Freigabe vorgelegt.

Kennzeichnung: **[T]** hat Timon so festgelegt. **[V]** ist ein Vorschlag bzw. eine Festlegung von Claude und darf korrigiert werden.

## 1. Absicht

Timon will auf seinem Android-Handy mehrere getrennte Kontaktbücher führen, von denen Dritt-Apps wie WhatsApp nur ausgewählte sehen. Alle Bücher liegen auf seinem eigenen Baïkal-Server (Unraid) und werden per CardDAV abgeglichen. **[T]**

Der Grund: Apps mit Kontakte-Berechtigung sollen nicht das ganze Adressbuch zu sehen bekommen. **[V, von Timon nicht widersprochen]**

## 2. Ziele, Nicht-Ziele, Anti-Ziele

**Ziele [T]**

- Abgleich mit Baïkal, in beide Richtungen (Anlegen, Ändern, Löschen in der App).
- Mehrere Kontaktbücher, jedes gehört zu genau einem Baïkal-Adressbuch.
- Pro Buch ein Schalter „für andere Apps sichtbar“.
- Versteckte Kontakte: Name bei eingehenden Anrufen, Anrufen und SMS aus der App heraus.
- Eigener Anrufverlauf in der App, der auch Namen versteckter Kontakte zeigt.
- Zwei SIM-Karten: Auswahl beim Anruf, optionale Standard-SIM pro Buch und pro Kontakt.
- Import vorhandener Kontakte aus einer Exportdatei (z. B. aus Google Kontakte) in ein gewähltes Buch.

**Nicht-Ziele [V]**

- Änderungen, die andere Apps (z. B. Google Kontakte) an sichtbaren Kontakten machen, gehen nicht zurück an Baïkal.
- Keine Gruppen, kein eigenes Wählfeld, keine eigene SMS-Ansicht, kein Ersatz der Telefon-App.
- Kein Play-Store-Vertrieb. Die App wird als APK installiert.
- Kein Abgleich von Kalendern oder Aufgaben.
- Die App legt auf Baïkal keine Adressbücher an, benennt keine um und löscht keine. Das geschieht in der Baïkal-Weboberfläche.

**Anti-Ziele**

- Ein versteckter Kontakt darf nie im Android-Kontaktspeicher landen, auch nicht kurzzeitig oder durch einen Fehler.
- Die App darf im Android-Kontaktspeicher nur Einträge ihres eigenen Kontos anfassen.
- Ein Abgleichfehler darf auf Baïkal keine Daten zerstören (keine Schreibzugriffe ohne Versionsprüfung).
- Zugangsdaten oder Serveradresse stehen nie im Repository. Das Repository ist öffentlich.

## 3. Rahmenbedingungen

- Gerät: OnePlus 10 Pro 5G, Android 15 (OxygenOS), Google-Kontakte-App. **[T]** Als Telefon-App wird Google Telefon angenommen, als SIMs zwei Karten. **[V]**
- Ausgangslage: Die Kontakte liegen heute im Google-Konto und sollen von dort wegziehen. **[T]**
- OxygenOS beendet Hintergrund-Apps strenger als reines Android. Abgleich und Anruferkennung müssen damit umgehen (Abschnitt 6.7).
- Baïkal ist nur im Heim-WLAN und über VPN erreichbar, nicht öffentlich. **[T]**
- Ob Baïkal per http oder https läuft und mit welchem Zertifikat, ist offen. Die App erlaubt beides und vertraut auch Zertifikaten, die der Nutzer auf dem Gerät installiert hat. **[V]**
- Android hat nur einen gemeinsamen Kontaktspeicher. Jede App mit Kontakte-Berechtigung sieht alles darin. Verstecken geht nur, indem die Kontakte gar nicht dort liegen.
- Repository: `timompf/secret-contacts` (öffentlich, zu Beginn leer). Gebaut wird über GitHub Actions. **[V]**

## 4. Wege

| Weg | Beschreibung | Abwägung |
|---|---|---|
| A | Nichts bauen: DAVx⁵ für das sichtbare Buch, OpenContacts für das versteckte | Kein Aufwand, aber zwei Apps ohne gemeinsame Liste, Baïkal-Abgleich in OpenContacts unbestätigt |
| B | Eigene App nur für versteckte Bücher, DAVx⁵ bleibt für das sichtbare | Weniger Aufwand und Risiko, aber kein Schalter pro Buch, zwei Apps für den Abgleich |
| **C** | **Eine App für alles, mit Schalter pro Buch** | Größter Aufwand, der Abgleich in den Android-Kontaktspeicher ist heikel. Dafür genau das gewünschte Verhalten in einer App |

**Gewählt: C. [T]** Claude hatte B empfohlen. Das Risiko von C wird dadurch begrenzt, dass der Android-Kontaktspeicher nur eine abgeleitete Einbahn-Kopie ist (Abschnitt 6.3).

## 5. Verhalten aus Sicht des Nutzers

### 5.1 Einrichtung

1. Baïkal-Adresse, Benutzer und Passwort eingeben.
2. Die App findet die Adressbücher und zeigt sie an.
3. Auswählen, welche abgeglichen werden. Jedes wird ein Kontaktbuch in der App.
4. Pro Buch: Schalter „für andere Apps sichtbar“ (Voreinstellung: aus), Standard-SIM (Voreinstellung: keine), Farbe/Name zur Anzeige.

Es gibt ein Baïkal-Konto pro Installation. **[V]** Mehrere Server sind nicht vorgesehen, das Datenmodell soll sie aber nicht verbauen.

### 5.1a Import und Umzug von Google

- **Import:** In den Einstellungen wählt man eine `.vcf`-Datei und ein Zielbuch. Die App zeigt die Anzahl der gefundenen Kontakte und legt sie nach Bestätigung im Buch an. Beim nächsten Abgleich gehen sie an Baïkal.
- Kontakte, die im Zielbuch schon vorhanden sind (gleiche UID, sonst gleicher Name und gleiche Nummern), werden übersprungen und gezählt. **[V]**
- Nach dem Import lassen sich Kontakte einzeln oder mehrere auf einmal in ein anderes Buch verschieben, um sichtbar und versteckt zu trennen. **[V]**
- **Umzug**, als Anleitung in der App und im Repository: 1. In Google Kontakte alles als `.vcf` exportieren. 2. In der App Baïkal einrichten und die Datei importieren. 3. Prüfen, dass alles in der App und auf Baïkal angekommen ist. 4. Erst dann die Kontakte-Synchronisierung des Google-Kontos abschalten bzw. die Kontakte dort löschen. Schritt 4 macht Timon selbst, die App löscht nichts im Google-Konto.
- Timons zweiter Vorschlag (Google direkt mit Baïkal abgleichen) entfällt, weil der Import denselben Zweck mit weniger Zwischenschritten erfüllt. **[V]**
- Kein Export aus der App. Die Daten liegen vollständig auf Baïkal. **[V]**

### 5.2 Hauptansicht

```
Kontakte | Anrufe              🔍  ⟳
[Alle] [Privat] [Versteckt 🔒]
A
  Anna Beispiel        📞 💬
  Arzt Dr. Muster 🔒   📞 💬
```

- Zwei Reiter: **Kontakte** und **Anrufe**.
- Kontakte: eine gemeinsame, alphabetische Liste über alle Bücher, Filter pro Buch, Suche über Name und Nummer. Versteckte Bücher sind mit einem Schloss markiert.
- Antippen öffnet den Kontakt. Dort: anrufen, SMS, bearbeiten, löschen, in ein anderes Buch verschieben.

### 5.3 Bearbeiten

- Felder: Name (Vor-/Nachname, Firma), Telefonnummern mit Typ, E-Mail-Adressen, Postadressen, Geburtstag, Notiz, Foto. **[V]**
- Beim Anlegen wird das Buch gewählt. Voreinstellung ist das aktuell gefilterte Buch.
- Felder, die die App nicht kennt, bleiben im Kontakt unverändert erhalten (Abschnitt 6.2).
- Bearbeiten geht auch ohne Verbindung. Die Änderung wird beim nächsten Abgleich übertragen.

### 5.4 Schalter „für andere Apps sichtbar“

- **An:** Die Kontakte des Buchs stehen zusätzlich im Android-Kontaktspeicher, unter einem eigenen Konto der App. Google Kontakte, Telefon, WhatsApp usw. sehen sie.
- **Aus:** Die App entfernt alle Kontakte dieses Buchs aus dem Android-Kontaktspeicher. In der App und auf Baïkal bleiben sie.
- Vor dem Einschalten erscheint ein Hinweis, dass danach alle Apps mit Kontakte-Berechtigung das Buch sehen.
- In Google Kontakte sind diese Einträge schreibgeschützt. Geändert wird in der App. **[V]**

### 5.5 Eingehende Anrufe

- Steht die Nummer in einem versteckten Buch, zeigt die App beim Klingeln ein kleines Fenster über der Telefon-App: Name, Buch, ggf. Foto. Es verschwindet, wenn der Anruf angenommen oder beendet wird, und lässt sich wegwischen.
- Für sichtbare Bücher zeigt die Telefon-App den Namen selbst. Die App blendet dann nichts ein.
- Die App blockiert oder verändert keine Anrufe.
- Danach wird auf dem Gerät getestet, ob der Name auch direkt in der Telefon-App erscheinen kann (Abschnitt 6.5, Stufe 7). Das ist ein Zusatz, keine Zusage.

### 5.6 Anrufverlauf

- Der Reiter **Anrufe** liest den Anrufverlauf des Handys und zeigt ihn mit Namen aus allen Büchern.
- Pro Eintrag: Name oder Nummer, Richtung (ein, aus, verpasst), Zeit, Dauer, verwendete SIM.
- Antippen ruft zurück, langes Drücken bietet „Kontakt öffnen“ bzw. „Als Kontakt anlegen“.
- Die App führt keinen eigenen Verlauf und löscht nichts im Verlauf des Handys. Sie ist eine Ansicht auf den Verlauf des Handys mit ergänzten Namen. **[V, von Timon am 2026-12-25 so bestätigt]**
- Die Telefon-App zeigt für versteckte Kontakte weiter nur die Nummer.

### 5.7 Anrufen, SMS, zwei SIM-Karten

- Anruf aus der App: Die App startet den Anruf direkt über die Telefonfunktion des Handys, die Telefon-App zeigt den laufenden Anruf.
- SIM-Wahl, in dieser Reihenfolge: SIM des Kontakts, sonst SIM des Buchs, sonst Nachfrage mit Auswahl. Langes Drücken auf den Anruf-Knopf öffnet die Auswahl immer.
- Die SIM-Zuordnung liegt nur auf dem Gerät und wird nicht abgeglichen. **[V]**
- Ist die zugeordnete SIM nicht mehr vorhanden, fragt die App nach.
- SMS: Die App öffnet die SMS-App des Handys mit der Nummer. Die SIM für SMS bestimmt die SMS-App.

### 5.8 Abgleich

- Automatisch im Hintergrund (etwa stündlich, wenn ein Netz da ist), beim Öffnen der App und per Knopf. **[V]**
- Ist Baïkal nicht erreichbar, bleibt die App still und versucht es später. Die Einstellungen zeigen Zeitpunkt und Ergebnis des letzten Abgleichs.
- Konflikt (Kontakt an beiden Stellen geändert): Baïkal gewinnt, die App zeigt einen Hinweis mit dem Namen des Kontakts. **[V, von Timon am 2026-12-25 so bestätigt]**
- Wurde ein Kontakt auf Baïkal gelöscht und lokal geändert: Löschung gewinnt, Hinweis. **[V]**

## 6. Technischer Aufbau [V]

Timon hat über Ergebnisse gesprochen, nicht über Technik. Alles in diesem Abschnitt ist Claudes Festlegung.

### 6.1 Grundlage

- Kotlin, Jetpack Compose (Material 3), ein Gradle-Modul `app`.
- minSdk 29 (Android 10), targetSdk 35 (Android 15).
- Room für die lokale Datenbank, WorkManager für den Hintergrund-Abgleich, OkHttp für CardDAV, ez-vcard zum Lesen und Schreiben von vCards, libphonenumber zum Normalisieren von Nummern.
- Oberfläche auf Deutsch, Texte in `strings.xml`.
- Paketname und App-Name wählt der Erbauer (Arbeitstitel „Secret Contacts“).

### 6.2 Datenhaltung

Die app-eigene Datenbank ist die einzige Quelle für alle Bücher, sichtbar oder versteckt.

- `AddressBook`: Server-URL der Sammlung, Anzeigename, Farbe, `visibleToOtherApps`, Standard-SIM, Sync-Token/CTag.
- `Contact`: Buch, UID, Server-Pfad, ETag, **vollständige vCard im Original**, Zustand (`SYNCED`, `DIRTY`, `NEW`, `DELETED`), optionale SIM, dazu abgeleitete Spalten für Liste und Suche (Anzeigename, Sortierschlüssel).
- `PhoneNumber`: Kontakt, Rohnummer, normalisierte Nummer (E.164, Region aus SIM/Netz) für die Zuordnung bei Anrufen und im Verlauf.

Die Original-vCard bleibt gespeichert. Beim Bearbeiten ändert die App nur die Felder, die sie kennt, alle anderen Eigenschaften bleiben erhalten. Neue Kontakte werden als vCard 3.0 geschrieben, bestehende behalten ihre Version.

Zugangsdaten liegen mit einem Schlüssel aus dem Android Keystore verschlüsselt im App-Speicher. `allowBackup` ist aus, damit versteckte Kontakte nicht in Geräte-Backups wandern. Die Datenbank selbst wird nicht zusätzlich verschlüsselt, die Geräteverschlüsselung gilt als ausreichend.

### 6.3 Abgleich mit Baïkal (CardDAV)

- Auffinden: `/.well-known/carddav`, dann `current-user-principal` und `addressbook-home-set`. Zusätzlich wird der übliche Baïkal-Pfad `/dav.php` probiert.
- Anmeldung: Basic und Digest. Baïkal nutzt je nach Einstellung eines von beiden.
- Änderungen holen: `sync-collection` (RFC 6578) mit Sync-Token. Fehlt das oder ist das Token ungültig: Liste aller ETags holen und vergleichen, geänderte per `addressbook-multiget` laden.
- Änderungen senden: `PUT` mit `If-Match: <ETag>` (neu: `If-None-Match: *`), `DELETE` mit `If-Match`. Antwort 412 bedeutet Konflikt, dann gilt Abschnitt 5.8.
- Reihenfolge je Buch: lokale Änderungen senden, dann Serveränderungen holen, dann Spiegel aktualisieren (6.4).
- Verschieben zwischen Büchern: im Zielbuch anlegen, nach Erfolg im Quellbuch löschen.
- http ist erlaubt (Heimnetz, VPN), https mit System- und Nutzer-Zertifikaten. Bei http zeigt die Einrichtung einen Hinweis.

### 6.4 Spiegel in den Android-Kontaktspeicher

- Die App legt ein eigenes Konto (eigener Kontotyp) an. Sichtbare Bücher werden als Kontakte dieses Kontos geschrieben, mit der UID als `SOURCE_ID`.
- Einbahnstraße: Datenbank → Android. Der Spiegel wird nie zurückgelesen. Das Konto ist als nicht bearbeitbar deklariert.
- Der Spiegel wird nach jedem Abgleich und nach jedem Umlegen des Schalters aus der Datenbank neu abgeglichen (fehlende anlegen, geänderte ersetzen, überzählige löschen). Dadurch repariert er sich selbst, falls ein Schritt abbricht.
- Alle Schreib- und Löschzugriffe sind auf den eigenen Kontotyp eingeschränkt.
- Ein Test stellt sicher, dass Kontakte aus Büchern mit `visibleToOtherApps = false` nie an den Spiegel übergeben werden.

### 6.5 Anruferkennung

- Stufe 1 (zugesagt): `CallScreeningService` mit der Rolle „Anrufer-ID und Spam“. Android ruft den Dienst bei eingehenden Anrufen auf, deren Nummer nicht im Android-Kontaktspeicher steht. Der Dienst lässt jeden Anruf unverändert durch, sucht die Nummer in der Datenbank und zeigt bei einem Treffer ein Overlay-Fenster (Berechtigung „Über anderen Apps einblenden“). Das Ende des Anrufs erkennt die App über den Telefonstatus.
- Stufe 2 (Versuch): ein `ContactsContract.Directory`-Provider, über den die Telefon-App Nummern bei der App nachschlagen kann, ohne dass die Kontakte im gemeinsamen Speicher liegen. Ob Google Telefon das auswertet, zeigt nur der Test auf dem Gerät. Wichtig: Andere Apps könnten ein solches Verzeichnis ebenfalls abfragen. Wird dieser Weg übernommen, dann nur als ausdrücklich einschaltbare Option mit Hinweis und nur für die Suche nach einer konkreten Nummer.

### 6.6 Anrufverlauf und SIM

- Verlauf: `CallLog.Calls` lesen (`READ_CALL_LOG`), Nummern normalisieren und gegen `PhoneNumber` abgleichen. SIM über `PHONE_ACCOUNT_ID`.
- SIM-Liste: `TelecomManager.getCallCapablePhoneAccounts()` (`READ_PHONE_STATE`).
- Anruf: `TelecomManager.placeCall()` mit `EXTRA_PHONE_ACCOUNT_HANDLE` (`CALL_PHONE`).
- Die SIM wird über die Kennung des Telefonkontos gespeichert, mit dem Anzeigenamen als Rückfall.

### 6.7 Berechtigungen

| Berechtigung | Wofür | Ohne sie |
|---|---|---|
| Kontakte lesen/schreiben, Konten | Spiegel sichtbarer Bücher | Schalter „sichtbar“ nicht nutzbar |
| Rolle Anrufer-ID, Overlay | Name bei eingehenden Anrufen | Kein Fenster beim Klingeln |
| Anrufliste lesen | Reiter „Anrufe“ | Reiter zeigt Erklärung statt Liste |
| Telefon (Anrufen, Telefonstatus) | Direktanruf, SIM-Wahl | Anruf über Wählfeld der Telefon-App |
| Benachrichtigungen | Hinweise zu Konflikten und Fehlern | Hinweise nur in der App |

Jede Berechtigung wird erst angefragt, wenn die zugehörige Funktion zum ersten Mal gebraucht wird. Android 15 kann bei von Hand installierten Apps einzelne Berechtigungen zunächst sperren („Eingeschränkte Einstellungen“). Die App erklärt in dem Fall den Weg zur Freigabe. Welche Berechtigungen das betrifft, wird auf dem Gerät geprüft.

OnePlus: Die App bittet bei der Einrichtung darum, sie von der Akku-Optimierung auszunehmen, und erklärt die OxygenOS-Einstellung dafür. Die Anruferkennung hängt nicht davon ab, dass die App im Hintergrund läuft, weil Android den Dienst bei jedem Anruf selbst startet. Der Hintergrund-Abgleich kann trotzdem verzögert sein, deshalb gleicht die App zusätzlich bei jedem Öffnen ab.

### 6.8 Bau und Auslieferung

- GitHub Actions baut bei jedem Push eine APK und hängt sie an den Lauf an. Markierte Versionen werden als Release veröffentlicht.
- Signatur: Ein fester Signierschlüssel liegt als Actions-Secret im Repository, damit Updates über die installierte App passen. Bis das Secret gesetzt ist, baut der Lauf eine Debug-APK. Die Schritte zum Anlegen des Secrets bekommt Timon als Anleitung.
- Tests im Lauf: Unit-Tests (vCard, Nummern, Abgleich-Logik, Spiegel-Regeln) und ein Abgleich-Test gegen einen Baïkal-Container. Anruferkennung, Overlay, SIM-Wahl und Spiegel testet Timon auf dem OnePlus 10 Pro anhand einer Prüfliste.

## 7. Stufen

Jede Stufe endet mit einer installierbaren APK.

1. Grundgerüst, Bau über GitHub Actions.
2. Einrichtung, Abgleich lesend, Kontaktliste mit Filter und Suche, Kontaktansicht mit Anruf und SMS.
3. Schalter „für andere Apps sichtbar“ mit Spiegel.
4. Name bei eingehenden Anrufen (Overlay).
5. Anrufverlauf, SIM-Wahl und Standard-SIM.
6. Bearbeiten, Anlegen, Löschen, Verschieben mit Abgleich in beide Richtungen, Import aus `.vcf` mit Umzugsanleitung.
7. Versuch: Name direkt in der Telefon-App.

## 8. Dem Erbauer überlassen

- Paketname, App-Name, Symbol, Farben, genaue Gestaltung der Bildschirme.
- Aufteilung in Klassen und Pakete, Wahl der Hilfsbibliotheken über die genannten hinaus.
- Genaues Abgleich-Intervall und Wiederholungsregeln.
- Aussehen und Position des Overlay-Fensters.
- Umgang mit seltenen vCard-Eigenheiten, solange unbekannte Felder erhalten bleiben.

## Nachtrag 2026-12-25: Sichtbarkeit pro Kontakt, Betrieb ohne Server, Sortierung

Wunsch von Timon nach dem ersten Gerätetest.

- **Sichtbarkeit pro Kontakt** [T]: Jeder Kontakt kann die Einstellung seines Buchs überschreiben. Drei Stufen [V]: „Wie das Buch“, „Immer sichtbar“, „Immer versteckt“. Gespeichert im vCard-Feld `X-SECRETCONTACTS-VISIBILITY` (`VISIBLE`/`HIDDEN`, fehlt = wie das Buch), geht also mit zum Server und übersteht eine Neuinstallation. Anruferkennung, Schloss-Symbol und Kopie in den Android-Kontaktspeicher richten sich nach der wirksamen Sichtbarkeit.
- **Betrieb ohne Server** [T]: Einrichtung bietet „Ohne Server nutzen“. Lokale Bücher (Adresse `local:…`) liegen nur auf dem Gerät, werden nie abgeglichen und lassen sich anlegen, umbenennen und löschen, auch neben Server-Büchern [V]. Jedes Buch lässt sich als `.vcf` sichern [V]. Ein Server kann später verbunden werden; Abmelden entfernt nur die Server-Bücher.
- **Sortierung** [T]: Nachname (Standard), Vorname, Firma, zuletzt hinzugefügt [V]. Die Wahl bleibt gespeichert.
- Datenbank Version 2 mit Migration; bestehende Kontakte werden beim ersten Start einmal neu indiziert.
