# Target architecture for the next iteration (proposal for review)

Status: reviewed by the product owner on 7 Dec 2026. The decisions are recorded in section 10. No code has been changed yet.
Inputs: [next-iteration.md](next-iteration.md), [CLAUDE.md](../CLAUDE.md), the current code in `android/`, and the `claude-android-ninja` skill (architecture, modularization, security and data-sync guidance).

The read-only safety rule in CLAUDE.md applies to everything below. This design also enforces it in code (section 6.4).

---

## 1. Summary

The app today is about 2,750 lines across 9 files. A foreground service does the Bluetooth and OBD work and stores trips as one JSON file each. The Compose screens poll the service's static fields every second and read JSON files while they draw. That was right for a prototype. The brief needs things this structure can't support well:

- relational data: service records linked to findings, before/after comparisons, documents with reminders, per-car dashboards, saved chats
- trip editing (merge and split)
- secrets (an API key)
- a network connection, which the app doesn't have today

Proposal in one paragraph: move to the skill's layered stack in steps, not as a rewrite.

- Pull the OBD and trip logic out into a **pure Kotlin module** that can be tested against your real field-test trips.
- Put all stored data in **Room** behind repositories.
- Drive every screen from **ViewModels with StateFlow**.
- Build the redesign on a **design-system module** and **Navigation3**.
- For testing and early users, AI runs from the phone: a `:core:ai` module builds a small, consented summary of the car data from Room and sends it to Anthropic **with the user's own API key**.
- **The version that pays for itself uses hosted AI** on our own server, included in a Pro plan, because a novice owner won't create an API account and paste in a key. The server is also where retrieval over shared knowledge (manuals, DIY guides) lives, which is real RAG with embeddings. Both run behind one `AiGateway` interface (section 9.2), so switching from the user's own key to hosted AI doesn't require rework.

Your decisions are recorded in section 10.

---

## 2. Where the app is today, compared with the brief

| Brief needs | Today | Gap |
|---|---|---|
| Trip pause/resume, merge, split (item 1) | Trip logic is inside `LoggerService.tripTick` and ends after 60 s with the engine off. The whole trip JSON is rewritten every 15 s. | Logic can't be tested and is tied to the service. Rewriting the whole file costs more as a trip gets longer. Merge and split mean rewriting JSON by hand. |
| Responsive redesign with previews (item 2) | One 523-line `MainActivity.kt`. The screens read files inside `remember` blocks (`CarStore.trips()`, `HealthBoard.build()`) and redraw every second. | Disk reads happen on the main thread during drawing. There's no design tokens or components, and no back stack for detail screens or onboarding. |
| Customisable dashboard (item 3) | Supported PIDs exist only in each trip's `supported` field. | No per-car record of supported PIDs, no stored widget layout, no catalogue of explanations. |
| A/C and cooling (item 4) | The guided A/C test exists. Coolant max is tracked per trip. | Passive A/C detection and the idle-cooling watch need a testable detector layer. |
| Service, documents, before/after (item 5) | Nothing | New relational data, encrypted files, and reminders that run in the background. |
| In-app chat (item 6) | `AskClaude.kt` shares a JSON file to the Claude app. | No `INTERNET` permission, no secret storage, no consent record. |
| Brand can change | `"carpulse-0.3"` is in the code, and the name is in the manifest label. | The name needs to live in one place (section 8). |
| Release signing (also pending) | The debug keystore and its password are committed. | The repo is public, so anyone can sign an APK that installs over a user's app and reads its data. Release signing is scheduled as step 7a, just before the AI chat. It must also come before the APK is shared or the app stores documents (8.3 and section 11). |

---

## 3. Guiding choices

1. **Change the existing app in steps; don't rewrite it.** The skill itself says to follow the existing project first and migrate step by step. Every step below ships a working app, and the order follows the brief's.
2. **Adopt the skill's default stack** for the parts the brief needs: Compose + Material 3, Navigation3, Hilt, Room 3 (with KSP and a `SQLiteDriver`), coroutines with `StateFlow`, DataStore, and WorkManager. Leave out what the brief doesn't need: Retrofit, Paging, and sync with a remote database.
3. **Pure logic goes in pure Kotlin.** Everything that decides something about the car goes in a JVM module with no Android types: PID decoding, trip state, health verdicts, the driving score, and the A/C and cooling detectors. Your recorded trips become test fixtures, and the `gherkin` scenarios in the brief become unit tests.
4. **Room is the single source of truth.** The UI reads Room through repositories. The service writes through the same repositories. Live 1 Hz values stay in memory and aren't written to the database row by row.
5. **Local-only by default.** No data leaves the phone unless the user starts it and has consented to that type of data (section 7).
6. **Build the toolchain first.** The skill's versions (AGP 9.3.1, Kotlin 2.3.21, KSP 2.3.10, Room 3 3.0.3, Hilt 2.60.1, Navigation3 1.2.0, compileSdk 37) are far ahead of the repo (AGP 8.5.2, Kotlin 2.0.21, compileSdk 34). This upgrade gets its own pull request before anything else depends on it.

---

## 4. Layers and data flow

