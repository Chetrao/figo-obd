# Next iteration: brief for Claude Code

Owner: Chetan (product owner). Written 7 Dec 2026 from field testing on a 2014 Ford Figo.
Read CLAUDE.md first. The read-only safety rule applies to everything below.

## Who we are building for

A **novice car owner** who knows very little about cars. Every screen must answer three questions in plain language:
1. Is my car OK? (green / amber / red, one sentence)
2. Should I worry? (what happens if I ignore it)
3. What do I do next? (a concrete action, e.g. "ask the mechanic to check the radiator fan")

No unexplained jargon. Every metric gets a "What is this?" explanation. Units: km, °C, ₹, km/L.

The working name "CarPulse" is **taken** (Play Store app and US trademark). Keep the code as is for now, but design the brand so the name can change: no name baked into the icon.

## Suggested order of work

| # | Item | Why first |
|---|---|---|
| 1 | Trip merging (bug from field test) | Small, fixes wrong stats today |
| 2 | Design system + app icon + screen redesign as Compose previews | Everything else builds on it |
| 3 | Customisable dashboard | Core of the redesign |
| 4 | A/C and cooling card | Real problem on the test car |
| 5 | Service history, document wallet, before/after diagnosis | Ties diagnostics to real repairs |
| 6 | In-app "Ask Claude" chat | Needs secure key storage and cost control |
| 7 | DigiLocker / insurer / FASTag / PUC links | Depends on partner access, see notes |

Work in small branches, one item per branch, with a pull request each.

---

## 1. Trip merging

**Problem seen in the field:** the owner switched the ignition off in traffic and back on; each restart became a new trip, splitting one journey into many.

**Today's behaviour:** `LoggerService` ends a trip after 60 s with the engine off (`tripTick`), or after 3 min without the adapter.

**Change:**
- A trip **pauses** when the engine stops and **resumes** if the engine restarts within a gap (default **10 minutes**, adjustable in Settings: 2–30 min). Only after the gap passes does the trip end and save.
- Paused time counts as a stop, not idling or driving.
- In the Trips list, add **Merge with previous** and **Split here** actions so the user can fix trips by hand. Merging joins samples, events, snapshots and totals; the second trip's timestamps are offset.
- Existing trips: offer a one-time "Combine trips less than 10 min apart?" prompt.

```gherkin
Given a trip is in progress
When the engine is switched off at a signal and restarted 3 minutes later
Then the app continues the same trip
And the trip shows one journey with a 3-minute stop

Given a trip is in progress
When the engine stays off for longer than the gap setting
Then the trip ends and is saved

Given two trips 6 minutes apart in the Trips list
When I tap "Merge with previous"
Then they become one trip with combined distance, fuel, cost and score
```

## 2. Design system, app icon and screen redesign

**Approach:** design as **Jetpack Compose screens with `@Preview` functions** (light, dark, small phone, large phone, font scale 1.3). Previews are the mockups: review them in Android Studio before wiring data. Use Material 3, a small set of design tokens (colours, type, spacing, corner radius), and reusable components (status card, metric tile, score ring, section header, empty state).

**Responsive:** must work from 360 dp phones to tablets, portrait and landscape, with system font scaling and dark mode. No fixed widths; scroll instead of clipping.

**App icon:** create an **original adaptive icon** (vector drawable: foreground + background) in `res/mipmap-anydpi-v26` with legacy fallbacks. Do not copy or imitate any existing brand, logo or app icon. Suggested idea: an abstract car front or steering-wheel shape combined with a simple health mark (e.g. a check or a gauge needle). It should read at 48 dp and contain no text. Include a monochrome layer for Android 13 themed icons.

**Screens and flow:**
1. **First run / onboarding:** welcome → add car (make, model, year, fuel, engine size, odometer) → pair adapter (illustrated steps incl. PIN 1234/0000) → permissions with plain reasons → battery-setting step for OnePlus/Xiaomi/Vivo/Oppo → first health check.
2. **Home:** a car health score with a one-line verdict, status cards (engine, battery, cooling, A/C, fuel economy), live strip while driving, last journey summary, next action.
3. **Trips:** week/month totals, journey list, journey detail with map-free timeline, score, tips.
4. **Health:** checks with traffic lights, "What is this / Should I worry / What to do", test buttons (full check, O2, A/C), before/after comparison (item 5).
5. **Car file:** service history, documents, fuel log (rename "Fuel" tab if helpful).
6. **Garage / Settings:** cars, adapter, trip gap, units, export, adapter log, AI settings.

