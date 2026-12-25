# Kontakt-App Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Android contacts app that syncs several address books with Baïkal (CardDAV), keeps hidden books out of the Android contact store, shows caller names, a call history and supports dual SIM.

**Architecture:** Two Gradle modules. `core` is pure Kotlin/JVM and holds everything that can be tested without Android: vCard mapping, phone matching, CardDAV client, sync engine, import, mirror planning, SIM resolution. `app` is the Android module: Room store, Compose UI, WorkManager, contact-store mirror, call screening, call log. The app database is the single source of truth, the Android contact store is a one-way derived copy.

**Tech Stack:** Kotlin 2.0.21, AGP 8.7.3, Gradle 8.14.3, Compose BOM 2024.12.01 (Material 3), Room 2.6.1 (KSP), WorkManager 2.10.0, OkHttp 4.12.0 + MockWebServer, ez-vcard 0.12.1, libphonenumber 8.13.52, JUnit 4.

**Spec:** `docs/superpowers/specs/2026-12-25-kontakt-app-design.md`, UI rules in `DESIGN.md`.

Deviation from spec 6.1: two modules instead of one, so the sync logic can be unit-tested on a plain JVM (the build machine has no Android SDK, CI has).

## Global Constraints

- minSdk 29, targetSdk 35, compileSdk 35. Package `de.timompf.secretcontacts`, app name „Secret Contacts“.
- UI language German, all texts in `strings.xml`.
- A contact of a book with `visibleToOtherApps = false` must never reach the Android contact store.
- Contact-store writes and deletes are always restricted to account type `de.timompf.secretcontacts.account`.
- Every `PUT`/`DELETE` to Baïkal carries `If-Match` (or `If-None-Match: *` for new).
- No credentials or server address in the repository. `allowBackup=false`.
- Unknown vCard properties survive an edit.
- Colors, type and measures follow `DESIGN.md`.

## Review Focus

1. vCard with only `ORG`/no `FN`, or no `UID`: contact still listed with a usable name, UID generated. (Task 2)
2. Same number written as `0171 2345678`, `+49 171 2345678`, `0049171…`: all match one contact; short/internal numbers do not crash. (Task 3)
3. Server returns 401, 404, timeout or HTML instead of multistatus: sync ends with a readable error, local data untouched. (Tasks 4, 5)
4. Sync token rejected by server (403/409 `valid-sync-token`): fallback to full ETag comparison, no local data loss. (Task 5)
5. `.vcf` with thousands of entries, broken entries or Windows line endings: valid entries imported, broken ones counted. (Task 6)

---

### Task 1: Scaffold and CI

**Files:** `settings.gradle.kts`, `build.gradle.kts`, `gradle/libs.versions.toml`, `gradle.properties`, wrapper, `.gitignore`, `core/build.gradle.kts`, `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml`, `.github/workflows/build.yml`.

- [ ] Gradle wrapper 8.14.3, version catalog with the versions above, `core` = `kotlin("jvm")` with JVM target 17, `app` = Android application depending on `core`.
- [ ] Workflow `build.yml`: on push and PR, JDK 17, `./gradlew :core:test :app:testDebugUnitTest :app:assembleDebug`, upload `app-debug.apk`. If secrets `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD` exist, also `assembleRelease` signed and upload; on tag `v*` attach to a release.
- [ ] Verify: `./gradlew :core:test` passes locally. Commit.

### Task 2: Contact model and vCard mapping (`core`)

**Files:** `core/src/main/kotlin/de/timompf/secretcontacts/core/model/ContactData.kt`, `.../vcard/VCardMapper.kt`, test `.../vcard/VCardMapperTest.kt`.

