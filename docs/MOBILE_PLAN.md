# TaleemERP app: plan (Dec 2026)

## Goal

A professional app that looks like the website (navy sidebar, TaleemERP green, slightly dark), where every menu item works.

- **Everyday, quick work gets a real app screen:** dashboard, attendance, fee collection, homework, diary, marks, notices, messages.
- **Pages with many fields or wide tables stay on the website:** setup, bulk work, payroll, settings. The app opens them in the browser **already signed in**, using a one-time link that works for two minutes.
- No "coming soon" screens.

## Decisions

- The super admin panel stays web-only.
- No online payment in the app.
- Sign-in without choosing a school is app-only. The website keeps its per-school login pages.

## Phases

| Phase | What | Status |
|---|---|---|
| 1 | Foundation: website colours; navy tab bar and side menu; sign in without searching for the school; the menu mirrors the website groups by permission and plan; website pages open signed in; a menu check test | Done |
| 2 | Students & admissions: quick admission (short form with photo, class fees, duplicate check). Search and profile were already in the app. Update check every hour | Done |
| 3 | Fees: collect fee (family, discount, wallet reference), share/print receipt PDF, WhatsApp reminder, receipts with reverse, expenses with bill photo and approval | Done |
| 4 | Staff attendance (P/A/L/H/Lv, all present, any past day); results: calculate, class list, publish/unpublish. Period attendance and marks entry were already in the app | Done |
| 5 | Final check: every role's menu opens a real screen (automatic test); the bottom bar keeps the tab you came from; buttons to screens a person doesn't have are hidden; leave shown in blue | This PR |

## How the menu is built (Phase 1)

- `RoleNav` holds the website's staff sidebar (same groups, same order, same permissions and plan modules).
  - An entry with an app screen opens it.
  - Any other entry is a **website item** (`web = true`, key `web:<path>`).
  - The server still checks every page and request; the menu only hides what the person can't use.
- **Bottom tabs, by role** (the first four the person has; the rest go under More):
  - Owner/admin: Home · Students · Attendance · Fees
  - Accountant (fees only): Home · Fees · then fee pages
  - Teacher: Home · My classes · Attendance · Homework
  - Parent: Home · Homework · Attendance · Messages/Fees
  - Student: Home · Timetable · Homework · Results
- **More** is grouped like the website and has a search box. Website items show a small "opens outside" mark.
- `RoleNavTest.everyAppMenuItemHasAScreen` fails if a menu item points to an app screen that does not exist.

## Sign in

- The app opens on the login screen.
- The server finds the school from the email, username, phone or CNIC with the password (`POST /api/v1/auth/login` with no `school`).
- If the same login and password work in more than one school, the app asks "Which school?".
- A school's own link (deep link) still opens that school's login.

## More screen (Phase 1.1)

- Light, with a profile card on top (tap to open the profile).
- The menu is shown as grouped lists. Each group has its own icon colour.

## Website pages inside the app (Phase 1.1)

- Pages without an app screen open **inside the app** with the app's own title bar. The website runs in app mode, with no sidebar or header.
- Locked down:
  - only https pages on the school's own address load; other links open outside;
  - no file access, no mixed content, no JavaScript bridge, no pop-ups;
  - certificate errors stop the page;
  - the in-app sign-in is wiped on sign-out and on account switch.
- If the website session ends, the app gets a fresh one-time link once.
- The web view fills its place (`MATCH_PARENT`). With "wrap content" Android tells the page that the screen is 0 high, and its boxes open as a thin strip.
- Downloads (receipts, exports) are saved to the phone's Downloads folder.

- **A notification about a website page opens that page** ("needs a new password" → Password requests). Only a page in the person's own menu can open (`RoleNav.itemFor`); any other address is ignored and the notifications list is shown.

## Office pages in the app (Dec 2026)

- These opened on the website before and are app screens now (`ui/office`): subjects, timetable (class or teacher, to look at), invoices, generate monthly fees, SMS to many, password requests. The owner's homework and diary use the teachers' screens.
- The website's own controllers answer (`/api/v1/admin/…`), so rules, checks and messages are the same. What a screen leaves out is one button away on the website: changing the timetable, one-time fees, WhatsApp.
- **Money and SMS are asked twice:** a question with the numbers first, then it is done. The same `Idempotency-Key` goes with a second try, so nothing happens twice.
- **A new password** is in memory until its box is closed: not in the saved copies, not in a log, and without an `Idempotency-Key`, because the school would have to keep the answer.
- A notification opens the menu item it is about, app screen or website page (`RoleNav.itemFor`).

## A student comes back (Re-admit)

- `ui/admin/Readmit.kt`: the card on the student's page, the questions, and `ReadmitController`. The rules (same or new admission number, roll number, old fee) are the website's: `GET`/`POST /api/v1/admin/students/{id}/readmit`.
- The school is asked only when the student has no roll number (left, passed out, or in no class) and the person has `students.create` or `students.withdraw`.
- New admission of someone who left: the alert offers **Open and re-admit** (`errors.left_student`), and "Another child: admit as new" when only the name and father are the same.
- It needs internet: it is not kept in the outbox, because the roll number and the plan's limit are decided by the school at that moment.

## Signed-in website pages

1. The app calls `POST /api/v1/web-link {to: "fees/generate"}`.
2. The school returns a one-time link: `/app/{school}/from-app/{token}`. It works once, for 2 minutes, only for that person in that school, and only for a plain path inside the school.
3. The browser opens it. The website signs the person in and goes to the page.

## Final check (Phase 5)

- `RoleNavTest.everyMenuItemOfEveryRoleOpensARealScreen`: owner, accountant, teacher, parent and student. Every menu item with an app screen must open it, never the fallback page. All routing goes through one function, `hostFor()`.
- `RoleNavTest.bottomBarKeepsTheTabYouCameFrom`: a screen opened from inside a tab (Fees → Receipts, Students → Admit) keeps that tab lit. Only screens picked in More light More.
- Buttons that jump to another screen (fee card "View", "See all", "Timetable", …) show only when the person has that screen (`canOpen()`).
- Fixes found:
  - teachers' Notices had no screen;
  - students saw a fee "View" button with no Fees screen;
  - leave looked like present on the attendance calendar.
