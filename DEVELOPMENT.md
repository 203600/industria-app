# How the Industria app works

To install the app, see the [README](README.md).

## How it gets its information

- Activities are read from the public pages of app.industria.be, which has no API
  (`data/EventParser.kt`). If the site changes a lot, that parser needs an update. Until the first
  refresh the app shows the activities in `data/Snapshot.kt`.
- The tiles in the Industria tab are in `ui/AssociationScreen.kt`. Their pages come live from the public content feed of industria.be, see `data/IndustriaPages.kt`.
- Timetables come from the student's personal iCal link. Both apps read it from KU Loket after the
  login (`data/KuLoket.kt`). Exams come from KU Loket too (`data/Exams.kt`). The addresses of the buildings are in `app/src/main/resources/buildings.txt`, taken from KU Leuven's public campus guide. The link stays in the app's private storage.
- Students log in to Toledo and Industria on those sites' own pages inside the app. The app never
  reads or stores passwords. The login cookies stay in the app's private storage.
- Toledo data comes from the Blackboard Learn REST API, with the student's own login
  (`data/Toledo.kt`). `data/Kept.kt` (`Kept.swift`) keeps every answer and opened file in the app's private storage, except
  videos, until the student logs out of Toledo. `ToledoSaver.kt` and `ToledoSaver.swift` go through all courses once a day, one file at a time. On iPhone, this only runs while the app is open. They leave out the archive, because KU Leuven asks students to only open what they need there. Videos are apart, because they are large: only when the student wants them, after the rest, and by themselves only on Wi-Fi. A video that is cut off starts again the next time. They play in `VideoActivity.kt` with `ui/VideoScreen.kt`, and in `VideoView.swift`. Lesson recordings from the archive play there too, straight from Kaltura and without cookies: `Archive.streams` lists the addresses to try, and Kaltura's own page is the way out when none of them works. Blackboard only links to a course's Media Gallery, so `GalleryReader.kt` opens that page in a browser that isn't shown, with the student's login, and `gallery.js` reads the list. `ShareVideo.kt` and `ShareVideo.swift` download a video before they give it to the share menu; the app deletes that copy after a day on Android, and the next time it starts on iPhone. Pages with other people's data, such as Recup's shifts and the admin page, are never kept.
- Presentations become PDFs through the viewer that Toledo's website uses for them: `Toledo.slidesPdf` opens the file's address with
  `render=inline`, which leads to Blackboard's document viewer, and asks that viewer for its `converted.pdf`. Blackboard doesn't document
  this. When it fails, the app opens the presentation itself.
- `data/OldCourses.kt` remembers every course that Toledo gave. When one is gone from the list, `Kept.hold` protects its files from the clean-up that
  makes room, because they can't be downloaded again.
- While Blackboard is down, `data/Archive.kt` (`Archive.swift`) reads the pages of KU Leuven's temporary archive (lms-backup.icts.kuleuven.be)
  with the student's own login, at most once an hour per page. Tested only with made-up pages.
- The Alma menu is read from alma.be (`data/Alma.kt`).
- "My shifts" is read from app.industria.be/shifts/me/ (`data/Shifts.kt`), tested only with made-up shifts.
- The widget, the reminders and the Home screen share one list of upcoming items (`data/Plan.kt`, `PlanSync.kt`). For
  that list the app stores the titles and times of Toledo deadlines, until the student logs out of Toledo. The iPhone
  widgets (`ios/Widgets`) load only public information themselves. Sharing the agenda with a widget needs an app
  group, which a free Apple Account through Sideloadly may not get.
- Seat counts come from KU Leuven Libraries' public feed (`data/Libraries.kt`). Booking opens KURT in the app.
  Classrooms open in KU Leuven's campus guide.
- Every text is written as `t("English", "Nederlands", "Français")` (`Lang.kt`).
- Free Recup shifts come from Recup's public Google Sheet (`data/Recup.kt`). It holds volunteers' names, so the app only
  counts empty places and never keeps or shows a name. The coordinator's Messenger link is read from fakbarrecup.be.
- The songbook is `assets/songs.json`. It only holds songs that are out of copyright or whose owner agreed. Songs of
  other student associations are links (`data/KringSongs.kt`).
