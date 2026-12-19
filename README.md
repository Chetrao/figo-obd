# CarPulse

An Android OBD-II trip logger and vehicle maintenance prototype. Pair a compatible Bluetooth adapter, record journeys and use the history to prepare for a workshop visit. The app only reads vehicle data.

[Installation, private signing, AI configuration and capstone walkthrough](docs/trip-review.md)

## Try it without a car

Choose **Capstone demo** on the welcome screen or in Garage. Investigate a recurring cooling signal, compare synthetic service outcomes and test the fleet pricing assumptions. The guided case works offline.

## Development

Use JDK 21, Android SDK 37 and Build Tools 36. From android run the following commands.

```sh
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest --tests 'com.chetrao.figoobd.*Test'
./gradlew recordRoborazziDebug
```

Keep keys, owner exports and private signing files out of Git. The in-place debug APK uses a public test certificate. Use the separate privately signed release variant for personal credentials.
