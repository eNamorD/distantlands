# Game art implementation rulings

Rulings the owner's orchestrator made while the
[game art design](2026-11-26-game-art-design.md) was implemented, on
questions the design and its plans did not settle. Each entry gives the
question, the decision and the reason. The design's own decisions are not
repeated here.

Plans: [slice 1](../../plans/2026-11/2026-11-26-game-art-slice1.md),
[slice 2](../../plans/2026-11/2026-11-26-game-art-slice2.md),
[slice 3](../../plans/2026-11/2026-11-26-game-art-slice3.md),
[slice 4](../../plans/2026-11/2026-11-26-game-art-slice4.md).

## Slice 1

**R1. Denizens with no "(NF)" file.**
Question: the catalog has 255 denizens, and only 33 of them are among the
240 "(NF)" files. The other 222 have only the base file `<Name>.png`,
which the design's folder left out.
Decision: a card's path is `cards/<Name> (NF).png` when the New
Foundations set has that file, else the base file `cards/<Name>.png`. The
catalog holds the explicit name list for each form. `game-art.md` lists
both and says the folder is a copy of the whole `en-US` directory, whose
unused files are ignored. The design's folder section is amended to match.
Reason: with the "(NF)" files alone most of the world deck stays drawn,
which defeats the feature. The owner confirmed it: a file is labelled
"(NF)" because it replaces base game art.
Source of truth: the `bgs-cards` clone's card data
(`content/card-data/oath/en-US`). A card uses the image its entry tagged
"New Foundations" names. The catalog's name lists are checked against
that data, not guessed from file names: all 255 denizens, 48 relics, 60
edifice faces, 36 legacies, 24 sites, the four Visions and the Conspiracy
were checked on 2026-11-26, and no entry names a file outside the two
forms.
Slice/files: slice 1; `ArtCatalog.scala`, `docs/operations/game-art.md`,
the design's "The art folder".

**R2. A card the viewer knows that lies facedown.**
Question: a knowable card shows its back at rest and a summary of its face
on hover, inside the same box; the design did not say which image goes
where.
Decision: the back's image goes on the box, and the face's image on the
hover summary, which is a box of its own with its own fallback.
Reason: the viewer knows the card, so its summary should match every other
face.
Slice/files: slice 1; `CardFace.scala`, `frontend/styles.css`.

**R3. Which printed content a ready box hides.**
Question: the design's rule `.art-ready .printed { opacity: 0 }` reaches
into boxes nested in a ready box, so a nested box whose own image is
missing would lose its drawn content.
Decision: printed content follows its nearest box. `.printed` reads the
custom property `--printed-opacity`; each box kind sets it to 1 and a
ready box sets it to 0. The design's `ArtLayer` text is amended to
describe it.
Reason: the design's selector breaks the box-by-box fallback for nested
boxes, which the design's goal requires.
Slice/files: slice 1; `frontend/styles.css`, the design's "`ArtLayer`".

**R4. `--art-path` naming something that is not a folder.**
Question: the design did not say what the server does then.
Decision: the server starts with no art and logs
`art: <dir> is not a folder; no game art is served`.
Reason: art is optional and must never block a game.
Slice/files: slice 1; `ArtLibrary.scala`.

**R5. An environment variable for the art folder.**
Question: every other option has a `DLQ_*` variable; the design named only
the flag.
Decision: `DLQ_ART_PATH`, read as the other options' variables are. It is
documented with the flag in slice 3.
Reason: consistency with every other option.
Slice/files: slice 1; `ServerConfig.scala`.

**R6. How much of the catalog each slice holds.**
Question: whether slice 1 lists every path the finished feature serves.
Decision: the catalog grows with each slice's surfaces. The test that
`game-art.md` equals `ArtCatalog.allPaths` holds at every slice.
Reason: keys without a consumer are untested shape.
Slice/files: every slice; `ArtCatalog.scala`,
`docs/operations/game-art.md`.

**R7. Six small points of slice 1.**
Question: details the design left open.
Decision: the manifest is served `Cache-Control: no-cache`, and only art
files carry the day's cache. While the manifest has not arrived the switch
is disabled with "Loading the art list…". A disabled switch shows Off,
whatever the stored preference. Opening Settings closes the development
panel and the reverse. The direction a Vision's image is turned in a
denizen box is confirmed by eye in the browser check and must match the
direction the inspection overlay shows a Vision's long edge. A dormant
legacy its viewer knows gets its face's image and keeps the Dormant tag.
Reason: each is the least surprising behaviour and none conflicts with the
design.
Slice/files: slice 1; `ArtRoutes.scala`, `SettingsDialog.scala`,
`GameTableShell.scala`, `CardFace.scala`, `frontend/styles.css`.

## Slice 1 browser check

**R8. Which way a Vision's image is turned in a denizen box.**
Question: the image is landscape and the box portrait, so the image is
turned a quarter; the design did not say which way.
Decision: `rotate(-90deg)`. The card's top edge points left and its text
reads from the foot of the box upward.
Reason: a quarter turn clockwise by the player gives the upright view, as
with a physical card laid sideways.
Slice/files: slice 1; `frontend/styles.css`.

