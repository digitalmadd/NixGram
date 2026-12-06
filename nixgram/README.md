# NixGram supporters

This folder is the source of truth for NixGram's own supporter list. It is
independent from exteraGram's `BadgesController` and `ApiBadgeSource`.

The app downloads this file from:

```
https://raw.githubusercontent.com/digitalmadd/NixGram/main/nixgram/supporters.json
```

The last good copy is cached on the device. The list is refreshed at most once
every 10 minutes and on the NixGram settings screen.

## Schema

```json
{
  "version": 1,
  "updatedAt": 0,
  "badgeDocumentId": 0,
  "donationUrl": "",
  "supporters": [
    {
      "id": 123456789,
      "role": "supporter",
      "number": 1,
      "badgeDocumentId": 0,
      "badgeText": null,
      "since": 1764892800,
      "until": 0
    }
  ]
}
```

Fields:

- `id` — Telegram user ID (numeric, not username).
- `role` — `supporter`, `developer` or `contributor`.
- `number` — optional sequential number shown as `#1`.
- `badgeDocumentId` — optional per-user custom emoji document ID. `0` means
  "use the global one".
- `badgeText` — optional caption for the badge.
- `since` — Unix timestamp, informational.
- `until` — Unix timestamp; `0` means forever.
- `badgeDocumentId` at the root — the custom emoji used for every supporter
  without a personal one.
- `donationUrl` — link opened by "Support NixGram". Leave empty until there is
  a real donation page.

## Adding a supporter

1. Add the user's numeric Telegram ID to `supporters`.
2. Give them a `number` if you want `#N`.
3. Commit and push this file to `main`.
4. The app will pick it up after the cache window or on the next settings visit.

## Snowflake emoji

The snowflake next to names is a Telegram **custom emoji** document. Until a
document ID is set, NixGram still shows the local 3D snowflake in its settings
and supporter sheet, but the global badge is hidden (the eTG badge fallback
stays untouched).

The shipped plate is the one from the reference adaptive emoji
`2_5474573827553928763.tgs`: it was rendered once with its icon hidden and
traced into `plate_ref.svg`, so the build does not need the original file. The
snowflake comes from `Pictures/snowflake.png`.

Both outlines are potrace traces, so the silhouettes are exact, and both are
painted **pure white**: the disc at 30% alpha and the flake at 100%, the same
way Telegram's own adaptive emoji are drawn. The client tints them — blue next
to names (the verified-check color), the sender's name color in messages — so
the badge works on light and dark themes and matches the reference packs.

Only the disc turns: 90° per 3 s (a full turn would take 12 s), linear and
seamless because the disc repeats every 90°. No glare, gradients or other
effects are added: with a flat disc the rotation shows on the scalloped edge.

### Building

Needs `python3`, Pillow, `potrace`, `rsvg-convert` and `ffmpeg`:

```bash
cd nixgram/badge
python3 build_tgs.py
```

Outputs:

- `snowflake.tgs` — 512×512, 60 fps, 3 s, vector, ~4 KB (preferred)
- `snowflake.webm` — 100×100, 30 fps, 3 s, VP9 + alpha (fallback)
- `preview.gif` — how the animation looks
- `preview.png` — light and dark theme, four rotation phases

### Alternative plate

`PLATE=png python3 build_tgs.py` rebuilds everything with the 12-scallop plate
traced from `Pictures/background.png` instead of `plate_ref.svg`. The rest of
the pipeline is identical.

`variants/ref-disc/build_variant.py` is the extractor that produced
`plate_ref.svg` from the reference TGS (and builds a standalone copy of this
badge); its `compare.png` shows the two plates side by side.

### Creating the pack

The pack **must be adaptive**, otherwise the client has nothing to tint and the
white badge disappears on the light theme.

1. Open `@Stickers` in Telegram and send `/newemojipack`.
2. Choose **Animated** (not Video), then send `/adaptive`. This is the step
   that makes the pack recolourable; the bot must confirm it before the name.
3. Send the pack name.
4. Send `snowflake.tgs` **as a file** (paperclip → File, not as a photo), then
   one ordinary emoji such as ❄️.
5. Send `/publish` (a custom emoji pack requires Telegram Premium).
6. Long-press the snowflake in the pack → **Copy link**. The link looks like
   `tg://emoji?id=5368324170671202286`; the number is the document ID.
7. Put that number into `badgeDocumentId` here and push.

A video (`.webm`) pack cannot be adaptive, so the `.webm` is only a fallback
if the bot refuses the TGS — in that case the badge stays white and is meant
for the dark theme.

No bot token is needed: the copied link already contains the ID.

The app renders the badge with `AnimatedEmojiDrawable`, the same way eTG does,
so it appears in the chat list, chat title, messages, profile and drawer. Every
one of those places already sets a color filter, which is why an adaptive
document is required.

## Notes

- This list is public. Do not add private data beyond the numeric user ID.
- NixGram never writes to exteraGram's supporter database.
- Revoking a supporter is just removing the entry; the next sync hides the badge.
