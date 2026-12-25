# Industria app

An Android and iPhone app for students at KU Leuven Campus Groep T. It brings together the activities and
services of the student association [Industria](https://industria.be) and Toledo.

This is a test version. It is not an official app of Industria or KU Leuven.

To install it, see [INSTALL.md](INSTALL.md).

## What it does

- **Home**: upcoming activities, shortcuts, and today's classes and activities.
- **Events**: search, save, share, add to the phone's calendar, and open the sign-up page.
- **Agenda**: classes, Toledo deadlines, Industria activities and your own items in one week view.
- **Toledo**: log in to see courses, files, announcements, grades and deadlines. Also the Alma menu.
- **Industria**: your Industria account and sign-ups, membership, and the pages of industria.be (course books, study help, Recup, common questions and more) laid out as part of the app.

After a student adds a timetable link, each activity shows whether it overlaps a class.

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