**Produces:**
```kotlin
data class ContactData(uid: String, givenName: String, familyName: String, organization: String,
  phones: List<LabeledValue>, emails: List<LabeledValue>, addresses: List<PostalAddress>,
  birthday: String?, note: String, photo: ByteArray?) { val displayName: String; val sortKey: String }
data class LabeledValue(value: String, type: String)   // type: CELL, HOME, WORK, OTHER
data class PostalAddress(street: String, postalCode: String, city: String, country: String, type: String)
object VCardMapper {
  fun parse(vcard: String): ContactData            // generates UID if missing
  fun parseAll(text: String): ParseResult          // ParseResult(contacts: List<Pair<ContactData,String>>, failed: Int)
  fun write(data: ContactData, original: String?): String  // original==null → new vCard 3.0
}
```
- [ ] Tests: round trip of all fields; `displayName` falls back to organization, then first phone, then „Ohne Name“; missing UID generated; `write(data, original)` keeps `X-CUSTOM:1` and `CATEGORIES` from the original and keeps its VERSION; vCard 4.0 input parsed.
- [ ] Implement with ez-vcard. Run tests. Commit.

### Task 3: Phone matching (`core`)

**Files:** `.../phone/PhoneNumbers.kt`, test.

**Produces:** `object PhoneNumbers { fun normalize(raw: String, region: String): String? ; fun matchKey(raw: String, region: String): String }` — `normalize` returns E.164 or null; `matchKey` returns E.164 when valid, else the digits only.
- [ ] Tests: the three spellings from Review Focus 2 give `+491712345678` with region `DE`; `110` and `**21#` give a digits-only key without exception; empty string gives `""`.
- [ ] Implement with libphonenumber. Commit.

### Task 4: CardDAV client (`core`)

**Files:** `.../dav/DavClient.kt`, `.../dav/DavXml.kt`, `.../dav/DigestAuthenticator.kt`, `.../dav/DavException.kt`, tests with MockWebServer.

**Produces:**
```kotlin
class DavException(val kind: Kind, message: String): Exception { enum class Kind { UNAUTHORIZED, NOT_FOUND, NETWORK, PRECONDITION_FAILED, INVALID_SYNC_TOKEN, SERVER } }
data class RemoteBook(url: String, displayName: String, ctag: String?, syncToken: String?)
data class RemoteEntry(href: String, etag: String)
data class RemoteCard(href: String, etag: String, vcard: String)
data class SyncDelta(changed: List<RemoteEntry>, deletedHrefs: List<String>, newToken: String?)
class DavClient(baseUrl: String, username: String, password: String, http: OkHttpClient = default) {
  fun discoverBooks(): List<RemoteBook>              // tries given URL, /.well-known/carddav, /dav.php
  fun listEntries(bookUrl: String): List<RemoteEntry>
  fun syncDelta(bookUrl: String, token: String): SyncDelta   // throws INVALID_SYNC_TOKEN
  fun currentSyncToken(bookUrl: String): String?
  fun multiget(bookUrl: String, hrefs: List<String>): List<RemoteCard>  // batches of 50
  fun put(url: String, vcard: String, ifMatch: String?): String?        // returns new ETag or null
  fun delete(url: String, ifMatch: String)
}
```
- [ ] Tests: discovery via principal → home-set → books (only collections with `addressbook` resource type); 401 → `UNAUTHORIZED`; HTML body → `SERVER`; 412 on put → `PRECONDITION_FAILED`; sync-collection response with a 404 status entry lands in `deletedHrefs`; Digest challenge is answered; `put` sends `If-None-Match: *` when `ifMatch == null`.
- [ ] Implement. Namespace-aware XML parsing with the JDK parser, external entities disabled. Commit.

### Task 5: Sync engine (`core`)

**Files:** `.../sync/SyncStore.kt`, `.../sync/SyncEngine.kt`, `.../sync/InMemorySyncStore.kt` (test source set), tests.

