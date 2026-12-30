# Secret Contacts

Kontakte-App für Android, die mehrere Adressbücher per CardDAV mit einem eigenen Baïkal-Server abgleicht. Pro Buch legst du fest, ob andere Apps es sehen dürfen. Versteckte Bücher liegen nur in der App und nie im Android-Kontaktspeicher.

## Was die App kann

- Abgleich mit Baïkal in beide Richtungen, automatisch im Hintergrund, beim Öffnen und per Knopf
- Beliebig viele Kontaktbücher, jedes gehört zu einem Adressbuch auf dem Server
- Schalter „Für andere Apps sichtbar“ pro Buch
- Name beim Klingeln auch für versteckte Kontakte (eigenes Fenster über der Telefon-App)
- Anrufverlauf mit Namen aus allen Büchern
- Anrufen und SMS aus der App, bei zwei SIM-Karten mit Auswahl und Standard-SIM pro Buch, Kontakt oder einzelner Nummer
- Favoriten: Stern im Kontakt, sie stehen oben im jeweiligen Buch und werden mit abgeglichen
- Doppelte Kontakte finden, vergleichen und zusammenführen, auch über Bücher hinweg. Hinweis beim Anlegen und beim Import. Ohne Bestätigung wird nichts geändert
- Import aus `.vcf`-Dateien, zum Beispiel aus Google Kontakte

Bewusst nicht dabei: Gruppen, eigenes Wählfeld, eigene SMS-Ansicht. Änderungen, die andere Apps an sichtbaren Kontakten machen, gehen nicht zurück an den Server. Sichtbare Kontakte sind in anderen Apps schreibgeschützt und werden in dieser App bearbeitet.

## Installieren

1. Unter [Releases](https://github.com/timompf/secret-contacts/releases/latest) die Datei `secret-contacts.apk` auf das Handy laden.
2. Die APK öffnen und die Installation aus dieser Quelle erlauben.

Den jeweils neuesten Stand von `main` gibt es dort als Vorabversion „Aktueller Stand“.

Die Debug-APK und die signierte APK haben unterschiedliche Signaturen. Wer von der einen auf die andere wechselt, muss die App einmal deinstallieren und neu einrichten. Die Kontakte liegen auf dem Server und kommen beim Abgleich zurück.

## Einrichten

1. Adresse von Baïkal eingeben, zum Beispiel `http://192.168.1.10/baikal/dav.php`, dazu Benutzername und Passwort.
2. Die Adressbücher auswählen, die abgeglichen werden sollen. Adressbücher legst du in der Baïkal-Weboberfläche an.
3. In den **Einstellungen** pro Buch festlegen, ob es für andere Apps sichtbar ist.
4. In den **Einstellungen** unter **Anrufe** die vier Punkte erlauben. Die Anleitung für das OnePlus steht in [docs/pruefliste-geraet.md](docs/pruefliste-geraet.md).

Umzug der bisherigen Kontakte: [docs/umzug-von-google.md](docs/umzug-von-google.md).

## Sicherheit

- Serveradresse und Zugangsdaten stehen nur auf dem Gerät. Das Passwort ist mit einem Schlüssel aus dem Android Keystore verschlüsselt.
- Die App ist von Geräte-Backups ausgeschlossen.
- Im Android-Kontaktspeicher fasst die App nur Einträge ihres eigenen Kontos an.
- Jede Änderung auf dem Server wird mit Versionsprüfung geschrieben. Wurde ein Kontakt gleichzeitig an beiden Stellen geändert, gilt die Version des Servers, und die App meldet den Namen.

## Entwicklung

- `core`: reines Kotlin ohne Android (vCard, Telefonnummern, CardDAV, Abgleich, Import). Tests: `./gradlew :core:test`
- `app`: Android-App (Room, Compose, WorkManager). Bau: `./gradlew :app:assembleDebug`
- Ohne Android SDK wird nur `core` gebaut.
- Entwurf und Plan: [docs/superpowers/specs](docs/superpowers/specs), [docs/superpowers/plans](docs/superpowers/plans), Gestaltung: [DESIGN.md](DESIGN.md)
