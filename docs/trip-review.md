# CarPulse 0.5 | Owner test guide

## Upgrade safely

Stop logging while parked. In the older app, export each vehicle separately and keep a private copy with its mileage and trip count. Use the reviewed GitHub Actions test APK from this repository. Select Update. If Android requires removal, stop and keep the current installation. Check Garage, Trips and fuel records after the update.

This is an owner prototype. The existing debug signing key is public. Anyone with that key can sign a replacement APK. Only install verified builds. Use synthetic documents and prefer the privately signed variant below for real credentials. Never share the test build as a production app.

## Ask about a trip

1. In Garage → AI configuration paste a restricted, revocable OpenAI project key. Tap **Test connection & save**. This checks access to the standard model without generating text. A restricted key without model-read permission can still be saved separately. Remove it from this phone at any time. Revoke it in OpenAI if exposed.
2. Select Health → Review my trips → 24 h, 7 days or All. The Home sparkle opens seven days. Completed journeys use their start time. Records with missing car IDs are excluded. Local summaries work offline.
3. Select Standard or Deep, enter a question and preview the exact user payload. Including the previous exchange is optional. Never enter identifiers or secrets in the question. The app sends the preview and fixed guidance over HTTPS directly to the OpenAI Responses API when you tap the paid send button. USB and a computer are unnecessary. Stay on screen while it streams. Check account usage after timeouts before resubmitting.
4. Check the evidence and compare with your manual. These are general observations. A workshop should verify faults. Follow vehicle warnings. Individual peaks and load changes do not establish a cause.

The preview includes numeric trip totals, up to eight recent summaries, code counts, model year, fuel type, number of logged services, retrieved guide entries and your question. No full trip files, VIN, adapter addresses, attachments or service notes are included. The app requests store=false. Provider retention policies still apply. Android Keystore protects the encryption keys for the API credential, attachments and last 20 exchanges per car. Local JSON records, device clipboard and exported copies have different protections.

Standard uses gpt-4.1-mini and up to 480 output tokens. Deep uses gpt-4.1 and up to 900. The cost model assumes ₹90/USD and input/output rates of $0.40/$1.60 and $2/$8 per million tokens respectively. Verify rates and access on your project. A conservative local reservation is reconciled against reported usage on completion. Timeouts can retain the reservation. ₹200 per calendar month on this installation is an estimate, with a warning at 80%. Check actual account usage in OpenAI. No key is needed to build or run the offline demo.

## Owner, workshop and fleet

- Customise the Home dashboard per vehicle. Choose a preset, add sensors and use Up, Down or a size control. Support reflects saved adapter data. Empty values are unmeasured.
- Garage → Trip gap & merging sets a 2–30 minute pause for ignition-off or link loss. Default 10 minutes. A stop adds no fuel or moving time. Merge adjacent completed journeys and split again at original file boundaries. Source samples remain untouched. Scores average available segment scores. Raw files remain separate in the export.
- Mark a finding in Health → Workshop. The handover stays local until shared. Record service in Car file, then compare a drive before the service day with the first eligible follow-up drive. Same-day entries use the recording time. Missing readings are shown as dashes. Close a case manually after verification.
- Car file holds service and expiry records. In-app reminders appear on Home and Fleet in 30, 7 and 1 day windows or at a mileage threshold. A daily Android job can notify you when the reminder window changes. Android may delay this. Enable notifications and check local deadlines. Attach JPEG, PNG or PDF up to 5 MB. Keep originals. The wallet can open DigiLocker. There is no automatic government or insurer data access.
- CSV import supports a subset of Fuelio-style service exports. Use a comma or semicolon delimiter, one line per service, Date (YYYY-MM-DD), Odometer (whole km), Cost and Description. Repeating identical lines preserves IDs.
- Garage → Fleet lists local vehicle records and maintenance priorities. Open a workshop file without switching the active logger. Traveller, bus and lorry are record categories. This build uses the existing OBD-II reader. It has no J1939 implementation or remote vehicle sync.
- Garage → Export garage includes vehicles, raw trips, fills, scoped latest checks, records, gap and merge links in plaintext JSON. Keys, attachments, chats and dashboard layout are excluded. Restore accepts trusted Android exports up to 8 MB. It adds missing IDs and keeps existing data. Validate counts on a second installation before relying on it. Old global health files remain untouched and are carried forward only for a single unambiguous car.

## Capstone walkthrough

Open **Capstone demo** from Garage or the welcome screen. Select Van 07. Two out of three synthetic trips have a rising idle temperature. Show the field note CP-01, create the simulated workshop case, and compare two later trips. Vary the fleet fee, avoided downtime and value per day to find break-even. Prices and outcomes are illustrations. No demo vehicle is inserted into the owner's garage.

The small retrieval pipeline filters local guidance passages by telemetry and question terms. It includes the matched IDs and evidence in the prompt. The optional paid question demonstrates live generation with synthetic readings. This is rules-based retrieval over original notes. It does not include vector search, licensed manufacturer manuals or a hosted service. Test the recurring-temperature hypothesis against inspection outcomes and measure precision, false alarms, workshop follow-up and downtime before making predictive claims.

## Private build for an owner

Use Android Studio's Generate Signed Bundle / APK → APK wizard with the release variant and an owner-controlled keystore stored outside the repository. The application ID ends in .owner so both installations can coexist. For Gradle, supply CARPULSE_STORE (absolute path), CARPULSE_STORE_PASSWORD, optional CARPULSE_ALIAS (default carpulse) and CARPULSE_KEY_PASSWORD in the local environment. Run ./gradlew :app:assembleRelease from android. Without a private key the release variant is unsigned. Keep a private backup of the signing material and use increasing RUN_NUMBER values for updates. Restore the garage before setting up AI. Do not run both loggers simultaneously.

GitHub Actions still builds the legacy-compatible debug APK for testing. The old manual publishing workflow also uses debug signing. Do not use it to distribute this prototype. The previous Python relay utilities apply only to 0.4 builds.

## Everyday ownership

- **Driving coach** on a completed trip uses speed, engine speed and fuel-rate samples. It ignores gaps over five seconds and the first minute of each stationary wait. It estimates fuel and money for the remaining interval. Restart consumption, traffic lights, visibility and cabin needs are unknown. This is a potential saving only.
- **Garage → Maintenance** combines all personal vehicles. Pick a vehicle, then a service report. Create one task per item using the applicable manual and confirmed history. Annual inspection, PUC and insurance deadlines depend on jurisdiction and individual certificates. Enter the actual date in Documents. The nearest-provider button opens an external Maps search.
- **Car file → Service** can fill a draft from one attached JPEG, PNG or the first page of a PDF. Preview a redacted copy before choosing the paid upload. OpenAI sees everything visible on that page. Check the car, items, date, amount, mileage and any printed due values before saving. Use the remaining pages manually. Seller reports only include selected vehicle fields and service dates, mileage and descriptions. Read descriptions for personal details before sharing.
- **Car file → Fuel** accepts a shared payment text or a manually entered amount. Use Share → CarPulse from the source app if available. No inbox permission or automatic banking access is used. Check the suggested amount, vehicle, actual price and mileage. The proposed price comes from the vehicle profile. Estimated fills and missed intervals are excluded from measured tank calibration.
- **Ask about a problem** works without a recorded drive. The optional forum search requests one OpenAI web search over Reddit and Team-BHP. It adds a ₹3 local allowance, which is an estimate. Availability depends on the API project and model. External map and forum searches send the visible query to the chosen provider. No results are paid placements and the prototype collects no referral fees.
