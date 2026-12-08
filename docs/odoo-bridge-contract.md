# Odoo bridge contract (GlassX → self-hosted module)

GlassX talks to your Odoo 20 module over plain HTTP. Your module only has to
match the three routes below; everything else (auth, retries, parsing, storage)
is in the app.

This file is the hand-off spec: if you change the module, check these shapes
first.

## Auth

Either of these works, per account:

- **API key**: every request carries `X-Api-Key: <key>`.
- **Odoo session**: the app POSTs to `/web/session/authenticate` with
  `{"jsonrpc":"2.0","method":"call","params":{"db":"","login":"…","password":"…"}}`,
  keeps the `session_id` cookie and sends it on later calls.

The settings page accepts both: fill the key, or fill login + password. When
both are set the API key wins.

## Routes

Paths live in `OdooBridge.Contract`
(`app/src/main/java/com/wa/beastclient/ui/components/OdooBridge.kt`), so renaming
them is a one-line change per route.

### GET /api/glassx/chats

```json
{"chats": [
  {"key": "5511999999999@s.whatsapp.net", "name": "Cliente", "unread": 3,
   "last_text": "Bom dia", "last_ts": 1800000000000}
]}
```

- A bare array is also accepted.
- `key` may be `jid` or `id`.
- `unread` defaults to 0.
- `last_text` (or `last_message` / `preview`) fills the preview line.
- `last_ts` (or `timestamp`) fills the time and drives the sort order.
- Chats without `last_ts` stay reachable but sort at the bottom.
- `unread_from` (or `unreadFrom`) is optional: the id of the first unread
  message. When present and that message is loaded, the "New messages" divider
  is drawn exactly there. Without it the app falls back to a local guess (the
  first incoming message after your last outgoing one).

### GET /api/glassx/messages?chat=&lt;key&gt;&amp;since=&lt;id&gt;

```json
{"messages": [
  {"id": "m1", "chat": "5511999999999@s.whatsapp.net", "from_me": false,
   "sender": "Cliente", "text": "Olá", "timestamp": 1800000000000}
]}
```

- `text` may be `body`; `from_me` may be `fromMe`.
- `timestamp` is epoch milliseconds.
- `since` is the id of the last message the app already stored; return only
  messages after it. The app keeps one cursor per chat, so repeat syncs stay
  small. An empty `since` means "everything you have".
- `id` must be stable: the app dedups on it.

### POST /api/glassx/send

```json
{"chat": "5511999999999@s.whatsapp.net", "text": "Confirmado, enviamos amanhã."}
```

Response: `{"id": "<message id>"}`. The id is kept for dedup; an empty body is
tolerated (the app then makes a local id).

## How the app stores what it syncs

- Synced chats get the prefix `odoo:` on their JID and `provider = "odoo"` in
  Room. Local chats keep `provider = "local"`, so the two lists never mix.
- The home list has an All / Local / Odoo filter, with counts, remembered across
  restarts.
- One chat failing during a sync no longer aborts the run: the app keeps going
  and reports `N chats · M messages synced · K failed: <name>`.
- Opening a synced chat marks it read (`odoo_read` bookkeeping) and clears the
  badge.
- A failed send keeps the text and offers **Retry**; retry repeats the same
  request.

## What the settings row shows

- Nothing configured: the intro text.
- Configured: `Connected to <host>/<first path segment>`, e.g.
  `Connected to erp.example.com/odoo`. Ports are kept.

## Errors the app shows

- `HTTP 401: …` when the key or session is rejected.
- `Login failed: check account and password` when Odoo returns no `uid`.
- `The endpoint answered HTTP <code>: <body>` for other status codes.
- An empty chat list is treated as success.
- A sync that partially failed still shows the success counts plus the names
  that failed.

## Limits worth knowing

- The thread loads 50 messages at a time; "Load earlier messages" asks for 50
  more from what is already stored.
- `since` is per chat, not global.
- The client sends no pagination parameters for `/chats`; if your module has
  thousands of chats, add `limit`/`offset` on your side and tell the app team.
- Read state is local only: the module is not told that a chat was read.

## Not in the contract yet

These would need new routes or fields:

- Sending read receipts back to the module: the app does not tell the module that
  a chat was read.
- Reactions, quotes and edits.
- Media upload/download.
- Message deletion.
- Typing indicators or presence.
