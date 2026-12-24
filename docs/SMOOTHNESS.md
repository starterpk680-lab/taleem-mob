# Keeping the app smooth

Step 1 of the app brief (December 2026) removed the causes of hanging; step 6 measures the result. These are the rules that keep it that way.

## Lists

- A list that can grow (students, receipts, notices, marks…) uses **`TitleFrame`** or **`HeroFrame`** (`ui/parent/LazyFrame.kt`). Only the rows on the screen are built.
  - `part(key) { }`: a title, button or card.
  - `parts(list, name, id) { }`: one card per entry.
  - `cardRows(list, name, id) { }`: a grouped white card. Each row is its own list item; only the first and last are rounded.
- Always give the server's id. The keys are made by `uniqueKeys`, so a missing or repeated id can never stop the app.
- Lists that come in pages use `LoadMoreNearEnd` (asks for the next page 10 rows before the end) and `showMore` (the way to try again after a failure). Add new rows with `plusNew`.
- A plain column (`FormPage`, or one `part`) is for short things only: a form, one day's timetable, the month calendar.

## Main thread

- Repositories do their own work off the main thread: `PortalRepository`, `ApiWriter`, `AccountStore`, `SubmissionUploader`. OkHttp gives the answer when its **first** bytes arrive; reading the rest on the main thread froze the screen on slow internet.
- Delete temporary photos with `Discard.file`. Work out big tables in the view model (`reportTable`).
- `Formats` keeps its formatters. Do not make a `SimpleDateFormat` or `NumberFormat` inside a row.
- Photos: `RoundPhoto(url, size)` loads them at the size shown.

## Redraws

- Read animated values while drawing: `graphicsLayer { }`, `offset { }`, `drawBehind { }`.
- UI state that never changes after it is made is marked `@Immutable`.

## Refresh rate

`preferHighRefreshRate()` (called when the app comes to the front) asks for the screen's fastest mode at the same resolution, except in battery saver. It is a request; the phone may refuse it.

## Baseline Profile

A Baseline Profile lists the code Android prepares in advance, so the first start and the first scroll do not wait for it. Ours is `app/src/main/baseline-prof.txt`. It is **recorded, never written by hand**.

- Module `:baselineprofile` drives the real app on an Android 14 emulator: start, sign in and the daily work of an owner, a teacher, a parent and the office (chat and the pages behind All tools).
- It talks to a made-up school of 1,000 students on the emulator itself (`FakeSchool`), never to the live site. The app's `benchmark` build type exists only for this: it points at that address, is shrunk like the release only with `-Pshrunk` (a profile needs the real names), and is the only build that allows plain HTTP (to `127.0.0.1` only).
- To make it again (after big changes to the screens): GitHub → Actions → **Baseline profile** → Run workflow. The result and a picture of each visited screen go to the branch `baseline-profile-output`; copy `baseline-prof.txt` over the old one.
- `profileinstaller` installs it on phones, because the app comes from our website and not from Play Store.
- The Android build checks that the release really contains it.

## Measuring

Always the shrunk build. A debug build is slower and looks jerky. The goals on an ordinary phone: 95% of pictures in time (16.7 ms at 60 Hz, 8.3 ms at 120 Hz), none over 700 ms, and an answer to every tap within 100 ms.

**On a real phone, inside the app** (`smooth/SmoothnessMeter`, Android 8 and newer): Profile → tap the version number five times → use the app for a minute → **Finish**. It shows the three goals and the numbers. **Send result** shares them as text, with the phone's model and nothing else. Nothing is measured before it is switched on, and nothing is sent by itself.

**On a real phone, with a cable**: `./gradlew :baselineprofile:connectedBenchmarkAndroidTest -Pshrunk -Pandroid.testInstrumentationRunnerArguments.class=store.taleemerp.baselineprofile.SmoothnessBenchmark` measures the start, changing tabs, scrolling 1,000 students and opening a student. Use a phone without the real app on it: the test build has the same package name but another key, so Android refuses to put it over the real one.

**On emulators**: GitHub → Actions → **Phones** → Run workflow (or push to the branch `phones-run`). Results and pictures go to the branches `phones-output-…`.

- `PhoneTest`: an owner, a teacher, a parent and the office use the app on Android 6, 7, 8, 12 (dark) and 16, and the check inside the app is used once.
- `LookTest`: a picture of every page on a small phone with Android 8, on a small dark phone with the largest text, and on a small phone that is set to 200% while the app fits its text to the screen.
- `SmoothnessBenchmark`: an emulator has no graphics chip and needs about 80 to 130 ms to paint one picture, so its share "in time" says nothing about a phone. `ownWorkMs` does say something: how long the app's main thread really runs for one picture.

24 December 2026, Android 14 emulator, the app's own work for one picture (not a phone; an ordinary phone has a slower processor):

| | usual | 95% under | slowest | under 16.7 ms |
|---|---|---|---|---|
| Scrolling 1,000 students | 1.5 ms | 8.3 ms | 16 ms | 100% |
| Changing tabs | 0.5 ms | 11.2 ms | 31 ms | 97.6% |
| Opening a student | 0.7 ms | 12.0 ms | 23 ms | 97.9% |

This is after Android has used the Baseline Profile. Directly after installing, before that, 95% of the pictures of the scrolling list stay under 17.1 ms. A second run the same day, on a faster server, gave 6.1, 6.9 and 8.6 ms in the second column, so small differences between two runs mean nothing. **A result from a real phone is still missing.**

## Tests

- `BigListTest`: 1,000 students build only the rows on the screen; paging; retry; repeated ids; typed marks survive scrolling.
- `StudentPagesTest`: pages against a local web server; an old search never lands in a new list.
- `OffMainThreadTest`: a slow answer does not block the drawing thread.
- `RefreshRateTest`: the right screen mode is chosen; battery saver takes the request back.
- `SmoothnessTest`: the counting of pictures and taps, and the text that is shared.
- `ListScreenshotTest`: a picture of every list screen (`L01…L45`), to compare before and after a change.