**R9. Where the Settings dialog opens on a phone.**
Question: on a phone the dialog opens at the upper right and covers the
Actions and Log switch while it is open.
Decision: keep it there, as the development panel is.
Reason: one pattern for both panels; it closes with Close or Escape.
Slice/files: slice 1; `frontend/styles.css`.

## Slice 1 review

**R10. Symbolic links in the art folder.**
Question: the scan keeps a catalog path whose file is a symbolic link, so
a served file may lie outside the folder.
Decision: accept, on purpose: a host may link `cards/` to a `bgs-cards`
clone. A test pins that a linked file under a catalog path is listed and
served, and `game-art.md` says so.
Reason: the host owns the folder; whoever can write there can already
place any file under a catalog name.
Slice/files: slice 1 review; `ArtLibrary.scala`,
`docs/operations/game-art.md`.

**R11. `/art` and the seat check.**
Question: the manifest and the images are served to anyone who can reach
the server, with no seat cookie.
Decision: `/art` stays outside the seat check.
Reason: the manifest and the images carry no game state, the page shell
is public too, and a seat check would break the browser's image cache
across seats. The orchestrator flags it to the owner.
Slice/files: slice 1 review; `ServerRoutes.scala`.

**R12. What the stylesheet suite pins.**
Question: `StylesheetArtSuite` asserts the text of declarations, not what
a browser lays out.
Decision: accepted. The layout-invariance tests and the browser check
cover behaviour.
Reason: the test browser has no CSS engine.
Slice/files: slice 1 review; `StylesheetArtSuite.scala`.

## Slice 2

**R13. Foundations, the Oath goal and a board's legacies.**
Amended by R37: the Oath goal is a card in the shared bank. Foundations
and a board's legacies keep this ruling.
Question: the design lists "the legacy and foundation strips, and the oath
goal" among the card faces, but on the table a foundation is a one-line
row, the Oath goal a text button and a board's legacy a pill; none is a
card box.
Decision: each gets its image in the inspection overlay, on the plate or
the card face drawn there. The rows, the button and the pills stay words.
The design's surface list is amended to say so.
Reason: the design forbids a layout that changes with the option, and
redrawing the strips as card boxes is the roadmap's separate Table UI
rework.
Slice/files: slice 2; `CardInspectionOverlay.scala`, `SetupCardStrip.scala`,
`FoundationStrip.scala`, `WorldBoardRenderer.scala`, the design's "The
surfaces".

**R14. A facedown legacy's pill.**
Question: whether the L pill on a player board shows the legacy back.
Decision: it stays drawn.
Reason: it is a pill on an abstract board, not a card box.
Slice/files: slice 2; `LegacyStrip.scala` (unchanged).

**R15. A site's power buttons over the image.**
Question: where the buttons go once their printed labels are hidden.
Decision: they stay in place. The browser check reports where each lands
on the site's art. A ruling is needed only if a button covers the card's
name band or cannot be found by hover.
Reason: the buttons are the map's only opener for a site power, and their
place over the art is best judged on the art.
Slice/files: slice 2; `ServerUiSupport.scala` (unchanged).

**R16. Piles on the mat.**
Question: how a deck or a discard pile shows art.
Decision: a pile on the mat shows the back of its top card's kind when
the viewer may know the kind and the pile holds a card. The world deck and
the discards lie on their sides, so their back is turned a quarter, as a
Vision is (R8). The count stays over the back, readable to the contrast
`DESIGN.md` asks. With art off a pile looks exactly as it does today: the
class that marks a sideways pile may be in the DOM but changes nothing
drawn. An empty pile, a pile whose top kind is hidden and a pile drawn off
the mat stay drawn.
Reason: the mat prints each pile's place, and the back is what lies there.
Slice/files: slice 2; `ServerUiSupport.scala`, `WorldBoardRenderer.scala`,
`frontend/styles.css`.

**R17. Chronicle Details' Atlas rows.**
Question: the Atlas rows are drawn by the world's site renderer, inside
the table.
Decision: they show site art.
Reason: it is the same renderer; suppressing art there needs a special
case with no benefit.
Slice/files: slice 2; `WorldBoardRenderer.siteRow`.

**R18. The rectangles placed by eye.**
Question: what to do when the tracker's line, the Visions Drawn label or a
favor bank box covers printed art on the mat.
Decision: move it and report. The rectangle moves for art on and off
alike, with the numbers before and after in `MatLayout`,
`asset-proportions.md` and the report, and the `MatLayout` suite still
passing. A bank's count that sits outside or badly off the mat's circle is
adjusted the same way.
Reason: the roadmap item asks for exactly this check.
Slice/files: slice 2; `MatLayout.scala`, `docs/catalog/asset-proportions.md`.

