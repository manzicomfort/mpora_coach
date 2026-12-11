# Mpora

Offline-first speed-limit assistant. This folder holds the Android app and the hotspot dashboard.

```
mpora/
  android/      Kotlin + Jetpack Compose app, package com.mpora.app (Firebase + Mapbox)
  dashboard/    Astro one-page dashboard (Mapbox GL JS + Firebase), hotspots from mock or live data
  firebase.json, firestore.rules
```

## Android app

**Screens:** Drive (the Mpora circle), Map (live Mapbox map), Stats, Settings.

- **Circle:** ring and difference colour follow the status. Green = more than 3 km/h under the limit, orange = within 3 km/h of the limit up to 10 km/h over, red = more than 10 km/h over (plus audio alert). It shows speed, limit sign, difference and a violation count. Thresholds live in `StatusLogic.kt`.
- **Mock GPS mode:** Settings > Mock GPS mode. Replays a scripted drive along a real 5.3 km route in Mbarara (John Stone Road, High Street, Hospital Road, Isingiro Road), through safe, warning and violation zones, and a weak-GPS patch. No movement or permission needed.
- **Road name:** shown under the circle and on the map. Mock mode uses the route's road names. Real GPS looks it up with Mapbox reverse geocoding (needs a connection and keeps the last name offline).
- **Theme and logo:** white theme; `mpora_logo.png` is the launcher icon and the app bar logo.
- **GPS accuracy:** chip on Drive and Map: good (up to 10 m), fair (up to 25 m), weak (over 25 m) with a warning banner.
- **Stats storage:** lifetime totals and the last 30 trips are stored on the device (DataStore) and each trip is synced to Firestore `trips`.
- **Incorrect reports:** "Report incorrect limit" on Drive saves location, the limit shown, the correct limit (if known), a reason and a note to Firestore `events` (type `report`). Violations are logged there too (type `violation`).
- **Offline:** Firestore queues writes made without a connection and uploads them later. Without `google-services.json` the app still runs and keeps everything local.

### Setup

1. Install Android Studio (or use the SDK already in `~/Android`) and JDK 17+.
2. Copy `android/local.properties.example` to `android/local.properties` and fill in:
   - `sdk.dir`
   - `MAPBOX_PUBLIC_TOKEN` (pk.*, from your Mapbox account)
   - `MAPBOX_DOWNLOADS_TOKEN` (sk.* with DOWNLOADS:READ). Needed by Gradle if the Mapbox repository asks for credentials.
3. Firebase: `android/app/google-services.json` is in place (project `maka-transit`, which already hosts another app). Make sure **Authentication > Anonymous** is enabled and **Firestore** exists. **Do not run `firebase deploy --only firestore:rules` against that project as is**: it would replace the existing rules. Merge the `events` and `trips` blocks from `firestore.rules` into the rules already there, or use a separate Firebase project for Mpora.
4. Build and run: `cd android && ./gradlew installDebug`, or open `android/` in Android Studio.
5. Unit tests: `./gradlew testDebugUnitTest`.

### Not done yet (by design, see the Limitations section of the submission)

- The offline speed-limit database (UNRA / OpenStreetMap, three-layer engine). Real GPS currently uses a **fallback limit** from Settings. The mock drive supplies its own limits.
- Background/foreground-service tracking: driving only works while the app is open.
- Map matching: the limit does not yet follow the road you are on.

## Dashboard (Astro)

One page: summary cards, Mapbox hotspot map, top hotspots table. A toggle switches between **mock data** (clusters at high-risk Kampala locations from the 2025 road safety report) and **live Firestore** `events`.

```bash
cd dashboard
cp .env.example .env      # fill PUBLIC_MAPBOX_TOKEN and PUBLIC_FIREBASE_*
npm install
npm run dev               # http://localhost:4321
npm test                  # vitest: aggregation, ranking, mock data
npm run build             # static site in dashboard/dist
```

Deploy (from `mpora/`):

```bash
npm i -g firebase-tools
firebase login
firebase use --add        # pick your project
firebase deploy --only hosting
```

Hotspots are ~220 m grid cells. Score = violations + 3 x incorrect-limit reports.

**Privacy:** `events` documents contain no user id. The rules let any signed-in (anonymous) client add an event, and nobody edit or delete one. Anyone who can sign in anonymously can read events, so restrict `read` to admins before a real launch.
