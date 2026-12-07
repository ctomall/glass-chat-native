# Odoo bridge contract (GlassX ↔ self-hosted module)

GlassX talks to your Odoo 20 module over plain HTTP. Your module only has to
match the three routes below; everything else (auth, retries, parsing) is in the
app.

## Auth

Either of these works, per account:

- **API key**: every request carries `X-Api-Key: <key>`.
- **Odoo session**: the app POSTs to `/web/session/authenticate` with
  `{"jsonrpc":"2.0","method":"call","params":{"db":"","login":"…","password":"…"}}`,
  keeps the `session_id` cookie and sends it on later calls.

The settings page accepts both: fill the key, or fill login + password.

## Routes

Paths live in `OdooBridge.Contract` (`app/src/main/java/com/wa/beastclient/ui/components/OdooBridge.kt`),
so renaming them is a one-line change per route.

### GET /api/glassx/chats

```json
{"chats": [{"key": "5511999999999@s.whatsapp.net", "name": "Cliente", "unread": 3}]}
```

A bare array is also accepted. `key` may be `jid` or `id`; `unread` defaults to 0.
Optional `last_text` (or `last_message` / `preview`) and `last_ts` (or `timestamp`)
fill the preview line and the time on the chat row.

### GET /api/glassx/messages?chat=<key>&since=<id>

```json
{"messages": [
  {"id": "m1", "chat": "5511999999999@s.whatsapp.net", "from_me": false,
   "sender": "Cliente", "text": "Olá", "timestamp": 1800000000000}
]}
```

- `text` may be `body` instead.
- `from_me` may be `fromMe`.
- `timestamp` is epoch milliseconds.
- `since` is the id of the last message the app already stored; return only messages
  after it. The app remembers one cursor per chat, so repeat syncs stay small.

### POST /api/glassx/send

Request:

```json
{"chat": "5511999999999@s.whatsapp.net", "text": "Confirmado, enviamos amanhã."}
```

Response: `{"id": "<message id>"}` (the id is kept for dedup; an empty body is
tolerated).

## What the app does today

- Settings → Odoo bridge: base URL, API key, login, password, "Test connection".
- The test performs a real `GET /api/glassx/chats` and reports the round trip.
- The module is *not* yet wired into the chat list or composer; that is the next
  step (transport abstraction + provider column on chats and messages).

## Errors the app shows

- `HTTP 401: …` when the key or session is rejected.
- `Login failed: check account and password` when Odoo returns no `uid`.
- Empty chat list is treated as success.
