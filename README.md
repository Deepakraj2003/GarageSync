# GarageSync

One app for all your vehicles. Log fuel and service, and the app works out
mileage, cost per km and monthly spending. Papers and bills stay in a locked
vault, and reminders arrive before insurance, PUC and service dates. People
sharing a vehicle see new entries within seconds when they're online, and
everything you save works offline first.

## Stack

- Kotlin + Jetpack Compose (Material 3), targeting Android 8.0+ (minSdk 26)
- Firebase Authentication (email/password and phone)
- Cloud Firestore, relying on its built-in offline persistence for the
  offline-first save → sync behavior
- Firestore Security Rules restricting each vehicle's data to its members
- WorkManager for the daily 9 am reminder check
- AndroidX Biometric for the vault lock

## One-time setup

1. Create a Firebase project at https://console.firebase.google.com.
2. In the project, add an Android app with package name `com.garagesync.app`.
3. Download the generated `google-services.json` and place it at
   `app/google-services.json` (this file is gitignored; you add your own).
4. In the Firebase console, enable **Authentication → Sign-in method →
   Email/Password** and **Phone**. Phone sign-in also needs:
   - the app's SHA-1 and SHA-256 (from `./gradlew signingReport`) under
     **Project settings → Your apps → Add fingerprint**, for every signing key
   - your countries allowed under **Authentication → Settings → SMS region
     policy**
5. Enable **Firestore Database** (start in production mode).
6. Deploy `firestore.rules` from this repo, either by pasting it into the
   Firestore console's Rules tab, or with the Firebase CLI:
   ```
   firebase deploy --only firestore:rules
   ```
   Deploy again whenever this file changes. Invite codes need the current rules.

## Running

Open the project folder in Android Studio and run the `app` configuration, or
from the command line:

```
./gradlew installDebug
```

(On Windows, use `gradlew.bat installDebug`.)

Unit tests: `./gradlew testDebugUnitTest`.

## Data model

- `vehicles/{vehicleId}`: name, type, registration, fuel type, odometer, next
  service, `ownerId`, `members` (Firebase Auth UIDs) and `memberNames`
  - `fuelEntries`: odometer, litres, amount, whether the tank was filled, bill
  - `serviceEntries`: work done, cost, labour, workshop, next check, note, bill
  - `documents`, each with `versions` holding the photo or PDF
  - `details` and `reminders` the user added
- `invites/{code}`: lets someone join a vehicle, for 6 days

Mileage is never stored. It is worked out on the phone from one full tank to
the next, so editing an entry corrects everything after it.

## Font

Anek Latin, under the SIL Open Font License (`licenses/AnekLatin-OFL.txt`).
