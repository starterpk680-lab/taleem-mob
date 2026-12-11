# Phase 7: Owner / admin app and student app

*Completed 11 December 2026*

## Delivered

**Owner / admin** (owners and staff with admin rights such as principal or accountant; each sees only what their role allows)
- **Dashboard:**
  - Key numbers: students, present today, collected today, fees owed, staff, admissions this month. As many fit per row as the screen allows, and with large text they show one per row.
  - Attendance today: "11 of 14 registers taken" with a progress bar, present and absent counts, staff present, and the sections not taken yet.
  - Fees: this month's total, how many students are overdue, expenses this month, and expenses waiting for approval.
- **Students:**
  - Search by name, admission number, father's name **or a parent's phone number**, and filter by class.
  - Tap a student for:
    - their class, this month's attendance, fees owed and unpaid invoices, and latest result;
    - every parent's and the emergency contact's number with **Call** and **WhatsApp** buttons (with a ready greeting).
- **Attendance:** the owner can open and take **any** register, using the same screen teachers use.
- **Fees:**
  - Today, this month and owed.
  - Today's receipts.
  - Families past the due date, biggest amount first, each with Call and **WhatsApp reminder** buttons. The reminder message is ready to send.
- **Staff:** search, designation, today's attendance mark, Call and WhatsApp.
- **Notices:** list (live, scheduled, expired), **Post a notice** (to everyone, parents, staff or selected classes, with a pin option), and remove. Everyone the notice is for gets a notification at once.
- **Privacy:** phones only. CNIC, B-form, medical notes, salaries and bank details never reach the app.
- Academics, exams and reports still open on the website ("coming to the app").

**Students**
- A student who signs in gets their own Home, Diary, Homework (with hand-in), Timetable, Attendance, Results and Notices, without the child switcher.
- They cannot see other students, and the teacher and admin screens refuse student and parent accounts.

## Tests
- Website: `AdminApiTest` (4):
  - owner dashboard and search (including by a parent's phone);
  - posting and removing a notice, which notifies a parent;
  - teacher, accountant and parent limits;
  - a student sees only their own data.
- App: `PhoneTest` (Call and WhatsApp links for Pakistani numbers), `RoleNavTest` (the owner's bottom bar).
- Screenshots 30–36: owner dashboard (also on a small phone at 200% text), student search, student profile, fees, post a notice (dark), student home.