**R19. The site back and the Oath goal back.**
Question: whether the catalog lists them.
Decision: no. No surface draws either.
Reason: R6.
Slice/files: slice 2; `ArtCatalog.scala`.

## Slice 2 browser check

**R20. A site's power buttons over its art.**
Replaced by R45: the owner asked for no power words over a site's art.
Question: with their printed labels hidden, the buttons were invisible
controls with no cue.
Decision: on a ready site each site-power button shows as a small chip:
its label visible on the name band's ground, in the same position and box
as now, with no layout change; the invariance test covers it. The label
inside a site-power button therefore stops following `--printed-opacity`
on a ready site, and the design's site card bullet is amended. The chip's
contrast is measured against `DESIGN.md`, and so are the `#1a1610d9`
grounds slice 2 added.
Reason: an invisible control with no cue fails `DESIGN.md` and the owner's
rule that players must see what they can act on; the button is a control,
not print (R9 of the real proportions design).
Slice/files: slice 3; `frontend/styles.css`, the design's "The surfaces".

**R21. An empty pile on a ready mat.**
Question: an empty pile drew its empty box over the slot the mat prints.
Decision: an empty pile on a ready mat drops its drawn fill so the mat's
printed slot shows. With the mat not ready it is unchanged.
Reason: the mat prints the slot; a drawn box over it is duplicate print.
Slice/files: slice 3; `frontend/styles.css`.

## Slice 3

**R22. How a glyph holds its image.**
Question: the design says each glyph becomes a span holding the printed
character and a 1em image; a glyph today is one `svg.token-glyph`.
Decision: keep `svg.token-glyph` and add an SVG `<image>` inside it,
hiding the sprite's `<use>` on load, with the same load, error and
remembered behaviour as `ArtLayer`, per glyph. The design's wording is
amended.
Reason: no DOM change with art off, and some two hundred selectors stay
valid.
Slice/files: slice 3; `ArtLayer.scala`, `RulesTextRenderer.scala`.