**Produces:**
```kotlin
enum class SyncState { SYNCED, NEW, DIRTY, DELETED }
data class StoredContact(id: Long, bookId: Long, uid: String, href: String?, etag: String?, vcard: String, state: SyncState)
data class StoredBook(id: Long, url: String, syncToken: String?)
interface SyncStore {
  fun pending(bookId: Long): List<StoredContact>
  fun byHref(bookId: Long): Map<String, StoredContact>
  fun upsertFromServer(bookId: Long, href: String, etag: String, vcard: String)
  fun markSynced(id: Long, href: String, etag: String?)
  fun deleteLocal(id: Long)
  fun setSyncToken(bookId: Long, token: String?)
}
data class SyncReport(uploaded: Int, downloaded: Int, deleted: Int, conflicts: List<String>)
class SyncEngine(dav: DavClient, store: SyncStore) { fun syncBook(book: StoredBook): SyncReport }
```
Rules: upload first (NEW → put If-None-Match, DIRTY → put If-Match, DELETED → delete If-Match; 404 on delete counts as done). On `PRECONDITION_FAILED` the local change is dropped, the server version is fetched and the display name goes into `conflicts`. Then download via `syncDelta`; on `INVALID_SYNC_TOKEN` or missing token compare `listEntries` with `byHref`. A put that returns no ETag is followed by a multiget of that href. Any `DavException` of kind NETWORK/UNAUTHORIZED/SERVER aborts the book without changing local contact data.
- [ ] Tests (MockWebServer + in-memory store): initial full download; delta with change and deletion; upload of NEW/DIRTY/DELETED; conflict on 412 → server wins and name reported; remote delete of a DIRTY contact → local deleted and reported; invalid token → fallback; network error → store unchanged.
- [ ] Implement. Commit.

### Task 6: Import, mirror planning, SIM resolution (`core`)

**Files:** `.../importer/VcfImporter.kt`, `.../mirror/MirrorPlanner.kt`, `.../sim/SimResolver.kt`, tests.

**Produces:**
```kotlin
data class ImportPlan(toCreate: List<ContactData>, skippedDuplicates: Int, failed: Int)
object VcfImporter { fun plan(vcf: String, existing: List<ContactData>): ImportPlan }  // duplicate: same UID, else same displayName and same set of phone matchKeys (region passed)
data class MirrorSource(uid: String, bookId: Long, visible: Boolean, hash: String)
data class MirrorPlan(insert: List<String>, update: List<String>, delete: List<String>)   // UIDs / sourceIds
object MirrorPlanner { fun plan(sources: List<MirrorSource>, mirrored: Map<String, String>): MirrorPlan } // mirrored: sourceId→hash
object SimResolver { fun resolve(contactSim: String?, bookSim: String?, available: List<String>): String? } // null = ask
```
- [ ] Tests: importer skips duplicates and counts broken entries, handles CRLF and 3000 entries; planner never returns a UID whose source has `visible=false`, deletes mirrored entries whose source became invisible or vanished, updates on hash change; resolver prefers contact, then book, returns null if the chosen SIM is not available.
- [ ] Implement. Commit.

### Task 7: Android data layer (`app`)

**Files:** `app/.../data/db/{AppDatabase,Entities,Daos}.kt`, `data/RoomSyncStore.kt`, `data/ContactRepository.kt`, `data/Credentials.kt` (Keystore AES-GCM), `data/Settings.kt` (DataStore), `sync/SyncWorker.kt`, `sync/SyncScheduler.kt`, `App.kt`.

Entities as in spec 6.2: `AddressBookEntity(id,url,name,color,visibleToOtherApps,defaultSim,syncToken,lastSync,lastError)`, `ContactEntity(id,bookId,uid,href,etag,vcard,state,sim,displayName,sortKey,organization,hasPhoto)`, `PhoneEntity(id,contactId,raw,matchKey,type)`.

**Produces:** `ContactRepository` with `observeContacts(bookId: Long?, query: String)`, `observeContact(id)`, `save(bookId, data, existingId?)`, `delete(id)`, `move(id, targetBookId)`, `findByNumber(raw): ContactMatch?`, `setVisible(bookId, Boolean)`, `setBookSim`, `setContactSim`, `importVcf(bookId, text): ImportPlan`, `syncAll(): Map<Long, Result<SyncReport>>`.
- [ ] Periodic work every hour with network constraint, plus `syncNow()`. After each sync and each visibility change call `ContactsMirror.reconcile()` (Task 9).
- [ ] CI compiles. Commit.

### Task 8: Theme, navigation, setup, contact list and detail (`app`)

