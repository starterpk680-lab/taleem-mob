# Phase 10: Speed and weak-network behaviour

Measured on the website side, against the endpoints the app calls (local copy of the demo school, second request). Full table in TaleemERP `docs/PERFORMANCE.md`.

| Screen | Server time | Queries | Response size |
|---|---:|---:|---:|
| Sign-in check (`/me`) | 26–41 ms | 10–15 | 1.5–3.5 KB |
| Owner dashboard | 41 ms | 29 | 1.0 KB |
| Teacher home | 53 ms | 27 | 1.0 KB |
| Parent summary | 56 ms | 33 | 2.3 KB |
| Chat list | 35–42 ms | 27–31 | < 1 KB |

## Weak network (what the app already does)
- **Every screen opens from its saved copy first**, then refreshes quietly. With no signal it shows "Offline — showing saved information".
- **ETag:** when nothing changed, the server answers "not modified" with no body.
- **Outbox (Phase 8):** saves made without signal are kept and sent by themselves later, and are never saved twice (Idempotency-Key).
- **Photos are shrunk before upload.** Uploads get longer timeouts (2G), and a dropped connection is retried with the same key.
- **Chat** checks for new messages every 5 seconds only while a conversation is open, and every 20 seconds for the list only while the Messages tab is visible.

## Fixed in this phase (server)
The chat list failed for teachers and parents once they had several chats. It is fixed on the server, and the app needed no change.