**R23. Favor and secrets: the symbol and the token.**
Question: the folder has the printed symbols and pictures of the tokens.
Decision: the printed symbol where a card prints it (rules text, a
power's cost, a Forge price, a cost badge); the token's picture where
tokens lie in play (on a card, a site, a bank, a banner).
Reason: that is what each is on the physical table.
Slice/files: slice 3; `RulesTextRenderer.scala` and its callers.

**R24. Which die is which symbol.**
Question: three die symbols, three die tokens.
Decision: `[defense-die]` is `symbol-diceb.png` and `[attack-die]` is
`symbol-dicer.png`, as the card data shows (Wrestlers, Bear Traps).
`[round-die]` is `symbol-dicep.png`: the card data uses it where the end
of the game is rolled for (Squalid District, "Whenever the die is rolled
to end the game"; the ruined site setup rules and Stone Portal, where our
text has `[round-die]`).
Reason: evidence from the card data, not elimination.
Slice/files: slice 3; `ArtCatalog.scala`.

**R25. The die chip.**
Question: a chip is not square and grows with its glyphs.
Decision: the face's square crop is centred in the chip and the chip
keeps its size; its glyphs hide when the crop is ready. A doubled face
must still read as doubled: if the sheet's face does not print the "×2",
the chip's "×2" stays visible.
Reason: the chip is the roll's place in the text; the crop is the face.
Slice/files: slice 3; `DieFaceChip.scala`, `frontend/styles.css`.

**R26. Pieces by colour.**
Question: which piece each force and pawn shows.
Decision: a player's colour for pawns and warbands; Imperial warbands
purple; bandits `tts/tokens/bandit.png`. The warband the Supply track
prints under each band stays drawn.
Reason: the pieces' own colours; the Supply track is print on an abstract
board.
Slice/files: slice 3; `ArtCatalog.scala`, the renderers.

**R27. The light outline.**
Question: the design names the black warband.
Decision: the black pawn gets the light outline too.
Reason: the same visibility problem on the dark table.
Slice/files: slice 3; `frontend/styles.css`.

**R28. The title's plate.**
Question: the overlay's plate is 1016 : 700 and the title files are
602×827.
Decision: keep the plate's ratio. The title's image is fitted with
`object-fit: contain`, turned a quarter only if the file is plainly the
landscape card stored on its side. No plate ratio changes in this work.
Reason: the plate's shape is the real proportions design's.
Slice/files: slice 3; `WorldBoardRenderer.scala`, `frontend/styles.css`.

**R29. The festival marker.**
Question: the map's band is about 11 : 1 and the art 2.9 : 1.
Decision: the image goes on the overlay's printed plate only; the map's
band stays drawn.
Reason: the art would be a sliver in the band.
Slice/files: slice 3; `FestivalMarker.scala`.

**R30. The first player marker.**
Decision: it stays words; no file is listed.
Reason: it is a pill on an abstract board (R14).
Slice/files: none.

**R31. The Visions Drawn marker and the round marker.**
Decision: the Visions Drawn marker takes its picture on its cell. The
current round's wedge stays drawn; the owner said the round marker needs
no art.
Slice/files: slice 3; `WorldBoardRenderer.scala`.

**R32. Restriction marks.**
Decision: the adviser-only and site-only banners take the two
restriction symbols; an edifice's towers stay drawn.
Reason: the folder has no tower symbol.
Slice/files: slice 3; `PowerMarks.scala`.

**R33. Files with no surface, and the Usurper's marker.**
Question: which files the catalog leaves out.
Decision: `symbol-chancellor.png`, `symbol-x2.png`, the suit tiles,
`festival-back.jpg`, `first-player.jpg` and the round die's texture are
not listed. The Usurper's limiter is a piece in play: the round wheel
draws it as a mark on the limiter's round, so it takes
`tts/tokens/usurper.png` there. The "Usurper locked" line under the wheel
is words and stays.
Reason: R6; a piece in play is drawn as its piece.
Slice/files: slice 3; `ArtCatalog.scala`, `WorldBoardRenderer.scala`.

## Slice 3 browser check

**R34. The ground under forces, loose tokens and pawns.**
Rewritten by R51 and then R61 for pawns and warbands; it stands for
loose tokens, whose ground is now the see-through chip ground (R59) and
whose words are Bright Cream over art (R65).
Question: on the name band's translucent fill the black player's colour
measured 4.17 : 1 over white art.
Decision: forces, loose tokens and pawns on a site's art stand on opaque
Base.
Reason: measured contrast; black fails on the translucent ground.
Slice/files: slice 3; `frontend/styles.css`.

**R35. The pawns' ground.**
Rewritten by R51: a pawn's picture has no ground, its name has a chip.
Question: the ground was the pawns' whole row, a dark strip across the
site's art for one pawn.
Decision: the ground hugs the pawns. It lies on each pawn that is not an
option target; a pawn a decision offers keeps its own background and
shadow for its option states. Box sizes do not change.
Reason: a strip hides art for nothing.
Slice/files: slice 3; `frontend/styles.css`.

## Whole-feature review

**R36. What the layout-invariance tests cover.**
Question: the invariance tests compare markup with art attached but never
dispatch `load`, so they do not compare the ready state.
Decision: they need not. The ready state's layout is covered by the
stylesheet pins (R12) and by the browser check's rectangle comparison.
Reason: the test browser has no layout engine.
Slice/files: `CardArtSuite`, `WorldArtSuite`, `PieceArtSuite`,
`DieArtSuite`.

## Slice 4: the owner's review of the running table

**R37. The Oath goal in the shared bank.**
Question: the owner asked for "the Oathkeeper image" in place of the
words "Oathkeeper of Supremacy"; the folder has the Oath goal card and the
Oathkeeper title.
Decision: the Oath goal card. It is a card box at the goal's ratio and
the banners' height, before the banners, and still the button that opens
the goal's overlay. The holder is a line of words under it. With art off
the box holds the drawn goal face at the same size. This amends R13 for
the Oath goal; foundations and a board's legacies keep R13.
Reason: the section names the goal, and the title's art already has its
plate.
Slice/files: slice 4; `WorldBoardRenderer.sharedBank`,
`frontend/styles.css`.

**R38. A site card and the frame the mat prints.**
Question: the mat's frame line showed around a site's card.
Decision: the site's box is the frame's rectangle grown by the line's
measured half-thickness on every side, and the image fills it with
`object-fit: cover`. The site's row and its neighbours do not move. The
drawn face takes the same box.
Reason: a one percent trim of the picture is invisible; scaling the card
whole would make sites taller than denizens.
Slice/files: slice 4; `MatLayout.siteCard`,
`docs/catalog/asset-proportions.md`.

**R39. The Usurper's token on the wheel.**
Question: the token was far smaller than the real one.
Decision: the token fills its wedge, its point to the hub. The drawn
fallback takes the same wedge shape. The round marker and the current
wedge's border lie over it.
Reason: that is the real token's size and place.
Slice/files: slice 4; `WorldBoardRenderer.roundTracker`, `ArtLayer`.

**R40. The round marker.**
Question: how the current round is shown.
Decision: a silver disc on the current round's wedge, for the game's
round marker, with art on and off. It takes a new colour,
`--round-marker`, recorded in `DESIGN.md`. Over a ready mat the current
wedge drops its brass fill and keeps its border and the disc; with art
off the fill stays.
Reason: the brass fill hid the mat's own wedge.
Slice/files: slice 4; `WorldBoardRenderer.roundTracker`,
`frontend/styles.css`, `DESIGN.md`.

**R41. Labels on the mat.**
Rewritten by R59: the chip's ground is the shared see-through one, and
by R65: the player named in a line is Bright Cream over art.
Question: the tracker's lines could not be read over the mat's art.
Decision: over a ready mat each line is a chip on opaque Base. With art
off the lines are unchanged.
Reason: the drawn mat already gives them contrast; the complaint was
about the art.
Slice/files: slice 4; `frontend/styles.css`.

**R42. Favor banks.**
Question: a bank's favor and count were too small to read.
Decision: the favor token fills the mat's circle, the count stands
centred over it on a small Base disc, as large as the disc allows, and
the suit's glyph stands on the mat's emblem. The drawn fallback has the
same three places.
Reason: legibility at Fit is the point of the request.
Slice/files: slice 4; `MatLayout`, `WorldBoardRenderer.favorBanks`,
`frontend/styles.css`.

**R43. A banner's overlay.**
Decision: the overlay shows the banner's own face at the overlay's size,
left of its rules, as a card's overlay shows the card.
Slice/files: slice 4; `BannerFace`, `CardInspection`,
`CardInspectionOverlay`.

**R44. Empty card slots on the mat.**
Decision: over a ready mat an empty slot's dashed outline is Bright Cream
with a dark line under it; a slot a decision offers keeps its ring. If
one pixel is too thin at a phone's Fit, the border's width follows the
map's scale, with art on and off alike.
Slice/files: slice 4; `frontend/styles.css`.

**R45. Site powers between slices 4 and 5.**
Question: R20's chips are removed (the owner's item 5) before slice 5
builds the click targets on the site's printed power symbols.
Decision: accepted for the time between the two slices; the buttons stay
focusable with their hover notes. If slice 5's click targets are deferred
to the roadmap, this is reopened before the branch is done. R20 is
replaced.
Slice/files: slice 4; `frontend/styles.css`.

