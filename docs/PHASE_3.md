# Phase 3: Homework hand-in (and teacher review on the website)

*Completed 10 December 2026*

## Delivered

**In the app, for parents and students**
- Each homework card shows what the teacher asked for and where the hand-in stands: **Handed in**, **Handed in again**, **Returned for correction** (with the teacher's note) or **Completed**.
- **Hand in** opens a sheet with:
  - a written answer box (when the teacher allows text);
  - **Camera**, **Photos** and **PDF** buttons (as the teacher allows), up to 5 files;
  - thumbnails, file sizes and a remove button.
- **Photos are made small on the phone** before sending: longest side 1600 px, JPEG 75%, turned the right way up, photo location data left out. A 4 MB camera photo is usually 200–400 KB.
- **Upload progress** (percentage) while sending, then a "Homework handed in" confirmation. The homework list updates at once.
- **Nothing is lost:**
  - the draft (text and files) is saved inside the app after every change;
  - if Android closes the app while the camera is open, the sheet comes back with the photo;
  - if the network fails, the work stays on the phone, the card shows "Not sent yet — saved on this phone", and **Send again** tries later.
- **Safe retries on 2G:** a dropped connection, a timeout or a server error is retried automatically (twice) with the same Idempotency-Key, so the teacher never gets the same work twice.
- The app checks the teacher's rules before sending (e.g. "Please add at least one photo"), so no data is wasted on a hand-in the server would refuse.
- No camera or storage permission is needed: the camera app saves into the app's own folder, and the system photo/file pickers are used.

**On the website (TaleemERP PR #23)**
- Teachers choose the hand-in type when setting homework, and whether families may send again before checking.
- The homework **Check** page shows who handed in, opens each student's work (photos, text, history), and has **Mark complete** and **Return for correction** (note required). "N to check" appears on the homework list.
- Parents can hand in from the website portal too.
- Notifications are separate from the hand-in status.

## Files
- `core/data/SubmissionDrafts.kt`: drafts on disk (per school account, removed on sign-out).
- `core/data/SubmissionUploader.kt`: multipart upload with progress, retries and Idempotency-Key.
- `core/util/ImageShrinker.kt`: shrink and rotate photos. `core/util/HandInRules.kt`: same rules as the server.
- `app/HandInFiles.kt`: camera, gallery and PDF import. `app/ui/parent/HandIn.kt`: the sheet and the card section.

## Tests
- `core/HandInTest.kt` (8): rules, who can hand in, photo size maths, drafts, size limit, multipart request with key and progress, retry with the same key after a dropped connection and a 503, no retry on a 422.
- Screenshots 14–17: homework statuses, sending at 42%, returned + offline (dark, small phone), sent.

## Not in this phase
- Instant push notifications (Phase 4) and the 8 PM / 6 AM reminders (Phase 5).
- Teacher review inside the app (Phase 6). Teachers review on the website for now.
- Sending drafts automatically in the background when the signal comes back (Phase 8, offline outbox).
