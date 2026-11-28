---
name: Distant Lands
description: A dark table for the painted world of Oath, built for players who know the board.
colors:
  brass: "#d2a85e"
  brass-bright: "#f1c781"
  consent-amber: "#e8a33d"
  mark-modifier: "#6e675c"
  mark-persistent: "#0e0d0b"
  restriction-adviser: "#e3672b"
  restriction-site: "#e2b245"
  restriction-edifice: "#c9bfa9"
  brass-label: "#d5bd8f"
  brass-line: "#7c694b"
  cream: "#f5ecd7"
  cream-bright: "#fff2d6"
  cream-focus: "#fff0c9"
  parchment-muted: "#d9cdb5"
  parchment-dim: "#c9bfa9"
  ink-dim: "#a99f8c"
  ink-spent: "#928876"
  ink-separator: "#6f6455"
  table: "#0f0e0c"
  base: "#17140f"
  pane: "#211f1b"
  pane-header: "#26231d"
  panel: "#211d17"
  site: "#2b251d"
  raised: "#302a20"
  pressed: "#3b3123"
  line: "#675a43"
  line-mid: "#88775d"
  line-dim: "#40382c"
  line-pane: "#443c30"
  region-cradle: "#213a24"
  region-cradle-line: "#3d5f40"
  region-provinces: "#1d3441"
  region-provinces-line: "#3a5b6d"
  region-hinterland: "#46261a"
  region-hinterland-line: "#7a4a35"
  selection: "#8ecbff"
  selection-fill: "#243442"
  facedown: "#2a2333"
  facedown-letter: "#cbb7dd"
  pile-back: "#493751"
  error-line: "#e27f79"
  error-text: "#ffd0cd"
  replay: "#9ed59e"
  limiter: "#ff8c7f"
  dev-panel: "#211d25"
  dev-line: "#927da4"
  token-favor: "#e4ba5a"
  token-favor-burnt: "#a28a5a"
  token-secret: "#66a8d8"
  token-secret-burnt: "#60849c"
  token-symbol: "#d8cdb4"
  suit-arcane: "#6e377d"
  suit-beast: "#8c371e"
  suit-discord: "#ce2029"
  suit-hearth: "#e06a1e"
  suit-nomad: "#4b9678"
  suit-order: "#14417d"
  die-attack: "#c0392b"
  die-defense: "#3d6fb4"
  die-round: "#9b59b6"
  festival-teal: "#0f8285"
  festival-rim: "#062b2c"
  round-marker: "#cfcac0"
  player-purple: "#d9b8ff"
  player-blue: "#8ecbff"
  player-red: "#ffaaa5"
  player-yellow: "#ffe08a"
  player-white: "#ffffff"
  player-black: "#8f9db0"
  player-pink: "#ffa6d8"
  player-brown: "#d0a075"
  force-bandit: "#d7ed72"
  band-campaign: "#d47c74"
  band-muster: "#c2b25c"
  band-challenge: "#c99a62"
  band-travel: "#7fb0a8"
  band-search: "#b88aae"
  band-trade: "#94b58a"
  band-recover: "#9f8fc0"
  band-forge: "#8fa3bd"
  band-neutral: "#b8ab92"
typography:
  display:
    fontFamily: "Georgia, serif"
    fontSize: "2.5rem"
    fontWeight: 400
    lineHeight: 1.2
  headline:
    fontFamily: "Georgia, serif"
    fontSize: "1.08rem"
    fontWeight: 700
    lineHeight: 1.2
  title:
    fontFamily: "Atkinson Hyperlegible Next, ui-sans-serif, system-ui, sans-serif"
    fontSize: "0.8rem"
    fontWeight: 700
    letterSpacing: "0.06em"
  body:
    fontFamily: "Atkinson Hyperlegible Next, ui-sans-serif, system-ui, sans-serif"
    fontSize: "0.9rem"
    fontWeight: 400
    lineHeight: 1.45
  label:
    fontFamily: "Atkinson Hyperlegible Next, ui-sans-serif, system-ui, sans-serif"
    fontSize: "0.78rem"
    fontWeight: 700
    letterSpacing: "0.14em"
  mono:
    fontFamily: "ui-monospace, monospace"
    fontSize: "0.85rem"
    fontWeight: 400
rounded:
  xs: "4px"
  sm: "6px"
  md: "9px"
  lg: "12px"
  card: "0.35em"
  die: "0.25em"
  pill: "999px"
spacing:
  gutter: "4px"
  xs: "6px"
  sm: "8px"
  md: "12px"
  lg: "18px"
components:
  pane-heading:
    textColor: "{colors.brass-label}"
    backgroundColor: "{colors.pane-header}"
    typography: "{typography.title}"
    padding: "4px 10px"
    height: "39px"
  button-control:
    backgroundColor: "{colors.raised}"
    textColor: "#e8d9bb"
    rounded: "{rounded.xs}"
    padding: "4px 9px"
    height: "30px"
  button-action:
    backgroundColor: "#282117"
    textColor: "{colors.player-white}"
    rounded: "7px"
    padding: "8px 12px"
    height: "44px"
  option-pressed:
    backgroundColor: "{colors.pressed}"
    textColor: "{colors.cream-bright}"
  chip-site-card:
    textColor: "{colors.cream}"
    rounded: "{rounded.pill}"
    padding: "2px 6px"
  pill-player-title:
    textColor: "{colors.token-favor}"
    rounded: "{rounded.pill}"
    padding: "0 0.45em"
  card-face:
    backgroundColor: "{colors.base}"
    textColor: "{colors.cream}"
    rounded: "{rounded.card}"
    padding: "0.4em"
    height: "18.2ex"
  die-face:
    backgroundColor: "{colors.base}"
    textColor: "{colors.cream}"
    rounded: "{rounded.die}"
    padding: "0 0.25em"
    height: "1.5em"
  site:
    backgroundColor: "{colors.site}"
    textColor: "{colors.cream}"
    rounded: "{rounded.md}"
    padding: "8px"
  input-field:
    backgroundColor: "{colors.base}"
    textColor: "{colors.player-white}"
    rounded: "{rounded.sm}"
    padding: "8px"
    height: "44px"
---

# Design System: Distant Lands

## Overview

**Creative North Star: "The Painted World"**

The source is the physical board: an illustrated map where every region is a
place with its own light, the Cradle green, the Provinces teal-blue, the
Hinterland orange-red, with chalk-brush titles, thick white card frames, gold
favor coins, blue secret books, and bright player colors laid on top. It is
colorful and playful, and at the same time evocative of place and history.
Distant Lands' job is to put that world on a screen for players who already
know it, so every piece should be recognized before it is read.

The implementation today is that world seen on a dark table. Surfaces are warm
near-blacks and browns, text is cream, and the accent is brass. The color of
the board lives in the pieces: suit and token colors were sampled from the
owner's reference images and pulled apart by eye so the three warm suits stay
distinct; the three map regions are painted in the board's own light, Cradle
green, Provinces teal-blue, Hinterland orange-red, deep enough for cream text;
region and site names are set in Georgia like the board's titles. The panes
around the map are not painted. A later pass may move them toward the board's
cream panels; this document records the incumbent, and names the board as the
direction.

The system is dense and instrumental. Four fixed panes with 4px gutters, no
page chrome, uppercase pane labels, and no motion anywhere: state is shown by
border color, an inset ring, or an outline, and the stylesheet reserves
borders at rest so hover and focus never reflow the board. Components are
physical and legible: bordered chips, pills, face-shaped dice, cards with the
real card ratio. They are read at a glance on the board and studied on the
overlay. The system rejects generic dark SaaS (grey dark mode, blue-purple
gradients, glass), fantasy ornament (parchment textures, scrollwork,
blackletter, fake-depth drop shadows) and cartoon game-UI chrome (gloss,
bevels, glowing borders beyond the target and focus rings).

**Key Characteristics:**
- The board's pieces are the color; the table is warm dark.
- Suits are told apart by glyph shape first, color second.
- Four fixed panes, no page chrome, brand in the details.
- Flat, layered by tone; rings for target and focus, shadows only on true
  overlays.
- No animation. Nothing moves on hover, focus or selection.
- Every card keeps its real card's ratio, from one ratio table; the map is the
  mat, at the mat's ratio.

## Colors