## Slice 4 review

**R46. The limiter's round as the current round, drawn.**
Question: with art off, the current round's brass fill covers the drawn
limiter's wedge when both are one round.
Decision: accepted, no change. The server clears the limiter at round 4,
so the two never coincide in play.
Reason: an unreachable state needs no drawing.
Slice/files: slice 4 review; none.

**R47. Tests that read `MatLayout.siteCard`.**
Question: `MatBoardSuite` and `SiteRowSuite` compare a face's box with
`MatLayout.siteCard` instead of literals.
Decision: allowed. `MatLayoutSuite` pins the rectangle in literals, so
the other suites may read it.
Slice/files: slice 4 review; the three suites.

## Slice 5: pieces and powers on a site

**R48. The pawn row.**
Decision: six fixed pawn boxes, filled from the left. One pawn has the
size it has among six; a pawn's place and size do not change as others
come and go.
Slice/files: slice 5; `MatLayout`, `SitePieces`, `frontend/styles.css`.

**R49. Warband groups.**
Decision: built for one group, since the projection carries one force a
site. The row stays a row, so a second group would need no layout
change.
Slice/files: slice 5; `SitePieces`.

**R50. Names under pawns.**
Decision: a pawn's name stands under it at its share of the site at
every zoom, and is hidden from sight on the tiny map. It stays the
pawn's accessible name and hover note everywhere. The pawn's colour
carries identity when zoomed out.
Slice/files: slice 5; `frontend/styles.css`.

**R51. Grounds under pieces.**
Rewritten by R61: a ground stands behind the whole piece, and by R65:
the words on it are Bright Cream.
Decision: no ground under a piece's picture; the black pieces keep R27's
light edge. Over art only, a pawn's name and a warband's count stand on
a Base chip. An offered pawn's ring goes around its piece and name.
Loose tokens keep R34. This rewrites R34 and R35 for pawns and warbands.
Slice/files: slice 5; `frontend/styles.css`.

**R52. The pieces' size against the site.**
Question: a fixed ratio makes pieces smaller than today's on a
zoomed-out map.
Decision: the ratio holds on every map size, a phone's included, with no
floor.
Reason: the owner asked for it in words: "zooming in and out should
maintain the pawns' and warbands' size relative to the site".
Confidence: low on the phone's result; the owner judges it from the
slice's phone screenshot.
Slice/files: slice 5; `frontend/styles.css`, `DESIGN.md`.

**R53. The drawn power shield.**
Decision: a plain rounded outline with the powers' labels inside, cut
with an ellipsis in a half; the full label stays in the accessible name
and the hover note.
Slice/files: slice 5; `SitePieces`, `frontend/styles.css`.

**R54. Small power targets.**
Decision: targets under 24px are accepted when zoomed out. The hit area
is the print's region and no larger, so it never takes a click from the
pieces beside it. A zoom and Chronicle Details are the other ways.
Slice/files: slice 5; `frontend/styles.css`.

**R55. Two powers on one shield.**
Decision: the islands print Coast above and Island below; the other
pairs stand left and right in the order Enduring, Mountain, River,
Coast. Confirmed on the images of all five two-power cards (Ancient
City, Headwaters, Tidal Marshes, Fair Isle, Sunken Isles): none
disagrees, so the table has no exception.
Slice/files: slice 5; `MatLayout.sitePowerRegions`.

With slice 5's click targets on the shield, R45's gap is closed.

## Slice 5 review