## 3. Customisable dashboard

The user chooses what they see.

- **Sensor catalogue screen:** lists every reading **this car actually reports** (from the supported-PID list), grouped (Engine, Fuel & air, Emissions, Electrical, Temperatures), each with a plain description, live value and typical range. Unsupported readings appear greyed out with "Your car doesn't report this".
- **Derived insights** in the same catalogue: mileage now / per trip, trip cost, idle cost, driving score, health score, fuel trim status, charging status, warm-up time, A/C status, CO2 estimate.
- **Dashboard editor:** add, remove, reorder (drag), and resize widgets (small tile / wide card / gauge). Save per car. Provide 3 presets: Simple (novice default), Driver, Enthusiast.

```gherkin
Given my car reports 14 readings
When I open "What my car reports"
Then I see those 14 with live values and plain explanations
And readings my car doesn't report are shown greyed out

Given I am editing the dashboard
When I add "Battery voltage" and drag it to the top
Then the Home dashboard shows it first, for this car only
```

## 4. A/C and cooling card

There is **no direct A/C sensor** in standard OBD. Show what we can infer, clearly labelled as such:
- Last **A/C test** result (compressor engages, cycling rate, voltage dip) with date, and a prompt to run it if never run.
- **Passive A/C detection:** at warm idle, a load step of about 8–15% with matching manifold-pressure rise indicates the compressor engaging; log engagements per trip.
- **Cooling at idle:** if coolant rises steadily above 102 °C while stationary (seen on the test car: 88 → 105 °C in 6 min), flag "Radiator fan may not be switching on", with the bonnet check: "with A/C on at idle, the fan behind the radiator should spin".
- Combine into one **A/C & cooling** card on Home and Health.

## 5. Service history, documents and before/after diagnosis

- **Service records:** date, odometer, workshop, items (pick from a list: engine oil, oil filter, air filter, cabin filter, spark plugs, coolant, brake fluid, battery, A/C gas, throttle-body clean, other), cost, notes, photos or PDFs of bills. Import from Fuelio CSV.
- **Issue → fix tracking:** a health finding can be marked "Sent to workshop". After a service is logged, the app asks for a **re-check drive** and shows **before vs after** for engine-related measures: fault codes, fuel trim at idle and cruise, coolant behaviour at idle, charging voltage, O2 response, idle stability. Clearly say non-engine items (A/C gas, lights, body) can't be verified by OBD.
- **Document wallet:** RC, insurance, PUC, FASTag details, driving licence. Store photos or PDFs on the phone, with expiry dates and reminders 30/7/1 days before expiry.
- **Maintenance reminders:** by km and by date (whichever first), using the odometer kept current from trips. Short-trip usage shortens the oil interval.

## 6. In-app "Ask Claude" chat

Replace the share-to-app flow (keep it as a fallback) with a chat screen inside the app.

- **How it connects:** a third-party app cannot use the owner's claude.ai subscription login. Use **bring your own API key** (Anthropic Console) for now, stored with **Android Keystore-backed encryption**, never in plain prefs or logs. Later options: a hosted backend for Pro users.
- **Context sent:** car profile, latest health check, a compact summary of recent trips (not raw second-by-second samples, to keep cost down), A/C and service history. Show the user what will be sent.
- **UI:** chat with suggested questions ("Is my car OK for a long trip?", "What should I ask my mechanic?"), streaming answers, copy/share, saved conversations per car.
- **Guardrails:** answers are advice, not a diagnosis; show estimated cost per question; handle no internet and bad key gracefully.

## 7. DigiLocker, insurer, FASTag and PUC links (later)

- DigiLocker's APIs are available to registered partner organisations ("requesters"), not to individual apps out of the box. Until that partnership exists: let users **attach documents manually** in the wallet and provide an **"Open DigiLocker"** shortcut.
- Insurer, FASTag issuer and PUC data: same approach. Store details and reminders now; integrations after partnerships.

---

## Also pending

- **Release signing:** create a private release keystore on the owner's laptop (never committed), add passwords as GitHub Secrets, sign release builds in CI, remove `figo-debug.keystore` from the repo, add `*.keystore` to `.gitignore`. Update CLAUDE.md afterwards.
- **README.md** for the repo.
