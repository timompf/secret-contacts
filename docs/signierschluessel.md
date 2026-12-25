# Signierschlüssel für Updates

Android installiert ein Update nur über eine vorhandene App, wenn beide mit demselben Schlüssel signiert sind. Ohne hinterlegten Schlüssel baut GitHub nur eine Debug-APK, deren Schlüssel sich von Lauf zu Lauf ändern kann.

## Einmalig anlegen

Auf einem Rechner mit Java:

```bash
keytool -genkeypair -v -keystore release.jks -alias secretcontacts \
  -keyalg RSA -keysize 4096 -validity 10000
base64 -w0 release.jks > release.jks.base64
```

`release.jks` und das Passwort sicher aufbewahren. Geht der Schlüssel verloren, lassen sich keine Updates mehr über die installierte App einspielen.

## In GitHub hinterlegen

Im Repository unter **Settings → Secrets and variables → Actions → New repository secret** vier Secrets anlegen:

| Name | Inhalt |
|---|---|
| `KEYSTORE_BASE64` | Inhalt von `release.jks.base64` |
| `KEYSTORE_PASSWORD` | Passwort des Keystores |
| `KEY_ALIAS` | `secretcontacts` |
| `KEY_PASSWORD` | Passwort des Schlüssels (bei `keytool` meist dasselbe) |

Ab dem nächsten Lauf gibt es zusätzlich das Artefakt `secret-contacts-release`. Ein auf GitHub veröffentlichtes Release bekommt die signierte APK automatisch angehängt. Heißt sein Tag zum Beispiel `v1.2.3`, bestimmt er die Versionsnummer, sonst gilt die aus `app/build.gradle.kts`.

**Neue Version veröffentlichen:** `versionName` in `app/build.gradle.kts` erhöhen und den Text dazu als `docs/releases/<Version>.md` anlegen. Liegt beides in `main`, legt der Bau das Release `v<Version>` mit der signierten APK selbst an.