```
 ┌──────────────── UI layer (Compose, Material 3, Navigation3) ────────────────┐
 │  Screens + @Preview  ←  UiState (immutable)  ←  ViewModel (one per screen)  │
 │  formatting (₹, km, °C, km/L) happens here, at the edge                     │
 └──────────────────────────────▲────────────────────────┬─────────────────────┘
                                │ StateFlow              │ intents (user actions)
 ┌──────────────── Domain (pure Kotlin) ───────────────────────────────────────┐
 │  use cases: MergeTrips, SplitTrip, BuildHealthBoard, CompareBeforeAfter,    │
 │  NextMaintenance, BuildAiContext …   +   :core:obd engines (section 6)       │
 └──────────────────────────────▲────────────────────────┬─────────────────────┘
                                │ Flow                   │ suspend calls
 ┌──────────────── Data layer ──────────────────────────────────────────────────┐
 │  Repositories: Car, Trip, Health, Service, Document, Dashboard, Chat,        │
 │  Settings (DataStore), SecretStore (Keystore), AttachmentStore (encrypted)   │
 │  Room 3 database  ·  files/attachments (encrypted)  ·  DataStore             │
 └──────────────▲───────────────────────────────────────────────▲──────────────┘
                │ writes trip segments, chunks, events          │ reads consented scopes
 ┌──────────────┴───────────── Session (Android) ─┐   ┌───────────┴──── AI ──────────────┐
 │ ObdSessionService (foreground, wake lock)      │   │ :core:ai ContextBuilder,         │
 │  → ObdSession loop (coroutines)                │   │ ConsentGate, CostEstimator,      │
 │  → ReadOnlyElm (allowlist) → RfcommTransport   │   │ AiGateway → Anthropic (BYOK)     │
 │ LiveSession: StateFlow<LiveState> (in memory)  │   │ (later: HostedGateway)           │
 └────────────────────────────────────────────────┘   └──────────────────────────────────┘
```

Rules:

- The UI never touches files, `SharedPreferences` or the service's fields directly.
- Data flows up as `Flow`, and user actions flow down.
- One-time UI effects (toasts, share sheets) go through a `Channel`, not as stored state. This follows the skill's anti-pattern list.
- **The service no longer reads flat prefs.** Today `CarStore.sync()` copies the active car into SharedPreferences for the service to read. In the new design, `ObdSession` reads the active `Car` from `CarRepository`, so that copy step goes away.
- **Service ↔ UI:** the service publishes `LiveSession.state: StateFlow<LiveState>`, which replaces `status`, `liveText`, `liveMap`, `lastMetrics` and `acText`. Commands go through `LiveSession.commands: Channel<SessionCommand>`, which replaces the `snapshotRequested`, `o2Requested`, `acRequested` and `acCancel` flags. The `Channel` and the `StateFlow` are both Hilt singletons, so no binding to the service is needed.

---

## 5. Modules

### 5.1 Target module graph

```
:app ──► :feature:* (packages first, see 5.2) ──► :core:designsystem
  │                                           ──► :core:data ──► :core:database ──► :core:model
  │                                           ──► :core:ai   ──► :core:data
  └────► :core:session ──► :core:obd ──► :core:model
                       └──► :core:data
```

| Module | Type | Contains | Must not depend on |
|---|---|---|---|
| `:core:model` | Kotlin/JVM | Data classes: `Car`, `Trip`, `TripSegment`, `Finding`, `Verdict(level, sentence, ifIgnored, nextStep)`, `ServiceRecord`, `CarDocument`, `Widget` … | anything |
| `:core:obd` | Kotlin/JVM | `ElmTransport` interface, `ReadOnlyElm` allowlist, PID table and decoders (from `Obd.java`), `PidPoller`, `TripEngine`, `HealthAccumulator` (from `Stat` and `LoggerService`), `HealthRules` (from `HealthBoard.java`), `DrivingScore` (from `CarStore.summarise`), `AcTestMachine`, `PassiveAcDetector`, `CoolingWatch`, `FuelRate` | Android, `:core:data`, `:core:ai` |
| `:core:database` | Android lib | Room 3 database, entities, DAOs, migrations, `LegacyJsonImporter` | `:core:obd`, `:core:ai` |
| `:core:data` | Android lib | Repositories, DataStore settings, `SecretStore`, `AttachmentStore`, export (keeps the `carpulse-export` JSON shape for the web app), WorkManager reminder worker | `:core:session`, `:core:ai` |
| `:core:session` | Android lib | `ObdSessionService`, `RfcommTransport` (from `Elm.java`), `LiveSession`, the replay transport for demo mode and previews | `:core:ai` |
| `:core:designsystem` | Android lib | Tokens (colour, type, spacing, radius), theme, components (status card, metric tile, score ring, section header, empty state, "What is this?" sheet), preview annotations (light, dark, 360 dp, large phone, font scale 1.3) | data modules |
| `:core:ai` | Android lib | `ContextBuilder`, `ConsentGate`, `CostEstimator`, the `AiGateway` interface, `AnthropicDirectGateway` | **`:core:session`**. This guarantees the AI can't reach the adapter. |
| `:app` | Android app | `MainActivity`, Navigation3 setup with `NavigationSuiteScaffold` (bottom bar on phones, navigation rail on tablets), the Hilt graph, feature packages | none |

### 5.2 Features: packages first, modules later

The brief's screens map to features: `onboarding`, `home`, `trips`, `health`, `carfile` (service, documents, fuel), `dashboard` (catalogue and editor), `garage` (cars, settings, adapter) and `assistant` (chat).

The skill's layout gives each feature its own Gradle module. For a one-person project that means 8 more build files and slower builds with no benefit yet. **Decided: features are built as packages inside `:app`**, following the same rules: no feature imports another feature, and navigation goes through `:app`. Extract one into a module only when build time or a second developer justifies it. The core modules do get split now, because those boundaries matter:

- The OBD logic stays pure and testable.
- The AI can't reach the adapter.
- The design system stays reusable.

---

## 6. Trip engine and the OBD session (item 1, then items 3 and 4)

### 6.1 Trip state machine (pure Kotlin, in `:core:obd`)