- The T-magazine, the photo albums and the aftermovies are found through industria.be (`data/Magazine.kt`, `data/Albums.kt`).
- The games need no internet. Their rules are in `data/`, for example `data/Wiezen.kt` and `data/Mexico.kt`.
- Appointments from the phone's calendars are read when the agenda opens and never sent anywhere (`data/PhoneCalendar.kt`).
- Print opens print.kuleuven.be (PaperCut Web Print) inside the app. It needs the KU Leuven network. The credit is
  read from that site after the login (`data/PrintCredit.kt`).

## Notes on a tablet

`NotesActivity.kt` is the window to write in, `ui/NoteScreen.kt` has the tools and `ui/NotePages.kt` the pages. All places on a page are in
units of a thousandth of its width. `data/Notes.kt` keeps each note in a folder of its own in `files/notes`: a copy of the PDF, one JSON
file per page and `note.json`. `data/NotePdf.kt` puts the notes in a PDF with [PdfBox-Android](https://github.com/TomRoush/PdfBox-Android)
(Apache 2.0 licence). Protected PDFs can be written on in the app, but not shared with the notes on them.

Older Samsung tablets send touches with action 211 to 214 while the button on the S Pen is held. `NotesActivity` turns them into ordinary ones.

On an iPad, `NoteEditor.swift` puts all pages below each other on one `PKCanvasView` of Apple's PencilKit, with the paper, typed text and
pictures in a view under the ink. A page is 768 units wide. `Notes.swift` keeps each note in a folder in `Documents/notes`: a copy of the PDF,
one PencilKit drawing per page and `note.json`. `PageArt.swift` draws the pages, also for a PDF to share. `NoteExport` makes the zip on both.

## Build the iPhone app

It is a separate SwiftUI app in `ios/`. On a Mac with Xcode 16 and
[XcodeGen](https://github.com/yonaskolb/XcodeGen), run `xcodegen` in `ios/` and open
`Industria.xcodeproj`. GitHub also tests and builds it when `ios/` changes on `main`, and saves the
result as `downloads/Industria-iPhone.ipa`. That file is unsigned, because Sideloadly or iloader signs it with
each person's own Apple Account.

## Build the Android app

Open the folder in Android Studio, or run:

    ./gradlew testDebugUnitTest assembleDebug

This makes a debug build for testing. GitHub also builds one after each push to `main`, under
Actions. The shared file in `downloads/` is a release build:

    ./gradlew assembleRelease -PindustriaStoreFile=... -PindustriaStorePassword=... -PindustriaKeyAlias=industria

`versions.json` holds the newest build number and version of both apps. The apps read it to tell students about an
update, so change it in the same commit as the files in `downloads/`.

Keep the signing key private and backed up. It must not go in this repository, and without it the
app can't be updated on phones that already have it.

## 3D figures

`avatars/` has the figures of the praesidium and Recup, drawn with [three.js](https://threejs.org) (MIT licence). Run `npm install` and
`npm run build` there to make the two pages that the app shows. `seal.mjs` makes `figures.json`: the 50 figures with first
names, for the games, and each figure once more, locked with the full name of its owner, so the app can show members their
own. The list with full names isn't in this repository.

The first page also has Praesidium Run: `run.js` has the rules, `game.js` draws it, `spiral.js` makes the spiral of Groep T, `skye.js` the dog that clears the way, `course.js` the course of the 24-hour run and `students.js` the made-up students and runners. The others in the 24-hour run are made bit by bit while you run (`building` in `figure.js`), a few milliseconds in each frame, so it doesn't stutter and you keep meeting new ones. `node --test run.test.mjs` plays 60 runs on each route
to check that there's always a way through.

The second page is the ski game: `slope.js` has the rules, `ski.js` draws it, `resort.js` makes the mountains, `park.js` the snowpark, boardercross and moguls, `route.js` and `planner.js` the navigator, and `skimap.js` the
map. `resort.py` makes `resort.json` and `heights.png` from open data, see the credits in the README. `node --test
slope.test.mjs` checks the speeds, the braking, and which slopes and lifts you can reach from the hotel. The game only shows what's
really there. Made up are how the buildings and the snow look, and where exactly each jump in the snowpark stands.

## Logo

The Industria logo belongs to Industria vzw and comes from app.industria.be.
