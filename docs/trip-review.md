# CarPulse trip review for the owner’s phone

This Android prototype builds on PR 8 at commit `31c853f`. It replaces the Claude share action on Home and Health. The phone calculates a local summary for the selected car. Optional explanations use a USB-connected computer and the OpenAI Responses API. No cloud service is deployed. Bluetooth logging and Garage exports remain independent.

## Try it while parked

1. Stop logging. Export from Garage once for **each car** and copy the files to a private backup. Record current trip counts. The standard export still filters trips by the active car. The old build has no automatic restore.
2. Install the test APK over your existing PR 8 build 17. Choose **Update**. If Android reports a mismatch, requests removal, or you already run a newer build, stop and keep the existing app. This owner-only build uses the existing public test signing identity. Never distribute it as a production release.
3. On the phone, select Health → Review my trips → 24 h, 7 days or All. The Home sparkle shortcut opens 7 days. Confirm the car and counts. Trips are selected by start time. Unfinished records and trips without the matching car ID are left out. Older records without a completion flag are treated as saved trips.
4. For the optional AI explanation, install Python 3.10+ and [Android Platform Tools](https://developer.android.com/tools/releases/platform-tools) on your computer. Put adb on PATH or extract the platform-tools folder next to the launcher. Enable USB debugging on your phone, connect one device by USB, and approve only your own computer.
5. Open the folder containing the scripts in a VS Code terminal. Run `python start_review.py` (or `python3 start_review.py`). From the repository root, run `python tools/start_review.py`. It uses the computer's existing OPENAI_API_KEY or asks privately for the key using a hidden terminal prompt. Never paste it into an AI chat, app, terminal command, GitHub or source file. Stop if the terminal warns that echo cannot be disabled.
6. Tap **Review data before sending**. Check the summary. Enter the eight-digit temporary relay code on the phone and select **Send summary to OpenAI**. Stay on this screen. Copy any report you want to keep. Leaving or rotating the screen can discard the result. Avoid resubmitting after a timeout until you check usage.
7. Stop the computer process with Ctrl+C. The launcher removes the USB route. Disable USB debugging after testing. If interrupted before cleanup, use `adb -d reverse --remove tcp:8765`.

## Data and cost

The relay listens only on the computer's loopback interface. adb reverse connects the phone's loopback port to it. This setup assumes a trusted phone and computer. A code expires after 30 minutes, six incorrect guesses or five API attempts. Never expose this prototype on the internet. Restarting it resets the limits. These are request limits, not a billing cap.

A report sends numeric totals, up to 24 diagnostic code counts and up to eight recent trip summaries to OpenAI with a fixed question. The API uses gpt-4.1-mini, caps output at 480 tokens, requests store=false and never retries automatically. Provider data policies still apply. No direct identifiers, full exports or second-by-second samples are sent. Health guidance is advisory. Follow vehicle warnings and consult a qualified mechanic. No vehicle commands are issued by this feature.

## Development

Run `python -B tools/test_trip_relay.py` and, from android, `./gradlew :app:testDebugUnitTest --tests '*TripReportTest' :app:assembleDebug`. Use the GitHub Actions run number for normal test builds. Keep this change on a separate branch based on the redesign until that work merges. Test a car switch, an empty period, and an unavailable relay before accepting the change.