**R56. A drawn power's label on the compact map.**
Question: with art off on the compact map a power's drawn label is a
share of the shield, about 4.5px at 50% zoom, and cannot be read there.
Decision: accepted. The hover note, the accessible name, a zoom and
Chronicle Details carry the power.
Reason: the label lives in the click region R54 fixes to the print's
size, and a floor on its size would overflow a half shield.
Confidence: low; flagged to the owner.
Slice/files: slice 5 review; `frontend/styles.css`.

## Slice 6: the owner's second review

**R57. The round marker's place.**
Decision (rewritten by the owner): the silver disc is centred in the
highlighted wedge and made larger, and the round's number stands in the
centre of the disc, dark on silver at 4.5 : 1 or better. The disc is
sized so the number reads at desktop Fit while the disc stays inside the
wedge. On the other wedges the numbers stay where they read, and the
limiter's diamond stays clear of round 4's number. As built: the disc's
radius is 16 of the wheel's 200 units, every number stands at its
wedge's centre, and the diamond stands in the wedge's rim.
Slice/files: slice 6; `WorldBoardRenderer.roundTracker`,
`frontend/styles.css`.

**R58. The Usurper's lock note.**
Decision: the whole wedge of the limiter's round carries the hover
note, with the token and with the drawn fallback. It carries no name of
its own (R67): the tracker's name and its line of words state the lock
for assistive technology.
Slice/files: slice 6; `WorldBoardRenderer.roundTracker`.

**R59. The chips' ground.**
Question: the owner asked for the bank counts' dark disc to be more
see-through: "let's try 65% transparency".
Decision (rewritten by the owner): the owner meant 65% opaque, so the
ground's alpha is 0.65. It is one custom property, `--chip-ground-alpha`,
which every chip ground over art uses. A figure may take a dark text
edge to stay readable. The owner still gets a comparison at 0.35 and
0.65.
Slice/files: slice 6; `frontend/styles.css`.

**R60. The same ground on the other chips.**
Decision: the shared ground goes wherever the text still reads over the
busiest art it can sit on, judged in the browser at 100% and at desktop
Fit, at alpha 0.65. A chip that does not read keeps opaque Base and is listed. Chips
with art off stay as they are unless the same token already drives them.
Result: every chip went see-through and none kept opaque Base: a bank's
count (in both modes, since one rule draws its disc), a pile's count on
its back and on an empty pile, the tracker's two lines, loose tokens on
a site, a banner's resources, a pawn's ground and a warband entry's.
What did not read was not a ground but a colour: a player's colour on
the ground over bright art. R65 answers that with Bright Cream words,
which measure 5.2 : 1 on the ground over white art.
Slice/files: slice 6; `frontend/styles.css`.

**R61. A ground behind the whole piece.**
Decision: one ground behind a pawn's picture and its name, and one
behind a warband entry, at the shared alpha. An offered pawn keeps its
ring around the same box and has the ground too. The black pieces keep
R27's light edge. This rewrites R51.
Slice/files: slice 6; `SitePieces`, `frontend/styles.css`.

**R62. A banner's resources.**
Decision: the favor or secrets a banner holds stand in the dark chip at
the middle of the banner's art, about one third down from its top, the
same box in both modes, sized to read at desktop Fit as the bank counts
do.
Slice/files: slice 6; `frontend/styles.css`.

**R63. Warbands drawn singly.**
Decision: a force of five warbands or fewer on a site is that many
pictures side by side; more than five is one picture and "x6". One to
five pictures fit the warband row without wrapping. The accessible name
and the hover note always state the number. The drawn fallback does the
same.
Slice/files: slice 6; `SitePieces`, `frontend/styles.css`.

**R64. Empty card slots' lines.**
Decision: twice as thick, the cream line and the dark line under it,
art on and off alike, still scaled with the map.
Slice/files: slice 6; `frontend/styles.css`.

## Slice 6 review

**R65. Words on a see-through chip.**
Question: on the 65% ground over bright art a player's colour fails
4.5 : 1 (black 2.6 : 1 and brown 3.1 : 1 on Salt Flats; black 3.15 to
3.44 : 1 in the tracker's line over the mat).
Decision: over art, words on a see-through chip are Bright Cream,
whatever player they name: pawn names, warband counts and the player in
the tracker's chips. The piece's picture carries the player's colour,
and a name is its own identification. With art off those words keep the
player's colour on their existing grounds.
Reason: measured contrast; Bright Cream is 5.2 : 1 on the ground over
white art.
Slice/files: slice 6 review; `frontend/styles.css`.

**R66. The black pieces on a chip ground.**
Decision: R27's light edge is strengthened for the black pawn and the
black warband where they stand on a chip ground, until the silhouette
reads at 100% and at desktop Fit, judged in the browser. Other colours
are unchanged. As built: a doubled Bright Cream edge, 1px and 2px.
Slice/files: slice 6 review; `frontend/styles.css`.

**R67. The limiter wedge's name.**
Question: the wedge's `aria-label` sat on a group with no role inside
the wheel's picture and was never announced.
Decision: removed. The hover note stays on the wedge; the tracker's
label and its line carry the lock for assistive technology. R58's
clause on the accessible name is rewritten.
Slice/files: slice 6 review; `WorldBoardRenderer.roundTracker`.

## Site pieces and offered cards (2026-11-27)

The owner's review of Malleable Frog's mock-up of a site, mocked up in the
browser and approved by the owner.

**R68. Purple is the Empire's alone.**
Question: the Empire's warband glyph wore a ring so it would not be
mistaken for a purple player's (slice 1's R7).
Decision: no lineage is purple. Purple is the Chancellor's, and every
purple warband is the Empire's, the Chancellor's and the Citizens' alike.
The new-game page never offered purple; the server now refuses it as a
participant's colour too. The ring is removed.
Slice/files: `TrustedGameProtocolCodec`, `frontend/styles.css`.