A warm dark table with cream ink and a brass accent, carrying the saturated
suit, token, die and player colors of the physical board.

### Primary
- **Brass** (`brass`): the one accent. Eyebrows, `h2` section titles, the
  current round segment, board-option borders, the
  Add Player control. Used for emphasis and
  legality, never as a fill for large areas.
- **Bright Brass** (`brass-bright`): brass raised for small readouts: the
  Oathkeeper status, target-detail badges, the debug label, the restart
  button border.
- **Brass Label** (`brass-label`): the muted brass of pane headings, where the
  accent must be present but quiet.
- **Brass Line** (`brass-line`): the brass-tinted border on map controls, die
  faces, the card overlay body and the close button.

### Secondary
- **Selection Blue** (`selection`): the one cool accent, reserved for "this
  is the thing you picked": the selected board option's border and inset
  ring, on a **Selection Fill** (`selection-fill`) background. It is the same
  hue as the blue player color; selection and blue player never share a
  surface, so it does not collide in practice.

### Tertiary: the board's own colors
These come from the physical components. They are semantic and must not be
reused for UI meaning.

- **Round Marker** (`round-marker`): the silver of the game's cylinder
  that stands on the current round of the round wheel. Used for that
  disc and nothing else.
- **Favor** (`token-favor`) and **Burnt Favor** (`token-favor-burnt`): the
  gold coin and its cracked, dulled twin. Favor also colors the player title
  pill.
- **Secret** (`token-secret`) and **Burnt Secret** (`token-secret-burnt`):
  the blue book, solid with a spine notch, and its torn twin. Secret also
  marks the knowable pip on a face-down card. The defense die is a shield
  with two pips, so the two blue glyphs never read as one another.
- **Suits**: Arcane (`suit-arcane`) violet, Beast (`suit-beast`) brick,
  Discord (`suit-discord`) pure red, Hearth (`suit-hearth`) orange, Nomad
  (`suit-nomad`) green, Order (`suit-order`) navy. Discord and Order also fill
  the attack and defense plan-side badges, and the both-sides badge is a
  left-to-right gradient of the two.
- **Dice**: Attack (`die-attack`) red, Defense (`die-defense`) blue, Round
  (`die-round`) purple. Die-face symbols (skull, shield, sword, hollow sword)
  are drawn in **Token Symbol** (`token-symbol`) on a neutral chip, and in
  Bright Cream on a face rolled on a known die.
- **Players**: purple, blue, red, yellow, white, black, pink, brown
  (`player-*`), plus bandit forces (`force-bandit`). White is pure white and
  underlined so it stays distinct from cream text. Black is the slate of the
  black player boards (sampled `#738292`), lifted to `#8f9db0` as blue and red
  are lifted from theirs, so it reads on every dark surface without a pill.
