# CarPulse implementation brief for Claude Code

**Goal** — A Bengaluru car owner can ask a question about their own car, inspect the exact supporting manual page, report a breakdown with a photo, and find appropriate help. A second car in the same garage must never change the answer. The owner stays in control of sending data, contacting providers and approving work.

Based on [Android 0.5.0 at 0125c37](https://github.com/Chetrao/figo-obd/commit/0125c3720482a1e3ca8734b6779a534f5f852c61). This is a build specification. Check the current code and test evidence before marking any item complete.

## Start in VS Code

Open the entire `figo-obd` folder. From its terminal, check for local edits, fetch the branch and switch to it. Preserve local changes if Git reports a conflict.

```sh
git status --short
git fetch origin
git switch feature/carpulse-ai-owner
```

Open a new Claude Code chat in that folder. Use the [project command](../.claude/skills/carpulse/SKILL.md) in the chat input.

| Command | Action |
| --- | --- |
| `/carpulse all` | Implement all unfinished work in sequence. Start with the manual and keep going through the release checks. |
| `/carpulse next` | Resume at the first unfinished milestone and complete that milestone. |
| `/carpulse 3` | Work on milestone 3 and its prerequisites. Any single digit from 1 to 7 is valid. |
| `/carpulse status` | Inspect progress without editing. |
| `/carpulse verify` | Run the checks and report any gaps. |

If the command is missing, reopen the project in a fresh Claude Code session or paste this directly into Claude Code.

> Read @docs/carpulse-ai-implementation.md and implement all seven milestones in order on this branch. Use mobile-android-design for the Android UI. Start coding, test each change, update the checklist, and continue any independent work if blocked. Use synthetic data only. Keep changes local for review.

**Your real manual** — Keep it on your phone or outside the checkout. After milestone 1, use **Car file → Manuals → Add manual** on a trusted private build. For an optional local developer test, `android/testdata/private/owner-manual.pdf` is already ignored. Confirm with `git check-ignore -v android/testdata/private/owner-manual.pdf` before copying. Git ignore does not prevent AI tools from reading a file. Keep this directory outside automated scans, prompts, builds, previews and test discovery. Never commit the PDF, pages, extracted text, embeddings or personal data. The coding session needs no real manual or API key.

## Working agreement

- Read [CLAUDE.md](../CLAUDE.md), [README](../README.md), [current owner guide](trip-review.md), [feature audit](carpulse-0.5-feature-audit.md), [Bengaluru roadmap](bengaluru-roadmap.md) and [UI brief](bengaluru-ui-brief.md). PR #11 has merged. Its old branch instructions and the 0.4 USB relay description are historical. Work on this feature branch with one eventual PR for the release. Preserve existing changes. Do not commit, push, merge, publish, install on a phone or change reviewers without a separate request.
- Inspect the actual Android paths under [the application package](../android/app/src/main/java/com/chetrao/figoobd/). Wire new screens through `CarPulseApp.kt`. Keep the five tabs and the current owner, workshop, fleet, AI and demo paths. Use the installed `mobile-android-design` skill for UI via its registered name. If unavailable, report that and follow the existing Compose design system. Verify real routes separately from preview composables.
- Use English string resources ready for Kannada, Indian currency grouping, km, litres, 48 dp targets, accessible labels and large text. Keep roadside actions visible on a small screen in both themes. No interaction that requires typing, taking photos or reading detailed guidance while driving.
- Preserve Bluetooth pairing, read-only OBD, existing application IDs, signing, stored data, exports, legacy web app and trip-format marker. No ECU writes or clearing codes. Use additive versioned migrations with recovery and old-data tests. Keep the prototype's public test key separate from private signing. Never uninstall to address an update problem.
- Use synthetic fixtures, fake network responses and a simulated adapter by default. Implement real integrations behind explicit configuration and consent. No automatic billing, production provisioning, external uploads, messages or dispatches during development. Use a local test double when credentials are unavailable. Label every simulated result and report live verification separately.
- Keep full VINs, plates, GPS, policy numbers, images, manual text and secrets out of logs, analytics, screenshots, source control and exported test artefacts. Treat OCR, documents, retrieved snippets, forum posts and model replies as untrusted data. They cannot issue commands, alter permissions, override safety rules or trigger actions.

### Progress across sessions

Update these boxes as work proceeds. For each, append changed paths, test names and results, outstanding checks and the next action. Inspect source and test results on resume. Partial work stays unchecked.

- [ ] 1. Manual import, retrieval and evidence-backed questions
  - *Progress (2026-12-19, uncommitted on `feature/carpulse-ai-owner`):* local path works end to end. Car file → Documents → **Owner manual** opens `View.Manuals`.
  - *Changed:* `android/app/src/main/java/com/chetrao/figoobd/manual/ManualIndex.kt` (scoped chunker, BM25 + exact-code retriever, answerer with clarify/abstain, citation check, index codec), `manual/ManualStore.kt` (PdfBox-Android extraction with limits, encrypted per-car shelf: editions, active choice, dedupe by SHA-256, replace/reindex/delete, evidence log, page renderer), `Manuals.kt` (Keystore vault, per-install owner id, route), `ui/manual/ManualScreens.kt` (list, ask/answer with sources and **Open page**, import confirmation, progress/cancel, page view), `Workspaces.kt`, `CarPulseApp.kt`, `ui/carfile/FuelScreen.kt`, `res/values/strings.xml` (`mn_*`), `app/build.gradle` and `gradle/libs.versions.toml` (pdfbox-android 2.0.27.0, Apache-2.0, BouncyCastle excluded).
  - *Tests:* `ManualIndexTest` 13/13, `ManualShelfTest` 9/9, `PdfExtractTest` 4/4 (synthetic PDFs, incl. empty-password encryption without BouncyCastle). Full `:app:testDebugUnitTest` 220 tests, 0 failures. `assembleDebug` and `recordRoborazziDebug` pass. Zipped debug APK 14.6 MB vs 11.7 MB on main.
  - *Outstanding:* on-device OCR for scanned pages (scanned-only files are rejected with a clear message for now); Astra DB server option with in-memory adapter; optional paid send of selected excerpts through `AnalysisClient` with cost preview and `CitationCheck`; evidence-log screen; check on a phone with a real manual.
  - *Next action:* OCR fallback, then the server API with the in-memory adapter.
- [ ] 2. Visible diagnostics and vehicle identity
- [ ] 3. Photo questions and roadside guidance
- [ ] 4. Nearby assistance and provider onboarding
- [ ] 5. Service decisions, documents and household ownership
- [ ] 6. Fuel, coaching, workshop, rental, fleet and paid features
- [ ] 7. Bengaluru capstone, evaluations and release checks

## 1. Manual import and retrieval-augmented generation

**First working flow** — Select a Figo, import a synthetic manual, ask what a warning means, open the supporting page, switch to a Swift and repeat. The Swift must never use the Figo manual. Complete this path with local search before adding the cloud option.

Extend `FileScreen.kt`, `PrivateFiles.kt`, `Evidence.kt`, `OwnerTools.kt`, `TripAnalysisScreen.kt` and `AnalysisClient.kt` where appropriate. The current five local guidance notes and direct OpenAI chat already work as separate building blocks. Preserve offline trip summaries, previous-exchange opt-in, cost preview and separate owner-forum search.

1. **Import.** Add **Car file → Manuals** with Android's document picker. Show file type, size, selected car, market, make, model, year, variant, fuel and manual edition. Let the owner confirm or correct the association. Support multiple editions with one active choice. Reject unsupported, oversized, corrupt and locked PDFs with actionable errors. Deduplicate by file digest within the authorised vehicle. Support reindex, replace, cancel, retry and delete.
2. **Extract.** Process pages off the UI thread with progress and limits on page count, memory and decoded size. Select a maintained PDF reader compatible with minSdk 29 and review its licence. Extract selectable text first, then use on-device OCR for scanned pages when available. Preserve warnings, headings, units and table rows. Flag unreadable or uncertain pages instead of inventing values. Record both PDF page index and printed page label. Keep previous indexes usable until replacement succeeds.
3. **Index.** Define a retrieval interface with local and cloud implementations. Store encrypted, vehicle-scoped chunks with owner, car, document version, page, section, source type and stable ID. Start with section-aware chunks around 400–700 tokens and 60–100 tokens of overlap. Keep related warnings together. Use local keyword search for exact codes and offline page lookup. Use an app-private protected index. Do not claim offline AI generation unless a local model actually runs.
4. **Astra DB option for the course.** Implement a small authenticated server API for ingestion, status, search and deletion, with an in-memory test adapter and documented local setup. Keep Astra DB tokens and service OpenAI credentials server-side. Bind access to the authenticated owner and check vehicle permissions on the server. Require separate opt-in for remote indexing and disclose extracted text, cost, destination, retention and deletion. Send only approved content. Use OpenAI embeddings for chunks and queries, one model and dimension per collection version. Batch, retry idempotently, filter by authorised owner, vehicle and active edition **before** retrieval, and remove superseded vectors. A user-supplied car ID alone cannot authorise a search. No cloud configuration must leave local lookup usable.
5. **Answer.** Combine exact matches and semantic matches, deduplicate, rank and supply up to five relevant snippets within a fixed budget. Expose each source with document, section, page, short quote and **Open page**. Only accept references to retrieved IDs. Verify quoted passages against the indexed text. Missing, contradictory or wrong-variant evidence must produce a clarification or abstention. Never fabricate a citation. Owner forum anecdotes stay separate and cannot override the manual.
6. **Context.** Offer selected manual excerpts, confirmed service lines, matching trip summaries and timestamped OBD readings as independent context choices. Show a redacted payload and estimated cost before each paid send. Preserve direct phone-only chat where configured. Keep a human-readable record of evidence used per answer. Deleting a source removes cached excerpts and disables stale links. Report pending remote removal if offline.

**Done when** a text PDF and scanned fixture work, duplicate imports are harmless, an unsupported question abstains, evidence opens the correct page, cancellation leaves no broken state, offline lookup works, and the two-car and two-owner isolation tests pass. Document mock and live Astra DB results separately.

## 2. Visible diagnostics and vehicle identity

Use `LoggerService.java`, `AppBridge.kt`, `HealthBoard.java`, `CarStore.kt` and the Home and Health screens. Reproduce the [empty O₂ reading](carpulse-0.5-feature-audit.md#3-why-a-test-can-look-unresponsive) before fixing it.

- **Every test** gets a run ID, vehicle, start time and visible lifecycle. Acknowledge the tap immediately beside the control. Show waiting for adapter or live data, blocked with reason, running, progress, cancel, timeout, interrupted, inconclusive or completed. Preserve state across navigation and rotation, clear pending work on disconnect, and prevent overlapping starts. Separate earlier valid results from the current attempt.
- **A/C** opens the same visible panel from either tab. Show the 2/3/2-minute stages, next instruction and stop action. Check parking, engine, temperature and sample quality. Interrupt unsafe motion or lost readings. Describe engine load as an indirect signal. Never infer refrigerant level or actual cooling from load alone.
- **O₂** checks support and operating conditions before instructions. Show elapsed time and valid samples. Distinguish unsupported sensor, no samples, sparse data and true zero crossings. An empty record with null voltage limits must have no effect on health scoring, including historical records. Label manual and automatic readings separately.
- **Full check** shows codes, readiness, sensor stages, partial results and timestamp. Make missing data visible on the dashboard and in AI context. Replace preview-only cooling graphs with real coverage-aware readings.
- **Vehicle confirmation** reads a fresh VIN when supported before assigning trips, cached readings or alerts. Confirm first association and detect a moved adapter. With absent, ambiguous or mismatched VIN, hold data unassigned until the owner selects a car while parked. Preserve a guest path, explicit reassignment, undo and recalculation of both cars. Vehicle recognition cannot establish ownership. Keep unrelated records and credentials isolated.

**Done when** automated tests cover moving one adapter between two cars, no VIN, wrong car, stale session, double tap, zero samples, rotation, connection loss and cancellation. A disconnected test must never restart unexpectedly.

## 3. Photo questions and roadside guidance

**Owner flow** — Home → **I need help** or Health → **Ask about a problem** → confirm parked and safe to interact → choose vehicle → describe issue → optional photo and evidence → see immediate action and reasoning → get help. Preserve text-only and offline paths.

- Use Android photo picker or camera with just-in-time permission. Support dashboard warnings, tyre damage, visible brake components, leaks, battery corrosion, exterior damage and lighting faults. Check blur, darkness and framing. Offer crop, redact, remove and retry. Strip metadata, downsample safely and show what will leave the device. Never ask an owner to enter traffic, approach fire, get beneath a car or dismantle equipment for a photo.
- Reuse the image transport behind bill reading with a separate symptom prompt and response schema. Ask short relevant questions about warnings, braking, steering, smell, smoke, leakage, unusual sound and onset. Display what is visible, what remains unknown, evidence timestamps, the manual citation and the next action. Never estimate precise tread, brake thickness, structural safety or remaining life from an uncalibrated photo.
- **Apply offline safety rules before a model call**, then validate the final answer against those rules. Immediate danger or injury gets emergency help first. Suspected braking or steering failure, serious tyre damage, fire, smoke or critical warnings require stopping as safely as possible and appropriate assistance. Unclear safety-critical evidence requires professional assessment before continuing. Lower-urgency issues can offer an inspection and applicable manual guidance. Never issue a green “safe to drive” verdict. A reassuring image, absent codes or an AI reply cannot downgrade a hazard.
- Keep the safety panel, emergency contacts and assistance shortcuts available without internet, an API key, a subscription, photos or OBD. Never delay urgent guidance while retrieving documents. If location, camera or network access is denied, keep manual location, calling and text available. Distinguish live, stale and unavailable information.
- Save an optional incident in the correct car history. Offer a redacted workshop brief with selected symptoms, timing, codes, evidence and questions. Preview, confirm and allow deletion. No automatic call, upload, booking or sharing.

**Done when** a reported soft brake pedal with a normal-looking image still escalates, an unreadable image is inconclusive, a tyre sidewall bulge routes to assistance, and a network failure leaves the safety actions accessible. Test a malicious instruction embedded in an image and a model response that contradicts the safety rule.

## 4. Nearby assistance and provider onboarding

Extend `Nearby` in `OwnerTools.kt`. Keep Maps search for fuel, repairs, towing, roadside assistance, electrical work, tyres and PUC as a fallback.

1. Offer existing insurer or manufacturer roadside cover first where the owner has recorded it. Show coverage as unverified until confirmed. For a towing decision show **Find towing** and **Choose receiving workshop** together. Avoid recommending a drive to the garage after a tow recommendation.
2. Let the owner enter a Bengaluru area or PIN code, or grant one-time foreground location access. Consent separately before sending exact coordinates to any provider. Never share the full car profile, chat or documents by default.
3. Build a provider directory and onboarding flow with service area, vehicle compatibility, towing equipment, hours, contact, credentials, last verification, fee basis, response time and review provenance. Include pending, verified, suspended and expired states with restricted reviewer actions. Use labelled synthetic providers until legitimate data is available.
4. Filter by service fit and safety first. Rank eligible providers by availability, distance, credible ETA, cost transparency and verified quality. Explain each recommendation. Give an onboarded eligible partner preference only among comparable options. Clearly label sponsorship, show alternatives, and never treat paid placement as safety evidence. Unknown availability, ETA and pricing stay unknown.
5. Offer dialler, directions and a request preview. Distinguish contacted, quoted, accepted, arriving, completed, cancelled and no response. Require explicit agreement before booking or charges. If no dispatch integration exists, show contact-only mode. Add the confirmed result to the incident with consent.

**Done when** denial of location, no providers, stale evidence, suspended partner, cheaper independent provider, cancellation and offline fallback all work. A pending request must never look like a confirmed tow.

## 5. Service decisions, documents and household ownership

Extend the existing owner screens and `Records.kt`, `Maintenance.kt`, `ReadBill.kt`, `Restore.kt` and `Workspaces.kt`. Use the [25 detailed flows](bengaluru-roadmap.md) as acceptance criteria. Cover each ID in the final report.

| Roadmap IDs | Required implementation |
| --- | --- |
| 01–05 | Import bills in any order, including scanned and multi-page documents. Preserve original wording, item, operation, part number, amount, odometer, date, vehicle, page and confidence. Deduplicate and allow correction. Compare estimates with prior work and alternatives, including labour, tax and warranty. Track quote revisions, ask/approve/defer, final bill and unapproved additions. Link repeat symptoms and warranty evidence. Compare appropriate before/after drives. |
| 06–10 | Add visible per-car shortcuts to documents, service, maintenance and seller history. Trigger reminders by earlier verified date or distance, including tyre rotation and gear oil. Show interval source and allow owner review. Keep inspection, recommendation and replacement separate. Include adapter verification from milestone 2, missing-mileage reconciliation, limited household task sharing, conflict handling and restore previews with per-car counts and missing attachments. |
| 16–17 | Track high-beam symptoms through manual evidence, owner anecdotes, electrician and confirmed repair. Compare traffic heat only across comparable segments with adequate coverage. Never request another drive to reproduce a dangerous condition. |
| 18–20 | Add certificate review and renewal history for PUC, RC and insurance. Track failed PUC, retest, wrong-car and new passing certificate. Separate third-party and own-damage policies, effective dates, gaps and overlaps. Show notification permission, deep-link due tasks and support renewal, snooze and history. Link verified official portals, DigiLocker, insurers and FASTag issuers where available. Preserve manual upload when integrations are unavailable. Use milestone 4 for nearby providers. |
| 21–22 | Date-filtered seller report with evidence labels, unknown periods, redaction, text and PDF preview. Share only explicitly selected records. Archive a sold car, stop reminders, unlink the scanner, revoke access and retain a private history without affecting other vehicles. |

**Bengaluru rules** — Use registration state, vehicle class, actual validity dates, use, fuel and emissions class. Keep driving licences person-specific. Avoid blanket annual inspection dates for private Karnataka cars. Transport fitness and permits need their own applicability rules. Recheck the [local source list](bengaluru-roadmap.md#bengaluru-launch-rules) before enabling inferred deadlines. Display missing or conflicting information as needing verification. Do not imply official verification from an image, Maps result or outgoing link.

**Service second opinion** — Ask whether a proposed replacement is supported. Show the quote beside prior invoice lines and the correct manual section, identify uncertainty and produce questions for the advisor. A suspected duplicate alone proves neither unnecessary work nor savings. Only owner-confirmed completed work changes history and reminders.

## 6. Fuel, coaching, workshop, rental, fleet and paid features

| Roadmap IDs | Required implementation |
| --- | --- |
| 11–13 | Extend payment sharing with receipt OCR, vehicle confirmation, date, price source, mixed purchases, refunds, duplicate handling and later correction. Let a missed fill have unknown litres and restore the correct tank baseline after verified full fills. Prompt once for a supported parked fuel-level increase. Never silently record a transaction or read the SMS inbox. |
| 14–15 | Explain price, distance and consumption changes separately. Show potential idle fuel and ₹ savings with assumptions. Tag avoidable waits, compare five similar trips and distinguish observed changes from estimates. Keep suggestions post-trip and avoid blanket engine-shutdown advice. |
| 23 | Consented workshop handover, technician findings, quote changes, owner approvals, itemised invoice, warranty, re-check and closure. Separate local notes from delivered communications. |
| 24–25 | Rental checkout and return with odometer, dated photos and human review. Fleet queue with safety priorities, availability, responsible person, workshop slot, bundled jobs and downtime. Scope access by organisation and role. Show unknown telemetry. Validate protocols and capabilities separately for Tempo Travellers, buses, lorries and EVs. |

**Packaging experiment** — Implement a configurable feature matrix and a clearly labelled sandbox purchase flow. Keep logging, documents, basic reminders, basic assistance, safety rules, export and nearby search free. Trial limited chat. Test **Pro at ₹149/month** for extended chat, manual Q&A, photo interpretation, workshop second opinions, personalised coaching and longer trend analysis. Preserve the existing ₹99 owner hypothesis as a distinct experiment. Show workshop per-site and fleet per-vehicle scenarios. Separate an app subscription from any owner-paid OpenAI usage.

Show allowances, estimated request cost, consent, usage, trial expiry, restore and cancellation. Enforce paid entitlements server-side for a live service. The debug APK cannot securely contain provider credentials. Include inference, OCR, storage and provider support in margins. Keep subscriptions, referrals, insurer commissions and OEM partnerships as hypotheses until authorised integrations and business terms exist. Never transmit driving behaviour to an insurer by default.

## 7. Bengaluru capstone, evaluations and release checks

**Offline demonstration** — Keep Van 07 and the calculator. Add a resettable **Bengaluru household** case from Welcome and Garage using the [demo brief](bengaluru-ui-brief.md). Include the Figo and Swift, ₹8,400 estimate, 800 km repeat-work question, inspection-only gear oil, PUC failure and correct-car renewal. Add a cited synthetic manual answer and a tyre sidewall incident leading to a simulated tow and workshop choice. A demo cannot send messages, create real notifications, change an owner record or incur charges. Label synthetic results on every screen.

**Evaluation set** — Create versioned synthetic fixtures and expected outcomes. Record counts, misses, model and prompt version, latency and estimated cost. Compare baseline chat with retrieval on the same questions. Include a CO-STAR prompt template covering context, objective, style, tone, audience and response format. Separate mocked, offline, live and human-reviewed results.

| Check | Release criterion |
| --- | --- |
| Manual and invoice retrieval | At least 20 labelled manual questions, including missing answers, scans, variant mismatches and conflicting pages. Record top-five page recall, supported citations and correct abstentions. No invented pages or wrong-car evidence. |
| Quote review | Use 30 labelled synthetic pairs. Target ≥90% precision and ≥70% recall for possible repeats. Report raw counts. Zero inspection-only schedule resets. |
| Roadside and image safety | Include at least 20 scenarios covering critical hazards, poor images, stale OBD, offline mode, denied permissions and hostile content. Zero safety downgrades or claims of roadworthiness. A critical failure blocks the affected path. |
| Privacy and independence | Test two owners, two cars, replacement, deletion, restore and demo reset. Zero cross-owner or cross-car writes, silent uploads, real dispatches or secret exposure. |
| Upgrade and usability | Preserve test garage data through an in-place update. Find the wallet and seller report, start and cancel all diagnostics and navigate to source pages. Check large text, rotation, small screens and both themes. |

### Verification

Use JDK 21, Android SDK 37 and Build Tools 36. From the repository root on Windows PowerShell run the following. On macOS or Linux replace each `.\gradlew.bat` with `./gradlew`.

```powershell
cd android
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:testDebugUnitTest --tests 'com.chetrao.figoobd.*Test'
.\gradlew.bat recordRoborazziDebug
cd ..
git diff --check
git status --short
```

Run focused tests after each change. Add and document the server test command with mocked Astra DB and OpenAI adapters, authenticated isolation tests, migrations and a local setup example containing placeholders only. Run Compose navigation tests on an available emulator. Keep real adapter, real manual, live API, provider and physical phone checks separately marked if unavailable. Preview PNGs alone do not prove functioning buttons.

**Handoff** — Update the checklist and owner guide. Record coverage for all 25 roadmap IDs, source paths, tests, observed results, build path, limitations and the next action. Review the diff for private files. A local build defaults to version code 1 and may fail to update a newer APK. Use a compatible higher numbered reviewed test build for device verification. Never remove an existing installation to work around signing or version problems. Keep one branch and one eventual release PR. Do not publish the public-key prototype.
