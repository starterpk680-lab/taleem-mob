# Phase 9: Messages, and the rest of the school in the app

## Parent ↔ teacher chat (Messages)
- A Messages tab appears only while the school has chat switched on (website: Settings → Chat), and only for parents, teachers, and owners or principals who may read chats. Students do not get it.
- **List:** unread badges, search, and "All chats" for the owner/principal. **Chat:** new messages show up every 5 seconds while it is open; earlier messages load on request.
- **Sending:** safe to retry (Idempotency-Key). Without signal, the message waits in the outbox and shows "Waiting for internet".
- **New message:** a parent picks one of their child's teachers; a teacher searches for a student and picks the parent.
- **Closed or read-only chats say so:** "the teacher no longer teaches this child" or "reading only".
- Pushes go to the **Messages** channel and open the conversation. Quiet hours are handled by the server.

## Teachers
- **Marks:** papers of the subjects you teach, with entered/total counts. Entry with Absent; blank means not checked yet. It refuses marks above the total and is locked when results are published. It works offline (outbox).
- **My classes:** today's periods. In period mode, tap a period to take its attendance (Everyone else present, Day status shown, offline-safe).
- **Leave:** balance for the year, apply (offline-safe), cancel a pending application.
- **Calendar** and **Library desk** (issue a book to a student or staff member, record returns), when the plan and permissions allow.
- **Students** opens the same list and profile as the owner's (the server limits it to what the teacher may see).

## Parents and students
- **Calendar:** holidays and events for families (no staff-only events).
- **Library:** the child's borrowed books, due dates, overdue and fines.

## Owner / admin
- **Academics** (classes, sections, class teachers), **Exams** (papers, marks entered, published), and **Reports**: every report the website has, as a table that scrolls sideways when wide. Downloads stay on the website.
- **Leave approvals** (approve, or reject with a reason), **Certificates** and **Inventory** (view; creating and printing stay on the website).

## Layout checks
- Marks entry puts the name on its own line, so long names are never squeezed at large text sizes. The controls wrap as whole pieces.
- Report columns are sized to their content.
- Screenshots: 50–54 (chat), 60–65 (marks, period register, leave, calendar, report).