- **Imperial roles**: wherever a role is labelled (a player board's identity
  line, game creation's color-and-role phrase), "Chancellor" and "Citizen"
  read in Player Purple (`role-imperial`), the colour of the Empire's
  warbands; "Exile" keeps the surrounding text colour. Rules text and log
  prose that mention a role stay uncoloured.

### Neutral
- **Table** (`table`): the gutter behind the four panes; the darkest surface.
- **Base** (`base`): the page background and the face of every card, die,
  input and restart button. The floor that pieces sit on.
- **Pane** (`pane`) and **Pane Header** (`pane-header`): the four panes and
  their header strips, one step up from the table.
- **Panel** (`panel`): status boxes.
- **Site** (`site`): a site on the world map, the most raised board surface.
- **Raised** (`raised`) and **Pressed** (`pressed`): small controls, and the
  fill an option takes when hovered or pressed.
- **Region tints**: Cradle (`region-cradle`) deep green, Provinces
  (`region-provinces`) deep teal-blue, Hinterland (`region-hinterland`) deep
  orange-red, in board order, each framed by a line cut from its own hue
  (`region-*-line`). These are the one place a UI surface carries the board's
  color, blended across the mat board as the printed mat blends them; site
  cards on them stay in the neutral ramp so cards read.
- **Lines**: `line` for sites, cards, zones and dividers; `line-mid` for
  decision options, empty slots and inputs; `line-dim` for regions, player
  boards and action groups; `line-pane` for pane headers.
- **Cream** (`cream`): body text. **Bright Cream** (`cream-bright`): emphasized
  text and the round-tracker numerals. **Cream Focus** (`cream-focus`): the
  focus and card-hover outline.
- **Parchment Muted** (`parchment-muted`), **Parchment Dim** (`parchment-dim`),
  **Ink Dim** (`ink-dim`), **Ink Spent** (`ink-spent`), **Ink Separator**
  (`ink-separator`): descending text emphasis, from site details, to the lede
  and event log, to helpers and restrictions, to a log line's spent cost, to
  the drawn "·" between identity fields. Ink Spent is the last step that
  still clears 4.5:1 on the Pane fill; Ink Separator is for drawn marks, not
  words.
- **States**: `facedown` and `facedown-letter` for a card back; `pile-back`
  for a stacked pile; `error-line` and `error-text`; `replay` green; `limiter`
  coral; `dev-panel` and `dev-line` for the developer aside, deliberately
  off-palette purple so it never reads as game.

### Log action bands
UI colors, used only in the Game Log (The Action Band Rule). The aggressive
actions are warm: **Campaign** (`band-campaign`) rose, **Muster**
(`band-muster`) ochre, **Challenge** (`band-challenge`) amber. The others are
cool: **Travel** (`band-travel`) sea green, **Search** (`band-search`) mauve,
also for playing a facedown adviser, **Trade** (`band-trade`) sage,
**Recover** (`band-recover`) lavender, **Forge** (`band-forge`) steel. Every
other action sits on the **Neutral band** (`band-neutral`).

### Named Rules
**The Pieces Carry the Color Rule.** Saturated color belongs to suits,
tokens, dice and players. UI surfaces stay in the warm neutral ramp; the only
UI accents are brass and selection blue. Two exceptions: the three map
regions carry the board's colors, not new ones, and the Game Log's action
bands follow The Action Band Rule.

One exception: **consent amber** (`consent-amber`) marks an option the viewer
may ask another player's consent to choose (consent design). It appears on
nothing else, so amber always means "ask first".

**The Action Band Rule.** In the Game Log the lines of one action share a
band: its color mixed 9% into the Pane fill, edged with the color mixed 28%
(the neutral band 6% and 20%), opened by a tag naming the action in its
color. The eight action colors are warm for aggressive actions, live only in
the log, and never stand for a suit, a player or a die. Every tag clears
4.5:1 on its band.

**The Shape First Rule.** Every suit, token and die has its own glyph. Color
only keeps them from blurring; it never carries meaning alone. A token glyph
is 1.25em of its line (`.token-glyph`); the strip's resource figures carry
it at 1.3em and a card header at 1.5em. The strip's warbands are the
piece the player places, an Exile's in their colour and an Imperial
player's in purple, before the count (game art ruling R75). A cost names its favor and secrets
by glyph, each right after its count at 1.1em ("1 Supply · 1 [favor] · 1
[favor-burnt]"); Supply has no glyph and stays a word, and a burnt part is
its own count beside its cracked glyph, never folded into the paid one. A
hover note is plain text, so a cost there stays in words.

**The One Cost Notation Rule.** Every price the table shows, a start's badge
in the Act menu, a destination's or a source's badge on the board, and a
plan's or a modifier's price beside its choice, is written one way by the
server and drawn one way by `RulesTextRenderer.cost`. A way to pay is its
parts in a fixed order, Supply, favor, burnt favor, secrets, X secrets,
burnt secrets, warbands, joined by " · ". A "+" after a count says some
other way spends more of that part ("1+ Supply"). Two ways to pay are joined
by an "or", drawn as its own small uppercase word in Ink Dim so the ways
read as a choice and never as one sum: a Travel that Way Station lets pay in
favor reads "1+ Supply OR 1 [favor]". A badge lists only the ways no other
way undercuts in every part, Supply ways first; one destination free in
Supply reads "0+ Supply"; a start free every way shows no badge. A plan's or
a modifier's price opens with "Cost:".

**The One Cool Rule.** Selection blue is the only cool UI color, and it means
"selected". Do not use it for links, information or decoration.

## Typography

**Display Font:** Georgia (with serif fallback)
**Body Font:** Atkinson Hyperlegible Next (with ui-sans-serif, system-ui,
sans-serif fallback)
**Label/Mono Font:** ui-monospace for the event log

**Character:** A serif for names of places and things on the board, a
legibility sans for the table around them. Georgia stands in for the board's
hand-brushed titles; Atkinson Hyperlegible Next was drawn for low vision
and low light, with letterforms that cannot be mistaken for one another
(a tailed l, a slashed zero, an open-jawed 3, a capital I with serifs), a
large x-height and wide apertures, so counts, supply and card names hold
at 11 to 13px on the dark table, and its humanist shapes sit beside
Georgia without competing.

**Delivery:** the face ships with the archive, since the table runs on a LAN
or offline: one variable woff2 (latin, weights 200 to 800, OFL, in
`frontend/fonts`) declared by the stylesheet with `font-display: swap` and
preloaded by both index pages, served at `/assets/fonts/` in production. The
system uses four of its weights. 400 is for reading. 600 is for the player
title pill alone. 700 is for everything bold, headings, labels, counts and
names alike. 800 is for the small marks on a board option and the board
decision's Confirm: the pick and lock mark, the inspect button, the Replace
badge and the Confirm button itself. Nothing asks for any other weight.

### Hierarchy
- **Display** (400, 2.5rem, Georgia): the page `h1` on the host page.
  `clamp(1.8rem, 9vw, 2.5rem)` under 760px.
- **Headline** (700, 1.08rem, Georgia): site names on the map, centered in
  the site heading. Region titles on the map are Georgia 1.6rem, 700, mixed
  case, Bright Cream: the brightest text on the map, like the board's brushed
  lettering. The card overlay name is Georgia 1.5em, 700, Bright Cream. On
  the zoomed-out map both are set against the scale (see The Glance Layer
  Rule): a site name holds 12px on screen, a region title 12.5px.
- **Title** (700, 0.8rem, uppercase, 0.06em, Atkinson): pane headings in Brass
  Label. Under 620px: 0.72rem, 0.025em.
- **Body** (400, 0.9rem in the action pane, 0.86rem/1.45 for site details,
  0.82rem on player boards, Atkinson): the reading size follows the pane. Bold
  runs at 700 for counts, forces, requirements and player references.
- **Label** (700, 0.78rem, uppercase, 0.14em, Atkinson): the eyebrow in Brass;
  region labels on the host page use 0.1em tracking in Ink Dim.
- **Mono** (400, 0.85rem, ui-monospace): the raw event log only.

### Named Rules
**The Font-Size Handle Rule.** Cards are sized in `ex`, never in px per
context. To make cards smaller on a player board or larger on the overlay,
change the container's font size and let the card follow.

**The Serif Names Things Rule.** Georgia is for names of sites, regions and
cards and the page title. It is never used for controls, labels or body text.

**The Eleven-Pixel Floor.** Functional text is never under 11px on screen. In
the panes this is a floor on the text, not the box: a card name is
`max(0.95em, 0.7rem)`, so a card scaled down by its pane's font size keeps
its box in `ex` and its text readable. The smallest steps in use are `.84em` for a partition option and
`.85em` for its end captions, both chosen to clear the floor at the pane's
0.9rem.

**The Glance Layer Rule.** The map is a fixed 2400px board scaled by the
viewport, so its text shrinks with it. Below a scale of 0.72, where the map
card name (0.95em of 16px) falls under the floor, `.map-content` carries
`map-compact` and `--map-scale`, and the glance layer is set against the
scale instead: `font-size: clamp(rest, calc(<screen px> / var(--map-scale)),
cap)` holds region names, tokens and card
names near one screen size while the board keeps shrinking under them, the
way a map's place names hold still while the map zooms. The pieces on a
site are not part of it: pawns and warbands keep their share of the site
at every scale (Sites). Nor are a site's name band, which holds the
requirement, and its defense badge: they are a share of the face at every
scale, as the card prints them, and read less well zoomed out by the
owner's choice (game art rulings R80 and R81); a card's own study layer
(defense and badge) is hidden there and read on a zoom or in the overlay;
the restriction banner stays, in the card's top-right corner, and the power
marks are hidden. Text on the map may fall under 11px; the Eleven-Pixel Floor is
a pane rule. On the map the glance layer's text holds about 9px or more on
screen at every supported Fit; a few small marks do not (on a phone at Fit
the wheel's limiter mark, a card's inspect button, a selected card's badge:
implementation ruling R10; and a site's pieces, which shrink with their
site by the owner's request, game art ruling R52). The board has the mat's fixed ratio; the table's edge
under it grows as the scale falls, which only lowers Fit, so a Fit that
lands near a threshold settles instead of flipping. The two glance sizes are named once on `.map-compact`
(`--glance-name`, `--glance-text`, each capped at 3.6rem). A site face's
lines stand on rows of one height, `--row`, which grows with the glance
size. Below a scale of
0.4 the map also carries `map-tiny`, a second step: a site face keeps its
name, its tokens, its pieces and its defense badge, and its requirement
leaves (implementation ruling R5). A pawn's
name under its piece is hidden from sight there and stays the pawn's name
and hover note (game art ruling R50); its colour says whose it is. On a
phone a cost badge wider than the face
grows rightward over its own row. A
decision's cost badge sits at the face's foot, over the name's tail, the
one thing it may cover. A card holding three kinds of token or more gives
its token band two lines, and on the mat the band wraps two kinds a line. A
site's requirement, the wheel's numbers and end dice and a bank's favor glyph leave
the board at that scale; the tracker's words, the slots' names and the track's label
leave the screen but stay in the accessibility tree, and the Usurper's
lock is also in the round tracker's name and on the limiter mark's hover
note. The table's edge is on the same zoom surface and holds
the glance size too: its headings, the Oath goal (a link with a 24px hit
area on screen) and its holder, and the Public Ambitions cards, which take
the compact face.

## Layout

The play surface is one fixed viewport, no page scroll: `html, body` are
`overflow: hidden`, and `#app` fills `100dvh`. Inside it, `.game-table` is a
CSS grid with 4px gaps on a Table background, four panes:

- Wide (default): columns `minmax(300px, 1fr) minmax(0, 2.4fr)`; rows
  `minmax(188px, 21%) minmax(0, 1fr) minmax(120px, 24%)`; areas Actions top
  left spanning two rows, the Log under it, Players across the top right and
  World under them spanning two rows. The parked decision leads the table,
  beside the players and the map it is answered on; the Log, least needed,
  takes the bottom-left corner.
- Narrow or squarer than 4:3, or under 1050px: the same arrangement at
  `minmax(260px, 1fr) / 1.65fr`, the Log row `minmax(120px, 23%)`. The point
  under the wide layout's share keeps the starting-site decision (three
  cards in hand and Confirm) out of scroll in the Actions pane at 1024×768.
  The World pane spans both rows beside Actions and Log in either layout, so
  the Log's share never moves the map's Fit scale.
- Upright (under 4:5, a tablet held upright): one column, rows
  `minmax(150px, 34%) / auto / 1fr / minmax(90px, 13%)`:
  Actions, Players, World, then the Log, shortest, at the foot. Pane padding
  drops to 8px and headings shrink. The Players row is `auto`, as tall as
  its tallest board, so the strip never scrolls vertically and the map takes
  what is left.
- Phone (under 620px wide): one column, rows `minmax(200px, 33%) / auto /
  minmax(120px, 1fr)`: Actions, Players, World. Actions holds a fixed third
  of the height whatever its content, and the map takes the rest; a board
  decision's Decision footer and a partition's footer pin to the pane's
  bottom edge, so Confirm stays in view while the rows above scroll. On a
  phone the Decision footer trades its labelled rule for a plain line and
  sets Clear beside Confirm, one 44px row, so a card in hand shows above it. Actions and Log take
  turns in the top row at full width, picked by a segmented switch that replaces both pane headings:
  the chosen side on the Pressed fill, the Log side carrying a Brass count of
  the events not yet seen, and the Actions side a Bright Brass dot when a
  decision parks while the log is in front. The Log pane keeps a Full log
  button in place of its heading. Player boards snap loosely to the strip's
  edge as it scrolls sideways.
- Under 500px tall in landscape: rows compress to `24% / 1fr / 20%`.

Where the main pointer is coarse (a finger), pane and map controls grow to
44px and the header strip to 52px; the map pinches about the fingers'
midpoint, and a partition card is taken by resting a finger on it a quarter
second, so a quick swipe still scrolls the pane.

Each pane is a `section` with a 39px header strip and a scrolling
`.pane-content` (12px padding, thin scrollbar in Brass Line on Pane). The
World pane is the exception: zero padding, a Base field, a hidden
scrollbar, and a `.map-content` surface fixed at 2416px wide with 8px padding
that is transform-scaled by the viewport. The map's font size is pinned to
1rem so zoom and font scaling never compound. Fit is the default and is
about 0.26 at 1024×768 and 0.16 on a 390×844 phone, width-bound, and about
0.416 at 1440×900, height-bound once the table's edge is counted; below 0.72 the map goes compact and the glance
layer is counter-scaled, and below 0.4 it goes tiny (The Glance Layer
Rule).

The map is the mat: one `.mat-board` with the mat image's ratio (5787 by
2303), 2400px wide before it is scaled. Every piece on it is placed from
`MatLayout`, a table of rectangles measured from the mat image and recorded
in `docs/catalog/asset-proportions.md`, as a percentage of the board, so the
mat's image can later lie under it without moving anything. A site is a site
card of the real ratio in the frame the mat prints for it, with three card
slots of the denizen ratio to its right; a relic takes the square top of its
slot. The site and its slots are one option target, and the ring a decision
draws on it, like a deck's, is laid over the pieces that fill it. An empty
site slot is the mat's frame, dashed. Each region's discard, the relic deck,
the world deck, the round wheel, the Visions Drawn track with its marker and
the six favor banks stand where the mat prints them. So do the mat's cost
reminders (R84): under each region's name, a dark chip with the Travel
modifier's boot and the Supply to travel from that region to each region,
by arrows in the mat's order, and a chip with the Search modifier's spyglass
and the Supply to search its discard; over the Visions Drawn cells, three
spyglass chips with the world deck's search cost. They are printed content,
hidden under the mat's image, and each has a hover note in both modes that
says its costs in words; each world deck bracket, and the cells under it,
names the counts it covers. In an Empire game the
wheel also prints the end die's Stable Regime targets as the mat does: a
die in the round die's purple with brass pips on the line after rounds 5, 6 and 7,
showing 6, 5 and 3, its rule in its hover note. The dice dim while the
Oathkeeper is neither the Chancellor nor a Citizen, since no roll is made. Under the mat, on the
same zoom surface, the table's edge holds what the physical table keeps
beside it: the Public Ambitions row, then the oath and the banners, and the
Chronicle Details button, in one row.

The Players pane is a horizontal strip of player boards, each `flex: 1 0
auto` from a 300px floor, divided by 1px Line-mid right borders. A board is a two-column grid:
identity, resources, the title or Vision row and any banner on the left
(8.5–17rem, taking what the board can spare so a banner stays one line), the
card row on the right (7.5rem at least, as wide as its cards), spanning
the rows. The tallest
board is a banner holder's four-line left column, about 134px, which the
strip row's 188px floor holds; a card at 0.86em is shorter. A board grows
to hold every card it has, so nothing inside it scrolls: the strip is the
one sideways scroll, past as many boards and cards as there are; a mouse
wheel turned over it scrolls it sideways while it has room. Nothing in
the strip scrolls vertically. The Actions pane stacks
decision zones in one column with 10px gaps and never scrolls sideways: its
content wraps to the pane's width, a word breaking only where nothing else
fits. Spacing runs 4, 6, 8, 12, 18px;
`min-height: 44px` is the touch floor for every action button.

The start pages (the Chronicle page and game creation) are the only
scrolling documents: they scroll inside `#app` with 28px/16px/48px padding,
each in one centered column at most 40rem wide. Headings and intro text are
centered; forms stay left-aligned inside the column. The Chronicle page
stacks its buttons one to a line, and opens Load, Import and Export as
dialogs. Above them, the Loaded Chronicle box is the page's one framed
surface: a 2px Brass border at 12px, its label set into the top edge on a
Base patch, "None" in Ink Dim when empty. Its scoresheet follows the paper
scorepad: running totals in tabular figures, the Chancellor's score in a
1.5px circle and Citizens' underlined, a Brass Line rule between rows.
Game creation labels each player row with its color and starting role in
one phrase ("Red Citizen", "Yellow Exile"), apart from the player name the
host types. The player rows share one set of columns so the name fields
line up, and the seat links do too on screens wider than a phone; the seat
links repeat the phrase in Ink Dim after each name.

## Elevation & Depth

Flat, layered by tone. Depth is read from the surface ramp (Table, Base,
Pane, Panel, Site, Raised, Pressed) and 1px borders, like paper laid on a
table. There are no resting shadows on any board piece. Rings carry state: a
brass inset ring for a board option, a soft brass halo on hover, a
2px selection-blue inset ring when picked, a Cream Focus outline (2px, offset
-3px) for keyboard focus inside the table, and a 3px white outline on the
host page.
An offered card is the exception to "no resting shadows": its image
covers a ring drawn inside it, so the ring is drawn over the image twice
as wide, and a brass line and the option glow stand outside the card at
rest, brighter under the pointer (game art ruling R73).

### Shadow Vocabulary
- **Target halo** (`box-shadow: 0 0 0 4px rgba(241, 199, 129, 0.5)`, twice
  the option ring in Bright Brass at half strength): a hovered or focused
  board option. It is a ring, not a lift.
- **Overlay lift** (`box-shadow: 0 12px 45px #000b`): the developer panel
  only, which floats above the table as a fixed aside.
- **Note lift** (`box-shadow: 0 6px 18px #000b`): the hover note only, a
  small slip floating over everything, the overlays included.
- **Overlay scrim** (`background: #0b0a08e8`): the card inspection overlay,
  the log overlay and Chronicle Details darken the table instead of casting
  a shadow.

### Named Rules
**The Flat Board Rule.** Board pieces never cast shadows. If something must
read as above the table, it is a fixed overlay with a scrim or a lift, and
there are five of those: the developer panel's lift, the hover note's lift,
and the card, log and Chronicle Details overlays' scrim.

**The No-Reflow Rule.** Every hover, focus and selection treatment fits in
space reserved at rest: transparent borders, inset rings, negative-offset
outlines. Nothing grows.

## Shapes

Gently rounded, with the radius following the size of the piece. Large
surfaces round more: status and panel boxes at 12px, sites, regions, zones and
player boards at 9px, options and cards at 8px, controls at 6px or 7px, the
tightest controls at 4px. Cards use `0.35em` and dice `0.25em` so their
corners scale with their font-size handle. Countable things are pills: site
card counts, target-detail badges, the player title, and
the plan-side badge at `1em`. The color swatch and the knowable pip are
full circles.

Borders are 1px solid in the Line ramp. Dashed means "not real yet": a blank
die face, an empty card slot, the debug toolbar, the active player board's
outline. A 2px border marks a piece that must read as an object at small
size: a deck's card, the Add Player control, the color swatch. A 3px
`currentColor` border is the victory banner, the one loud frame in the
system.

Cards keep the real cards' proportions, from one ratio table on `:root`
(`--ratio-*`, the pixel size of each card's image): denizens and edifices
381:596, sites 770:596, relics and banners square, legacies 596:381. A card
outside the mat keeps `--card-h` and derives its width from the denizen
ratio, so a pane's height budget does not depend on the ratio; a Vision in
a row keeps the denizen box and turns upright, landscape, in the overlay. A
card the table shows as words (a foundation, the Oath goal, the Oathkeeper
title) opens in the overlay with a plate at its real ratio; the Oath goal in
the shared bank is a link that opens it (implementation ruling R2).

Everything a card prints carries the class `printed`, so the host's art can
replace exactly that; what lies on it in play is anchored to the box. The
token band stands at a square or landscape box's foot, and just above a
denizen's power marks, above the marks on any box that prints them; the
face keeps the band's room free, and a name too long for what is left is
cut there (implementation ruling R4).
Nothing on the board is clipped except by its own `overflow: hidden` box.

## Components

### Buttons
Solid, bordered, no gloss. Every action button is at least 44px tall; compact
controls are 30px.
- **Shape:** 4px on map controls and the dev toggle; 7px on load-game,
  the chronicle save dialog's buttons and restart.
- **Control** (map zoom, Fit, Settings and its Close, dev tools, overlay
  close, the log's New chip):
  Raised fill, `#e8d9bb`
  text, Brass Line border, `4px 9px` padding, 0.78rem. Hover: Pressed fill,
  Bright Cream border, the Action face's own answer. The two player pills
  (title, Vision) take the Raised fill on hover.
- **Action** (load game, the chronicle save dialog, and every act,
  decision and confirm button in the Actions pane): `#282117` fill, white text, `#bca780`
  border, `8px 12px` padding. Hover: Pressed fill, Bright Cream border. The
  small movers and steppers beside an option (card pickers, distribute
  `−`/`+`) wear the Control face at their
  own sizes. Decision buttons keep their 5px margins. The partition confirm
  sits in a footer strip pinned to the pane's bottom edge (Pane fill,
  Line-pane top border, 12px padding), full width, so the answer stays in
  view while the zones scroll.
- **Undo and Redo**: the Action face, side by side in one row, 8px apart
  with Undo first, directly under the Actions pane's status line and 12px
  above what follows. Each shows only to the player the server offers that
  step to. The labels are always "Undo" and "Redo"; each hover note names
  the step.
- **Pressed option** (`aria-pressed="true"` on many-options and card choices):
  Pressed fill, Bright Cream border and text, weight 700, "✓ " prefix.
- **Focus:** 2px Cream Focus outline, -3px offset, inside the table; 3px white
  outline, 3px offset, on the host page.
- **Disabled:** opacity 0.5, `cursor: not-allowed` or default.
- **Withheld** (an unavailable option with a reason): the Disabled face, but
  `aria-disabled="true"` instead of `disabled`, so it still takes focus and
  a tap, and both show its reason in the hover note. The reason is never
  printed beside it. Confirm's blocked line under the button stays printed.
- **Partition surface:** options move only by drag and drop: a drop on a
  zone moves the card there, and a drop on a card places it before that
  one. An option holds nothing but its card. The instruction line opens
  with "Drag and drop the cards." A keep-one partition (Search, the
  starting adviser) then reads "Keep one; discard the rest." with no
  minimum lines, and a drop on the keep zone swaps the cards. A pick (a
  capped zone beside one that takes the rest) opens with every card in the
  zone that takes the rest, so nothing is picked for the player; an empty
  zone that needs a card holds a dashed card-sized blank reading "Drag a
  card here". A zone whose order counts captions its first and last cards,
  Ink Dim uppercase 700 at 0.85em: "Bottom" and "Top" on a pile (the last
  card lands on top), "First" and "Last" on kept cards played in order.
  The captions sit on the cards, so they stay true when the row wraps, and
  every card in the row keeps the caption line so wrapped cards share a
  floor. An italic Ink Dim sentence under the row says the same in words
  ("The last one lands on top of the pile."). A zone beside them keeps the
  caption line empty, so the cards share a floor. Forge's payment
  partition keeps its minimum lines and opens filled.

### Chips and Pills
- **Site card count**: pill, 1px Line border, Cream 700 text, `2px 6px`
  padding, 1.65rem minimum width.
- **Target detail badge**: pill, `#a98b58` border, Base fill, Bright Brass
  0.72rem 700 text, absolutely placed top-right of a site.
- **Player title**: pill in Favor color, Favor border, 0.78rem 600, no fill,
  clickable.
- **First player badge**: the target detail badge's pill (`#a98b58` border,
  Bright Brass 0.72rem 700) with no fill, inline after the role on the first
  player's identity line, with no separator dot before it.
- **Festival marker**: the printed marker's plate: Festival Teal
  (`festival-teal`) with a 2px Festival Rim (`festival-rim`) and a soft
  drop shadow, its corners rounded and both side edges leaning right, the
  right one more. Its title, "Festival Underway", is Georgia 400 in Bright
  Cream capitals tracked 0.08em. On the map it is a band over a site's
  cards (Sites). In the inspector it is the whole printed marker, about
  three to one, or taller on a phone to hold its text: the title on two
  lines, then its text at 0.85em. The
  Darkest Secret's Festival inspection repeats it, as a 16em picture of the
  title alone with no hover, after the face's rules, and under it "Festival
  marker: at Deep Woods", or "beside the map" before the holder's first
  Rest and after a ribbon removes it (a Challenge, a Raid or the
  Conspiracy).
- **Vision tile**: two lines tall in the title row, 8px corners, a 1px
  Line-mid border, no fill. The Visions Drawn marker's eye (1.5em by 2.2em)
  leads it, then the card's name in Parchment at 0.9em 600. The empty slot,
  drawn only while a decision lights it, is dashed in Parchment Dim, with
  "Vision Slot" in Ink Dim capitals at 0.72em 700 tracked 0.08em over
  "Place your Vision" ("Place Vision" on another player's board). Without
  the marker's image, an eye of our own drawing stands in. While the slot
  is lit, a Vision in the hand points at it: hovering the card lights the
  slot, a click brings the slot into view and lights it for 1.5s, and an
  inspect button beside the card reads it.
- **Plan side**: 1em pill, `0 0.6em` padding, 0.75em; Discord fill for attack,
  Order fill for defense, a Discord-to-Order gradient for both; white text.
- **Option cost**: the plan-side pill's shape on a choice, read as a target
  detail badge: `#a98b58` border, Base fill, Bright Brass 700 text.
- **Power marks** (`PowerMarks`): original glyphs after the printed card's
  layout, never its art, each a small SVG whose frame takes its fill from a
  class and whose emblem takes Bright Cream through `currentColor`.
  - A **modifier** is an arch-topped tab with a faint inner keyline,
    holding its action's emblem: a boot for Travel, a spyglass for Search, a
    hand under a coin for Trade, a swallowtailed flag for Muster, a pack for
    Recover, a scroll and quill for Challenge, a horse's head for Campaign.
    No power modifies Forge, so it has no emblem. The tab is Mark Modifier
    warm grey, or Mark Persistent black with a brighter keyline when the
    power is persistent. A power the engine offers as a modifier but whose
    card prints no icon, as Spiteful Mirror's, shows none.
  - A **battle plan** is a Campaign modifier: a crowned tab holding the
    Campaign emblem, filled Discord for attack, Order for defense and a
    Discord-to-Order gradient for either side, the plan-side chip's colours.
    The side is also the crown's name and the chip's word, so colour never
    carries it alone. No plan is persistent.
  - A **restriction** is a banner hung over the whole card, a flat top and a
    pointed foot, edged in its colour on a Mark Persistent body: a bust on a
    cream disc, edged Restriction Adviser, for adviser only; a fir, edged
    Restriction Site, for site only; a tower, whole or broken, edged
    Restriction Edifice, for an edifice's face; and a chain of three links
    across the top of any locked card.
  - A choice that offers a power leads with its tab at 1.45em: a plan with
    its crown before its side chip, a modifier at its action's modifier
    decision with its arch, so the two never read alike in one list.
    Offered on the board instead, the card face shows its own marks.

### Cards
The signature component. A card is a bordered box in Base with the physical
ratio, sized in `ex` from `--card-h: 18.2ex`, its width read from the ratio
table.
- **Corner:** 0.35em.
- **Border:** 1px, transparent at rest so states never reflow; Line for a
  denizen, `#7a6a4c` for a relic, dashed Line-mid with transparent fill for
  an empty slot.
- **Face:** header row of suit glyph (1.5em) and name (700, 0.95em) with
  defense dice pushed right; a restricted card hangs its restriction banner
  (1.5em, no words) under the suit glyph, as the printed card does, the two
  one column (`.card-emblems`); a name that does not fit beside the glyph
  or the column drops under it whole rather than breaking mid-word, and a
  single word too long for the box is hyphenated at a syllable; token row
  and defense row at 1em. Each power's modifier tab or battle-plan crown
  stands in the lower-left corner at 1.5em, a row of them for a card with
  several, lifted above a Replace badge: a first step toward a face that
  shows its powers, whose text and cost are read in the overlay. Footer
  sinks to the bottom.
- **Compact (zoomed-out map only):** the box and ratio are unchanged; the
  suit glyph moves to the top-left corner at 1.5em, with the face padded
  1.7em at the top so the name starts under it, and the name sits centered
  in the box. The face inherits the counter-scaled size from the site, so the name
  holds 11px on screen. A name whose longest word does not fit one line at
  the current scale shows its initials instead, at 1.5em 700: the first
  character of each word as written ("Rotting Fortress" is RF, "Master of
  Disguise" is MoD), or a lone word's first two ("Quartermaster" is Qu).
  Both forms are in the DOM. The fit is measured, not estimated: the card
  carries its longest word's width in em of the compact text, measured in
  the body face at 700 (`--name-em`, `CardFace.nameWidthEm`; 0.6em a
  character where there is no canvas), the map carries the width its scale
  leaves one line on a card slot of the mat, 134.95px wide in the map's own
  pixels (`--box-em`, `GameTableShell.nameBoxEm`),
  and the stylesheet folds whichever form does not apply to no height. A
  character count could not do this: in Atkinson "Summon" is 4.09em and
  "Dazzle" 3.2em at the same six letters. The compact name spans the face
  to its border, never breaks inside a word and never hyphenates: initials
  are the compact face's answer to a word that does not fit. The whole
  name stays in the button's label and hover note.
  The restriction banner leaves the glyph's column for the top-right corner
  at 1.5em, in the room the top padding keeps, since under the glyph it
  would run into the centred name, and is hidden on a card under 3.6em wide (a
  container query), where it would cover the suit glyph. Defense and the power
  marks are hidden; tokens stay.
- **Face-down:** Facedown fill, centered Facedown Letter at 1.9em 700; a
  knowable card adds a Secret pip top-right and reveals a summary on hover or
  focus (pointer devices only, CSS only, no client state).
- **Hover / Focus:** 2px Cream Focus outline, -3px offset. No lift, no move.
- **Deck:** the world deck, the relic deck and each region's discard are
  drawn as a card: Pile Back fill (Base when empty), a 2px Line-mid edge,
  7px radius, the top card's back letter centered at 700 and the count
  ("×4") under it in `#e8d9bb`. Each fills the slot the mat prints for it:
  a discard and the world deck lie on their side, the relic deck is square.
  A decision's cost badge sits at the card's foot and the board-option ring
  is drawn over the card; the caption ("Discard", "Relic deck", "World
  deck") lies on the slot's upper edge, as the mat prints the slot's name,
  in Parchment Dim. An inspect button takes the card's lower right.
- **Overlay:** the same card at `font-size: 1.9em` beside a details column
  (Georgia name, `dt`/`dd` property grid), inside a Brass Line box on
  `#1b1811` over the scrim. Each printed power sits under its braid, a
  0.5em band that divides it from the power above, as the card's braids
  do: a twisted rope in parchment tones, or a black herringbone for a
  persistent power. The modifier tab stands on its left end at 2.8em, and
  the power's cost sits on its middle as token glyphs on a `#1b1811` pill,
  so the text below no longer opens with the cost symbols.
- **Rows that wrap:** a row of cards that needs more than one line splits
  its cards evenly: as many lines as plain wrapping needs, the same count on
  each, give or take one. Six cards with room for five sit three and three,
  not five and one; seven sit four and three. Cards of mixed widths, a
  legacy among denizens, even out by line length instead. The row is capped
  at the narrowest width that keeps plain wrapping's line count, and is
  re-measured as its pane resizes (`EvenRows`). It applies
  to a decision's card wells (the temporary hand and a public preview such
  as the available edifices), the relics on offer, card lists and the
  Reliquary. A partition's zones are left to wrap plainly, since balancing
  would reshuffle them under a drag, and a row set not to wrap is untouched.

### Dice
A rolled die is a face-shaped chip: 1.9em minimum width, 1.5em tall, 1px
Brass Line border, 0.25em radius, Base fill, symbols in Token Symbol at 0.9em
700 with the glyph at 1.1em. A face rolled on a known die is that die: filled
with Attack red or Defense blue, with a border of the die color mixed 30%
toward Bright Cream and its symbols in Bright Cream. A blank face is a dashed
chip with nothing on it: `#5d5144` on Base when its die is unknown, and on a
known die a border in the die color on the die color mixed 25% into Base. The
sword is solid; the hollow sword is the same sword with blade, guard and grip
each drawn as a ring, so the two part by shape at log size. Faces sit in an inline wrap with 0.25em gaps; a walk's roll
shows the faces, then one line
of totals. A roll in the game log draws the same chips inline in its line,
hung from the line's top so the 13px line never grows; the totals follow as
their own log lines.

### Sites
A site is the board's unit: a site card of the real ratio in the frame the
mat prints for it, with its three card slots to its right (Layout). On the
card: Site fill with 18% of the site's own tint, the hue of its card's
colouring (R83), Line border, 9px radius; loose tokens in a corner at
the upper left, left of the warbands and never larger than it holds, so
they shrink with the site on the zoomed-out map (R74), over a frosted
plate where the card prints starting resources, so over art the print
never stands in for tokens taken; the Atlas site in Chronicle Details
holds the starting resources it brings back to the map (R76), and the
defense
badge in the upper right where the card prints its die: a die's outline
in Defense blue holding the count in Bright Cream, the dice its accessible
name (R80); inside its top edge the warbands, left of the die; then two rows
of pawns; then the print's band at its foot, the power shield at the
lower left and the band right of it, never under a power (R77). The band
holds the name, left-aligned, and the requirement at its right, which
takes no pointer (R78). Their sizes are shares of the band, so the two
keep one line at every zoom (R81); should they not fit, the requirement
moves up a line inside the band, and only a name wider than the band is
cut. The pawns
and the warbands are boxes the mat's layout places on the card,
and every length inside them is a share of the box, so a piece is the
same share of its site at every zoom (game art rulings R48 to R52, R69
and R70). The pawns stand in two rows of three on seven columns: a pawn
takes two, the lower row starts half a place right of the upper and a
little over it, and three or fewer use the upper row alone, at the same
size (R69). A pawn is its piece, a disc of its player's colour, over its
player's name, cut with an ellipsis. A site's warbands stand in a row
inside the card's top edge that ends at the die the card prints: one
picture, two overlapping, or three overlapping and "x#", each picture
after the first half under the one before, starting at the row's left
so a picture keeps its place (R70), in the force's colour; purple is the Empire's alone
(R68). The site shows only the die its card prints (R71); the
force's words are its name and hover note. Each
power is a button on the part of the shield the card prints it in: the
whole shield for one, left and right of the shield's line for two, the
Coast above the Island on an island (R55). Drawn, a part is a Line
outline with the power's label in up to two lines, then cut; a lone
power's part rounds to the shield's point at its foot (R82); the button is no
larger than its part, so it takes no click from the pieces beside it, and
may be under 24px on a zoomed-out map, where a zoom and Chronicle Details
are the other ways to a power (R54). A site offered as a board option gets a brass
border and inset ring; hover brightens the border to
Bright Cream with the target halo; selected turns Selection blue on Selection
Fill. A slot of a region that holds no site is an empty frame after the
region's sites (`.site-slot-empty`): the frame the mat prints, a 1px dashed
Line-mid border, no fill and nothing inside. It is not an option and
answers nothing; its label names it for a screen reader. The festival
marker (`.festival-marker`) lies over the cards of the site it is at: a
band across the middle of the three card slots, half a slot gap short of
their ends and 18% of a card tall, where a denizen prints nothing. It
covers the lower part of a relic. The title fills half the band's height,
and the marker's text is its hover note. The tops and feet of the cards
stay uncovered and open the cards. Zoomed out, the title keeps the glance
layer's size, as a site's name does, so it reads at every scale: the band
grows around it, centred on the cards' middle, and the title wraps to two
lines where one no longer fits. At the smallest scales the band covers
the middle half of the cards; the title matters more than what it hides.
A card's name moves to the card's top, above the band. It is a button, as a
player's title pill is, so a keyboard reaches it and its note shows on
focus; pressing it opens the printed marker in the inspector. It is no
board option.

### Panes
Four `section`s with a header strip (Pane Header fill, Line-pane bottom
border, 39px, Brass Label uppercase title) and a scrolling content area. The
Log pane is a 13px list, one step under the Actions pane's 0.9rem body so
the two reading surfaces on the right column read as a pair (the Arcs table
this layout follows sets its log at its body size for the same reason):
round and victory headlines in Replay green, a turn headline naming its
player in the seat color, a phase headline in Brass Label at `0.92em`,
floored at the Eleven-Pixel Floor, and
every other line one gutter in, in Ink Dim, with card and site names in
Cream and a spent cost set apart in Ink Spent rather than by a separator. A
line that wraps hangs its continuation 10px past its first word, so the
start of every entry sits on one edge. The lines of one action sit on its
band (The Action Band Rule): 1px edges, 4px radius and 4px of space at the
band's two ends, 6px of right padding, the hanging indent kept inside. A band
opens with its tag: the action's name in 11px uppercase, 700, 0.12em
tracking, in the band's color, then the Supply it spent in 12px, 0.6em after
it. Inside a band a spent cost is Ink Dim, because Ink Spent falls under
4.5:1 on a band's fill. A Wake's Take Wealth, phase changes, triggered
procedures, state-based changes and headlines stand outside any band, and the
"Since you last looked" rule splits a band in two. Three reading aids sit on
that list.
The current turn's headline sticks to the pane's top edge on the Pane fill,
so the lines under it scroll beneath their turn. Where the reader left off,
"Since you last looked" is a Brass Label rule across the list, its lines in
Brass Line. While the reader is scrolled up, a Control-face "New" chip
rides the list's bottom edge; like the stuck headline it sits past the
scroller's padding, so it meets the pane's edge with no line showing under
it. The pane heading itself opens the log overlay; it answers hover in
Bright Cream, and because it is a control it wears 6px of padding given
back as margin, so its hit area is a Control's height and its focus ring
sits clear of the letters while the header strip stays 39px.

Taken-back moves (undo) stay where they were, folded into one group per
contiguous run: a full-width toggle line in italic Ink Dim, "▸" closed and
"▾" open, naming who took the moves back with each player in their seat
color. Opened, the lines keep their bands and colors and are struck through
with an Ink Spent line. A group is closed until the reader opens it, and it
stays open through the redraw an undo or a redo causes, even when a redo
changes the group's first line; that redraw keeps the reader's place. The "Since you last looked" rule never splits a group and stands
before it instead.

The **log overlay** is the whole log over the table. It takes the card
overlay's scrim and holds a Pane-fill panel with a Line-pane border, full
height, at a 46rem measure, under a pane header with Close. Its list is the
pane's list at the pane's 13px; the overlay adds room, not scale, and there
the round headlines stick instead of the turns.

The **Chronicle Details** overlay gathers the Chronicle's meta information
over the table: the log overlay's scrim and layer, a Pane-fill panel at a
50rem measure under a pane header naming the Chronicle, with Close. Its
content scrolls in one column: a quiet Ink Dim line ("Chronicle Details ·
Era target N"), the Foundations, the Era Scorepad with each lineage's
legacy chips, the Atlas's Recent site drawn as one mat row at the map's
100% (scrolling sideways in a narrower panel), and the Chronicle Phase
aids in the Foundation Strip's face. It is read-only. The card overlay
stacks one step above it and closes first on Escape. It opens from a wide
Control-face button after the Shared Bank on the table's edge, which takes
the edge's whole width on a phone.

The **card list** shows cards in pile order: what Scryer or Oracular Pig
looked at, or a log line's list of more than five cards. It is a count title
in the Brass Label over a grid of ordinary card faces, each a face or a back
as the viewer may identify it, and the grid scrolls inside itself. The
container's font size sets the least column width, one card box; the
columns then share the list's whole width, and each card follows its
column at the card ratio, as a site's card row does. In the action pane it
sits between the decision's heading and Done, about a row and a half tall,
so a longer pile shows that it scrolls and Done stays in reach. From the log, the count ("6 cards") reads as part of the sentence, a
Cream name underlined in Brass Line, and opens the list in the card overlay.
There the list takes a 60em measure at 0.8em, never smaller than the action
pane's 0.9rem and never the lone card's 1.9em, and scrolls with the overlay
body. The card overlay stacks one step above the
log overlay, so a list opened from the whole log covers it.

Every pane's empty or
loading line, and a waiting or seat notice in the Actions pane, is Ink Dim
0.82rem. On the map the empty line is set against the scale
(`0.82rem / --map-scale`) and centered, so it reads at one size whatever
Fit came to. The pane header is each pane's visible title; the `h2`s the
renderers write inside a pane ("The World", "Available actions", a decision's
heading) are kept for the document outline and taken off the screen with
the clip pattern, never `display: none`.

Text selection is brass on Base (`::selection`), so the one browser surface
a player touches in every pane carries the palette.

### Hover Note
The table's tooltip, in place of the browser's `title`, which is slow and
wears the system's chrome. An element asks for one with `HoverTip.set`
(`data-tip`); never set `title`.
- **Face:** Raised fill, 1px Brass Line border, 4px radius, `6px 10px`
  padding, Cream 13px at 1.4 line height, at most 20rem wide, with the note
  lift. A rotated-square arrow in the same fill and border points at the
  middle of the element.
- **Place:** centered 8px above the element, below it where the top of the
  window leaves no room, always 8px inside the window. It never takes the
  pointer.
- **Timing:** a mouse resting 150ms; at once on keyboard focus, and at once
  for a second note within 300ms of the last. It neither fades nor moves.
- **Touch:** a tap on a Withheld control shows its note; a tap elsewhere
  hides it. Touch passing over anything else shows nothing.
- **Hides** on leaving, blur, a press elsewhere, scroll, Escape, or a render
  that removes the element.

### Consent Column
A power the viewer rules opens in the card overlay with their consent
column after the details (consent design, ruling 16; reconsider design):
beside them where the overlay is wide enough, under them where it is
not. Beside the details it keeps its content's width; under 620px,
alone on its line, it fills the line up to 22rem. The column carries a
16px top margin on
top of the overlay body's gap, and reads at the details column's size,
`0.82em`.
- **Heading:** "Who may ignore this power", in Brass Label, 12px over
  the first row.
- **Preference row:** one per other player, 12px apart. The player's name
  has its own line. Under it, 4px down, stand that player's three
  settings, "Never Allow", "Case-by-case" and "Always Allow", in equal
  thirds of the column, 6px apart, so the three always share one line,
  at 360px too. The three are one group, named for the player.
- **Setting:** the compact Control face. In thirds it takes 6px of side
  padding, because the third sets its width. The setting in force is
  pressed (`aria-pressed="true"`): a Selection border on Selection Fill,
  the column's one selected thing. Without control the settings wear
  the Disabled face and answer no hover; the setting in force stays
  pressed under it. Where the main pointer is coarse they grow to 44px.
- **Requests list:** under the rows, absent while the power has no
  requests this turn. Its heading, "Requests this turn", is the rows'
  heading again, 20px under the last row and 8px over the first entry.
  Entries stand 12px apart, newest first. An entry is one line saying
  what was asked ("Blue asked to select Deep Woods"), a quiet second line
  in Ink Dim for the other powers the answer covers ("Also answers Secret
  Police"), and a line with the state as a word ("Refused", "Allowed",
  "Allowed, used") before one compact Control button, "Allow" or
  "Refuse". An automatic power's entry says what happened in its first
  line ("Blue's Tyrant: deactivated") and shows its button alone. Each
  entry is a group named by its first line.
- **A change that cannot be made** keeps its button, in the Withheld
  face: the Disabled face with `aria-disabled="true"`, so it takes focus
  and a tap, and the hover note gives the reason. The reason is never
  printed in the list. Without control an open button is disabled.
- **Live:** the list is the one part of the card overlay redrawn from
  each snapshot, and only when it changed, so an open hover note is left
  alone. Focus stays on the entry's button, whatever it now reads. A
  clicked button waits in the Disabled face, as `aria-disabled`, so it
  keeps the focus, until the table's position or its shown failure
  changes; a repaint of the same position leaves it waiting.
- The column uses no amber and no second blue: consent amber stays on
  the option a player may ask about, and selection blue on the pressed
  setting.

### Inputs / Fields
- **Style:** Base fill, white text, Line-mid border, 6px radius, 8px padding,
  44px minimum height, `font: inherit`. Host-page inputs use browser defaults
  with `font: inherit` and 0.5rem padding.
- **Focus:** browser default on the host page; the table's focus outline
  inside the table.
- **Error:** `.error` sets Error Line border and Error Text.
- **Number inputs** in negotiation are 5em wide; distribute steppers are
  `−` / `+` buttons of 2.2em around a tabular-nums count.

### Navigation
There is no navigation bar. The Players pane header carries Settings for
every player and, in development, the Dev tools toggle beside it; the
World pane header carries the zoom controls (−, percentage
label, +, Fit). The developer panel is a fixed aside, top-right, 540px wide,
in the off-palette purple with the overlay lift. Settings opens in the
same place, 360px wide, on Base with a Brass Line border; the two never
show together.

### Game Art
**Game art** is a switch in Settings, on by default; a player may turn it
off or on. While it is on the table shows the host's art images in
place of what it draws. The switch is a
full-width Control 44px tall, its name at the left and On or Off at the
right; on, it wears the selection colours. When the server has no art it
wears the Withheld face, with the reason on the line below and in its
hover note.

- **The layer.** An image is laid over the box that draws the same thing
  and never sizes it; every box already has its real proportions, so the
  layout is the same with art or without. When the image has loaded the
  box is `art-ready` and its `printed` content is hidden with opacity,
  which keeps the text in the accessibility tree. Printed content follows
  its nearest box, so each box falls back to its drawing alone when its
  image is slow, missing or failed.
- **What stays over art.** Tokens, warbands, pawns, counts, option rings
  and badges. Each stands on a chip: Base, see-through, 65% opaque, from
  one setting (`--chip-ground-alpha`, `--chip-ground`), a fill and a
  same-colour shadow with no padding. Over art its words are Bright
  Cream, whatever player they name, with a Base edge
  (`--chip-text-edge`): 5.2 : 1 on the ground over white art, where the
  black player's colour measured 2.6 : 1 (R59, R60, R65). The piece's
  picture carries the player's colour; with art off the words keep it.
  The chips are a bank's count, a pile's count, the tracker's lines,
  loose tokens on a site, a banner's resources, a pawn's name and a
  force's count. A site's pieces have no chip: each is outlined along
  its own shape in Bright Cream, and the Empire's warbands in gold
  (`--empire-edge`, R72).
- **Site powers.** A site's power buttons are controls, not print. Each
  stands on the part of the shield the site's card prints its power in;
  over the art its label and its drawn outline hide with the print and
  the button keeps its place, focusable, with its hover note, so the
  printed symbol is what a player clicks.
- **A site's box.** The site's card covers the frame the mat prints and
  the frame's line: the frame grown by 8 mat pixels a side, the image
  fitted with `cover`. The drawn face has the same box.
- **The mat.** Over the mat a favor bank drops its own pill, unless a
  decision offers it, and an empty pile drops its fill: the mat prints
  both. The tracker's lines are chips.
  An empty card slot's dashed line is Bright Cream with a Base line
  under it; each is two pixels on screen at any zoom, its width
  following the map's scale, with art on and off (R64).
- **Favor banks.** A bank's parts stand where the mat prints them, at
  every zoom, with art on and off: the suit's glyph on the emblem, the
  favor filling the circle, and the count over the favor on a chip's
  disc (62% of the circle, the figure 44% of it). On the far zoomed-out
  map the count takes the whole circle, so it holds about 9px on a phone.
- **Banners.** What a banner holds stands in a chip at the middle of its
  face, a third down from its top, 24% of the face's width in size, so
  it reads on the zoomed-out table as a bank's count does; the same box
  with art on and off (R62). The drawn name stands at the face's foot.
- **The round wheel.** The current round carries the round marker, a
  disc in Round Marker silver with a Line Mid rim at the centre of its
  wedge, 16 of the wheel's 200 units in radius, with art on and off, and
  the round's number in Base at the disc's centre, over the mat too
  (R57). Every other number stands at its wedge's centre, printed. Over
  the mat the current wedge keeps
  its Bright Cream border and drops its brass fill. The Usurper's token
  fills the limiter's wedge, its point to the hub, in a box 54 by 55 of
  the wheel's 200 units; drawn, it is the wedge's own shape in the
  limiter's red with a small diamond in its rim. The lock's words are
  the hover note of the whole wedge (R58); the tracker's name and its
  line state the lock for assistive technology (R67).
- **An offered site or bank.** A site's ring runs along its card's edge,
  frame line included; a favor bank's ring is drawn over its favor.
- **The Oath goal.** In the shared bank the Oath goal is its card, the
  goal's ratio at a banner's height, with the holder in words under it;
  drawn, the plate holds the goal's title, and on the zoomed-out edge
  the goal's short name at the glance size, as a banner's.
- **Glyphs.** A token glyph keeps its `svg` and holds the symbol's image
  inside it, fitted to the glyph's square. A card's text shows the printed
  symbol; favor and secrets lying in play show the token itself, and
  warbands and pawns the piece of their colour. The black pawn and
  warband carry a 1px Cream edge so they read on the dark table.
- **Dice.** A rolled face shows a square crop of its die's sheet, centred
  in its chip; the chip keeps its size.
- **Turned cards.** A Vision in a denizen box, a pile lying on its side
  and a title on its plate are each turned a quarter, counter-clockwise,
  so a quarter turn clockwise by the reader gives the upright card.
- No transition and no animation: an image appears when it has loaded.

### Player Boards
One board per player in the strip: 300px minimum, `6px 12px` padding,
0.82rem, a Line-mid right border. The active board gets a dashed `#c8b48b`
outline and a `#29251d` fill. The identity line joins name, role and title
with drawn "·" separators in Ink Separator. Cards on a board render at 0.86em
in one row beside the identity column, the board as wide as the row
(Layout). The Supply
figure and a region's discard pile are buttons on the pill hover that open
the text and card-list overlays: Supply at Rest and the pile's cards.

### Foundation Strip
The six foundation setup cards, read-only (`FoundationStrip`, drawn by
`SetupCardStrip`, which the Chronicle Phase aids share). In Chronicle
Details they stand first, in three columns, one column at 620px wide and
narrower, as the aids' strip does, one row a card: Base
fill, 1px Line border, 4px radius, `4px 8px` padding, the numeral in Ink Dim
700 and the name of the face in use in Georgia 700. The name holds one line
and is cut with an ellipsis where the column is too narrow; the whole name
stays in the hover note and in the row's label. An altered
card adds the word "Altered" under its name, in Parchment Dim uppercase at
`max(0.72em, 0.7rem)`, 700, 0.1em tracking. The word alone marks it: the
frame stays Line, because brass on the board means an option. A row is a
button that opens its face's rules in the text overlay, and answers hover as
a Control does (Pressed fill, Bright Cream border). The Chronicle Phase aids
share the face, with no numeral.

## Do's and Don'ts

### Do:
- **Do** keep saturated color on the pieces: suits, tokens, dice, players,
  plan sides. Keep UI surfaces in the warm neutral ramp with brass as the
  accent; the three painted map regions are the only colored surfaces.
- **Do** give every new token or suit its own glyph in `TokenSprite` before
  giving it a color.
- **Do** size cards through the container's font size (`ex`-based
  `--card-w`), never with a per-context pixel width.
- **Do** reserve space for every state at rest: transparent borders, inset
  rings, negative-offset outlines.
- **Do** keep every site the same fixed height and every action button at
  least 44px tall.
- **Do** use Georgia for names of sites, regions, cards and the page title,
  and Atkinson for everything else.
- **Do** use a pill for a count or a state of a player, and a dashed border
  for something not yet real.

### Don't:
- **Don't** add `transition` or `animation`. State changes by color, ring and
  outline only.
- **Don't** put a resting `box-shadow` on a board piece; only the developer
  panel and the hover note lift, and only the card, log and Chronicle
  Details overlays scrim.
- **Don't** introduce grey or blue-tinted neutrals, blue-purple gradients,
  glassmorphism or translucent panels.
- **Don't** add parchment textures, scrollwork, blackletter, bevels, gloss
  or glowing borders beyond the target halo and focus outline.
- **Don't** use selection blue for anything except "selected".
- **Don't** reuse a suit, token, die or player color for UI meaning.
- **Don't** let a hover, focus or preview change the size of a card, site
  or player board.
