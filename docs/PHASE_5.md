# Phase 5: Homework reminders

*Completed 11 December 2026*

## Delivered

**Website (TaleemERP PR #25)**
- **Evening reminder (default 8 PM):** parents and students get tomorrow's homework, one message per family listing each child's items.
  - Example: "Maths: Exercise 4.2 · English: Write 5 sentences (returned — please correct)".
- **Morning reminder (default 6 AM):** homework due today that is not handed in yet.
- **Teachers:** "3 hand-ins to check" with the evening reminder.
- **Only real, unfinished work:**
  - handed-in and completed work is left out;
  - no homework means no message;
  - nothing on non-working days or while the school's plan is locked.
- **Once a day, never at midnight:** a late cron still sends within 3 hours, and after that the day is skipped.
- **School settings → Notifications → Homework reminders:** on/off and time for each, the teacher reminder, and a list of recent reminders.
- **Personal switches:** each person can turn reminders off in My account → Reminders.

**App**
- Reminders arrive as instant notifications in the **Reminders** channel. People can change its sound in phone settings, or mute only reminders.
- Tapping a reminder opens **Homework** for the right child.
- **Profile → Notifications → Homework reminders:** evening and morning switches with the school's times (e.g. "Evening · 8:00 PM"). They save at once and go back if saving fails.
- Teachers see only the evening switch ("Hand-ins waiting to be checked").

## Tests
- Website: `HomeworkReminderTest` (4):
  - right homework for each section, once only;
  - handed-in work left out and returned work pointed out;
  - teacher reminder;
  - personal, school, working-day and late-cron switches.
- App: `PushLogicTest`: reminder opens Homework, time labels, older servers without reminders still work.
