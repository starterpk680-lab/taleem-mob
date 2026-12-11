# Phase 6: Teacher app (and every screen size)

*Completed 11 December 2026*

## Delivered

**Teacher app** (shown when a teacher signs in)
- **Home:**
  - greeting and today's date;
  - **Write diary** and **Set homework** buttons;
  - "3 hand-ins to check";
  - today's registers (Taken / Take);
  - today's periods from the timetable.
- **Attendance:**
  - Opens straight into the register when the teacher has one section, or shows a list when there are several.
  - Each student has **Present / Absent / Late / Leave** buttons, and "Mark the rest present" fills in everyone not yet marked.
  - Live counts and the save bar stay at the bottom of the screen.
  - The same rules as the website: every student must be marked, no future dates, locked registers need a reason (and only the principal can change them), and period-attendance schools see a clear message.
- **Diary:** list (with Edit and Remove), and **Write diary** with:
  - class, section, subject, today or yesterday, title and text;
  - up to 3 photos (camera or gallery; shrunk first);
  - **Publish to parents** or **Save as draft**.
- **Homework:**
  - List with "to check", "handed in" and "done" counts.
  - **Set homework**: class, section, subject, title, details, due date (Tomorrow / In 2 days / Next week / pick a date), hand-in type and "allow sending again", plus up to 3 photos or PDFs.
  - Tapping a homework opens the class list:
    - counts and filters (All / To check / Not handed in);
    - **Check work** on any hand-in: text, photos, history and a note, then **Mark complete** or **Return for correction**;
    - **Done / Late / Not done** marks for notebook work, saved together.
- **Saving is safe on 2G:** each save has a retry key, so a register or diary is never saved twice. The website's own error messages are shown.

**No squeezing, cutting or stretching on any phone**
- **Buttons grow with the text:** they have a minimum height instead of a fixed one, so large text is never cut off.
- **Rows wrap instead of squeezing:** attendance buttons, chips and quick actions move to a new line on small phones or with large text.
- **Stat cards stack** one per row when the phone's text size is large. Numbers wrap rather than being cut ("Rs 12,5…" would mislead).
- **Time and grade columns** get a minimum width instead of a fixed one.
- **Photos keep their shape:** they are always cropped to a box (never stretched), and phone photos are turned upright.
- **Tablets and landscape:** a side rail, with content kept at a readable width.
- **New `ResponsiveGrid`:** fits as many items per row as the width and the text size allow.
- **Screenshots now cover:**
  - a small 320 dp phone at the **largest text size (200%)**;
  - 150% text on normal phones;
  - landscape;
  - a tablet;
  - dark mode.

## Tests
- Website: `TeacherApiTest` (4): only her classes; register with retries, missing-student and future-date errors, and another section refused; diary with a photo reaching parents; homework set, hand-in returned and done marks.
- App screenshots 20–29: teacher home, register (normal and small phone at 200% text), landscape dark, set homework, write diary at 150% text, check hand-ins (phone and tablet), review, parent home at 150% text on a small phone.
- `FormatsTest`: adding days across months and years.

## Later
- Period attendance in the app; student lists and marks entry (Phase 9).
- A register saved with no signal is kept and sent later (Phase 8, offline outbox). For now the teacher sees a clear "not saved" message and taps Save again.
