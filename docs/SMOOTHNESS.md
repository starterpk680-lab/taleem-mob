# Keeping the app smooth

Step 1 of the app brief (December 2026): the causes of hanging were removed, with no visual change. These are the rules that keep it that way.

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
- It talks to a made-up school of 1,000 students on the emulator itself (`FakeSchool`), never to the live site. The app's `benchmark` build type exists only for this: it is not shrunk, points at that address, and is the only build that allows plain HTTP (to `127.0.0.1` only).
- To make it again (after big changes to the screens): GitHub → Actions → **Baseline profile** → Run workflow. The result and a picture of each visited screen go to the branch `baseline-profile-output`; copy `baseline-prof.txt` over the old one.
- `profileinstaller` installs it on phones, because the app comes from our website and not from Play Store.
- The Android build checks that the release really contains it.

## Tests

- `BigListTest`: 1,000 students build only the rows on the screen; paging; retry; repeated ids; typed marks survive scrolling.
- `StudentPagesTest`: pages against a local web server; an old search never lands in a new list.
- `OffMainThreadTest`: a slow answer does not block the drawing thread.
- `RefreshRateTest`: the right screen mode is chosen; battery saver takes the request back.
- `ListScreenshotTest`: a picture of every list screen (`L01…L45`), to compare before and after a change.
