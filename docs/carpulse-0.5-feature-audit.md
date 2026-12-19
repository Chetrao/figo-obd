# CarPulse Android 0.5 · Feature audit and pending work

**19 December 2026 · Bengaluru owner pilot**
Compared [main at a25e997](https://github.com/Chetrao/figo-obd/tree/a25e997aa8eeab12a5b2b35849ad93d3d91a1112) with [PR #11 at f33e69a](https://github.com/Chetrao/figo-obd/tree/f33e69a9b3eef42920389920da5a17187e948921). This is a source and build audit with one isolated diagnostic test. The installed phone, adapter and ECU were unavailable for testing.

**First priority** — Make every test visibly acknowledge the tap, prevent missing data from producing a fault verdict and verify the selected vehicle before recording. The wallet, service entry and basic seller report already have routes in the 0.5 branch. Improve those routes before building duplicate screens.

## 1. Identify the installed app

Check **Garage → bottom of page → Version … (build …)**. Record the full string and where the APK came from.

| What you see | What it means |
| --- | --- |
| 0.4.0 or 0.4.0-test.* | The [main branch Car file](https://github.com/Chetrao/figo-obd/blob/a25e997aa8eeab12a5b2b35849ad93d3d91a1112/android/app/src/main/java/com/chetrao/figoobd/ui/carfile/FuelScreen.kt) deliberately displays “Service history is coming” and “Documents are coming”. Changing permissions cannot unlock those screens. |
| 0.5.0-test.28 | [Android build #28](https://github.com/Chetrao/figo-obd/actions/runs/49289554201) succeeded on the open release PR. GitHub listed [figo-health-logger-debug-28](https://github.com/Chetrao/figo-obd/actions/runs/49289554201/artifacts/16752241572) at review time. Artifacts expire after 14 days. A successful build does not confirm installation or vehicle compatibility. |
| Another 0.5 build | Compare the source revision with the audited build. If a selected vehicle still shows placeholders, capture the version, the whole Car file screen and the APK source. Redact personal details. |

For an update, stop logging while parked and back up the garage first. Keep original attachments separately. Use **Update** if offered. **Do not uninstall or clear storage** to resolve a version or signing conflict. The private `.owner` app has separate storage. The test APK uses a public debug key. Use synthetic files for testing. See the [upgrade guide](trip-review.md#upgrade-safely).

## 2. Where to find the owner features in 0.5

Select a car in **Garage** and exit the demo. **Car file opens on Fuel**. Switch sections at the top of the screen. These routes come from the running app code, independently of design previews.

| Task | Tap path and current capability | Remaining gap |
| --- | --- | --- |
| PUC, insurance and RC | **Car file → Documents → Document wallet & expiry dates → Add document**. Choose the type, enter the printed expiry as YYYY-MM-DD and save. The attachment is optional. FASTag, licence and inspection labels also exist. | Manual wallet and Open DigiLocker shortcut only. No insurer account, policy purchase, automated PUC verification, FASTag sync or renewal portal. A file alone cannot set an expiry. |
| Check all reminders | **Garage → Maintenance → All** or select one car. Home lists due items for the active car. Allow Android notifications for background alerts. | Daily checks are inexact. A changed 30-day, 7-day, tomorrow, due or overdue window can trigger one combined alert. Tapping opens the app. Add a direct link to the relevant tasks and show notification status. |
| Upload service history | **Car file → Service → Service history & bills → Add service**. Enter work, date and odometer. Attach one JPEG, PNG or PDF up to 5 MB and save. **Import CSV** accepts Fuelio service rows. | Optional **Preview bill for AI entry** sends a reviewed image only after consent. PDF extraction covers page one. Verify the draft before saving. Multi-page reconciliation remains open. |
| Tyre rotation or gear oil | **Garage → Maintenance → select car**. Start from an earlier service or create one reminder per item. Enter the last verified work and time or distance interval. | The owner sets intervals. A multi-item invoice does not automatically create verified schedules. |
| Seller report | **Car file → Service → Seller report → Preview → Share this report**. The selected car’s dated service descriptions, odometers and estimated mileage are shared as text. | No date filter, proof labels, automatic free-text redaction or PDF. Check descriptions for personal data. Bills, amounts, workshop names, notes, documents and trips are omitted. |
| Car identity | **Garage → Your cars**. Select the car and its adapter before logging. Stop logging before moving the scanner. | The Bluetooth adapter can move. No automatic identity check protects a new trip. Until fixed, verify the selected profile manually each time. |

**Findability check** — Give a first-time owner a sample bill and a PUC expiring in seven days. Without prompting, can they save both, locate the reminder and preview a seller report? Add labelled shortcuts for Documents, Service history and Seller report on the selected car, plus a visible confirmation linking to the saved record.

## 3. Why a test can look unresponsive

**Current behaviour.** Logging means the Android service exists. It can still be connecting, retrying or waiting for the car. Start sets a request flag. The service consumes flags only when polling reaches `autoTasks()`. While A/C is active it defers O₂ and full checks. The controls do not clearly represent that wait.

| Test | What the source does | What to change before relying on it |
| --- | --- | --- |
| A/C | Home and Health both request the test. Neither moves the owner to progress. The running panel and **Stop test** are at the **top of Health**. Start is near the bottom. Low or missing RPM can put a rejection at the top too. The phases are 2 min off, 3 min on and 2 min off. | Open progress at the tap location with current action, stage, countdown, sample health and Stop. Block duplicate starts from Home. Require safe stationary conditions and sufficient data in each phase. Load changes are indirect evidence. The app cannot measure refrigerant pressure or vent temperature. |
| Oxygen sensor | A brief RPM prompt appears when the request is made, before the service accepts it. There is no dedicated running panel. The manual path polls OBD command `0114` for about 8 seconds. The latest reading appears under **Front O2 sensor response**. Automatic tests can update that same result. | Check sensor type, support, temperature and operating conditions before prompting. Show actual start, elapsed time, valid samples, completion time and manual vs automatic origin. An unsupported or incomplete run must remain inconclusive. |
| Full health check | A request message and logger status exist. The Health summary refreshes from saved data. Its previous timestamp may remain visible while the request waits. | Show queued, reading codes, monitors, sensors, partial or complete, then link to the results for this request. Identify unavailable sections. |

On 0.4 the UI also treats **any** non-empty A/C text as running. The 0.5 branch separates that flag. It still puts feedback above the controls. A tap or brief prompt alone cannot establish that any particular test ran. Do not change engine speed based on a transient message. Use simulated data for interruption and movement checks.

### Reproduced O₂ error

An isolated JVM check ran the unchanged `HealthBoard.build` with a stubbed store. The middle case mirrors the record produced by an empty manual capture. No physical sensor was involved.

| Input supplied to the health board | Observed | Required |
| --- | --- | --- |
| No saved O₂ record | Unmeasured | Unmeasured |
| 0 samples, null min/max, 0 crossings | **Bad**, “0 switches in 8 s, range 0.00–0.00 V” | **No usable data**, excluded from the health score |
| 24 synthetic samples, 0.10–0.85 V, 6 crossings | OK | Retain as a control for valid data |

The manual request bypasses the automatic path’s sensor-support check. Missing voltage bounds default to zero in the verdict. The summary deducts 30 points per bad check before clamping. A similar risk exists for A/C because phase averages can default to zero. Add coverage guards before scoring or replacing a valid result. Check stored results too.

### Release blockers and acceptance criteria

- [ ] **Diagnostic feedback.** Give each request a run ID and vehicle ID. Show immediate receipt, waiting with reason, accepted, running, then a timestamped result or explicit rejection, cancellation, timeout or interruption. Keep the active state visible on Home and Health, including after rotation. Keep a previous valid result separately dated.
- [ ] **Safe test execution.** Allow one manual run at a time. Clear pending flags on stop, disconnect, car change or timeout. Prevent delayed starts after reconnect. Stop guided stationary tests on motion or lost required readings. Handle unsupported sensors, no samples, sparse samples and valid zero readings separately. Never score an invalid capture as a fault or a pass.
- [ ] **Vehicle verification.** Read a fresh VIN where supported before writing vehicle-specific data. Ask the owner to confirm the first association. If another car is detected, offer the matching profile or leave the trip unassigned. If VIN is absent or unreliable, require explicit car selection for that session. Never silently use a cached VIN. A VIN identifies a vehicle and cannot prove legal ownership.
- [ ] **Recovery.** Test a single adapter moved from a Figo to a Swift. Until confirmed, neither vehicle’s health, trips, mileage, reminders nor AI context may change. Support correcting an assignment, recalculating both vehicles and undoing the correction. Keep full VINs out of shared reports and AI payloads.

## 4. All 25 Bengaluru roadmap flows

IDs match the [Bengaluru roadmap](bengaluru-roadmap.md). **Partial** means a working code path covers part of the flow. **Open** means the core action is missing. These statuses describe the reviewed 0.5 source. They do not certify a phone test.

| ID | Owner or operator task | Current 0.5 support | Remaining acceptance check |
| --- | --- | --- | --- |
| 01 | Import old bills | Partial · manual entry, single-page draft and CSV deduplication by ID | Re-import the same scanned bill in any order without duplicate costs. Check vehicle, pages, conflicting mileage and corrections. |
| 02 | Catch repeat work | Open | Show the prior invoice line, date, page and km. Distinguish inspected from replaced, and engine from cabin filters. |
| 03 | Compare estimates | Open | Match quantities, parts, labour, tax and warranty. Flag missing scope before comparing totals. |
| 04 | Approve changes | Open | Preserve the original estimate, record each decision and reconcile the final invoice. Only verified work resets a reminder. |
| 05 | Reopen a complaint | Partial · local case, reopen, before/after figures for latest service | Link repair, warranty, owner feedback and comparable drives. Show uncertainty for missing evidence. |
| 06 | Maintain a low-use car | Partial · per-item date and distance rules | Show the first trigger and interval source. Require confirmed work before resetting. Check short-trip guidance against the correct manual. |
| 07 | Move the adapter | Partial · manually chosen profile | Enforce the vehicle verification and correction checks above before saving any readings. |
| 08 | Reconcile mileage gaps | Partial · baseline plus logged trips | Compare a dashboard or receipt reading, record unexplained distance and update deadlines without inventing journeys. |
| 09 | Share a household task | Open | Assign one renewal with limited access. Resolve duplicate completions and keep other vehicle data private. |
| 10 | Change phones | Partial · restore missing IDs and preview aggregate counts | Show per-car differences, missing attachments and conflicts. Preserve originals and exclude credentials. |
| 11 | Confirm a fuel payment | Partial · shared text, amount review, profile price, duplicate check | Verify price source and date, refunds and mixed purchases. ₹2,000 less ₹200 groceries at ₹100/L gives 18 L after confirmation. No inbox scanning. |
| 12 | Recover a missed fill | Partial · missed and estimated intervals excluded from calibration | Record unknown litres independently. Show the next valid full-tank baseline and let a receipt repair the gap. |
| 13 | Notice a cash refill | Open | Prompt once for a supported, sustained fuel-level increase. Never create a purchase without approval. |
| 14 | Explain commute cost | Partial · trip costs and totals | Separate distance, price and consumption across comparable journeys. Price changes alone must not trigger faults. |
| 15 | Coach prolonged idling | Partial · estimated litres and ₹ after the first minute of each qualifying wait | Tag avoidable waits and compare five similar trips. Separate estimated opportunity from measured change. Avoid automatic shutdown advice. |
| 16 | Resolve a failed high beam | Partial · symptom chat, optional forum search and nearby electrician | Record side and onset, cite the right manual, label anecdotes, then capture the repair and functional check. |
| 17 | Investigate traffic heat | Partial · repeat high readings and workshop comparison | Compare stationary segments, duration, peaks and coverage. Never request another unsafe drive to reproduce an alert. |
| 18 | Renew PUC after failure | Partial · document, reminders and Maps search | Keep the failure and prior certificate. Show retest needed. Verify car and actual passing certificate before retiring the old reminder. |
| 19 | Renew insurance early | Partial · generic insurance record and expiry | Separate third-party and own-damage dates. Detect gaps and overlaps. Preserve history and activate future cover on its effective date. |
| 20 | Find help | Partial · fuel, PUC, inspection, workshop, tyres, electrical repair and towing searches | Distinguish breakdown from routine service. Show authorisation uncertainty, coverage, booking and outcome. Label paid listings if introduced. |
| 21 | Share seller history | Partial · per-car text preview and share | Select dates and entries, flag evidence gaps, redact free text and preview exactly what leaves the phone. |
| 22 | Sell one vehicle | Open | Export only eligible records, archive the car, silence alerts, unlink the adapter and revoke shared access without deleting other cars. |
| 23 | Collaborate with a workshop | Partial · shareable handover and local issue tracking | Capture consent, technician findings, approvals, invoice and warranty. A local status change cannot prove delivery. |
| 24 | Hand over a rental | Open | Compare dated photos, defects and odometer at checkout and return. Require human review of differences. |
| 25 | Allocate a fleet slot | Partial · local priority list, flags and workshop link | Schedule by safety and availability, bundle jobs, assign responsibility and count downtime through return to service. |

For Bengaluru, use the actual document, vehicle class, fuel, registration state and emissions standard. Keep a driver’s licence separate from vehicle records. Avoid a blanket annual inspection rule for Karnataka private cars. Recheck the [local rule sources](bengaluru-roadmap.md#bengaluru-launch-rules) before enabling automatic legal deadlines. A Maps listing cannot establish authorisation.

## 5. Other commitments and delivery order

1. **Protect data and fix diagnostics first.** Complete the four release blockers. Preserve read-only vehicle access, identifiers, old trips, local attachments and update compatibility. Keep public distribution blocked until private signing and a tested migration path are in place.
2. **Make everyday tasks easy to find.** Complete the shortcuts and notification checks above. Test PUC, insurance, service, seller preview and restore on two cars. Keep existing trip gap and reversible merge controls, per-car dashboard presets, sensor selection, resizing and ordering. Add clearer unavailable-reading explanations, a real cooling trend and the source of each estimate. The sample cooling graph is a preview.
3. **Deliver the Bengaluru demo and owner pilot.** Keep the current offline Van 07 case and pricing calculator. Add the [household demo](bengaluru-ui-brief.md) with the ₹8,400 estimate, 800 km comparison, PUC failure, wrong-car rejection, correct renewal and reset. Use synthetic data isolated from the owner garage. Start real workflows with 01–06 and 18–21.
4. **Ground the AI answers.** Garage → AI configuration and Health → Review my trips already support direct OpenAI requests without USB. Symptom chat offers optional Reddit and Team-BHP search. Current retrieval uses a small set of local notes. Add manual upload, model/year/variant filtering, page citations and vehicle-scoped invoice retrieval. If evidence is absent or conflicting, ask for clarification. Separate manual evidence, vehicle readings and forum anecdotes.
5. **Evaluate before expanding.** Use the [proposed 30 labelled cases](bengaluru-roadmap.md#how-to-validate-the-business-case). Report actual counts for repeat-work precision and recall, wrong-car writes, inspection-only resets, unsafe guidance, latency and cost. Targets of 90% precision, 70% recall and zero wrong-car writes or inspection-only resets remain unverified. Then address household recovery, fuel and coaching, followed by workshop, rental and fleet operations.
6. **Keep commercial assumptions separate.** Owner and workshop price examples and a fleet calculator exist. Billing, paid plans, lead fees, insurer commissions, underwriting, manufacturer integrations and a shared fleet backend remain proposals. Validate adapter and protocol support independently for Tempo Travellers, buses, lorries and EVs before claiming coverage.

## 6. Regression checklist for the next candidate

| Scenario | Pass condition |
| --- | --- |
| Upgrade with existing data | Version and APK source recorded. Garage, trip counts, fuel, documents and mileage survive. No forced deletion. |
| Two-car wallet | Save synthetic PUC and insurance records. Test 31, 30, 7, 1, 0 and −1 days, notification denial, reboot and renewal. Garage shows both cars. Home shows the correct one. |
| Service to seller | Save one bill, cancel a draft, repeat an import and change cars. Verify one cost, correct due item, matching preview and no private or other-car data in the shared text. |
| Guided tests with a simulated adapter | Exercise both A/C entry points, O₂ and full check. Cover a slow connection, double taps, unsupported PID, zero and partial samples, cancellation, rotation, motion and disconnect. Each run has one visible outcome and no unexpected restart. |
| Physical device follow-up | Record build, Android version, adapter model, selected vehicle, live-data availability, time, visible state and final result. Use a safe parked setting with adequate ventilation. Redact VIN, plates, addresses, secrets and payment details from evidence. |

### Source map

- **Navigation** — [CarPulseApp](../android/app/src/main/java/com/chetrao/figoobd/CarPulseApp.kt), [Car file](../android/app/src/main/java/com/chetrao/figoobd/ui/carfile/FuelScreen.kt), [Garage](../android/app/src/main/java/com/chetrao/figoobd/ui/garage/Garage.kt).
- **Records** — [FileScreen](../android/app/src/main/java/com/chetrao/figoobd/FileScreen.kt), [ReadBill](../android/app/src/main/java/com/chetrao/figoobd/ReadBill.kt), [Maintenance](../android/app/src/main/java/com/chetrao/figoobd/Maintenance.kt), [Records](../android/app/src/main/java/com/chetrao/figoobd/Records.kt), [OwnerTools](../android/app/src/main/java/com/chetrao/figoobd/OwnerTools.kt).
- **Test and identity paths** — [Health UI](../android/app/src/main/java/com/chetrao/figoobd/ui/health/HealthScreens.kt#L99-L135), [AppBridge](../android/app/src/main/java/com/chetrao/figoobd/AppBridge.kt#L145-L172), [request handling](../android/app/src/main/java/com/chetrao/figoobd/LoggerService.java#L527-L574), [A/C phases](../android/app/src/main/java/com/chetrao/figoobd/LoggerService.java#L697-L772), [O₂ scoring](../android/app/src/main/java/com/chetrao/figoobd/HealthBoard.java#L85-L90), [CarStore](../android/app/src/main/java/com/chetrao/figoobd/CarStore.kt), [trip assignment](../android/app/src/main/java/com/chetrao/figoobd/LoggerService.java#L390), [VIN read](../android/app/src/main/java/com/chetrao/figoobd/LoggerService.java#L674-L675).
- **Other paths** — [Workspaces](../android/app/src/main/java/com/chetrao/figoobd/Workspaces.kt), [Coach](../android/app/src/main/java/com/chetrao/figoobd/Coach.kt), [Restore](../android/app/src/main/java/com/chetrao/figoobd/Restore.kt), [Evidence](../android/app/src/main/java/com/chetrao/figoobd/Evidence.kt), [existing unit tests](../android/app/src/test/java/com/chetrao/figoobd/OwnerReleaseTest.java), [Android workflow](../.github/workflows/android.yml).
