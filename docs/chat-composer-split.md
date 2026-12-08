# Splitting the chat composer (plan)

`ChatScreen.kt` is 553 KB and 9,414 lines. The composer is the largest self-contained
piece in it, but the pieces are interleaved, so this is a map for doing it in
slices without breaking behaviour.

## Where it lives

| Lines | Block |
|---|---|
| 8302–8450 | Composer container: `Box` + `Column`, close badge, AI chips |
| 8454–8468 | `ComposerAiChips(visible, onDraft?, configured)` call |
| 8476–8690 | Text entry row: ghost @everyone pill, input `Box`, placeholder, RTL handling |
| 8708–8770 | Emoji picker anchor sizing |
| 8772–8920 | Right side of the row: camera + mic when empty, green send circle when typing |
| 8922–9070 | Sticker / attachment buttons |
| 9072–9370 | Attachment sheet: schedule, quality, silent mention, attachment grid |
| 9416–9580 | Emoji + sticker dock (keyboard-height) |

## State the composer touches

Reading only, from the enclosing screen:

- `draftValue` (TextFieldValue), `draftFocused`, `showAiChips`
- `showEmojiPicker`, `animatedDockDp`
- `ghostMentionEveryone`, `chat`, `chatTextDirection`
- `colors`, `density`
- `showAttachmentSheet`-style flags around lines 9072+

Writing (callbacks the screen must keep):

- `onDraftChange`, `onSend`, emoji insertion, mention insertion
- toggles for the emoji dock and attachment sheet

## Slice order (each slice lands as its own PR with screenshots)

1. **Chips row** — done in 0.2.82 / 0.2.83. `ComposerAiChips(visible, hasDraft, configured)` is now pure.
2. **Send button** — the green circle at 8772–8920. Inputs: enabled, sending, onClick.
   Output: `ChatSendButton(enabled, sending, onSend)`.
3. **Input field row** — 8476–8690 minus the send button. Inputs: draft, focused,
   placeholder, textDirection, onDraftChange, onFocusChange.
4. **Camera/mic alternatives** — same region, shown only when the draft is empty.
5. **Attachment sheet** — 9072–9370, mostly independent already.
6. **Emoji dock** — 9416–9580, needs the keyboard height state.
7. **Merge into `ChatComposer(...)`** once 2–6 exist, and have `ChatScreen` call it.

## Rules for each slice

- Read the exact lines first; never patch by string match inside this file.
- Compile, then run the full suite, then capture the composer screenshots and
  compare them with the previous ones.
- One slice per PR so a regression points at a single change.

## Why not one big move

The composer shares ~10 state values with the rest of the screen and the file has
a blank line between nearly every line, which makes large line-range edits risky:
earlier attempts in this repo broke braces twice. Slices keep each diff reviewable.
