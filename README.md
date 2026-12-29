# GarageSync

One app for all your vehicles. Add a fuel fill-up with the odometer reading and
amount, and the app works out litres, mileage and cost per km. Family members
sharing a vehicle see new entries within seconds when they're online, and
everything you save works offline first.

This is a working scaffold covering the core vertical slice: sign in, a static
home dashboard, and an Add Fuel flow wired end-to-end to Firestore with
offline-first sync. Add Service, History, Insights, Papers/Reminders and the
Family Sharing UI are not built yet.

## Stack

- Kotlin + Jetpack Compose (Material 3), targeting Android 8.0+ (minSdk 26)
- Firebase Authentication (email/password)
- Cloud Firestore, relying on its built-in offline persistence for the
  offline-first save → sync behavior
- Firestore Security Rules restricting each vehicle's data to its members

## One-time setup

1. Create a Firebase project at https://console.firebase.google.com.
2. In the project, add an Android app with package name `com.garagesync.app`.
3. Download the generated `google-services.json` and place it at
   `app/google-services.json` (this file is gitignored; you add your own).
4. In the Firebase console, enable **Authentication → Sign-in method →
   Email/Password**.
5. Enable **Firestore Database** (start in production mode).
6. Deploy `firestore.rules` from this repo, either by pasting it into the
   Firestore console's Rules tab, or with the Firebase CLI:
   ```
   firebase deploy --only firestore:rules
   ```

## Running

Open the project folder in Android Studio and run the `app` configuration, or
from the command line:

```
./gradlew installDebug
```

(On Windows, use `gradlew.bat installDebug`.)

## Data model

- `vehicles/{vehicleId}`: `name`, `makeModel`, `ownerId`, `members` (array of
  Firebase Auth UIDs who can see/edit the vehicle)
- `vehicles/{vehicleId}/fuelEntries/{entryId}`: `odometerKm`, `litres`,
  `amount`, `distanceKm`, `mileageKmPerLitre`, `costPerKm`, `createdBy`,
  `createdAtMillis`

On first sign-in, a user with no vehicle gets a default one created for them
automatically so the Add Fuel flow always has somewhere to save to. Sharing a
vehicle with family today means adding their UID to its `members` array
directly in Firestore — a proper invite UI is part of the not-yet-built
Family Sharing screen.
