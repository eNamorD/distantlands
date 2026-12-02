# Player Aid

**Status:** designed 2026-11-28. Not started.

## Goal and scope

The printed reference cards (`reference/2026-03-17-new-foundations-rev1/reference-cards.pdf`)
explain the major actions, the Campaign summary, Recover, Challenge, the
minor actions, card restrictions, card powers and the sites. The table
already explains some of this where it is drawn: a site power's hover note
gives the whole power, a card's restriction hangs over its face as a
banner, and a power's button carries its card text on hover. The rest, above
all the major actions, appears nowhere in the app.

This design puts everything on the reference cards in the app, in two forms:

- a **Reference** panel, opened from a button beside Settings, that holds
  the whole of the reference cards as one scrolling page; and
- a **`?`** beside each major and minor action in the action panel, whose
  hover note gives that action's reference text and whose click opens the
  Reference panel at that action; and
- a **`?`** beside the role "Citizen" or "Chancellor" in a player's area,
  which opens the Reference panel at the Laws and Restrictions of
  Citizenship.

A new **Player aid** setting hides the `?` buttons for players who no longer
need them. The Reference button always stays.

Out of scope: changing the existing hover notes on site powers, card
restrictions or power buttons; reference text for powers (they already have
their card text); a server-side or per-account preference.

## Sources

Every word of reference text comes from a printed component, kept as
printed except for the three adjustments under "The `?` buttons":

| Entries | Source |
|---|---|
| Action Reference, Campaign Summary, Recover, Challenge, Minor Actions, Card Reference, Site Reference | `reference-cards.pdf` |
| Explore | the Foundation I: Wide Horizons setup card, `setup-cards.pdf` |
| Transfer warbands | "Warband Transfers" on the Citizen side of the player boards (`reference/assets/boards/player-*-citizen.jpg`) |
| Exile yourself | "Self-Exile" on the Citizen side of the player boards |
| Citizenship | "Laws and Restrictions of Citizenship", all six laws, on the Citizen side of the player boards |

Each entry records its source beside it in the code. The owner reviews the
transcribed Explore, Transfer warbands, Exile yourself and Citizenship
entries before
slice 1 merges.

## Components

### `ReferenceText` (protocol)

A static, typed table of the reference, in `distantlands.protocol` beside
`ArtCatalog`, so the frontend draws it and the engine's tests can check it.

- **Sections**, in the cards' order: Major actions (the Action Reference),
  Campaign, Recover, Challenge, Minor actions, Cards (restrictions, then
  powers and their costs), Sites, then Citizenship: the Citizen board's
  "Laws and Restrictions of Citizenship" whole (Seal of the Empire,
  Chancellor's Eye, Warband Transfers, Imperial Tactics, Imperial
  Infighting, Self-Exile). Each section has a key, a heading and its
  entries.
- **Entries.** Each has an id, its section, an optional cost line (the
  card's generic cost, such as "2–4 Supply"), an optional short text and a
  body. An action's id is its menu option id (the `ActOffers` button ref);
  both Trade buttons map to the one Trade entry. Other entries use a
  section-local key. The body leaves out "(See next page.)", since the
  section it points to follows in the same panel.
- **Minor actions.** The card prints them as one paragraph. Each minor
  option's short text is its own sentence or clause of that paragraph
  (Play facedown adviser, Peek, Reveal, Move warbands, Negotiate); the
  panel shows the paragraph whole.
- **Text** is a sequence of tokens: words, emphasis, and glyphs for favor,
  secrets, the die faces and the restriction marks. `RulesTextRenderer`
  draws them as it draws cost badges, with a spoken name for each glyph.
- **Explore** is marked as belonging to Wide Horizons, so the panel shows it
  only when Foundation I is Wide Horizons.

### `ReferencePanel` (frontend)

A non-modal panel in the place Settings and Dev tools open, on the
`SettingsDialog` idiom: an `aside` with `role="dialog"`, a pane header with
the heading "Reference" and Close, and a content area. It does not make the
table inert, so a player can read it while choosing.

- **Shared place.** Opening it closes Settings and Dev tools; opening either
  of them closes it.
- **Layout.** One scrolling page. A jump list at the top links to each
  section. Each section has a heading and its entries; an entry shows its
  name, its cost line and its body. The Campaign summary table stacks into
  rows when the panel is narrow.
- **`open(section or entry)`** opens the panel if it is closed, scrolls the
  target into view and moves focus to its heading.
- **Closing.** Close or Escape hides it and returns focus to the control
  that opened it.
- **Explore** shows under Major actions only when the projection's
  Foundation I is Wide Horizons.

### The Reference button

A button labelled "Reference" in the Players pane header's controls, beside
Settings, with `aria-controls` and `aria-expanded` as the Settings toggle
has. It is always shown; the Player aid setting does not touch it.

### The `?` buttons (`MenuPanel`)

In the Major actions and Minor actions bands, each option with a
`ReferenceText` entry gets a `?` button after its own button, in the same
row.

- **Separate from the option.** The option's own hover note (a withheld
  reason or a warning) stays as it is.
