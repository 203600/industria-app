# How the Industria app works

To install the app, see the [README](README.md).

## How it gets its information

- Activities are read from the public pages of app.industria.be, which has no API
  (`data/EventParser.kt`). If the site changes a lot, that parser needs an update. Until the first
  refresh the app shows the activities in `data/Snapshot.kt`.
- The tiles in the Industria tab are in `ui/AssociationScreen.kt`. Their pages come live from the public content feed of industria.be, see `data/IndustriaPages.kt`.
- Timetables come from the student's personal iCal link. The Android app reads it from KU Loket after the
  login (`data/KuLoket.kt`). The link stays in the app's private storage.
- Students log in to Toledo and Industria on those sites' own pages inside the app. The app never
  reads or stores passwords. The login cookies stay in the app's private storage.
- Toledo data comes from the Blackboard Learn REST API, with the student's own login
  (`data/Toledo.kt`). It is kept in memory only. Course files that a student opens are saved in the
  app's cache, and removed after a day or on logging out of Toledo.
- The Alma menu is read from alma.be (`data/Alma.kt`).
- "My shifts" is read from app.industria.be/shifts/me/ (`data/Shifts.kt`), tested only with made-up shifts.
- The widget, the reminders and the Home screen share one list of upcoming items (`data/Plan.kt`, `PlanSync.kt`). For
  that list the app stores the titles and times of Toledo deadlines, until the student logs out of Toledo. The iPhone app has the reminders but no widget. A widget needs a
  shared app group, which a free Apple Account through Sideloadly may not get.
- Seat counts come from KU Leuven Libraries' public feed (`data/Libraries.kt`). Booking opens KURT in the app.
  Classrooms open in KU Leuven's campus guide.
- Every text is written as `t("English", "Nederlands", "Français")` (`Lang.kt`).
- Free Recup shifts come from Recup's public Google Sheet (`data/Recup.kt`). It holds volunteers' names, so the app only
  counts empty places and never keeps or shows a name. The coordinator's Messenger link is read from fakbarrecup.be.
- Print opens print.kuleuven.be (PaperCut Web Print) inside the app. It needs the KU Leuven network.

## Build the iPhone app

It is a separate SwiftUI app in `ios/`. On a Mac with Xcode 16 and
[XcodeGen](https://github.com/yonaskolb/XcodeGen), run `xcodegen` in `ios/` and open
`Industria.xcodeproj`. GitHub also tests and builds it when `ios/` changes on `main`, and saves the
result as `downloads/Industria-iPhone.ipa`. That file is unsigned, because Sideloadly signs it with
each person's own Apple Account.

## Build the Android app

Open the folder in Android Studio, or run:

    ./gradlew testDebugUnitTest assembleDebug

This makes a debug build for testing. GitHub also builds one after each push to `main`, under
Actions. The shared file in `downloads/` is a release build:

    ./gradlew assembleRelease -PindustriaStoreFile=... -PindustriaStorePassword=... -PindustriaKeyAlias=industria

Keep the signing key private and backed up. It must not go in this repository, and without it the
app can't be updated on phones that already have it.

## Logo

The Industria logo belongs to Industria vzw and comes from app.industria.be.