**R69. Pawns in two staggered rows.**
Decision: rewrites R48. A site's pawns stand in two rows of three on a
grid of seven columns: a pawn takes two, the upper row starts at the
first column and the lower row at the second, half a place right and a
little over the upper. With three or fewer only the upper row is used,
at the same size. The box runs from 25.5% to 83% of the frame's height,
under the warbands, and its lower row starts right of the
power shield. The names stay shown.
Slice/files: `MatLayout.sitePawnRow`, `frontend/styles.css`.

**R70. Overlapping warbands inside the top edge.**
Decision: rewrites R49's place and R63. The warband row lies inside the
card's top edge, a fifth of the frame's height tall, and ends just left
of the die the card prints (x 666 to 754, y 14 to 102 of the 770 by
596 image, the same on all 24). One warband is one picture, two are two overlapping, three
or more are three overlapping and an "x#" chip; each picture after the
first lies half under the one before. The row is as long as three
pictures and the chip whatever the count, and the pictures start at its
left, so a picture keeps its place.
Slice/files: `MatLayout.siteWarbandRow`, `SitePieces.warbandRow`,
`frontend/styles.css`.

**R71. No magnified die.**
Question: the defense number is printed on the site card's art, and at
table zoom it is hard to read; the drawn defense hides under art.
Decision: the site shows only the die its card prints. A copy of the
printed die, cut from the card's image and drawn 1.6 times its size, was
built and withdrawn on the owner's review: it did not look good enough.
The heading's defense stays what assistive technology reads.
Slice/files: none.

**R72. Outlines, not boxes.**
Decision: rewrites R61 and R66. Over art a site's pieces lose their dark
chip and are outlined along their own shape, Bright Cream, and the
Empire's warbands in gold (the favor's gold). A pawn's name and a
force's count keep a dark chip; R65's Bright Cream words stand.
Slice/files: `frontend/styles.css`.

**R73. An offered card's ring.**
Question: a card's image covered the 2px ring drawn inside it, so the
battle plans a player could pick were hard to find.
Decision: on a card the ring is drawn over the image, twice as wide, on
a layer that takes no pointer and lies under the pick's badge, and a
line and a glow stand outside the card at rest, brighter under the
pointer. Every offered card gets it, not only battle plans.
Slice/files: `frontend/styles.css`.

**R74. Loose tokens kept in their corner.**
Question: on the zoomed-out map the loose tokens are set at the glance
size, up to 3.6 times larger, and ran over the warbands at the card's top
edge.
Decision: the tokens stand in a corner the mat places on the card, from
its left to just short of the warbands and as tall as their row. Their
size is the glance size, but no more than 60% of the corner's height or
24% of its width, so zoomed out they shrink with the site. The owner
accepted that they read less well there.
Slice/files: `MatLayout.siteTokenCorner`, `ServerUiSupport.siteHeading`,
`frontend/styles.css`.

**R75. A board's warbands as their piece.**
Decision: the players pane shows a board's warbands as the piece the
player places and the count, like favor and secrets, in place of the word
"Warbands". An Exile's piece is their colour; the Chancellor's and a
Citizen's are the Empire's purple, since a Citizen's warbands are the
Chancellor's Imperial warbands. The figure's accessible name stays
"Warbands N" and its hover note is unchanged.
Slice/files: `WorldBoardRenderer.playerBoards`.