**Files:** `ui/theme/{Color,Type,Theme}.kt`, `ui/AppNav.kt`, `ui/setup/*`, `ui/contacts/{ContactListScreen,ContactDetailScreen,Avatar,BookBadge}.kt`, `MainActivity.kt`, `res/values/strings.xml`.

- [ ] Palette, type and measures exactly from `DESIGN.md`. Bottom bar: Kontakte, Anrufe, Einstellungen. Setup in three steps. List with search, filter chips, letter headers, FAB. Detail with header, action row, section cards.
- [ ] Call via `Dialer.call()` (Task 11), SMS via `ACTION_SENDTO sms:`.
- [ ] CI compiles. Commit.

### Task 9: Mirror into the Android contact store (`app`)

**Files:** `mirror/ContactsMirror.kt`, `mirror/AccountAuthenticatorService.kt`, `mirror/StubSyncAdapterService.kt`, `res/xml/{authenticator,syncadapter,contacts}.xml`, settings UI for books.

- [ ] Account type `de.timompf.secretcontacts.account`, sync adapter declared with `supportsUploading=false`, raw contacts written with `SOURCE_ID=uid`, `SYNC1=hash`, read-only. `reconcile()` reads mirrored `SOURCE_ID→hash` for the own account, calls `MirrorPlanner.plan`, applies batches of ≤100 operations. All URIs carry the account query parameters and `CALLER_IS_SYNCADAPTER`.
- [ ] Switch asks for contacts permission, shows the warning from spec 5.4.
- [ ] CI compiles. Commit.

### Task 10: Caller name overlay (`app`)

**Files:** `calls/CallerIdService.kt` (CallScreeningService), `calls/CallerOverlay.kt`, settings section „Anrufe“.

- [ ] Service always responds with an allow-all `CallResponse`, looks up `findByNumber`, shows the overlay for incoming calls when a match exists and overlay permission is granted. Overlay removed on swipe, on call state idle/offhook, and at the latest after 60 s.
- [ ] Settings show state of role and overlay permission with buttons to grant. Commit.

### Task 11: Call history and SIM (`app`)

**Files:** `calls/CallLogRepository.kt`, `calls/Sims.kt`, `calls/Dialer.kt`, `ui/calls/CallLogScreen.kt`, `ui/common/SimPicker.kt`.

- [ ] `Sims.available(): List<SimInfo(id,label,slot)>` from `TelecomManager.callCapablePhoneAccounts`. `Dialer.call(number, contactSim, bookSim, forcePicker)` uses `SimResolver`, then `TelecomManager.placeCall` with the handle; without `CALL_PHONE` falls back to `ACTION_DIAL`.
- [ ] Call log grouped by day, direction icon, name or number, time, duration, SIM label; tap calls back, long press opens contact or „Als Kontakt anlegen“. Without permission an explanation with a button. Commit.

### Task 12: Editing, moving, deleting, import (`app`)

**Files:** `ui/contacts/ContactEditScreen.kt`, `ui/settings/ImportScreen.kt`, multi-select in the list, `docs/umzug-von-google.md`.

- [ ] Edit form for all fields from spec 5.3, photo via system picker (scaled to ≤ 720 px JPEG). Save marks `NEW`/`DIRTY` and triggers a sync. Delete asks for confirmation. Move for one or several selected contacts.
- [ ] Import: pick `.vcf`, pick book, show counts from `ImportPlan`, confirm, result summary. Conflict and error notices as notification and in settings. Commit.

### Task 13: Directory experiment, docs, release (`app`)

**Files:** `calls/HiddenDirectoryProvider.kt`, `README.md`, `docs/signierschluessel.md`, `docs/pruefliste-geraet.md`.

- [ ] Opt-in setting „Name direkt in der Telefon-App (Experiment)“, off by default, with the warning from spec 6.5. Provider answers only phone-lookup queries for one number and only while the setting is on.
- [ ] README (German): what the app does, install, setup, permissions, OnePlus battery setting. Signing-key guide, device checklist.
- [ ] CI green, debug APK attached. Commit.