- **Name.** Its accessible name is "Rules for" and the option's label, such
  as "Rules for Search".
- **Hover and focus** show the entry's short text through `HoverTip`.
- **Click or tap** opens the Reference panel at the entry. A touch screen
  cannot hover, so a tap goes straight to the panel, whose entry starts with
  the same text.
- **Always active.** The `?` works when its option is withheld and when the
  player cannot act, since reading the rules is never refused.
- **Touch floor.** Its target is at least as large as the table's other
  touch targets (44px on a touch screen).

The short text is the card's wording, with three adjustments:

1. The cost line is left out, because the option's button already shows the
   cost in play. The panel keeps it.
2. Icons are drawn as glyphs, as above.
3. "(See next page.)" on Campaign, Recover and Challenge becomes "Click ? for
   the full rules".

No `?` is drawn beside Powers, the unheaded band, the phase's ending, Place
on banner (a power printed on the banner, treated like a card power), or any
option without an entry.

### The `?` beside an Imperial role (`WorldBoardRenderer`)

In each player's area, the role label of a Citizen or a Chancellor
(`RoleText.imperial`) gets a `?` after it. Its accessible name and hover
note are "Laws and Restrictions of Citizenship"; a click or tap opens the
Reference panel at the Citizenship section. It follows the action panel's
`?` in everything else: always active, the same touch floor, and hidden
when Player aid is off. An Exile's role gets none.

### The Player aid setting

- **`PlayerAid`** (frontend), on the `GameArt` idiom: the preference is in
  `localStorage` under `distantlands.player-aid`; "off" turns the aid off,
  and anything else, or nothing, leaves it on.
- **`SettingsDialog`** gains a second switch, "Player aid", On/Off, built as
  the Game art switch, with the hint "Rules notes beside each action. The
  Reference button stays."
- Switching it saves the preference and redraws the table, so every `?`,
  in the action panel and beside the roles, appears or disappears at once.

## Testing

- **Coverage (JVM).** Every Major and Minor offer in `ActOffers` except
  Place on banner has a `ReferenceText` entry, so an action added later
  without reference text fails the build. Every entry's tokens are known
  glyphs, and every short text, less the closing "Click ? for the full
  rules", appears word for word in its entry's body.
- **`MenuPanelSuite`.** Major and Minor options with entries get a `?`;
  Powers and the ending do not. A withheld option keeps its reason, and its
  `?` still opens the panel. With Player aid off, no `?` is drawn.
- **Player area suite** (the one covering `WorldBoardRenderer`). A
  Citizen's and a Chancellor's role get a `?` that opens the Citizenship
  section; an Exile's does not; with Player aid off, none is drawn.
- **`SettingsDialogSuite`.** The Player aid switch shows the preference,
  saves it, and redraws.
- **`ReferencePanelSuite`.** `open` scrolls to its target and focuses its
  heading; the panel and Settings close each other; Escape returns focus to
  the opener; Explore shows only under Wide Horizons.
- **In the browser,** on a scratch server on port 8081, at desktop width and
  at 375px: the `?` target size, the stacked Campaign table, and that the
  panel stays open and usable while a decision is parked.

## Slices

1. **Reference.** `ReferenceText`, `ReferencePanel` and the Reference
   button. Useful on its own, with no `?`.
2. **Aid on the table.** The `?` buttons in the action panel and beside
   the Imperial roles, the Player aid setting and the coverage test.