```
            rpm > 300                       engine off  OR  link lost
  IDLE ──────────────────► DRIVING ───────────────────────────────► PAUSED(since)
                              ▲                                        │
                              └──────── rpm > 300 within gap ──────────┤
                                                                       │ now − since > gap (default 10 min, setting 2–30)
                                                                       ▼
                                                                    ENDED → summarise, save
```

- **Paused time is a stop**, not idling or driving. Each time the engine runs creates a `trip_segment`, and the gaps between segments are the stops shown on the timeline.
- **The pause survives the service restarting.** The trip's state (`PAUSED`, `paused_at`) is stored in Room. If Android kills the service at a traffic signal and restarts it within the gap, the trip resumes. The current in-memory `trip` field would lose the trip.
- **Link loss is treated as a pause** with the same gap. Today a lost link ends the trip after 3 min. Many adapters lose power with the ignition, so this matches what happened in the field test. (Decided, section 10.)
- The gherkin scenarios in the brief become `TripEngineTest` cases. They're driven by a fake clock and by a `ReplayTransport` fed with the recorded Figo trips.

### 6.2 Merge and split

These are `TripRepository` operations in a single Room transaction:

- **Merge:** move the second trip's segments, sample chunks, events and snapshots onto the first trip, shifting their time offsets by the difference in start times. Then recompute the totals with `TripStats`, which is pure and in `:core:obd`.
- **Split:** cut at a time offset and re-chunk the one chunk that crosses the cut.
- **The one-time "Combine trips less than 10 min apart?" prompt** runs a query after the import. It suggests merges and never merges on its own.

### 6.3 Session loop

`ObdSession` is the coroutine version of `runLoop` and `pollCycle`. The fast and slow PID polling, the voltage reads and the automatic tasks keep their current behaviour, and each part becomes a small class with its own tests. `ObdSessionService` stays a `connectedDevice` foreground service with a wake lock. It does only Android work: the notification, the lifecycle and Hilt injection.

### 6.4 Read-only enforcement (the safety rule, enforced in code)

Every command goes through `ReadOnlyElm`. It's the only class that can write to a transport, and it rejects anything not on an allowlist:

- `AT…` adapter-configuration commands
- OBD modes `01` (live data), `02` (freeze frame), `03` (stored codes), `06` (test results), `07` (pending codes), `09` (vehicle info) and `0A` (permanent codes)

Everything else is rejected before it reaches the socket. That includes mode `04` (clear codes), mode `08` (control) and UDS services such as `10`, `11`, `14`, `2E`, `2F`, `31` and `3B`. A rejection throws an error and is logged. A unit test checks that `04` and `14` are rejected. `:core:ai` has no path to this class at all.

### 6.5 Detectors for items 3 and 4 (pure, replay-tested)

- **`PassiveAcDetector`:** at warm idle, a load step of about 8–15% together with a matching rise in manifold pressure counts as the compressor engaging. Each engagement is stored as a `trip_event` of type `ac_on`.
- **`CoolingWatch`:** coolant rising steadily above 102 °C while stationary raises the finding "Radiator fan may not be switching on" with the bonnet check. This is tested against the recorded rise from 88 to 105 °C.
- **Sensor catalogue:** `car_pid_support` is filled in each time the app connects, so "What my car reports" works when the adapter isn't connected. Explanations ("What is this? / Should I worry? / What to do") come from a bundled **knowledge pack** (`assets/knowledge/*.json`, one entry per PID, check and insight). The UI and the AI context both use it.

---

## 7. Room schema (Room 3, one database)

The columns listed are the important ones, not the full set. Unless noted otherwise, IDs are text UUIDs and times are epoch milliseconds.

### Cars and odometer

| Table | Key columns | Notes |
|---|---|---|
| `car` | id, name, make, model, year, fuel_type, engine_l, tank_l, price_per_l, adapter_mac, fuel_cal, created_at | Replaces `cars.json`. The active car is stored in DataStore. |
| `odometer_reading` | id, car_id, time, km, source (`user`/`fill`/`service`) | Current odometer = latest reading + trip km since then. This brings together `odoBase`, the fill odometer and the service odometer. |
| `car_pid_support` | car_id, pid, first_seen, last_seen | Feeds the sensor catalogue. |

### Trips

| Table | Key columns | Notes |
|---|---|---|
| `trip` | id, car_id, state (`DRIVING`/`PAUSED`/`ENDED`), start, end, paused_at, dist_km, fuel_l, idle_s, idle_fuel_l, moving_s, stopped_s, max_speed, max_rpm, max_coolant, warm_at_s, hard_acc, hard_brk, score, price_per_l_at_trip, protocol, elm_id, app_version, merged_from (json) | Stats are calculated when the trip ends and recalculated after a merge or split. Tips are derived at the UI edge and not stored. |
| `trip_segment` | trip_id, seq, start, end | Periods when the engine ran. Gaps between them are stops. |
| `sample_chunk` | trip_id, seq, t0_s, cols (json), data (BLOB, ≤ 60 rows) | A 1 Hz chunk is written about once a minute and appended, never rewritten. Merge and split only change `trip_id` and `t0_s`. |
| `trip_event` | id, trip_id, t_s, type, message | Link, trip, `ac_on` and harsh-driving events. |

### Health

