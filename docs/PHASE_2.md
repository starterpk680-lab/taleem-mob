# Phase 2: Parent app (and Diary on the website)

*Completed 10 December 2026*

## Delivered

**In the app, for parents and students**
- **Child switcher** at the top of every screen, for parents with several children. The choice is remembered per school.
- **Home:**
  - today's attendance and this month's %;
  - fee due / overdue;
  - last result;
  - homework due;
  - today's diary;
  - today's classes;
  - notices.

  Each card opens its screen.
- **Diary:** grouped by day, with older entries on demand.
- **Homework:** due and last 30 days, with the teacher's done / late / not-done mark. Tap for details and attachments.
- **Attendance:** a month calendar coloured present / absent / leave / late, with month and whole-session totals, classes missed (period mode), and previous months.
- **Results:** each exam with %, grade, pass/fail and position; tap for subject marks (absent and failed subjects in red).
- **Fees:** balance, overdue amount, vouchers with fee lines, and payments received.
- **Timetable:** by day. **Notices:** pinned first.
- **Attachments:** downloaded once with the sign-in, then opened in the phone's PDF viewer or gallery (private files are never public links).
- **Students** get the same screens for themselves.

**Offline and slow networks**
- Every screen is saved on the phone after it loads. The next time it opens **instantly**, even without internet, then refreshes quietly.
- If nothing changed, the server answers "304: same as before" and almost no data is used.
- Offline, screens show their saved copy with "Showing saved information from 1 h ago. Pull down to try again."
- Saved data is deleted when that school account signs out.

**Website (TaleemERP repository, branch `mobile-2`)**
- New **Diary** module, on every plan:
  - teachers write today's classwork for their classes;
  - publish now, save a draft, or schedule for later;
  - parents of that section are notified;
  - parents also see a new **Diary** page on the web portal.
- Parent app API under `/api/v1/portal/*` (see `docs/MOBILE_API.md` there).

## Tested

| What | How | Result |
|---|---|---|
| Diary rules | Section-only notifications, drafts hidden, scheduled release at the right minute, teachers limited to their classes, existing roles received the permissions | Pass |
| Parent API | Own children only (404 for any other child, in every endpoint, and across schools); staff refused; plan modules; ETag 304 | Pass. Backend total 261 tests |
| App logic | Date/money formatting, calendar layout, role menus | Pass in CI |
| Layout | Screenshots: parent home (phone, dark, tablet), attendance calendar on a small phone, results, fees, diary showing saved data offline | Reviewed; see `screenshots` branch |
| Build | Debug APK, lint | Pass |

## Limits

- **Not yet run on a real phone.** Please use the checklist below.
- **Notifications** appear in the website bell and arrive with the next app refresh. **Phone push notifications come in Phase 4.**
- **Homework submissions** by parents (photos/text) are Phase 3. Phase 2 shows the teacher's done / not-done mark.
- Report card PDF and fee receipt PDF downloads are not in the app yet. They are on the website.

## Phone checklist

1. After `update.sh`, as a teacher on the website: School life → **Diary** → write today's entry for a class → Publish.
2. In the app, as a parent of that class:
   - **Home** shows today's diary;
   - open **Diary**, **Homework**, **Attendance** (go back a month), **Results**, **Fees**.
3. With two children: tap **Switch** and check everything changes to the other child.
4. Turn on airplane mode and reopen the app. Screens open instantly with "Showing saved information".
5. Open a homework or diary attachment: it opens in your PDF viewer or gallery.