**R76. A site card's printed starting resources frosted over.**
Question: five site cards (Broken Peaks, Fair Isle, Mines, Shrouded
Woods, Solitary Pillar) print their starting resources in their upper
left. Over art, once those tokens were taken, the print still showed and
read as tokens on the site; with some left, the chip covered only part of
the print.
Decision: on those five sites, a frosted plate (a blur of a share of its
own height, a desaturated tint on the chips' ground) always covers the
print, at every count; the live tokens stand on it. The box is the same
on all five, x 10 to 146 and y 10 to 116 of the 770 by 596 image. The
projection says whether a site's card prints starting resources. With art
off the cover draws nothing. The Atlas's Recent site in Chronicle Details
shows the starting resources its card prints as its tokens, since a site
leaves the Atlas with them, so it is drawn as the map draws a site
holding them, with art on or off (owner's follow-up, 2026-11-27).
Slice/files: `SetupSiteProjection.printsStartingResources`,
`GamePresentationProjector.atlasSite`, `MatLayout.sitePrintedResources`,
`WorldBoardRenderer.siteRow`, `frontend/styles.css`.

**R77. The name's band starts right of the shield.**
Question: with art off the dark band at a site's foot spanned the whole
face, so it ran through the power shield, and the name stood centred in
the space past the shield, unlike the card.
Decision: the band starts where the shield ends and runs to the face's
right edge, as the card prints it, and the name stands at its left. Only
its lower right corner is rounded. Over art the band draws nothing.
Slice/files: `WorldBoardRenderer.siteRow`, `frontend/styles.css`.

**R78. The requirement in the name's band.**
Question: the requirement ("Forge" with its price, or "Recover N") stood
over the band at the face's right, where it covered the lower pawn row's
names.
Decision: the requirement moves into the band, at its right, as the card
prints its cost boxes beside the name. The name is set at 1rem and the
requirement at 0.85 of the site's text, so both fit on one line from
about 110% zoom. When they do not fit, as on the zoomed-out map, the
requirement moves up a line inside the band, so the name keeps its
length; only a name wider than the band is cut. R81 replaces the sizes.
Slice/files: `WorldBoardRenderer.siteRow`, `frontend/styles.css`.

**R79. Drawn warbands outlined.**
Question: with art off a site's warband glyphs, each half under the one
before, ran together into one shape and did not stand off the card.
Decision: a drawn warband glyph on a site wears the outline the pieces
wear over art: four hard shadows, 2.4% of the row, Bright Cream, and the
Empire's 3.2% in its gold edge. Only a site's warbands; the players pane
and the cards keep theirs.
Slice/files: `frontend/styles.css`.

**R80. A defense badge where the card prints its die.**
Question: with art off, a site's defense was a small die glyph per point
at the face's upper right, hard to find; the card prints one large die
holding the number.
Decision: on the mat the defense is a badge in the box where the card
prints its die: a die's outline (a hexagon) in Defense blue, holding the
count in Bright Cream, a share of its box at every zoom, 0 included. It
is the short form of defense, now shown at every zoom on the mat, so the
far zoomed-out swap of implementation ruling R5 no longer applies there.
The dice stay out of sight as the accessible name. Over art the badge is
printed and hidden.
Slice/files: `MatLayout.siteDefenseBadge`, `WorldBoardRenderer.siteRow`,
`frontend/styles.css`.

**R81. The name's band a share of the face.**
Question: art-off text kept the glance size on the zoomed-out map while
the art scales with it, so the name and the requirement no longer fit on
one line and the requirement covered the lower pawn row's names.
Decision: the band is a size container and its words are shares of its
width: the name 6.4%, the requirement 5.2%. The two keep one line at
every zoom. The owner accepted that they read less well zoomed out.
Slice/files: `frontend/styles.css`.

**R82. Power labels in two lines, a lone power shaped as the shield.**
Question: with art off, labels such as "Order Homeland" were cut to one
line ("Order Ho…").
Decision: a label takes up to two lines, breaking anywhere if a word is
wider than its part, and is cut after the second. A lone power, which
takes the whole shield, rounds to the shield's point at its foot; split
parts keep their square foot.
Slice/files: `frontend/styles.css`.

**R83. Each site its own tint.**
Question: with art off every site face had the same fill, so sites read
alike; the cards each have their own colouring.
Decision: each site's drawn face mixes 18% of its own tint into the Site
fill. The tint is the hue of the card's image, averaged over it and
saturated, so sites keep their card's colour; several share yellows, as
their cards do. Over art the image covers the fill.
Slice/files: `SiteTints`, `WorldBoardRenderer.siteRow`,
`frontend/styles.css`.

**R84. The mat's cost reminders, drawn and described.**
Question: with art off, the board lacked the travel and search costs the
mat prints under each region's name and over the Visions Drawn cells.
Decision: draw them as printed content in the places the mat prints them,
measured from the image: a travel chip per region (boot, then one arrow
and cost per region, left to right), a discard search chip per region and
three world deck search chips over the cells. The boot and spyglass are the
Travel and Search modifiers' emblems. The chip is a size container, so its
contents are a share of it at every zoom. Every chip, and every Visions
Drawn cell, carries a hover note in both modes: "Travel from the
Cradle..." with one line per region, "Searching the Cradle discard pile
costs 2 Supply", and for each world deck bracket, and the cells under it,
what its own counts cost: "With 0 Visions Drawn...", "With 1 or 2 Visions
Drawn...", "With 3 or more Visions Drawn...". The brackets are three
places, so each says what it means rather than the current count. The numbers are the mat's, held in the
frontend, which cannot use the engine's `TravelRules` and `SearchRules`;
they agree today.
Slice/files: `MatCostStrips`, `MatLayout`, `PowerMarks.actionEmblem`,
`WorldBoardRenderer`, `frontend/styles.css`.