| Table | Key columns | Notes |
|---|---|---|
| `snapshot` | id, car_id, trip_id?, time, label, dtcs, pending, permanent, monitors, freeze_frame, mode06, counters (json columns) | A snapshot can be taken without a trip (manual). |
| `o2_test` | id, car_id, trip_id?, time, condition, result (json), verdict | |
| `ac_test` | id, car_id, time, phases (json), compressor_engaged, cycling_rate, volt_dip, verdict | |
| `health_measure` | id, car_id, trip_id, key (`idle_rpm`, `idle_trim`, `cruise_ltft`, `charge_v`, …), condition, n, mean, sd, min, max, time | Replaces `last-metrics.json`. Keeps a history, which before/after needs. |
| `finding` | id, car_id, check_key, level, first_seen, last_seen, status (`open`/`sent_to_workshop`/`resolved`/`dismissed`), service_record_id? | "Sent to workshop" connects a finding to a repair. |
| `recheck` | id, car_id, service_record_id, baseline_from, baseline_to, after_trip_id?, status, result (json) | Before/after is calculated from `health_measure`, `snapshot` and `o2_test` rows in the two time windows. |

### Car file

| Table | Key columns | Notes |
|---|---|---|
| `fuel_fill` | id, car_id, time, odo_km, litres, total_rs, full | Replaces `fills_<carId>.json`. |
| `service_record` | id, car_id, date, odo_km, workshop, cost_rs, notes, source (`manual`/`fuelio_csv`) | |
| `service_item` | record_id, item (enum of the brief's list + `other`), other_text | |
| `maintenance_rule` | id, car_id, item, every_km, every_months, short_trip_factor | Next due is calculated by km or by date, whichever comes first. |
| `car_document` | id, car_id? (null for a driving licence), type (`RC`/`INSURANCE`/`PUC`/`FASTAG`/`DL`), number_enc (encrypted), issuer, issued, expires, notes | Reminders at 30, 7 and 1 days before expiry are calculated from `expires`, so no reminder table is needed. |
| `attachment` | id, owner_type (`service`/`document`), owner_id, file_name, mime, size, sha256 | The file itself is stored encrypted under `filesDir/attachments/` (section 8.3). |

### Dashboard, AI and consent

| Table | Key columns | Notes |
|---|---|---|
| `dashboard_widget` | id, car_id, position, widget_key (`pid:05`, `insight:trip_cost`, …), size (`tile`/`wide`/`gauge`) | Three presets (Simple, Driver, Enthusiast) are defined in code and copied into this table. |
| `chat_thread` | id, car_id, title, created_at, model, context_snapshot_id | |
| `chat_message` | id, thread_id, role, text, created_at, input_tokens, cache_read_tokens, output_tokens, cost_usd_micros | |
| `ai_context_snapshot` | id, created_at, scopes (json), payload (json), token_count | The exact data that was sent, so the user can check it later. |
| `consent_record` | id, scope, policy_version, granted, time | Append-only audit log of consent changes. |

**Settings** go in DataStore and not Room. They include the active car, trip gap, units, onboarding done, AI model, monthly AI budget and theme. The skill forbids DataStore for list data, and Room for this kind of single-value setting adds nothing.

**Migration from today's files:** `LegacyJsonImporter` runs once on the first launch of the new version:

1. Read `cars.json`, `fills_*.json`, `trips/*.json` and the `last-*.json` health files. It uses the same parser as Restore from backup (step 2b).
2. Write them to Room in one transaction per trip.
3. Check that the counts in Room match the files: cars, trips, fills, and each trip's sample count.
4. Mark the import done only if every check passes. If anything fails, the app keeps reading the old JSON files, offers "Export all data", and retries on the next launch. It never deletes or half-replaces data (data safety rule in CLAUDE.md).
5. Keep the old files for at least one more release after a successful import, then delete them.

The current single-car migration in `CarStore.migrate` runs before this importer.

---

## 8. Consent and security model

### 8.1 Data inventory

| Data | Sensitivity | Stored | Leaves the phone? |
|---|---|---|---|
| Car telemetry (PIDs, trips, health) | Low to medium. It has **no GPS**, so keep location out. | Room | Only with an AI request or an export the user starts |
| Car profile, fuel and service history | Medium | Room | Same as above, scope by scope |
| Documents (RC, DL, insurance, PUC, FASTag) | **High**: identity numbers, address, photos | Room (number encrypted) + encrypted files | **Never sent to AI.** Shared only when the user shares one document. |
| Anthropic API key | **Secret** | Keystore-wrapped in DataStore | Only in the request header to `api.anthropic.com` |
| Chat history | Medium | Room | It's the conversation itself |
| Adapter log | Low | In-memory ring buffer, exported on request | When exported |

### 8.2 Consent

1. **Onboarding** tells the user plainly that no account is needed and nothing leaves the phone unless they choose. The app has no analytics or crash-reporting SDK. If one is added later, it's off until the user opts in (the skill also requires scrubbing personal data from crash reports).
2. **First use of Ask Claude** explains bring-your-own-key: the user's data goes to Anthropic under the user's own API account. It then shows per-scope switches:

   | Scope | Default |
   |---|---|
   | Car profile | On |
   | Health results | On |
   | Trip summaries | On |
   | A/C & cooling | On |
   | Service history | On |
   | Document expiry dates only | Off |
   | Documents themselves | Not offered |
   | Raw 1 Hz samples | Not offered |

   Each choice is written to `consent_record` with a `policy_version`.
3. **Before each question** an expandable "What will be sent" panel shows the payload, the token count and an estimated cost in ₹. The first time, the user must open it before sending.
4. **Changing the context format** increases `policy_version`, and the app asks the user again.
5. **Revoking** in Settings → AI takes effect on the next request. "Delete key" and "Delete chats" are separate actions.
6. The **existing share-to-Claude-app flow** stays as a fallback and goes through the same scopes and preview.
7. A **hosted backend** (section 9.3) changes who receives the data. It needs a new consent screen, a privacy policy, a stated retention period, and an update to the Play Data Safety form.

### 8.3 Security controls

These follow the skill's security rules.

- **API key:**
  - One app-wide AES-256-GCM key in Android Keystore, using StrongBox when the phone has it. Check where the key actually lives with `KeyInfo.getSecurityLevel()`, not by assuming that generating it succeeded. The skill forbids that assumption, and also forbids making a new Keystore key per record.
  - Only the encrypted key text is stored in DataStore. It's decrypted in `:core:ai` at request time.
  - It's never logged, exported or backed up. The key-entry screen uses `FLAG_SECURE`, and the field is hidden from accessibility services.
  - The skill's sample code uses `EncryptedSharedPreferences`. Recent androidx.security releases deprecate it, so I propose using Keystore with DataStore directly.
- **Documents:**
  - Attachment files are encrypted with AES-GCM using a data key wrapped by the same Keystore key, and document numbers are encrypted at the field level.
  - The wallet screens use `FLAG_SECURE`.
  - Sharing a document makes a temporary decrypted copy in `cache/shared/`, grants access to it through `FileProvider` for that one share, and deletes it afterwards.
- **Database (decided):** no full-database encryption (SQLCipher) in version 1. Room 3 would need a SQLCipher-compatible `SQLiteDriver`, which adds size and risk. Instead, rely on Android's file-based encryption, plus field encryption for document numbers, encrypted attachment files and the Keystore-wrapped API key. Revisit whole-database encryption when sharing with insurers or dealers arrives.
- **Backup:** keep `allowBackup="false"` and add data-extraction rules that exclude everything. Users back up with an export they start themselves. Documents and the key are left out of exports by default.
- **Network:**
  - Add the `INTERNET` permission, used only by the AI feature. The app doesn't have this permission today, so adding it changes the app's privacy profile, and the Data Safety form must say so.
  - `network_security_config` turns cleartext off. In the bring-your-own-key phase it allows only `api.anthropic.com`.
- **FileProvider** paths are limited to `cache/shared/`.
- **Logs:** the adapter log never contains AI payloads, keys or document data, and a redaction check runs before it's exported.
- **Release signing (step 7a, just before the AI chat. It must also come before the APK is shared with anyone or the app stores documents. See the reminder in section 11.):**
  - Create a private release keystore, keep its passwords in GitHub Secrets, and sign releases in CI.
  - Remove `figo-debug.keystore` from the repo and add `*.keystore` to `.gitignore`. This matches the brief's pending list.
  - Anyone can currently sign an APK with the committed key, and Android would install it as an update that can read everything the app stores.
  - Removing the file doesn't remove it from git history. The old key must be treated as public for good: never use it to sign a release.
  - Apps installed with the old key won't accept an ordinary update signed with the new key. Android's key rotation (APK Signature Scheme v3) could carry them over, but it isn't worth the effort for a handful of testers when the old key is public. Existing testers export their data, uninstall and reinstall once, then use Restore from backup (step 2b). The data safety rule in CLAUDE.md forbids changing the key without this path.
- **Brand:** the app name lives only in `strings.xml` (`app_name`) and in one `BrandConfig` constant used for export file names. The `applicationId` (`com.chetrao.figoobd`) stays, because changing it creates a new app on the Play Store. The adaptive icon has no text, as the brief requires.

---

## 9. AI and retrieval

### 9.1 Version 1: user's own key, for testing and early users (item 6)

Bring-your-own-key (BYOK) is for the owner and early testers. The target user, a novice owner, won't create an Anthropic Console account and paste in a key, so BYOK isn't the product. The product is the hosted Pro plan (section 9.4). Everything here is built so the hosted version can reuse it.

The brief doesn't ask for RAG, and in version 1 a vector database would add cost without improving answers. Each user's data is small: a summary of their car is a few thousand tokens. So the retrieval is **structured retrieval from Room**:

- `ContextBuilder` asks the repositories for each consented scope and produces a compact JSON summary:
  - car profile
  - latest health board with verdicts
  - open findings
  - weekly and monthly trip totals plus the last 10 trips
  - A/C and cooling results
  - service history and next maintenance due
- It adds the **knowledge-pack** entries for the checks and findings involved, so the answers use the same plain-English explanations as the app.
- Raw samples are never sent, as the brief requires.

**Request layout:**

1. `system`: fixed instructions — novice owner; answer "Is it OK / Should I worry / What next"; advice, not a diagnosis; km, °C and ₹. **Cache breakpoint.**
2. A user content block with the car context, frozen for the whole chat thread. A "Refresh with latest data" button starts a new snapshot. **Cache breakpoint.**
3. The conversation.

Freezing the context gives cache hits on follow-up questions, and it lets "What will be sent" show exactly what was sent.

API facts as of the claude-api skill's model table (Nov 2026). Check them again when implementing:

| Topic | Proposal |
|---|---|
| Client | The official **Anthropic Java SDK** (`com.anthropic:anthropic-java`, built on OkHttp), called from Kotlin. Start with a short test to confirm it runs on Android at minSdk 29 and with R8 shrinking. If it doesn't, call the HTTP API directly with OkHttp and server-sent events. |
| Model (decided) | Normal questions use **`claude-sonnet-5-5`** ($2 in / $10 out per million tokens, cache reads $0.10). A **"Deep analysis"** button sends that one question to **`claude-opus-5-5`** ($4 / $20, cache reads $0.20). The button shows its higher estimated cost before sending. |
| Thinking and effort | Sonnet 5.5: `output_config.effort: "low"` for chat (the default is `high`). Deep analysis on Opus 5.5: `medium`, which is its default; set it explicitly anyway. Thinking can't be turned off on either model with `disabled`, so lower effort is the control. |
| Streaming | Always stream, and show the answer as it arrives. |
| Refusals | Check `stop_reason`. Turn on the server-side fallback (`fallbacks: "default"` with the `server-side-fallback-2026-07-01` beta). |
| Caching | The minimum cacheable prefix on current models is 512 tokens, which the system prompt plus context clears. Use the 5-minute TTL by default. Measure how long users wait between follow-up questions before considering the 1-hour TTL, which costs 2× to write. The cache belongs to one model, so the first Deep analysis in a thread pays to write the context into Opus's cache. |
| Cost | Before sending, show an estimate: token count for the context and question plus an assumed answer size, converted to ₹. After the answer, show the actual cost from `usage`. |
| Budget (decided) | **₹200 a month** by default, adjustable in settings. A warning appears at 80% (₹160), and sending is blocked at 100% until the next month or until the user raises the budget. With BYOK the phone enforces the budget. With hosted AI the server enforces it as the Pro plan's quota (section 9.4). |
| Errors | No internet, an invalid key (401), rate limits (429) and overload each get their own plain-language message. A failed answer is never saved as a reply. |

**Rough cost.** These figures are calculated, not measured. They assume about 6k tokens of context, a 600-word answer and ₹88 to the dollar. Check them with one real request in step 7b.

| Question | Sonnet 5.5 (normal) | Opus 5.5 (Deep analysis) |
|---|---|---|
| First question in a thread | ≈ $0.026 (≈ ₹2.3) | ≈ $0.05–0.09 (≈ ₹4–8, depending on how much it thinks) |
| Follow-up (context read from cache) | ≈ $0.012 (≈ ₹1) | ≈ $0.025+ (≈ ₹2+) |

At these prices, ₹200 a month covers roughly 100–150 normal questions. Most of each cost is the answer itself, because output tokens cost 5× as much as input.

### 9.2 One interface for BYOK and hosted AI

The switch from BYOK to hosted AI must not need rework, so the screens and `ContextBuilder` only see this contract in `:core:ai`:

```kotlin
interface AiGateway {
    fun ask(request: AiRequest): Flow<AiEvent>   // streamed
    suspend fun estimate(request: AiRequest): CostEstimate
    suspend fun quota(): QuotaStatus             // budget used / limit; local for BYOK, server for hosted
}

data class AiRequest(val threadId: String, val context: ContextSnapshot,
                     val history: List<ChatTurn>, val question: String, val mode: AiMode)
enum class AiMode { STANDARD, DEEP }             // the gateway maps modes to models; the UI never names a model

sealed interface AiEvent {
    data class TextDelta(val text: String) : AiEvent
    data class Source(val title: String, val ref: String) : AiEvent   // citations from hosted RAG; never sent by BYOK
    data class Usage(val inputTokens: Int, val cachedTokens: Int, val outputTokens: Int, val costInr: Double) : AiEvent
    data class Failed(val kind: AiError) : AiEvent // Offline, BadKey, QuotaReached, RateLimited, Refused, ServerError
    data object Done : AiEvent
}
```

Rules that keep the switch cheap:

- **The phone always builds and shows the context**, under the same consent scopes, in both modes. The hosted server receives the same `ContextSnapshot` it would have sent to Anthropic.
- **Model names stay inside the gateway.** `STANDARD` and `DEEP` map to Sonnet 5.5 and Opus 5.5 on the phone today. On the server, the mapping can change without an app update.
- **`Source` events exist from day one** even though BYOK never sends them, so the chat UI is ready to show "From: Ford Figo owner's manual, p. 112" when hosted RAG arrives.
- A setting (later, the Pro plan state) chooses `AnthropicDirectGateway` or `HostedGateway`. Nothing else in the app changes.

### 9.3 Version 1.1 (optional): read-only local tools

Instead of sending everything up front, give Claude a few **read-only tools** that run on the device against Room, for example `get_trips(range)`, `get_check_history(key)` and `get_service_records()`. They're limited by the same consent scopes, each call is shown in the chat, and none of them can reach `:core:session`. This lowers cost for broad questions. Version 1 doesn't need it.

### 9.4 The product: hosted AI in a Pro plan, with RAG on the server

```
App ── AiGateway ─┬─ AnthropicDirectGateway (BYOK: owner, testers) ─────────────────► api.anthropic.com
                  └─ HostedGateway ──HTTPS/SSE──► AI server (ours) ──────────────────► api.anthropic.com
                                                   │ 1 auth: account + Play Integrity, decided on the server
                                                   │ 2 quota: Pro plan allowance (replaces the phone's ₹ budget)
                                                   │ 3 retrieve: LangChain → Astra DB vector search over
                                                   │   manuals and DIY guides, filtered by make/model/year
                                                   │ 4 call Claude: system + passages (as cited documents)
                                                   │   + the phone's ContextSnapshot + question
                                                   │ 5 stream back as AiEvent (TextDelta, Source, Usage)
                                                   └ stores no car data by default; short log retention
```

**Why RAG belongs here and not on the phone.** Each user's car data is small and already structured, so the phone sends it directly (9.1). Manuals and DIY guides are the opposite: large, shared by every user of the same model, and needing a search to find the right page. That's what a vector database and embeddings are for, and the work happens once on the server for all users.

**Proposed server design** (it uses the owner's LangChain + Astra DB learning):

- **Ingestion:**
  - Split each source into passages.
  - Embed the passages and store them in **Astra DB** with metadata: make, model, year range, engine, system (cooling, A/C, charging …), source and page.
  - Anthropic doesn't offer an embeddings model, so this needs an embeddings provider: Voyage AI, which Anthropic's docs point to, or Astra DB's built-in embedding service. That's a decision for when the server is built.
- **Retrieval:**
  - A LangChain retriever filters by the car in the `ContextSnapshot`, so a Figo owner gets Figo pages.
  - The search query combines the question with the open findings, for example "coolant 105 °C at idle" plus "radiator fan".
- **Generation:**
  - Use LangChain's Anthropic chat-model integration, with the same STANDARD → Sonnet 5.5 and DEEP → Opus 5.5 mapping.
  - Send the retrieved passages as document blocks with Anthropic's citations turned on, and turn each citation into an `AiEvent.Source`.
  - Cache the system prompt, which costs the server less per question than BYOK costs the user.
  - It's one retrieval and one model call per question, so it's a plain request pipeline. No agent framework is needed.
- **Content rights (blocks building):** owner's manuals and workshop manuals are copyrighted by the carmakers and publishers. Indexing them needs permission or a licence. Until then, the corpus can be guides we write ourselves plus content that is clearly licensed for reuse.
- **Content safety:**
  - DIY passages are reviewed before they're indexed.
  - The system prompt sends anything involving brakes, airbags, steering or fuel lines to a mechanic.
  - Nothing tells the user to clear codes. The app stays read-only, and clearing codes hides problems from a novice.
- **Security:**
  - The organization's API key lives only on the server.
  - The server decides who may send requests from the account plus a Play Integrity verdict it decodes itself (the skill's rule), and never trusts a verdict cached on the phone.
  - Quotas are enforced on the server.
  - Moving to hosted AI changes who receives the data, so it brings the new consent screen, privacy policy and Data Safety update listed in 8.2.

---

## 10. Decisions (product owner, 7 Dec 2026)

| # | Topic | Decision | Reason |
|---|---|---|---|
| 1 | Modules | Separate modules for the core parts only. Features are packages in `:app`. | One developer. Full multi-module adds build complexity with no payoff yet. |
| 2 | Database encryption | Encrypt documents, attachment files and the API key in v1. No whole-database encryption. | Enough for now. Revisit when sharing with insurers or dealers arrives. |
| 3 | AI model and budget | Sonnet 5.5 by default. An optional "Deep analysis" button uses Opus 5.5. Budget ₹200/month, with a warning at 80%. | Explaining car data doesn't need the top model every time, and Sonnet halves the cost. Check the ₹ estimates once with a real request. |
| 4 | Lost connection | Same pause gap as engine-off. | One rule is simpler for novices, and it fixes the traffic-signal case. |
| 5 | Repo visibility and signing | The repo is public. Release signing is done **just before the AI chat, as step 7a** (8 Dec 2026), so user-facing features come first. It must also come before the APK is shared with anyone or the app stores documents. CI stops publishing the APK automatically in step 1 (approved). | Anyone can sign an APK with the committed key (8.3). Until signing is done, builds stay on the owner's phone. |
| 6 | Web app | Freeze `index.html`. Only keep the export format compatible. | The Android app is the product. |
| 7 | AI delivery | BYOK for v1, the owner and early testers. The funded version uses hosted AI in a Pro plan, with RAG over shared knowledge on the server (LangChain + Astra DB). Both sit behind one `AiGateway` (9.2). | A novice won't create an Anthropic Console account and paste in an API key. |
| 8 | Order of work | Features first: minimal build-tool upgrade → trip merging → design system and redesign with onboarding → dashboard → A/C & cooling → service history and re-check → release signing → AI chat (BYOK, owner only). Each item on its own branch with a pull request. | Gets visible value to users sooner. See section 11. |

Still open, to decide when the server is built: the embeddings provider (9.4), licensing for manuals (9.4), and Pro plan pricing and quota.

---

## 11. Order of work, mapped to the brief

The product owner's order (8 Dec 2026) puts user-facing features first. **Every row is its own branch and its own pull request**, and the app works after each one. Some items need more than one pull request, because merging trips needs the database first.

> **⚠ Reminder: release signing is scheduled as step 7a, just before the AI chat.** If plans change, it must still come **before** any of these:
> - sharing the APK with anyone, including posting it on the `app-latest` release for testers
> - storing documents in the app
> - storing an API key in the app
>
> Until then, the build is for the owner's own phone only. The committed debug key is public, so anyone can sign an "update" that would be able to read what the app stores.
>
> **CI shares the APK today without anyone asking.** `.github/workflows/android.yml` runs on every push that touches `android/**`, on any branch, and publishes the APK to the public `app-latest` release. Every feature branch would publish its build. Step 1 therefore changes CI (approved by the product owner, 8 Dec 2026):
>
> - **Every branch push and pull request:** CI builds and tests, then uploads the debug APK as a **workflow artifact**, so the owner can download it from the run page and install it on a phone for testing. Artifacts are kept for 14 days.
> - **The `app-latest` release:** published only when someone runs the workflow by hand.
>
> Note: on a public repo, any signed-in GitHub user can download a run's artifacts. That's acceptable for test builds that don't store documents or API keys. Until step 7a, every build is signed with the public debug key.

**Change of order (12 Dec 2026).** Steps 1, 3a and 3b are done. The product owner asked to see the redesign working on their own data before trip merging. So a first part of step 3c comes next, ahead of step 2: branch `feature/redesign-current-data`, released as **v0.4.0**. It connects the redesigned Home, Trips, Health, Car file (fuel) and Garage to the existing JSON files through one bridge file (`AppBridge.kt`), and loads them off the main thread. File formats, the logging service and every existing feature stay the same. It does not yet add ViewModels, Navigation3 or onboarding; those stay in steps 2c and 3c. Service history, documents, the dashboard editor and AI chat are still previews only.

| Step | Brief item | Branch | What lands | Notes |
|---|---|---|---|---|
| 1 | (prerequisite) | `build/toolchain-minimal` | CI builds and tests on every branch and pull request and uploads the debug APK as a 14-day workflow artifact. It publishes to `app-latest` only when run by hand (see the reminder). Gradle wrapper (pinned), version catalog. Add **only what step 2 needs**: KSP, Room 3, coroutines, lifecycle-ViewModel, DataStore, Hilt (Dagger). Raise Kotlin, KSP and AGP only as far as those require. | The big jump (AGP ≥ 9.2, compileSdk 37) waits for step 3a. The skill notes that Compose 1.12, Navigation3 1.2 and androidx.hilt 1.4 are what force it. |
| 2a | 1 Trip merging | `feature/trip-pause-resume` | `:core:obd` with `TripEngine` (pause/resume, gap setting) and the `ReadOnlyElm` allowlist, with replay tests from the field trips. Still saves to the existing JSON files. | Fixes the split-journey bug on its own. |
| 2b | (data safety) | `feature/restore-backup` | **"Restore from backup" in Garage.** It imports a `carpulse-export` JSON file (from Export all data) through the system file picker. It adds cars, fills, trips and the latest health results that aren't already in the app, matched by id. It never deletes or overwrites existing data. Before importing, it shows what it will add ("3 cars, 214 trips, 18 fills") and asks the user to confirm. It reports anything it skipped. **Also fixes Export all data so it includes every car's trips.** Today `Store.buildExport` keeps only the active car's trips when a car is selected, so a multi-car user's backup is incomplete. | Required by the data safety rule in CLAUDE.md. This is the export/restore path that step 2c's database migration and step 7a's signing-key change both rely on. Still uses the JSON storage. Step 2c reuses the same parser for its importer. |
| 2c | 1 Trip merging | `feature/data-foundation` | `:core:model`, `:core:database`, `:core:data`, the JSON importer, ViewModels for the current screens (no visual change), `LiveSession` replacing the static fields. The importer follows the data safety rule: import first, verify the counts, and keep the old JSON files until the import has succeeded (section 7). | Merge and split need trips in Room. This also moves disk reads off the main thread. |
| 2d | 1 Trip merging | `feature/trip-merge-split` | Merge with previous, Split here, the one-time "Combine trips less than 10 min apart?" prompt | |
| 3a | (prerequisite) | `build/toolchain-compose` | AGP ≥ 9.2, compileSdk 37, current Compose and Navigation3, androidx.hilt | Kept separate so a build break is easy to trace. |
| 3b | 2 Design system | `feature/design-system` | `:core:designsystem` (tokens, components, preview set), Navigation3 with `NavigationSuiteScaffold`, original adaptive icon with a monochrome layer | |
| 3c | 2 Redesigned screens | `feature/redesign-onboarding` | Onboarding flow and redesigned Home, Trips, Health, Car file and Garage, each with previews | May split per screen if the pull request gets large. The first part shipped early as `feature/redesign-current-data` (see the change of order above). |
| 4 | 3 Customisable dashboard | `feature/dashboard` | `car_pid_support`, knowledge pack, sensor catalogue, dashboard editor, presets | |
| 5 | 4 A/C & cooling | `feature/ac-cooling-card` | `PassiveAcDetector`, `CoolingWatch`, A/C & cooling card on Home and Health | |
| 6 | 5 Service history and re-check | `feature/service-recheck` | Service records, Fuelio CSV import, bill attachments, findings → "Sent to workshop" → re-check drive → before/after | Bill photos are stored encrypted (8.3). Documents aren't stored in this step. |
| 7a | (also pending) Release signing | `build/release-signing` | Private release keystore (made on the owner's laptop, never committed), passwords in GitHub Secrets, CI signs releases, `figo-debug.keystore` removed, `*.keystore` in `.gitignore`. Testers export their data, reinstall once, and use Restore from backup (step 2b). | Decided: done just before step 7, because step 7 stores an API key. Changing the signing key relies on the export/restore path from step 2b (data safety rule). CLAUDE.md is updated afterwards. |
| 7b | 6 In-app AI chat (BYOK, owner only) | `feature/ai-chat-byok` | `:core:ai` with the `AiGateway` contract (9.2), consent screens, Keystore-backed key storage, chat with Standard and Deep analysis, ₹200 budget with the 80% warning. Check the cost estimates with one real request. | Stores an API key, so it starts only after step 7a is merged. |

**Test data for steps 2b and 2c: the owner's real export.** The owner's own exported data, from real driving in the Figo, is the main test case for both restore and the database migration. Tests import it and check that the following come through unchanged:

- the number of cars, trips and fills
- each trip's distance, fuel and score
- the latest health results
- running the import a second time adds nothing, so there are no duplicates

**The real export must not be committed.** This repo is public, and the export holds the owner's driving history. The file stays on the owner's computer in a git-ignored folder (`android/testdata/private/`). Tests that need it skip with a clear message when it's missing, so CI still passes. A shortened, anonymised copy can be committed later as a permanent fixture, but only after the owner has reviewed it.

**Deferred** (not in the current order):

| Item | Why deferred |
|---|---|
| Document wallet and expiry reminders (rest of brief item 5) | Stores documents, so it needs release signing first. |
| Maintenance reminders (rest of brief item 5) | Not in the current order. It can follow step 6, since it uses the same service data. |
| DigiLocker, insurer, FASTag and PUC (brief item 7) | Depends on partnerships, and on the document wallet. |
| Hosted AI server for the Pro plan (9.4) | Its own repository and plan. The app side is only `HostedGateway`, because of 9.2. |

After step 1, CLAUDE.md gets an update for the new build commands, the module map and the test command. It's updated again after step 3a.
