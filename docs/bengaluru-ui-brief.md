# Bengaluru household demo for Android

**First task for Claude Code in VS Code.** Open the repository root, select the installed `mobile-android-design` skill in Claude Code and give it this prompt. If the slash menu shows a plugin prefix, use that full command. If the skill is unavailable, identify where it is installed before starting. Do not silently substitute a different skill.

```text
/mobile-android-design Read @CLAUDE.md and @docs/bengaluru-ui-brief.md, including the linked Bengaluru roadmap. Implement Step 1 only in native Jetpack Compose. Show the previews, changed files and checks. Stop before Step 2. Do not commit, push or open a PR.
```

[Roadmap and 25 workflows](bengaluru-roadmap.md) · [Karnataka rules and official sources](bengaluru-roadmap.md#bengaluru-launch-rules) · [Current implementation](trip-review.md)

## What the owner needs to decide

A second workshop has quoted ₹8,400 for a Figo. Can the owner find the one item worth questioning, explain why and deal with a PUC renewal without changing another car’s history? Complete the demo in about two minutes, offline. All identities, prices, documents and dates below are fictional.

## Step 1 · Design and preview

Create previewable screen composables and static UI state in the Android app. Use the existing theme and components from `android/core/designsystem`. Keep this step out of live navigation and storage. Review the small-screen layout before wiring the actions.

| Screen | Content and hierarchy | Primary action |
| --- | --- | --- |
| Household | “Bengaluru · Demo data”, Figo selected, second car Swift. Show the ₹8,400 quote, then “PUC due in 7 days · 21 Dec 2026”. Give each task a car name. | Review estimate |
| Estimate | Show the four amounts and original total. Lead with “Engine air filter · possible repeat”. Expand a row to compare the old invoice and current estimate. Use a separate label for inspected, recommended and replaced. | See prior invoice |
| Evidence | “Air cleaner element replaced” · Jayanagar · 2 Nov 2026 · 62,000 km · page 1. “800 km since replacement.” Explain why the match is uncertain. Show “Can you show me why the filter needs replacing again?” | Add question for workshop |
| PUC | Show car, fuel, BS class, expiry, document source and local verification options. Preview due, retest, wrong-car and confirmed states. A location result carries the label “Authorisation unverified”. | Review certificate |
| Outcome | Summarise open workshop questions and the next date for the Figo. Make it clear that no message was sent. Include a way to replay the case. | Reset demo |

Keep the important amount, due date and action visible on a narrow phone. Use text and icons for status, 48 dp touch targets, accessible labels and scrolling at large font sizes. Use Android string resources ready for Kannada translation, English copy, Indian number grouping, km, litres and dates like 14 Dec 2026. No new font or icon dependencies.

## Step 2 · Connect the approved demo screens

Use the same skill and this brief when the owner asks for Step 2. Find `View.Demo` in `CarPulseApp.kt` and `Capstone()` in `Workspaces.kt` under `android/app/src/main/java/com/chetrao/figoobd/`. Offer “Bengaluru household” beside the existing Van 07 case. Preserve Welcome and Garage entry points, the calculator and back navigation. Isolate demo state, support rotation and discard state on reset or exit.

1. Freeze the demo clock at **14 Dec 2026** in Asia/Kolkata. Use a synthetic Karnataka private diesel Figo, BS IV per its mock RC, 62,800 km. Switching to the Swift hides the Figo’s quote and reminders. Switching back restores the in-progress case.
2. Load the HSR Layout estimate. Engine air filter ₹900, gear oil ₹2,400, alignment ₹1,100 and other scheduled work ₹4,000 total ₹8,400. Show the three prior lines from the [case](bengaluru-roadmap.md#the-service-counter-demo). Inspection never resets gear-oil history. Alignment stays open. A cabin filter cannot match the engine filter.
3. Let the user ask, approve or defer per item. Keep the original quote visible. A decision changes only the draft. Use a sample final bill and explicit confirmation to update only completed demo work. Never count a deferred item or a possible repeat as money saved.
4. The Figo PUC expires on 21 Dec 2026. Simulate a failed test and retain the previous date as history. Show “Retest needed”. A Swift certificate, unreadable date or unsupported vehicle leaves the Figo task open. Show a mock passing Figo certificate dated 18 Dec 2026, valid through 18 Dec 2027. **Advance the demo date to 18 Dec 2026** before accepting it. Confirm once and replace only the Figo reminder. Preserve the earlier records.
5. Use a local sample of the centre search and show the Karnataka contact option when state coverage is unavailable. Keep the whole path operable without maps, a live government integration, an API key, phone permissions or a connected car. Label simulated suggestions and sample documents throughout.

## Step 3 · Prepare a Bengaluru pilot after demo feedback

Start with workflows 01–05 and 18–20, then 06–10. Test equivalent parts, wrong vehicles, ambiguous dates and inspection-only invoices before connecting real data. Add fuel and coaching 11–15, then issue guidance 16–17. Expand to seller, workshop and operator flows 21–25 after validating demand. Revisit the rule sources with the relevant RTO before enabling production deadlines. Keep out-of-state and unsupported categories in manual review.

For the AI pilot, retrieve invoice lines within the selected vehicle first. Show original text, date, page and source, keep model matches provisional and require owner confirmation. A scripted demo is not evidence of live retrieval accuracy. Use the roadmap’s labelled comparison task and measure false flags, correct questions, completion time and wrong-car updates.

## Checks for each step

- Read `CLAUDE.md` and inspect existing previews before editing. Keep Bluetooth and read-only OBD behaviour, user files, signing, app identifiers, trip data format and the legacy web app unchanged. No external uploads or real notifications from the demo.
- Use `@ScreenPreviews` for the new states. Inspect light and dark layouts, large text and a small device. Check that long labels and ₹ amounts are readable.
- From `android/` with JDK 21 and SDK 37, run the following commands. On Windows PowerShell use `.\gradlew.bat` in place of `./gradlew`.

```sh
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest --tests 'com.chetrao.figoobd.*Test'
./gradlew recordRoborazziDebug
```

- For Step 2 add tests for the ₹8,400 total, the 800 km comparison, immutable original estimate, no automatic service resets, wrong-car rejection, failed retest, future dates, single confirmation and reset. Smoke-test both entry points and Van 07.
- Report actual checks, preview paths and any failures. Keep changes local for review. Use the existing release branch while PR #11 remains open. Do not publish a build or open an additional PR.
